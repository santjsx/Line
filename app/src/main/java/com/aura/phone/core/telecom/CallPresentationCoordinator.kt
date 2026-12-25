package com.aura.phone.core.telecom

import androidx.core.content.edit
import android.content.SharedPreferences
import com.aura.phone.core.model.CallSessionState
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.settings.AppSettings
import com.aura.phone.core.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single authoritative coordinator for all application-controlled call presentation surfaces.
 *
 * Enforces strict mutual exclusivity between the compact incoming call popup
 * ([CallPresentationMode.INCOMING_POPUP]) and the full-screen call interface ([CallActivity]):
 * - Only one primary presentation owner exists at any instant.
 * - All transitions are serialized, generation-tagged, and re-validated against [CallRegistry].
 * - Answering, rejecting, disconnecting, or leaving RINGING cleans up obsolete incoming UI.
 */
class CallPresentationCoordinator(
    private val callRegistry: CallRegistry,
    private val surface: PresentationSurfaceAdapter,
    private val settingsRepository: SettingsRepository? = null,
    private val diagnostics: CallingDiagnostics? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val fsiFallbackDelayMs: Long = 700L,
    private val launchGuardTimeoutMs: Long = 1_500L,
    private val presentationPreferences: SharedPreferences? = null,
    private val foregroundContextDetector: ForegroundContextDetector? = null
) {
    private val lock = Any()

    private val _state = MutableStateFlow(CallPresentationState())
    val state: StateFlow<CallPresentationState> = _state.asStateFlow()

    private var currentSettings: AppSettings = AppSettings()
    private enum class AutomaticPresentation { RINGING, LOCKED_RINGING, ONGOING }

    private val automaticRequests = mutableMapOf<String, AutomaticPresentation>()
    private val minimizedIds = mutableSetOf<String>()
    private val ringingBannerDismissedIds = mutableSetOf<String>()
    private val keepMinimizedOnAnswerIds = mutableSetOf<String>()
    private val recoveryKeys = mutableMapOf<String, String?>()
    private var fsiFallbackJob: Job? = null
    private var launchGuardJob: Job? = null

    init {
        callRegistry.addSessionListener { reconcileNow("registry_sync") }
        // Audio and other flow-only updates also refresh the ongoing notification.
        scope.launch {
            callRegistry.sessionState.collect { reconcileNow("session_flow") }
        }
        settingsRepository?.let { repo ->
            scope.launch {
                repo.settings.collect { settings ->
                    synchronized(lock) {
                        currentSettings = settings
                        reconcileLocked(callRegistry.sessionState.value, reason = "settings_changed")
                    }
                }
            }
        }
    }

    fun onCallAdded(callId: String) {
        synchronized(lock) {
            diagnostics?.record("PRES_ADD", callId, "onCallAdded")
            reconcileLocked(callRegistry.sessionState.value, reason = "onCallAdded")
        }
    }

    fun onCallRemoved(callId: String?) {
        synchronized(lock) {
            diagnostics?.record("PRES_REM", callId, "onCallRemoved")
            reconcileLocked(callRegistry.sessionState.value, reason = "onCallRemoved")
        }
    }

    fun onDeviceStateChanged(isLocked: Boolean, isScreenInteractive: Boolean) {
        synchronized(lock) {
            val prev = _state.value
            if (prev.isDeviceLocked == isLocked && prev.isScreenInteractive == isScreenInteractive) return
            _state.value = prev.copy(
                isDeviceLocked = isLocked,
                isScreenInteractive = isScreenInteractive
            )
            diagnostics?.record("PRES_DEV", prev.ownerCallId, "locked=$isLocked interactive=$isScreenInteractive")
            reconcileLocked(callRegistry.sessionState.value, reason = "device_state_changed")
        }
    }

    fun onDialerForegroundChanged(isInForeground: Boolean) {
        synchronized(lock) {
            val prev = _state.value
            if (prev.isDialerInForeground == isInForeground) return
            _state.value = prev.copy(isDialerInForeground = isInForeground)
            diagnostics?.record("PRES_DIALER_FG", prev.ownerCallId, "dialerForeground=$isInForeground")
            reconcileLocked(callRegistry.sessionState.value, reason = "dialer_fg_changed")
        }
    }

    fun onCallActivityCreated(callId: String?, intentGeneration: Long = 0L): IntentValidationResult {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val result = when {
                intentGeneration == 0L -> validateIntentLocked(session, callId)
                intentGeneration == _state.value.generation && callId != null &&
                    session.calls.any { it.id == callId && !it.state.isTerminated } -> IntentValidationResult.VALID_LIVE
                else -> IntentValidationResult.STALE_REJECTED
            }
            diagnostics?.record("PRES_ACT_INTENT", callId, "result=$result intentGen=$intentGeneration")
            if (result == IntentValidationResult.STALE_REJECTED) {
                return IntentValidationResult.STALE_REJECTED
            }
            // Creation can precede a visible window by seconds on a locked device.
            // Keep the wake-up route until visibility is confirmed, even on a details refresh.
            val cur = _state.value
            val waitingForLockedWindow = !cur.isFullScreenVisible &&
                (cur.isDeviceLocked || !cur.isScreenInteractive) &&
                session.calls.any { it.id == callId && it.state.isRinging }
            if (!waitingForLockedWindow) cancelAsyncJobsLocked()
            if (result == IntentValidationResult.VALID_LIVE && callId != null) {
                if (!waitingForLockedWindow && cur.isPopupAttached) {
                    dismissPopupLocked("activity_created_$callId", null)
                }
                setMinimizedLocked(callId, false)
            }
            return result
        }
    }

    fun onCallActivityVisibilityChanged(visible: Boolean, callId: String? = null, userLeftCallId: String? = null) {
        synchronized(lock) {
            val prev = _state.value
            val session = callRegistry.sessionState.value
            val resolvedCallId = callId ?: prev.fullScreenCallId ?: session.foregroundCall?.id
            if (visible) {
                session.calls.filter { !it.state.isTerminated }.forEach {
                    setMinimizedLocked(it.id, false)
                    keepMinimizedOnAnswerIds.remove(it.id)
                    ringingBannerDismissedIds.remove(it.id)
                }
                cancelAsyncJobsLocked()
                dismissPopupLocked("fullscreen_became_visible", null)
                _state.value = _state.value.copy(
                    isFullScreenVisible = true,
                    fullScreenCallId = resolvedCallId,
                    isCallActivityLaunching = false,
                    launchingCallId = null,
                    bannerTarget = IncomingBannerTarget.NONE,
                    minimizedCallId = null
                )
                diagnostics?.record("PRES_FS_VIS", resolvedCallId, "visible=true gen=${_state.value.generation}")
            } else {
                val userLeft = userLeftCallId != null
                val ownerIsDifferentRinging = _state.value.ownerCallId != null &&
                    _state.value.ownerCallId != userLeftCallId &&
                    session.calls.any { it.id == _state.value.ownerCallId && it.state.isRinging }
                val shouldCancelOwner = userLeft && !ownerIsDifferentRinging
                if (userLeft) {
                    session.calls
                        .filter { !it.state.isTerminated && (!it.state.isRinging || it.id == userLeftCallId) }
                        .forEach { setMinimizedLocked(it.id, true) }
                    if (shouldCancelOwner) {
                        nextGenerationLocked()
                        cancelAsyncJobsLocked()
                    }
                }
                _state.value = _state.value.copy(
                    isFullScreenVisible = false,
                    fullScreenCallId = null,
                    isCallActivityLaunching = if (shouldCancelOwner) false else _state.value.isCallActivityLaunching,
                    launchingCallId = if (shouldCancelOwner) null else _state.value.launchingCallId
                )
                diagnostics?.record("PRES_FS_VIS", resolvedCallId, "visible=false gen=${_state.value.generation}")
            }
            reconcileLocked(session, reason = if (visible) "activity_visible" else "activity_hidden")
        }
    }

    fun onBringToForegroundRequested(callId: String?) {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val target = session.foregroundCall?.takeIf { !it.state.isTerminated && (callId == null || callId == it.id) }
                ?: return
            keepMinimizedOnAnswerIds.remove(target.id)
            ringingBannerDismissedIds.remove(target.id)
            setMinimizedLocked(target.id, false)
            dismissPopupLocked("bring_to_foreground", null)
            if (!_state.value.isFullScreenVisible) {
                launchFullScreenLocked(target.id, reason = "bring_to_foreground")
            }
            reconcileLocked(session, reason = "bring_to_foreground")
        }
    }

    fun dismissIncomingPopupByUser(callId: String): Boolean {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val target = session.calls.firstOrNull { it.id == callId && it.state.isRinging }
                ?: return false
            ringingBannerDismissedIds.add(target.id)
            _state.value = _state.value.copy(
                bannerTarget = IncomingBannerTarget.NONE,
                lastTransitionReason = "user_dismiss_banner"
            )
            diagnostics?.record("PRES_BANNER_DISMISS", callId, "Swiped/dismissed in-app banner without rejecting")
            reconcileLocked(session, reason = "user_dismiss_banner")
            return true
        }
    }

    fun requestExpandIncomingPopup(callId: String, generationFromIntent: Long = 0L): Boolean {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val target = session.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
            if (target == null || generationFromIntent != 0L && generationFromIntent != _state.value.generation) {
                diagnostics?.record("STALE_EVENT_REJECTED", callId, "Expand rejected (gen=$generationFromIntent)")
                return false
            }
            // Atomic transition: dismiss popup & confirm removal BEFORE launching full-screen
            cancelAsyncJobsLocked()
            val dismissed = dismissPopupLocked("user_expand_popup", callId)
            if (!dismissed) {
                _state.value = _state.value.copy(lastError = "Failed dismissing popup before expand")
                return false
            }
            // Revalidate Telecom state after dismissal confirmation
            val revalidated = callRegistry.sessionState.value.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
            if (revalidated == null) {
                diagnostics?.record("STALE_EVENT_REJECTED", callId, "Call ended during popup dismissal")
                reconcileLocked(callRegistry.sessionState.value, reason = "expand_revalidation_ended")
                return false
            }
            keepMinimizedOnAnswerIds.remove(target.id)
            ringingBannerDismissedIds.remove(target.id)
            setMinimizedLocked(target.id, false)
            _state.value = _state.value.copy(bannerTarget = IncomingBannerTarget.NONE)
            val launched = launchFullScreenLocked(callId, reason = "user_expand_popup")
            reconcileLocked(callRegistry.sessionState.value, reason = "user_expand_popup")
            return launched
        }
    }

    fun requestExpandMinimizedCall(callId: String): Boolean {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val target = session.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
            if (target == null) {
                diagnostics?.record("STALE_EVENT_REJECTED", callId, "Expand minimized rejected: call not live")
                reconcileLocked(session, reason = "minimized_call_missing")
                return false
            }
            keepMinimizedOnAnswerIds.remove(target.id)
            ringingBannerDismissedIds.remove(target.id)
            setMinimizedLocked(target.id, false)
            dismissPopupLocked("expand_minimized", null)
            val launched = if (!_state.value.isFullScreenVisible) {
                launchFullScreenLocked(callId, reason = "expand_minimized")
            } else true
            reconcileLocked(session, reason = "expand_minimized")
            return launched
        }
    }

    fun requestMinimizeCallScreen(callId: String): Boolean {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val call = session.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
                ?: return false
            // Never abandon a lock-screen ringing call without a presentation
            if (call.state.isRinging && _state.value.isDeviceLocked) {
                diagnostics?.record("PRES_MIN_BLOCKED", callId, "Cannot minimize ringing call on lock screen")
                return false
            }
            val gen = nextGenerationLocked()
            if (!surface.minimizeFullScreenCall(callId, gen)) return false
            session.calls
                .filter { !it.state.isTerminated && (!it.state.isRinging || it.id == callId) }
                .forEach { setMinimizedLocked(it.id, true) }
            _state.value = _state.value.copy(
                isFullScreenVisible = false,
                fullScreenCallId = null,
                isCallActivityLaunching = false,
                launchingCallId = null,
                pendingTargetMode = if (call.state.isRinging) CallPresentationMode.INCOMING_POPUP else CallPresentationMode.ACTIVE_MINIMIZED,
                lastTransitionReason = "user_minimize_request"
            )
            cancelAsyncJobsLocked()
            reconcileLocked(callRegistry.sessionState.value, reason = "user_minimized")
            return true
        }
    }

    /**
     * Marks the active/held call minimized inside coordinator state so launching the AURA dialer
     * for "Add call" does not trigger moveTaskToBack() or bounce back into [CallActivity].
     */
    fun requestMinimizeForAddCall(callId: String): Boolean {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val call = session.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
                ?: return false
            if (call.state.isRinging) {
                return false
            }
            nextGenerationLocked()
            cancelAsyncJobsLocked()
            setMinimizedLocked(callId, true)
            _state.value = _state.value.copy(
                isFullScreenVisible = false,
                fullScreenCallId = null,
                isCallActivityLaunching = false,
                launchingCallId = null,
                pendingTargetMode = CallPresentationMode.ACTIVE_MINIMIZED,
                lastTransitionReason = "add_call_dialer"
            )
            diagnostics?.record("PRES_ADD_CALL_MIN", callId, "Minimized for in-app Add call dialer")
            reconcileLocked(session, reason = "add_call_dialer")
            return true
        }
    }

    fun onAnswerRequested(callId: String, source: String) {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val target = session.calls.firstOrNull { it.id == callId }
            if (target == null || target.state.isTerminated) {
                diagnostics?.record("STALE_EVENT_REJECTED", callId, "Answer requested on missing/terminated call src=$source")
                dismissPopupLocked("answer_stale_$callId", callId)
                return
            }
            val cur = _state.value
            val isPopupSource = cur.mode == CallPresentationMode.INCOMING_POPUP ||
                source.startsWith("NOTIF") ||
                source.startsWith("BANNER") ||
                source.startsWith("POPUP")
            val shouldKeepMinimized = target.state.isRinging &&
                !cur.isDeviceLocked &&
                cur.isScreenInteractive &&
                !cur.isFullScreenVisible &&
                !(cur.isCallActivityLaunching && cur.launchingCallId == callId) &&
                isPopupSource
            if (shouldKeepMinimized) {
                keepMinimizedOnAnswerIds.add(callId)
                minimizedIds.add(callId)
            } else {
                keepMinimizedOnAnswerIds.remove(callId)
            }
            _state.value = cur.copy(pendingAnswerCallIds = cur.pendingAnswerCallIds + callId)
            diagnostics?.record("PRES_ANS_REQ", callId, "source=$source keepMinimized=$shouldKeepMinimized")
            if (target.state.isRinging && (source.startsWith("NOTIF") || source.startsWith("BANNER") || source.startsWith("POPUP"))) {
                cancelAsyncJobsLocked()
            }
        }
    }

    fun onAnswerOutcome(callId: String, result: CallActionResult, source: String) {
        synchronized(lock) {
            val session = callRegistry.sessionState.value
            val call = session.calls.firstOrNull { it.id == callId }
            when (result) {
                is CallActionResult.NoOpAlreadyInState -> {
                    _state.value = _state.value.copy(pendingAnswerCallIds = _state.value.pendingAnswerCallIds - callId)
                    if (call == null || !call.state.isRinging) {
                        dismissPopupLocked("answer_noop_not_ringing", callId)
                    }
                    reconcileLocked(session, reason = "answer_noop_$source")
                }
                is CallActionResult.Rejected -> {
                    _state.value = _state.value.copy(pendingAnswerCallIds = _state.value.pendingAnswerCallIds - callId)
                    diagnostics?.record("PRES_ANS_FAIL", callId, "src=$source err=${result.error.category}")
                    // Call may still be RINGING in Telecom -> restore eligible incoming UI immediately
                    reconcileLocked(session, reason = "answer_rejected_$source")
                }
                is CallActionResult.Dispatched -> {
                    // Wait for Telecom callback (or timeout failure via onAnswerTimedOut)
                    if (call != null && !call.state.isRinging) {
                        reconcileLocked(session, reason = "answer_already_progressed_$source")
                    }
                }
                is CallActionResult.TimedOut -> {
                    _state.value = _state.value.copy(pendingAnswerCallIds = _state.value.pendingAnswerCallIds - callId)
                    reconcileLocked(session, reason = "answer_timed_out_$source")
                }
            }
        }
    }

    fun onAnswerTimedOut(callId: String) {
        synchronized(lock) {
            if (callId in _state.value.pendingAnswerCallIds) {
                _state.value = _state.value.copy(pendingAnswerCallIds = _state.value.pendingAnswerCallIds - callId)
                diagnostics?.record("PRES_ANS_TIMEOUT", callId, "Restoring incoming presentation if still ringing")
                reconcileLocked(callRegistry.sessionState.value, reason = "answer_timeout")
            }
        }
    }

    fun onRejectOrDisconnectRequested(callId: String, source: String) {
        synchronized(lock) {
            _state.value = _state.value.copy(pendingAnswerCallIds = _state.value.pendingAnswerCallIds - callId)
            if (_state.value.attachedPopupCallId == callId) {
                dismissPopupLocked("reject_requested_$source", callId)
            }
            diagnostics?.record("PRES_REJ_REQ", callId, "src=$source")
        }
    }

    fun validateActionTarget(callId: String): Boolean {
        val session = callRegistry.sessionState.value
        val call = session.calls.firstOrNull { it.id == callId }
        return call != null && !call.state.isTerminated
    }

    fun reconcileNow(reason: String = "manual") {
        synchronized(lock) {
            reconcileLocked(callRegistry.sessionState.value, reason = reason)
        }
    }

    private fun setMinimizedLocked(callId: String, minimized: Boolean) {
        val current = _state.value
        if (minimized && callId in current.pendingAnswerCallIds) {
            _state.value = current.copy(pendingAnswerCallIds = current.pendingAnswerCallIds - callId)
        }
        val changed = if (minimized) minimizedIds.add(callId) else minimizedIds.remove(callId)
        if (changed && recoveryKeys[callId] != null) saveMinimizedCallsLocked()
    }

    private fun saveMinimizedCallsLocked() {
        val keys = minimizedIds.mapNotNullTo(mutableSetOf()) { recoveryKeys[it] }
        presentationPreferences?.edit { putStringSet("minimized", keys) }
    }

    private fun validateIntentLocked(session: CallSessionState, callId: String?): IntentValidationResult {
        if (callId.isNullOrBlank()) {
            return when {
                session.calls.any { !it.state.isTerminated } -> IntentValidationResult.VALID_LIVE
                session.lastTerminatedCall != null && _state.value.isFullScreenVisible && !_state.value.isDeviceLocked && currentSettings.showPostCallScreen ->
                    IntentValidationResult.VALID_POST_CALL
                else -> IntentValidationResult.STALE_REJECTED
            }
        }
        val liveMatch = session.calls.firstOrNull { it.id == callId && !it.state.isTerminated }
        if (liveMatch != null) return IntentValidationResult.VALID_LIVE

        val postCall = session.lastTerminatedCall
        if (postCall != null && postCall.id == callId && _state.value.isFullScreenVisible && !_state.value.isDeviceLocked && currentSettings.showPostCallScreen) {
            return IntentValidationResult.VALID_POST_CALL
        }
        return IntentValidationResult.STALE_REJECTED
    }

    private fun reconcileLocked(session: CallSessionState, reason: String) {
        val liveCalls = session.calls.filter { !it.state.isTerminated }
        val liveIds = liveCalls.mapTo(HashSet()) { it.id }
        // Turning the display on may clear the keyguard before the first Compose frame.
        // Retain the safer gesture only for the ringing call that woke the phone.
        val current = _state.value
        val sliderCallId = liveCalls.firstOrNull {
            it.state.isRinging && (current.isDeviceLocked || !current.isScreenInteractive ||
                current.lockedRingingCallId == it.id)
        }?.id
        if (sliderCallId != current.lockedRingingCallId) {
            _state.value = current.copy(lockedRingingCallId = sliderCallId)
        }
        automaticRequests.keys.retainAll(liveIds)
        ringingBannerDismissedIds.retainAll(liveIds)
        keepMinimizedOnAnswerIds.retainAll(liveIds)
        for (endedId in (recoveryKeys.keys + minimizedIds) - liveIds) {
            setMinimizedLocked(endedId, false)
            recoveryKeys.remove(endedId)
        }
        for (call in liveCalls) {
            // Registry UUIDs last one process. Telecom creation time and SIM survive reattachment.
            val key = call.creationTimeMillis.takeIf { it > 0 }?.let {
                "$it|${call.isIncoming}|${call.simAccount?.id.orEmpty()}"
            }
            if (call.id in recoveryKeys && recoveryKeys[call.id] == key) continue
            recoveryKeys[call.id] = key
            if (key != null && call.id in minimizedIds) {
                saveMinimizedCallsLocked()
            } else if (key != null && presentationPreferences?.getStringSet("minimized", emptySet())?.contains(key) == true) {
                minimizedIds.add(call.id)
            }
        }

        val cur = _state.value
        val cleanedPendingAnswers = cur.pendingAnswerCallIds.filterTo(HashSet()) { id ->
            val call = liveCalls.firstOrNull { it.id == id }
            call != null && call.state.isRinging
        }
        val foregroundId = session.foregroundCall?.id
        for (call in liveCalls) {
            if (!call.state.isRinging && call.id in cur.pendingAnswerCallIds && call.id !in keepMinimizedOnAnswerIds) {
                setMinimizedLocked(call.id, false)
            }
        }
        val cleanedMinimizedId = foregroundId?.takeIf { it in minimizedIds || it in keepMinimizedOnAnswerIds }
        val cleanedFullScreenId = if (cur.isFullScreenVisible) {
            session.foregroundCall?.id ?: cur.fullScreenCallId
        } else null

        if (cleanedPendingAnswers != cur.pendingAnswerCallIds ||
            cleanedMinimizedId != cur.minimizedCallId ||
            cleanedFullScreenId != cur.fullScreenCallId
        ) {
            _state.value = _state.value.copy(
                pendingAnswerCallIds = cleanedPendingAnswers,
                minimizedCallId = cleanedMinimizedId,
                fullScreenCallId = cleanedFullScreenId
            )
        }

        // Sync phoneCall ForegroundService strictly for non-ringing live calls
        val hasOngoingNonRinging = liveCalls.any { !it.state.isRinging }
        surface.syncOngoingService(session, hasOngoingNonRinging)

        val fgCall = session.foregroundCall
        val ringingCalls = liveCalls.filter { it.state.isRinging }

        // If any call transitioned out of RINGING into CONNECTING/ACTIVE/ON_HOLD, cancel incoming popup immediately
        if (ringingCalls.isEmpty() && _state.value.isPopupAttached) {
            dismissPopupLocked("no_ringing_calls_$reason", null)
        }

        // No live calls remaining
        if (liveCalls.isEmpty()) {
            cancelAsyncJobsLocked()
            if (_state.value.isPopupAttached || !hasOngoingNonRinging) {
                dismissPopupLocked("no_live_calls_$reason", null)
            }
            val terminated = session.calls.firstOrNull { it.state == CallState.DISCONNECTED }
                ?: session.lastTerminatedCall
            val showPostCall = terminated != null &&
                !_state.value.isDeviceLocked &&
                currentSettings.showPostCallScreen &&
                _state.value.isFullScreenVisible
            surface.stopAllCallNotifications("session_empty_$reason")
            val nextMode = if (showPostCall) CallPresentationMode.POST_CALL else CallPresentationMode.NONE
            _state.value = _state.value.copy(
                mode = nextMode,
                ownerCallId = if (showPostCall) terminated?.id else null,
                pendingTargetMode = null,
                isCallActivityLaunching = false,
                launchingCallId = null,
                presentationDecision = null,
                bannerTarget = IncomingBannerTarget.NONE,
                lastTransitionReason = reason
            )
            checkInvariantLocked()
            return
        }

        // Determine single desired presentation mode + owner
        val primaryCall = fgCall ?: liveCalls.first()
        val stateSnapshot = _state.value
        val canNotify = surface.canShowIncomingNotifications()

        val locked = stateSnapshot.isDeviceLocked || !stateSnapshot.isScreenInteractive
        val request = when {
            !primaryCall.state.isRinging -> AutomaticPresentation.ONGOING
            locked -> AutomaticPresentation.LOCKED_RINGING
            else -> AutomaticPresentation.RINGING
        }
        val alreadyRequested = automaticRequests[primaryCall.id] == request
        val minimized = primaryCall.id in minimizedIds
        if (primaryCall.state.isRinging) {
            val hasOtherNonRinging = liveCalls.any { it.id != primaryCall.id && !it.state.isRinging }
            val isLaunchingThis = stateSnapshot.isCallActivityLaunching &&
                stateSnapshot.launchingCallId == primaryCall.id &&
                stateSnapshot.minimizedCallId != primaryCall.id
            val detectedContext = when {
                locked || stateSnapshot.isFullScreenVisible -> stateSnapshot.foregroundContext
                stateSnapshot.isDialerInForeground -> ForegroundAppContext.DIALER_APP
                else -> foregroundContextDetector?.detectForegroundContext() ?: ForegroundAppContext.UNKNOWN
            }
            val plan = classifyIncomingPresentation(
                isDeviceLocked = stateSnapshot.isDeviceLocked,
                isScreenInteractive = stateSnapshot.isScreenInteractive,
                isDialerInForeground = stateSnapshot.isDialerInForeground,
                canUseFullScreenIntent = surface.canUseFullScreenIntent(),
                hasActiveFullScreenCall = hasOtherNonRinging &&
                    (stateSnapshot.isFullScreenVisible || stateSnapshot.isDialerInForeground),
                detectedForegroundContext = detectedContext
            )
            val dismissedInAppBanner = primaryCall.id in ringingBannerDismissedIds
            val holdingLockedFsi = locked &&
                stateSnapshot.attachedPopupCallId == primaryCall.id &&
                stateSnapshot.popupSignature?.contains("|fsi") == true

            val resolvedPlan = when {
                stateSnapshot.isFullScreenVisible || isLaunchingThis -> IncomingPresentationPlan(
                    decision = if (locked) IncomingPresentationDecision.LOCKED_FULLSCREEN else IncomingPresentationDecision.UNLOCKED_HOME_FULLSCREEN,
                    foregroundContext = plan.foregroundContext,
                    bannerTarget = IncomingBannerTarget.NONE,
                    useFullScreenIntent = false,
                    reason = "fullscreen_already_active_or_launching"
                )
                hasOtherNonRinging && (stateSnapshot.isDialerInForeground || stateSnapshot.isFullScreenVisible) -> plan
                holdingLockedFsi -> IncomingPresentationPlan(
                    decision = IncomingPresentationDecision.LOCKED_FULLSCREEN,
                    foregroundContext = plan.foregroundContext,
                    bannerTarget = IncomingBannerTarget.NONE,
                    useFullScreenIntent = true,
                    reason = "holding_locked_fsi"
                )
                !locked && stateSnapshot.isDialerInForeground && !dismissedInAppBanner && !minimized -> plan
                minimized || dismissedInAppBanner -> IncomingPresentationPlan(
                    decision = if (dismissedInAppBanner) IncomingPresentationDecision.FOREGROUND_BANNER else IncomingPresentationDecision.SAFE_NOTIFICATION_FALLBACK,
                    foregroundContext = plan.foregroundContext,
                    bannerTarget = IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER,
                    useFullScreenIntent = false,
                    reason = if (dismissedInAppBanner) "in_app_banner_dismissed_to_notif" else "minimized_to_notif"
                )
                alreadyRequested && plan.bannerTarget == IncomingBannerTarget.NONE -> {
                    val keepLockedFsi = locked && plan.useFullScreenIntent
                    IncomingPresentationPlan(
                        decision = if (keepLockedFsi) IncomingPresentationDecision.LOCKED_FULLSCREEN
                        else IncomingPresentationDecision.SAFE_NOTIFICATION_FALLBACK,
                        foregroundContext = plan.foregroundContext,
                        bannerTarget = IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER,
                        useFullScreenIntent = keepLockedFsi,
                        reason = if (keepLockedFsi) "already_requested_locked_fsi_fallback"
                        else "already_requested_fullscreen_fallback"
                    )
                }
                else -> plan
            }

            val desiredMode = when {
                stateSnapshot.isFullScreenVisible || isLaunchingThis -> {
                    if (hasOtherNonRinging) CallPresentationMode.ACTIVE_FULLSCREEN else CallPresentationMode.INCOMING_FULLSCREEN
                }
                hasOtherNonRinging && stateSnapshot.isDialerInForeground -> CallPresentationMode.ACTIVE_FULLSCREEN
                resolvedPlan.bannerTarget == IncomingBannerTarget.APP_COMPOSE_BANNER -> CallPresentationMode.INCOMING_POPUP
                resolvedPlan.bannerTarget == IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER -> {
                    if (canNotify) CallPresentationMode.INCOMING_POPUP
                    else if (hasOtherNonRinging) CallPresentationMode.ACTIVE_FULLSCREEN
                    else CallPresentationMode.INCOMING_FULLSCREEN
                }
                else -> CallPresentationMode.INCOMING_FULLSCREEN
            }

            if (desiredMode == CallPresentationMode.INCOMING_POPUP) {
                if (stateSnapshot.isFullScreenVisible) {
                    dismissPopupLocked("invariant_fs_visible", null)
                    return
                }
                if (resolvedPlan.bannerTarget == IncomingBannerTarget.APP_COMPOSE_BANNER) {
                    if (_state.value.isPopupAttached) {
                        dismissPopupLocked("in_app_banner_owns_$reason", null)
                    }
                    val gen = if (_state.value.ownerCallId == primaryCall.id &&
                        _state.value.mode == CallPresentationMode.INCOMING_POPUP &&
                        _state.value.bannerTarget == IncomingBannerTarget.APP_COMPOSE_BANNER
                    ) {
                        _state.value.generation
                    } else {
                        nextGenerationLocked()
                    }
                    _state.value = _state.value.copy(
                        mode = CallPresentationMode.INCOMING_POPUP,
                        ownerCallId = primaryCall.id,
                        generation = gen,
                        pendingTargetMode = null,
                        isPopupAttached = false,
                        attachedPopupCallId = null,
                        popupSignature = null,
                        presentationDecision = resolvedPlan.decision,
                        bannerTarget = IncomingBannerTarget.APP_COMPOSE_BANNER,
                        foregroundContext = resolvedPlan.foregroundContext,
                        lastTransitionReason = resolvedPlan.reason,
                        lastError = null
                    )
                } else {
                    val keepFsi = resolvedPlan.useFullScreenIntent
                    val signature = "${primaryCall.id}|${primaryCall.displayName}|${primaryCall.number}|${primaryCall.networkCallerId}|${primaryCall.isSavedContact}" +
                        if (keepFsi) "|fsi" else ""
                    val needsPost = !_state.value.isPopupAttached ||
                        _state.value.attachedPopupCallId != primaryCall.id ||
                        (_state.value.popupSignature != signature && primaryCall.id !in _state.value.pendingAnswerCallIds)

                    if (needsPost) {
                        val gen = if (_state.value.ownerCallId == primaryCall.id && _state.value.mode == CallPresentationMode.INCOMING_POPUP) {
                            _state.value.generation
                        } else {
                            nextGenerationLocked()
                        }
                        val posted = surface.showIncomingPopup(primaryCall, gen, useFullScreenIntent = keepFsi)
                        if (posted) {
                            _state.value = _state.value.copy(
                                mode = CallPresentationMode.INCOMING_POPUP,
                                ownerCallId = primaryCall.id,
                                generation = gen,
                                pendingTargetMode = null,
                                isPopupAttached = true,
                                attachedPopupCallId = primaryCall.id,
                                popupSignature = signature,
                                presentationDecision = resolvedPlan.decision,
                                bannerTarget = IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER,
                                foregroundContext = resolvedPlan.foregroundContext,
                                lastTransitionReason = resolvedPlan.reason,
                                lastError = null
                            )
                        } else {
                            _state.value = _state.value.copy(lastError = "Popup notification failed; using full-screen")
                            if (!minimized && !alreadyRequested) {
                                automaticRequests[primaryCall.id] = request
                                transitionToFullScreenLocked(
                                    call = primaryCall,
                                    targetMode = CallPresentationMode.INCOMING_FULLSCREEN,
                                    reason = "popup_post_failed",
                                    allowFsiFallback = false,
                                    decision = IncomingPresentationDecision.UNLOCKED_HOME_FULLSCREEN,
                                    foregroundContext = resolvedPlan.foregroundContext
                                )
                            }
                        }
                    } else {
                        _state.value = _state.value.copy(
                            mode = CallPresentationMode.INCOMING_POPUP,
                            ownerCallId = primaryCall.id,
                            pendingTargetMode = null,
                            presentationDecision = resolvedPlan.decision,
                            bannerTarget = IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER,
                            foregroundContext = resolvedPlan.foregroundContext,
                            lastTransitionReason = resolvedPlan.reason
                        )
                    }
                }
            } else {
                automaticRequests[primaryCall.id] = request
                val allowFsiFallback = primaryCall.state.isRinging &&
                    (resolvedPlan.useFullScreenIntent || holdingLockedFsi)
                transitionToFullScreenLocked(
                    call = primaryCall,
                    targetMode = desiredMode,
                    reason = resolvedPlan.reason,
                    allowFsiFallback = allowFsiFallback,
                    decision = resolvedPlan.decision,
                    foregroundContext = resolvedPlan.foregroundContext
                )
            }
        } else {
            // Non-ringing foreground call: DIALING, CONNECTING, ACTIVE, ON_HOLD, DISCONNECTING
            fsiFallbackJob?.cancel()
            if (_state.value.isPopupAttached) {
                dismissPopupLocked("call_left_ringing_$reason", null)
            }
            val awaitingLaunch = stateSnapshot.isCallActivityLaunching && stateSnapshot.launchingCallId == primaryCall.id
            if (stateSnapshot.mode == CallPresentationMode.INCOMING_POPUP &&
                stateSnapshot.ownerCallId == primaryCall.id &&
                !locked &&
                !stateSnapshot.isFullScreenVisible &&
                !awaitingLaunch
            ) {
                keepMinimizedOnAnswerIds.add(primaryCall.id)
                setMinimizedLocked(primaryCall.id, true)
            }
            val isMinimizedCall = (primaryCall.id in minimizedIds) || (primaryCall.id in keepMinimizedOnAnswerIds)
            val targetMode = when {
                !stateSnapshot.isFullScreenVisible && (isMinimizedCall || (alreadyRequested && !awaitingLaunch)) ->
                    CallPresentationMode.ACTIVE_MINIMIZED
                primaryCall.state.isDialingOrConnecting && !primaryCall.isIncoming -> CallPresentationMode.OUTGOING_FULLSCREEN
                else -> CallPresentationMode.ACTIVE_FULLSCREEN
            }
            if (targetMode == CallPresentationMode.ACTIVE_MINIMIZED) {
                _state.value = _state.value.copy(
                    mode = CallPresentationMode.ACTIVE_MINIMIZED,
                    ownerCallId = primaryCall.id,
                    pendingTargetMode = null,
                    isCallActivityLaunching = false,
                    launchingCallId = null,
                    presentationDecision = null,
                    bannerTarget = IncomingBannerTarget.NONE,
                    lastTransitionReason = reason
                )
            } else {
                automaticRequests[primaryCall.id] = request
                transitionToFullScreenLocked(
                    call = primaryCall,
                    targetMode = targetMode,
                    reason = reason,
                    allowFsiFallback = false,
                    decision = null,
                    foregroundContext = stateSnapshot.foregroundContext
                )
            }
        }
        checkInvariantLocked()
    }

    private fun transitionToFullScreenLocked(
        call: CallSnapshot,
        targetMode: CallPresentationMode,
        reason: String,
        allowFsiFallback: Boolean,
        decision: IncomingPresentationDecision? = null,
        foregroundContext: ForegroundAppContext = _state.value.foregroundContext
    ) {
        val cur = _state.value
        val alreadyHoldingFsiForThisCall = cur.isPopupAttached &&
            cur.attachedPopupCallId == call.id &&
            cur.popupSignature?.contains("|fsi") == true &&
            (allowFsiFallback || cur.isDeviceLocked || !cur.isScreenInteractive) &&
            call.state.isRinging &&
            !cur.isFullScreenVisible
        if (alreadyHoldingFsiForThisCall) {
            _state.value = cur.copy(
                mode = targetMode,
                ownerCallId = call.id,
                lastTransitionReason = reason
            )
            return
        }
        if (cur.isPopupAttached) {
            val dismissed = dismissPopupLocked("transition_to_$targetMode", null)
            if (!dismissed && call.state.isRinging && !cur.isFullScreenVisible) {
                // Previous incoming popup could not be dismissed cleanly: keep existing accessible
                // incoming presentation rather than spawning a simultaneous competing full-screen UI.
                diagnostics?.record(
                    "PRES_TRANSITION_ABORTED",
                    call.id,
                    "Aborting transition to $targetMode: popup dismissal failed while ringing"
                )
                return
            }
        }
        val alreadyShowingThisOrVisible = cur.isFullScreenVisible
        val alreadyLaunchingThis = cur.isCallActivityLaunching && cur.launchingCallId == call.id

        if (alreadyShowingThisOrVisible) {
            setMinimizedLocked(call.id, false)
            _state.value = _state.value.copy(
                mode = targetMode,
                ownerCallId = call.id,
                fullScreenCallId = call.id,
                minimizedCallId = null,
                pendingTargetMode = null,
                isCallActivityLaunching = false,
                launchingCallId = null,
                presentationDecision = decision,
                bannerTarget = IncomingBannerTarget.NONE,
                foregroundContext = foregroundContext,
                lastTransitionReason = reason
            )
            return
        }

        if (alreadyLaunchingThis) {
            _state.value = _state.value.copy(
                mode = targetMode,
                ownerCallId = call.id,
                minimizedCallId = null,
                pendingTargetMode = targetMode,
                presentationDecision = decision,
                bannerTarget = IncomingBannerTarget.NONE,
                foregroundContext = foregroundContext,
                lastTransitionReason = reason
            )
            return
        }

        val gen = launchFullScreenLocked(
            callId = call.id,
            reason = reason,
            intentAction = null,
            returnGen = true
        )
        val launched = _state.value.isCallActivityLaunching

        _state.value = _state.value.copy(
            mode = targetMode,
            ownerCallId = call.id,
            minimizedCallId = null,
            pendingTargetMode = if (launched) targetMode else null,
            presentationDecision = decision,
            bannerTarget = IncomingBannerTarget.NONE,
            foregroundContext = foregroundContext,
            lastTransitionReason = reason
        )

        if (allowFsiFallback && call.state.isRinging) {
            if (!launched || !cur.isScreenInteractive) {
                if (surface.canShowIncomingNotifications()) {
                    // Only post FSI notification when Activity launch was blocked or screen is off
                    val posted = surface.showIncomingPopup(call, gen, useFullScreenIntent = true)
                    if (posted) {
                        _state.value = _state.value.copy(
                            isPopupAttached = true,
                            attachedPopupCallId = call.id,
                            popupSignature = "${call.id}|fsi|$gen"
                        )
                    }
                }
            } else {
                scheduleFsiFallbackLocked(call.id, gen)
            }
        }
    }

    private fun launchFullScreenLocked(
        callId: String,
        reason: String,
        intentAction: String? = null
    ): Boolean {
        if (_state.value.isCallActivityLaunching && _state.value.launchingCallId == callId) return true
        launchFullScreenLocked(callId, reason, intentAction, returnGen = false)
        return _state.value.isCallActivityLaunching
    }

    private fun launchFullScreenLocked(
        callId: String,
        reason: String,
        intentAction: String?,
        returnGen: Boolean
    ): Long {
        val startedAsleep = !_state.value.isScreenInteractive
        val gen = nextGenerationLocked()
        val ok = surface.launchFullScreenCall(callId, gen, intentAction)
        launchGuardJob?.cancel()
        if (ok) {
            _state.value = _state.value.copy(
                isCallActivityLaunching = true,
                launchingCallId = callId,
                generation = gen,
                lastTransitionReason = reason
            )
            launchGuardJob = scope.launch {
                delay(launchGuardTimeoutMs)
                synchronized(lock) {
                    val current = _state.value
                    if (current.generation == gen && current.isCallActivityLaunching && !current.isFullScreenVisible) {
                        // startActivity may return successfully without waking a sleeping device.
                        // Retry once with the original generation so the notification stays valid.
                        if (startedAsleep && !current.isScreenInteractive &&
                            current.ownerCallId == callId && current.attachedPopupCallId == callId &&
                            current.popupSignature?.contains("|fsi") == true &&
                            current.minimizedCallId != callId && callId !in current.pendingAnswerCallIds &&
                            callRegistry.sessionState.value.calls.any { it.id == callId && it.state.isRinging } &&
                            surface.canUseFullScreenIntent()
                        ) {
                            diagnostics?.record("PRES_WAKE_RETRY", callId, "gen=$gen")
                            surface.launchFullScreenCall(callId, gen, intentAction)
                        }
                        diagnostics?.record("PRES_LAUNCH_TIMEOUT", callId, "Clearing stuck launching flag gen=$gen")
                        _state.value = current.copy(
                            isCallActivityLaunching = false,
                            launchingCallId = null
                        )
                    }
                }
            }
        } else {
            _state.value = _state.value.copy(
                isCallActivityLaunching = false,
                launchingCallId = null,
                generation = gen,
                lastError = "Unable to open call screen directly"
            )
        }
        return gen
    }

    private fun scheduleFsiFallbackLocked(callId: String, expectedGen: Long) {
        fsiFallbackJob?.cancel()
        fsiFallbackJob = scope.launch {
            delay(fsiFallbackDelayMs)
            synchronized(lock) {
                val cur = _state.value
                val session = callRegistry.sessionState.value
                val liveCall = session.calls.firstOrNull { it.id == callId }
                if (cur.generation == expectedGen &&
                    cur.minimizedCallId != callId &&
                    surface.canUseFullScreenIntent() &&
                    cur.ownerCallId == callId &&
                    !cur.isFullScreenVisible &&
                    liveCall != null &&
                    liveCall.state.isRinging &&
                    (cur.isDeviceLocked ||
                        !cur.isScreenInteractive ||
                        cur.presentationDecision == IncomingPresentationDecision.UNLOCKED_HOME_FULLSCREEN) &&
                    surface.canShowIncomingNotifications()
                ) {
                    diagnostics?.record("PRES_FSI_FALLBACK", callId, "gen=$expectedGen triggered")
                    val posted = surface.showIncomingPopup(liveCall, expectedGen, useFullScreenIntent = true)
                    if (posted) {
                        _state.value = cur.copy(
                            isPopupAttached = true,
                            attachedPopupCallId = callId,
                            popupSignature = "$callId|fsi_delayed|$expectedGen"
                        )
                    }
                }
            }
        }
    }

    private fun dismissPopupLocked(reason: String, expectedCallId: String?): Boolean {
        val currentPopupId = _state.value.attachedPopupCallId
        val shouldCancel = _state.value.isPopupAttached || expectedCallId != null
        val ok = if (shouldCancel) {
            surface.dismissIncomingPopup(expectedCallId, reason)
        } else {
            true
        }
        if (ok) {
            if (expectedCallId == null || currentPopupId == null || currentPopupId == expectedCallId) {
                _state.value = _state.value.copy(
                    isPopupAttached = false,
                    attachedPopupCallId = null,
                    popupSignature = null
                )
            }
        } else {
            diagnostics?.record("PRES_DISMISS_FAIL", expectedCallId ?: currentPopupId, "reason=$reason")
            _state.value = _state.value.copy(lastError = "Failed dismissing incoming popup ($reason)")
        }
        return ok
    }

    private fun cancelAsyncJobsLocked() {
        fsiFallbackJob?.cancel()
        fsiFallbackJob = null
        launchGuardJob?.cancel()
        launchGuardJob = null
    }

    private fun nextGenerationLocked(): Long {
        val next = _state.value.generation + 1L
        _state.value = _state.value.copy(generation = next)
        return next
    }

    private fun checkInvariantLocked() {
        val s = _state.value
        if (s.hasSimultaneousPresentationViolation) {
            val newCount = s.invariantViolationCount + 1
            diagnostics?.record(
                "INVARIANT_VIOLATION",
                s.ownerCallId,
                "Simultaneous popup ($s.attachedPopupCallId) & fullscreen (${s.fullScreenCallId}) detected! Reconciling."
            )
            _state.value = s.copy(invariantViolationCount = newCount)
            dismissPopupLocked("invariant_violation_reconcile", null)
        }
    }
}
