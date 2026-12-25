package com.aura.phone.ui.call

import com.aura.phone.core.designsystem.theme.iconInk
import com.aura.phone.core.designsystem.theme.accentStyle
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.isOled
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.DIALPAD_KEYS
import com.aura.phone.core.designsystem.components.DotGridKeypadIcon
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.PosterSurface
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.core.designsystem.components.safeNavigationAndImePadding
import com.aura.phone.core.designsystem.components.tactilePressScale
import com.aura.phone.core.designsystem.diagnostics.trackLayoutStability
import com.aura.phone.core.designsystem.theme.AuraMotion
import com.aura.phone.core.designsystem.theme.AuraPlatformTextStyle
import com.aura.phone.core.designsystem.theme.BottomSheetTopShape
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.ViceColors
import com.aura.phone.core.designsystem.theme.ViceGradients
import com.aura.phone.core.contacts.ContactResolutionState
import com.aura.phone.core.model.AudioEndpointInfo
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.poster.PosterResolutionState
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterBackground
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.core.settings.CallScreenThemeId
import com.aura.phone.core.settings.CustomCallThemeConfig
import com.aura.phone.core.telecom.CallOperationError
import com.aura.phone.core.telecom.PendingActionKind
import com.aura.phone.core.telecom.PendingOperation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CallPanelMode {
    COLLAPSED,
    EXPANDED,
    KEYPAD
}

private enum class CallUiStage {
    INCOMING,
    CALL_SESSION,
    POST_CALL
}

private fun resolveNextSpeakerToggleRoute(
    currentRoute: AudioRoute,
    availableRoutes: Set<AudioRoute>
): AudioRoute {
    if (currentRoute != AudioRoute.SPEAKER) {
        return AudioRoute.SPEAKER
    }
    return when {
        AudioRoute.BLUETOOTH in availableRoutes -> AudioRoute.BLUETOOTH
        AudioRoute.HEADSET in availableRoutes -> AudioRoute.HEADSET
        AudioRoute.EARPIECE in availableRoutes -> AudioRoute.EARPIECE
        else -> availableRoutes.firstOrNull { it != AudioRoute.SPEAKER } ?: AudioRoute.EARPIECE
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedCallScreen(
    call: CallSnapshot,
    modifier: Modifier = Modifier,
    themeId: CallScreenThemeId = CallScreenThemeId.VICE_CITY,
    customConfig: CustomCallThemeConfig = CustomCallThemeConfig(),
    poster: ContactPoster? = null,
    posterResolutionState: PosterResolutionState = if (poster != null) PosterResolutionState.POSTER_AVAILABLE else PosterResolutionState.NO_CUSTOM_POSTER,
    photoUri: String? = null,
    useContactPhoto: Boolean = true,
    useDotMatrixAvatars: Boolean = true,
    frozenDurationSeconds: Long? = null,
    isMuted: Boolean = false,
    audioRoute: AudioRoute = AudioRoute.EARPIECE,
    availableAudioRoutes: Set<AudioRoute> = setOf(AudioRoute.EARPIECE, AudioRoute.SPEAKER),
    bluetoothDeviceName: String? = null,
    hasMultipleCalls: Boolean = false,
    canAddCall: Boolean = true,
    secondaryCall: CallSnapshot? = null,
    availableEndpoints: List<AudioEndpointInfo> = emptyList(),
    activeEndpointId: String? = null,
    pendingOperations: Map<String, PendingOperation> = emptyMap(),
    activeError: CallOperationError? = null,
    hasVoicemailConfigured: Boolean = false,
    isContactSaved: Boolean = false,
    contactResolutionState: ContactResolutionState? = null,
    quickReplies: List<String> = CallExtrasRepository.DEFAULT_QUICK_REPLIES,
    existingNote: String? = null,
    reducedMotion: Boolean = false,
    hapticEnabled: Boolean = true,
    startIncomingRevealed: Boolean = false,
    isLocked: Boolean = false,
    spamNotice: CallSpamDisplayInfo? = null,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onSendToVoicemail: () -> Unit = onDecline,
    onRejectWithMessage: (String) -> Unit = { onDecline() },
    onEndCall: () -> Unit,
    onMuteToggle: () -> Unit,
    onHoldToggle: () -> Unit,
    onAudioRouteSelect: (AudioRoute) -> Unit,
    onSelectAudioEndpoint: (AudioEndpointInfo) -> Unit = { onAudioRouteSelect(it.route) },
    onAddCall: () -> Unit = {},
    onSwapCalls: () -> Unit = {},
    onMergeCalls: () -> Unit = {},
    onSeparateConferenceParticipant: (String) -> Unit = {},
    onDisconnectConferenceParticipant: (String) -> Unit = {},
    onDtmfDigitPress: (Char) -> Unit,
    onDtmfDigitRelease: (Char) -> Unit,
    onOpenContact: () -> Unit = {},
    onMessage: () -> Unit = {},
    onCallBack: () -> Unit = {},
    onSaveNote: (String) -> Unit = {},
    onScheduleReminder: (minutes: Int, note: String?) -> Unit = { _, _ -> },
    @Suppress("UNUSED_PARAMETER") onBlockCaller: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onClosePostCall: () -> Unit = {},
    onPostCallInteraction: () -> Unit = {},
    onPosterRenderFailed: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var panelMode by remember(call.id) { mutableStateOf(CallPanelMode.COLLAPSED) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showConferenceSheet by remember { mutableStateOf(false) }
    var showQuickReplySheet by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var dtmfDigits by remember(call.id) { mutableStateOf("") }

    LaunchedEffect(call.id, call.state) {
        if (!call.state.isRinging) {
            showQuickReplySheet = false
        }
        if (!call.state.isActive && panelMode == CallPanelMode.KEYPAD) {
            panelMode = CallPanelMode.COLLAPSED
        }
        if (call.state.isTerminated) {
            showAudioRouteSheet = false
            showConferenceSheet = false
            panelMode = CallPanelMode.COLLAPSED
        }
    }

    BackHandler(enabled = panelMode != CallPanelMode.COLLAPSED || showAudioRouteSheet || showConferenceSheet || showQuickReplySheet || showNoteDialog || showReminderDialog) {
        when {
            showNoteDialog -> showNoteDialog = false
            showReminderDialog -> showReminderDialog = false
            showConferenceSheet -> showConferenceSheet = false
            showAudioRouteSheet -> showAudioRouteSheet = false
            showQuickReplySheet -> showQuickReplySheet = false
            panelMode != CallPanelMode.COLLAPSED -> panelMode = CallPanelMode.COLLAPSED
        }
    }

    val isLightSurface = isCallScreenThemeLight(themeId, customConfig)
    val uiStage = when (call.state) {
        CallState.RINGING_INCOMING -> CallUiStage.INCOMING
        CallState.DISCONNECTED -> CallUiStage.POST_CALL
        else -> CallUiStage.CALL_SESSION
    }

    LaunchedEffect(showNoteDialog, showReminderDialog, uiStage) {
        if (uiStage == CallUiStage.POST_CALL && (showNoteDialog || showReminderDialog)) {
            onPostCallInteraction()
        }
    }

    var posterRenderFailed by remember(poster?.id, poster?.revision, call.id) { mutableStateOf(false) }
    val posterPhotoBg = poster?.background as? PosterBackground.Photo
    var posterPhotoValid by remember(poster?.id, poster?.revision, posterPhotoBg?.localFilePath) {
        mutableStateOf(true)
    }
    LaunchedEffect(poster?.id, poster?.revision, posterPhotoBg?.localFilePath) {
        posterPhotoValid = if (posterPhotoBg == null) {
            true
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val f = java.io.File(posterPhotoBg.localFilePath)
                f.exists() && f.isFile && f.length() > 0L
            }
        }
    }
    val hasActivePoster = poster != null &&
        !call.isConference &&
        posterPhotoValid &&
        !posterRenderFailed &&
        posterResolutionState == PosterResolutionState.POSTER_AVAILABLE
    val isResolvingPoster = !call.isConference &&
        (posterResolutionState == PosterResolutionState.RESOLVING_CALLER ||
            posterResolutionState == PosterResolutionState.RESOLVING_POSTER) &&
        !hasActivePoster

    val activePosterBg = if (hasActivePoster) poster.background else null
    val syncPalette = remember(call.id, hasActivePoster, poster?.id, poster?.revision, activePosterBg) {
        if (hasActivePoster) {
            CallControlPalette.fromPosterSync(poster)
        } else {
            CallControlPalette.Default
        }
    }
    var resolvedPaletteState by remember(call.id, hasActivePoster, poster?.id, poster?.revision, activePosterBg) {
        mutableStateOf(syncPalette)
    }
    var stickyCallPalette by remember(call.id) {
        mutableStateOf<CallControlPalette?>(null)
    }
    LaunchedEffect(call.id, poster?.id, poster?.revision, activePosterBg, hasActivePoster) {
        val expectedCallId = call.id
        val expectedPosterId = poster?.id
        val expectedRevision = poster?.revision
        if (!hasActivePoster) {
            resolvedPaletteState = CallControlPalette.Default
            return@LaunchedEffect
        }
        val resolved = CallControlPalette.resolve(poster, hasActivePoster = true)
        if (call.id == expectedCallId &&
            poster?.id == expectedPosterId &&
            poster?.revision == expectedRevision &&
            hasActivePoster
        ) {
            resolvedPaletteState = resolved
            stickyCallPalette = resolved
        }
    }
    LaunchedEffect(hasActivePoster, syncPalette, uiStage) {
        if (hasActivePoster && uiStage != CallUiStage.POST_CALL && poster?.background !is PosterBackground.Photo) {
            stickyCallPalette = syncPalette
        }
    }
    val effectiveTargetPalette = if (uiStage == CallUiStage.POST_CALL && !hasActivePoster) {
        stickyCallPalette ?: resolvedPaletteState
    } else {
        resolvedPaletteState
    }
    val oledDefault = LocalAuraPalette.current.isOled && !hasActivePoster &&
        effectiveTargetPalette == CallControlPalette.Default
    val callPalette = key(call.id, oledDefault) {
        rememberAnimatedCallControlPalette(
            target = if (oledDefault) CallControlPalette.oled(LocalAuraPalette.current) else effectiveTargetPalette,
            reducedMotion = reducedMotion
        )
    }

    val bottomControlsOverlay: @Composable (usableHeight: Dp, isLandscape: Boolean) -> Unit = { usableHeight, isLandscape ->
        Column(modifier = Modifier.fillMaxWidth()) {
            // Non-blocking contextual error banner (never obscures Answer, Decline, or End Call)
            AnimatedVisibility(
                visible = activeError != null,
                enter = fadeIn(tween(150)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                activeError?.let { err ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(callPalette.panelBg.copy(alpha = 0.88f))
                            .clickable(role = Role.Button, onClick = onDismissError)
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ViceColors.EndCallRed)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = err.userMessage,
                            fontFamily = NeutralSansFamily,
                            fontSize = 13.sp,
                            color = callPalette.inkPrimary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        LineIcon(
                            iconRes = R.drawable.ic_line_close,
                            contentDescription = "Dismiss error",
                            tint = callPalette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Bottom Control Stage grouped into 3 stable stages so active controls never flicker/remount across DIALING -> ACTIVE -> ON_HOLD
            AnimatedContent(
                targetState = uiStage,
                transitionSpec = {
                    fadeIn(tween(if (reducedMotion) 1 else 200)) togetherWith
                        fadeOut(tween(if (reducedMotion) 1 else 160))
                },
                label = "CallStageTransition"
            ) { stage ->
                when (stage) {
                    CallUiStage.INCOMING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (secondaryCall != null) {
                                val secStatusColor = when (secondaryCall.state) {
                                    CallState.ON_HOLD -> callPalette.holdAccent
                                    CallState.ACTIVE -> ViceColors.AnswerCallGreen
                                    else -> LocalAuraPalette.current.accentPeach
                                }
                                val secLabel = when (secondaryCall.state) {
                                    CallState.ON_HOLD -> "On hold"
                                    CallState.ACTIVE -> "Active call"
                                    else -> "Current call"
                                }
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = 24.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.5.dp)
                                            .clip(CircleShape)
                                            .background(secStatusColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$secLabel · ${secondaryCall.displayName.ifBlank { secondaryCall.number }}",
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = callPalette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IncomingCallStage(
                                callId = call.id,
                                callState = call.state,
                                isLocked = isLocked,
                                forceRevealed = startIncomingRevealed,
                                hasVoicemailConfigured = hasVoicemailConfigured,
                                canSendQuickReply = call.number.isNotBlank() && !resolveCallerIdentity(call).isUnknownNumber,
                                isLightSurface = isLightSurface,
                                palette = callPalette,
                                reducedMotion = reducedMotion || !customConfig.incomingRingAnimation,
                                hapticEnabled = hapticEnabled,
                                isAnswerPending = pendingOperations.values.any {
                                    it.kind == PendingActionKind.ANSWER && it.targetCallId == call.id
                                },
                                onAnswer = {
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAnswer()
                                },
                                onDecline = {
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDecline()
                                },
                                onSendToVoicemail = onSendToVoicemail,
                                onOpenQuickReply = { showQuickReplySheet = true },
                                onOpenRemindMe = { showReminderDialog = true }
                            )
                        }
                    }
                    CallUiStage.POST_CALL -> {
                        PostCallControlPanel(
                            hasNumber = call.number.isNotBlank(),
                            isContactSaved = isContactSaved,
                            contactResolutionState = contactResolutionState,
                            isLightSurface = isLightSurface,
                            hasPosterBackdrop = hasActivePoster,
                            palette = callPalette,
                            onCallBack = {
                                onPostCallInteraction()
                                onCallBack()
                            },
                            onMessage = {
                                onPostCallInteraction()
                                onMessage()
                            },
                            onOpenContact = {
                                onPostCallInteraction()
                                onOpenContact()
                            },
                            onOpenNote = {
                                onPostCallInteraction()
                                showNoteDialog = true
                            },
                            onOpenReminder = {
                                onPostCallInteraction()
                                showReminderDialog = true
                            },
                            onClose = onClosePostCall,
                            onAnyInteraction = onPostCallInteraction
                        )
                    }
                    CallUiStage.CALL_SESSION -> {
                        ActiveCallControlPanel(
                            call = call,
                            secondaryCall = secondaryCall,
                            panelMode = panelMode,
                            dtmfDigits = dtmfDigits,
                            isMuted = isMuted,
                            audioRoute = audioRoute,
                            availableAudioRoutes = availableAudioRoutes,
                            availableEndpoints = availableEndpoints,
                            bluetoothDeviceName = bluetoothDeviceName,
                            hasMultipleCalls = hasMultipleCalls,
                            canAddCall = canAddCall,
                            usableViewportHeight = usableHeight,
                            isLandscape = isLandscape,
                            pendingOperations = pendingOperations,
                            roundedCorners = customConfig.roundedControlCorners,
                            isLightSurface = isLightSurface,
                            hasPosterBackdrop = hasActivePoster,
                            palette = callPalette,
                            reducedMotion = reducedMotion,
                            hapticEnabled = hapticEnabled,
                            onSpeakerClick = {
                                val hasMultiBt = availableEndpoints.count { it.route == AudioRoute.BLUETOOTH } > 1
                                if (availableAudioRoutes.size > 2 || availableEndpoints.size > 2 || hasMultiBt) {
                                    showAudioRouteSheet = true
                                } else {
                                    val next = resolveNextSpeakerToggleRoute(audioRoute, availableAudioRoutes)
                                    onAudioRouteSelect(next)
                                }
                            },
                            onMuteToggle = onMuteToggle,
                            onHoldToggle = onHoldToggle,
                            onAddCall = onAddCall,
                            onSwapCalls = onSwapCalls,
                            onMergeCalls = onMergeCalls,
                            onManageConference = { showConferenceSheet = true },
                            onOpenNote = { showNoteDialog = true },
                            onToggleKeypad = {
                                panelMode = if (panelMode == CallPanelMode.KEYPAD) CallPanelMode.COLLAPSED else CallPanelMode.KEYPAD
                            },
                            onToggleExpand = {
                                panelMode = if (panelMode == CallPanelMode.EXPANDED) CallPanelMode.COLLAPSED else CallPanelMode.EXPANDED
                            },
                            onDtmfPress = { digit ->
                                dtmfDigits = (dtmfDigits + digit).takeLast(24)
                                onDtmfDigitPress(digit)
                            },
                            onDtmfRelease = onDtmfDigitRelease,
                            onEndCall = onEndCall
                        )
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val topInsetDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val bottomInsetDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val usableHeight = (maxHeight - topInsetDp - bottomInsetDp).coerceAtLeast(240.dp)
        val isLandscape = maxWidth > maxHeight
        val isCompact = maxHeight < 700.dp || isLandscape

        if (hasActivePoster) {
            val activePoster = checkNotNull(poster)
            val callerIdentity = remember(
                call.displayName,
                call.number,
                call.numberLabel,
                call.isSavedContact,
                call.networkCallerId
            ) { resolveCallerIdentity(call) }
            val simText = call.simAccount?.label?.takeIf { it.isNotBlank() }

            PosterSurface(
                poster = activePoster,
                name = callerIdentity.displayName,
                applySystemBarsPadding = false,
                modifier = Modifier
                    .fillMaxSize()
                    .modalTouchBoundary()
                    .testTag("caller_poster_stage"),
                onPhotoDecodeFailed = {
                    posterRenderFailed = true
                    onPosterRenderFailed()
                },
                topBar = {
                    CallStatusHeaderBar(
                        call = call,
                        frozenDurationSeconds = frozenDurationSeconds,
                        timerColor = LocalAuraPalette.current.primaryText,
                        showHorizonDivider = false,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                },
                status = { captionInk ->
                    if (callerIdentity.formattedNumberWithLabel.isNotBlank()) {
                        Text(
                            text = callerIdentity.formattedNumberWithLabel,
                            fontFamily = NeutralSansFamily,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = captionInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                subheadline = {
                    val isLightPoster = com.aura.phone.core.poster.ContrastGuard.calculateContrastRatio(
                        activePoster.typography.textColor,
                        Color(0xFF191620)
                    ) < 3f
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (simText != null) {
                            SimChipBadge(label = simText, isLight = isLightPoster, simAccount = call.simAccount)
                        }
                        CallSpamNoticeSlot(
                            spamInfo = spamNotice,
                            isLight = isLightPoster,
                            centered = true
                        )
                    }
                },
                controls = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caller_poster_controls")
                    ) {
                        bottomControlsOverlay(usableHeight, isLandscape)
                    }
                }
            )
        } else if (isResolvingPoster) {
            val callerIdentity = remember(
                call.displayName,
                call.number,
                call.numberLabel,
                call.isSavedContact,
                call.networkCallerId
            ) { resolveCallerIdentity(call) }
            val simText = call.simAccount?.label?.takeIf { it.isNotBlank() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (LocalAuraPalette.current.isOled) androidx.compose.ui.graphics.SolidColor(Color.Black) else ViceGradients.twilightCallBackground)
                    .modalTouchBoundary()
                    .testTag("poster_resolving_stage")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CallStatusHeaderBar(
                            call = call,
                            frozenDurationSeconds = frozenDurationSeconds,
                            timerColor = LocalAuraPalette.current.primaryText,
                            showHorizonDivider = true
                        )
                        Spacer(Modifier.height(28.dp))
                        Text(
                            text = callerIdentity.displayName,
                            fontFamily = EditorialSerifFamily,
                            fontSize = 32.sp,
                            lineHeight = 38.sp,
                            style = accentStyle(LocalAuraPalette.current.primaryText),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (callerIdentity.formattedNumberWithLabel.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = callerIdentity.formattedNumberWithLabel,
                                fontFamily = NeutralSansFamily,
                                fontSize = 14.sp,
                                color = LocalAuraPalette.current.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (simText != null) {
                            Spacer(Modifier.height(8.dp))
                            SimChipBadge(label = simText, isLight = false, simAccount = call.simAccount)
                        }
                    }
                    bottomControlsOverlay(usableHeight, isLandscape)
                }
            }
        } else {
            CallScreenBackground(
                themeId = themeId,
                customConfig = customConfig,
                photoUri = photoUri,
                poster = null,
                useContactPhoto = useContactPhoto,
                callState = call.state,
                modifier = Modifier
                    .fillMaxSize()
                    .modalTouchBoundary()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Upper Stage: Stationary Caller Identity Card bounded so bottom call controls never clip
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopStart
                    ) {
                        CallerIdentityStage(
                            call = call,
                            themeId = themeId,
                            photoUri = photoUri,
                            frozenDurationSeconds = frozenDurationSeconds,
                            useContactPhoto = useContactPhoto,
                            useDotMatrixAvatar = useDotMatrixAvatars,
                            customConfig = customConfig,
                            compactMode = isCompact,
                            isLocked = isLocked,
                            spamNotice = spamNotice,
                            modifier = Modifier
                                .testTag("caller_identity_card")
                                .trackLayoutStability("caller_identity_card", stateLabel = call.state.name)
                        )
                    }

                    bottomControlsOverlay(usableHeight, isLandscape)
                }
            }
        }
    }

    val modalContainer = callPalette.panelBg
    val modalRowBg = callPalette.chipBg
    val modalSelectedRowBg = callPalette.chipSelectedBg
    val modalInk = callPalette.inkPrimary
    val modalSubInk = callPalette.inkSecondary
    val modalHairline = modalInk.copy(alpha = 0.08f)
    val modalFieldColors = TextFieldDefaults.colors(
        focusedContainerColor = modalRowBg.copy(alpha = 0.45f),
        unfocusedContainerColor = modalRowBg.copy(alpha = 0.28f),
        focusedTextColor = modalInk,
        unfocusedTextColor = modalInk,
        focusedIndicatorColor = callPalette.accentPrimary,
        unfocusedIndicatorColor = Color.Transparent,
        cursorColor = callPalette.accentPrimary
    )

    // Audio Route Bottom Sheet (supports API 34+ multi-device endpoints and legacy CallAudioState routes)
    if (showAudioRouteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioRouteSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = modalContainer,
            shape = BottomSheetTopShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Audio route",
                    fontFamily = EditorialSerifFamily,
                    fontSize = 24.sp,
                    style = accentStyle(modalInk, enabled = oledDefault)
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (availableEndpoints.isNotEmpty()) {
                    availableEndpoints.forEachIndexed { idx, endpoint ->
                        val isSelected = if (activeEndpointId != null) {
                            endpoint.id == activeEndpointId
                        } else {
                            endpoint.isActive || endpoint.route == audioRoute
                        }
                        val label = when (endpoint.route) {
                            AudioRoute.EARPIECE -> "Phone earpiece"
                            AudioRoute.SPEAKER -> "Speaker"
                            AudioRoute.HEADSET -> endpoint.name.ifBlank { "Wired headset" }
                            AudioRoute.BLUETOOTH -> endpoint.name.ifBlank { bluetoothDeviceName ?: "Bluetooth" }
                            AudioRoute.STREAMING -> endpoint.name.ifBlank { "Streaming" }
                        }
                        val iconRes = when (endpoint.route) {
                            AudioRoute.BLUETOOTH -> R.drawable.ic_line_bluetooth
                            AudioRoute.SPEAKER -> R.drawable.ic_line_speaker
                            AudioRoute.HEADSET -> R.drawable.ic_line_headset
                            AudioRoute.EARPIECE -> R.drawable.ic_line_earpiece
                            AudioRoute.STREAMING -> R.drawable.ic_line_earpiece
                        }
                        val rowInk = if (isSelected) callPalette.accentPrimary else modalInk
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(role = Role.Button) {
                                    onSelectAudioEndpoint(endpoint)
                                    showAudioRouteSheet = false
                                }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LineIcon(iconRes = iconRes, contentDescription = null, tint = rowInk, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = label,
                                fontFamily = NeutralSansFamily,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                style = accentStyle(rowInk, enabled = isSelected && oledDefault),
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                LineIcon(R.drawable.ic_line_check, contentDescription = "Selected", tint = callPalette.accentPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < availableEndpoints.lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(modalHairline))
                        }
                    }
                } else {
                    val routes = availableAudioRoutes.toList()
                    routes.forEachIndexed { idx, route ->
                        val isSelected = route == audioRoute
                        val label = when (route) {
                            AudioRoute.BLUETOOTH -> bluetoothDeviceName ?: "Bluetooth"
                            AudioRoute.EARPIECE -> "Phone earpiece"
                            AudioRoute.SPEAKER -> "Speaker"
                            AudioRoute.HEADSET -> "Wired headset"
                            AudioRoute.STREAMING -> "Streaming"
                        }
                        val iconRes = when (route) {
                            AudioRoute.BLUETOOTH -> R.drawable.ic_line_bluetooth
                            AudioRoute.SPEAKER -> R.drawable.ic_line_speaker
                            AudioRoute.HEADSET -> R.drawable.ic_line_headset
                            AudioRoute.EARPIECE -> R.drawable.ic_line_earpiece
                            AudioRoute.STREAMING -> R.drawable.ic_line_earpiece
                        }
                        val rowInk = if (isSelected) callPalette.accentPrimary else modalInk
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(role = Role.Button) {
                                    onAudioRouteSelect(route)
                                    showAudioRouteSheet = false
                                }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LineIcon(iconRes = iconRes, contentDescription = null, tint = rowInk, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = label,
                                fontFamily = NeutralSansFamily,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                style = accentStyle(rowInk, enabled = isSelected && oledDefault),
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                LineIcon(R.drawable.ic_line_check, contentDescription = "Selected", tint = callPalette.accentPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < routes.lastIndex) {
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(modalHairline))
                        }
                    }
                }
            }
        }
    }

    if (showConferenceSheet && call.conferenceParticipants.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showConferenceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = modalContainer,
            shape = BottomSheetTopShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Conference (${call.conferenceParticipants.size})",
                    fontFamily = EditorialSerifFamily,
                    fontSize = 24.sp,
                    style = accentStyle(modalInk, enabled = oledDefault)
                )
                Spacer(modifier = Modifier.height(12.dp))
                call.conferenceParticipants.forEachIndexed { idx, participant ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = participant.displayName.ifBlank { participant.number.ifBlank { "Participant" } },
                                fontFamily = NeutralSansFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = modalInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (participant.number.isNotBlank() && participant.number != participant.displayName) {
                                Text(
                                    text = participant.number,
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 12.sp,
                                    color = modalSubInk
                                )
                            }
                        }
                        if (participant.canSeparate) {
                            TextButton(onClick = {
                                onSeparateConferenceParticipant(participant.callId)
                                showConferenceSheet = false
                            }) {
                                Text("Split", fontFamily = NeutralSansFamily, color = modalInk, fontSize = 13.sp)
                            }
                        }
                        if (participant.canDisconnect) {
                            TextButton(onClick = {
                                onDisconnectConferenceParticipant(participant.callId)
                            }) {
                                Text("Remove", fontFamily = NeutralSansFamily, color = ViceColors.EndCallRed, fontSize = 13.sp)
                            }
                        }
                    }
                    if (idx < call.conferenceParticipants.lastIndex) {
                        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(modalHairline))
                    }
                }
            }
        }
    }

    // Quick Reply Bottom Sheet
    if (showQuickReplySheet) {
        var customReply by remember(call.id) { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showQuickReplySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = modalContainer,
            shape = BottomSheetTopShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationAndImePadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Quick reply",
                    fontFamily = EditorialSerifFamily,
                    fontSize = 24.sp,
                    style = accentStyle(modalInk, enabled = oledDefault)
                )
                Spacer(modifier = Modifier.height(12.dp))
                quickReplies.forEachIndexed { idx, message ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable(role = Role.Button) {
                                showQuickReplySheet = false
                                onRejectWithMessage(message)
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message,
                            fontFamily = NeutralSansFamily,
                            fontSize = 15.sp,
                            color = modalInk,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (idx < quickReplies.lastIndex) {
                        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(modalHairline))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                TextField(
                    value = customReply,
                    onValueChange = { customReply = it },
                    placeholder = { Text("Write a custom message", color = modalSubInk) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = modalFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showQuickReplySheet = false },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel", fontFamily = NeutralSansFamily, color = modalSubInk)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(if (customReply.isNotBlank()) ViceColors.AnswerCallGreen else modalSelectedRowBg.copy(alpha = 0.45f))
                            .clickable(enabled = customReply.isNotBlank(), role = Role.Button) {
                                showQuickReplySheet = false
                                onRejectWithMessage(customReply.trim())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Send",
                            fontFamily = NeutralSansFamily,
                            color = if (customReply.isNotBlank()) Color.White else modalSubInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    // Call Note Editor Dialog
    if (showNoteDialog) {
        var draftNote by remember(call.id, existingNote) { mutableStateOf(existingNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
            containerColor = modalContainer,
            title = { Text("Call note", fontFamily = EditorialSerifFamily, style = accentStyle(modalInk, enabled = oledDefault)) },
            text = {
                TextField(
                    value = draftNote,
                    onValueChange = { draftNote = it },
                    placeholder = { Text("Write a note for ${call.displayName}", color = modalSubInk) },
                    shape = RoundedCornerShape(12.dp),
                    colors = modalFieldColors,
                    modifier = Modifier.fillMaxWidth().imePadding()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveNote(draftNote.trim())
                    showNoteDialog = false
                }) {
                    Text("Save", color = modalInk, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) {
                    Text("Cancel", color = modalSubInk)
                }
            }
        )
    }

    // Callback Reminder Dialog
    if (showReminderDialog) {
        var selectedMinutes by remember(call.id) { mutableIntStateOf(15) }
        var noteText by remember(call.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
            containerColor = modalContainer,
            title = { Text("Remind me", fontFamily = EditorialSerifFamily, style = accentStyle(modalInk, enabled = oledDefault)) },
            text = {
                Column(modifier = Modifier.imePadding()) {
                    Text(
                        "Schedule a callback reminder for ${call.displayName}:",
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.sp,
                        color = modalSubInk
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15 to "15m", 60 to "1h", 180 to "3h", 1440 to "1d").forEach { (mins, label) ->
                            val isSelected = selectedMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) callPalette.accentPrimary.copy(alpha = 0.22f) else modalRowBg.copy(alpha = 0.35f))
                                    .clickable { selectedMinutes = mins }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    style = accentStyle(if (isSelected) callPalette.accentPrimary else modalInk, enabled = isSelected && oledDefault)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        placeholder = { Text("Optional note", color = modalSubInk) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = modalFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onScheduleReminder(selectedMinutes, noteText.trim().ifBlank { null })
                    showReminderDialog = false
                }) {
                    Text("Schedule", color = modalInk, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDialog = false }) {
                    Text("Cancel", color = modalSubInk)
                }
            }
        )
    }
}

private enum class IncomingHoldTarget {
    NONE,
    DECLINE,
    ANSWER,
    VOICEMAIL,
    QUICK_REPLY
}

private fun resolveIncomingHoldTarget(
    dragX: Float,
    dragY: Float,
    commitThresholdPx: Float,
    verticalCommitPx: Float,
    hasVoicemailConfigured: Boolean,
    isRtl: Boolean
): IncomingHoldTarget {
    val logicalX = if (isRtl) -dragX else dragX
    return when {
        logicalX >= commitThresholdPx -> IncomingHoldTarget.ANSWER
        logicalX <= -commitThresholdPx -> IncomingHoldTarget.DECLINE
        hasVoicemailConfigured && dragY <= -verticalCommitPx && abs(logicalX) < commitThresholdPx * 0.65f ->
            IncomingHoldTarget.VOICEMAIL
        dragY >= verticalCommitPx && abs(logicalX) < commitThresholdPx * 0.65f ->
            IncomingHoldTarget.QUICK_REPLY
        else -> IncomingHoldTarget.NONE
    }
}

internal fun incomingCommitThresholdDp(targetOffsetDp: Dp): Dp =
    (targetOffsetDp * 0.48f).coerceIn(52.dp, 64.dp)

internal fun resolveIncomingDragTargetName(
    dragX: Float,
    dragY: Float,
    commitThresholdPx: Float,
    verticalCommitPx: Float,
    hasVoicemail: Boolean,
    isRtl: Boolean = false
): String = resolveIncomingHoldTarget(
    dragX = dragX,
    dragY = dragY,
    commitThresholdPx = commitThresholdPx,
    verticalCommitPx = verticalCommitPx,
    hasVoicemailConfigured = hasVoicemail,
    isRtl = isRtl
).name

internal const val SLIDE_TO_ANSWER_COMMIT_FRACTION = 0.82f

internal fun evaluateSlideCompletionFraction(
    logicalDragPx: Float,
    maxTravelPx: Float
): Float = if (maxTravelPx <= 0f) 0f else (logicalDragPx / maxTravelPx).coerceIn(0f, 1f)

@Composable
private fun IncomingCallStage(
    callId: String,
    callState: CallState,
    isLocked: Boolean,
    forceRevealed: Boolean,
    hasVoicemailConfigured: Boolean,
    canSendQuickReply: Boolean,
    @Suppress("UNUSED_PARAMETER") isLightSurface: Boolean = false,
    palette: CallControlPalette = CallControlPalette.Default,
    reducedMotion: Boolean,
    hapticEnabled: Boolean,
    isAnswerPending: Boolean = false,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onSendToVoicemail: () -> Unit,
    onOpenQuickReply: () -> Unit,
    onOpenRemindMe: () -> Unit
) {
    val currentCallState by rememberUpdatedState(callState)
    val currentOnAnswer by rememberUpdatedState(onAnswer)
    val currentOnDecline by rememberUpdatedState(onDecline)
    val currentOnSendToVoicemail by rememberUpdatedState(onSendToVoicemail)
    val currentOnOpenQuickReply by rememberUpdatedState(onOpenQuickReply)
    val currentOnOpenRemindMe by rememberUpdatedState(onOpenRemindMe)

    var answerActionInFlight by remember(callId) { mutableStateOf(false) }
    var declineActionInFlight by remember(callId) { mutableStateOf(false) }
    var answeredForCallId by remember(callId) { mutableStateOf(false) }

    LaunchedEffect(callId, answerActionInFlight) {
        if (answerActionInFlight) {
            delay(250L)
            answerActionInFlight = false
        }
    }

    LaunchedEffect(callId, declineActionInFlight) {
        if (declineActionInFlight) {
            delay(250L)
            declineActionInFlight = false
        }
    }

    LaunchedEffect(callId, callState, isAnswerPending) {
        if (!callState.isRinging || isAnswerPending) return@LaunchedEffect
        // Reset single-answer guard if an answer dispatch failed while call remained ringing
        if (answeredForCallId && !answerActionInFlight) {
            delay(1_200L)
            if (currentCallState.isRinging && !isAnswerPending) {
                answeredForCallId = false
            }
        }
    }

    val dispatchAnswerOnce: () -> Unit = {
        if (currentCallState.isRinging && !answerActionInFlight && !answeredForCallId && !isAnswerPending) {
            answeredForCallId = true
            answerActionInFlight = true
            currentOnAnswer()
        }
    }
    val dispatchDeclineOnce: () -> Unit = {
        if (currentCallState.isRinging && !declineActionInFlight) {
            declineActionInFlight = true
            currentOnDecline()
        }
    }
    val dispatchVoicemailOnce: () -> Unit = {
        if (currentCallState.isRinging && !declineActionInFlight) {
            declineActionInFlight = true
            currentOnSendToVoicemail()
        }
    }

    val showLockedSlider = isLocked && !forceRevealed

    AnimatedContent(
        targetState = showLockedSlider,
        transitionSpec = {
            fadeIn(tween(if (reducedMotion) 1 else 180)) togetherWith
                fadeOut(tween(if (reducedMotion) 1 else 140))
        },
        label = "IncomingPresentationMode"
    ) { lockedMode ->
        if (lockedMode) {
            LockedSlideToAnswerStage(
                callId = callId,
                callState = callState,
                palette = palette,
                reducedMotion = reducedMotion,
                hapticEnabled = hapticEnabled,
                hasVoicemailConfigured = hasVoicemailConfigured,
                canSendQuickReply = canSendQuickReply,
                isAnswerPending = isAnswerPending || answeredForCallId,
                onSlideComplete = dispatchAnswerOnce,
                onDecline = dispatchDeclineOnce,
                onSendToVoicemail = dispatchVoicemailOnce,
                onOpenQuickReply = { currentOnOpenQuickReply() },
                onOpenRemindMe = { currentOnOpenRemindMe() }
            )
        } else {
            UnlockedIncomingButtonsStage(
                palette = palette,
                hasVoicemailConfigured = hasVoicemailConfigured,
                canSendQuickReply = canSendQuickReply,
                isAnswerPending = isAnswerPending || answeredForCallId,
                onAnswer = dispatchAnswerOnce,
                onDecline = dispatchDeclineOnce,
                onSendToVoicemail = dispatchVoicemailOnce,
                onOpenQuickReply = { currentOnOpenQuickReply() },
                onOpenRemindMe = { currentOnOpenRemindMe() }
            )
        }
    }
}

@Composable
private fun IncomingUtilityActionItem(
    @DrawableRes iconRes: Int,
    label: String,
    ink: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .testTag(tag)
            .widthIn(min = 64.dp)
            .heightIn(min = 52.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .alpha(if (enabled) 1f else 0.38f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LineIcon(
            iconRes = iconRes,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LockedSlideToAnswerStage(
    callId: String,
    callState: CallState,
    palette: CallControlPalette,
    reducedMotion: Boolean,
    hapticEnabled: Boolean,
    hasVoicemailConfigured: Boolean,
    canSendQuickReply: Boolean,
    isAnswerPending: Boolean,
    onSlideComplete: () -> Unit,
    onDecline: () -> Unit,
    onSendToVoicemail: () -> Unit,
    onOpenQuickReply: () -> Unit,
    onOpenRemindMe: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentCallState by rememberUpdatedState(callState)
    val currentOnSlideComplete by rememberUpdatedState(onSlideComplete)
    val currentOnDecline by rememberUpdatedState(onDecline)
    val currentOnVoicemail by rememberUpdatedState(onSendToVoicemail)
    val currentOnMessage by rememberUpdatedState(onOpenQuickReply)
    val currentOnRemind by rememberUpdatedState(onOpenRemindMe)
    val answerLabel = stringResource(R.string.action_answer)
    val declineLabel = stringResource(R.string.action_decline)

    var isDragging by remember(callId) { mutableStateOf(false) }
    var dragOffsetPx by remember(callId) { mutableFloatStateOf(0f) }
    var snappedToEnd by remember(callId) { mutableStateOf(false) }
    var showTapHint by remember(callId) { mutableStateOf(false) }
    var tapHintNonce by remember(callId) { mutableIntStateOf(0) }

    LaunchedEffect(callId, callState) {
        if (!callState.isRinging) {
            isDragging = false
            dragOffsetPx = 0f
            snappedToEnd = false
        }
    }

    LaunchedEffect(showTapHint, tapHintNonce) {
        if (showTapHint) {
            delay(1_800L)
            showTapHint = false
        }
    }

    val trackHeight = 84.dp
    val handleSize = 68.dp
    val trackInnerPadding = 8.dp
    val physicalSign = if (isRtl) -1f else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp)
            .testTag("incoming_locked_stage"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IncomingUtilityActionItem(
                iconRes = R.drawable.ic_line_reminder,
                label = "Remind me",
                ink = palette.inkPrimary.copy(alpha = 0.90f),
                tag = "incoming_remind_me_button",
                onClick = { currentOnRemind() },
                modifier = Modifier.weight(1f)
            )
            IncomingUtilityActionItem(
                iconRes = R.drawable.ic_line_call_end_filled,
                label = "Decline",
                ink = ViceColors.EndCallRed,
                enabled = !isAnswerPending,
                tag = "incoming_locked_decline",
                onClick = { currentOnDecline() },
                modifier = Modifier.weight(1f)
            )
            IncomingUtilityActionItem(
                iconRes = R.drawable.ic_line_message,
                label = "Message",
                ink = palette.inkPrimary.copy(alpha = 0.90f),
                enabled = canSendQuickReply,
                tag = "incoming_message_button",
                onClick = { currentOnMessage() },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(lerp(palette.chipBg, palette.chipSelectedBg, 0.22f))
                    .testTag("incoming_slide_to_answer_track"),
                contentAlignment = Alignment.CenterStart
            ) {
            val trackWidthPx = with(density) { maxWidth.toPx() }
            val handlePx = with(density) { handleSize.toPx() }
            val paddingPx = with(density) { trackInnerPadding.toPx() }
            val maxTravelPx = (trackWidthPx - handlePx - paddingPx * 2f).coerceAtLeast(1f)

            val targetPx = if (isAnswerPending || snappedToEnd) maxTravelPx else dragOffsetPx
            val animatedOffsetPx by animateFloatAsState(
                targetValue = targetPx.coerceIn(0f, maxTravelPx),
                animationSpec = when {
                    isDragging || reducedMotion -> tween(0)
                    else -> spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
                },
                label = "SlideToAnswerHandleOffset"
            )
            val progress = evaluateSlideCompletionFraction(
                logicalDragPx = if (isDragging) dragOffsetPx else animatedOffsetPx,
                maxTravelPx = maxTravelPx
            )
            val labelAlpha = (1f - progress * 1.65f).coerceIn(0f, 1f)
            val tapNudgeScale by animateFloatAsState(
                targetValue = if (showTapHint && !isDragging && !reducedMotion) 1.07f else 1f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                label = "SlideHandleTapNudge"
            )
            val thresholdReached = progress >= SLIDE_TO_ANSWER_COMMIT_FRACTION

            val slideLabel = if (isAnswerPending || snappedToEnd) "Answering…" else stringResource(R.string.slide_to_answer)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(start = trackInnerPadding + handleSize, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Text(
                    text = slideLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = accentStyle(
                        ink = palette.inkPrimary.copy(alpha = 0.86f * labelAlpha),
                        enabled = palette.inkPrimary == LocalAuraPalette.current.primaryText,
                        base = androidx.compose.ui.text.TextStyle(
                            fontFamily = NeutralSansFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                    )
                )
                if (!isAnswerPending && !snappedToEnd) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_chevron_right,
                        contentDescription = null,
                        tint = palette.inkSecondary.copy(alpha = 0.72f * labelAlpha),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(trackInnerPadding)
                    .fillMaxWidth()
                    .height(handleSize)
                    .pointerInput(callId, maxTravelPx, isRtl, hapticEnabled) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!currentCallState.isRinging || isAnswerPending || snappedToEnd) {
                                return@awaitEachGesture
                            }
                            var activePointerPressed = true
                            var accumulatedLogicalPx = 0f
                            var passedSlop = false
                            var passedThresholdHaptic = false
                            var completedCleanly = false

                            try {
                                while (activePointerPressed) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        activePointerPressed = false
                                        break
                                    }
                                    if (change.isConsumed) {
                                        activePointerPressed = false
                                        break
                                    }
                                    if (!change.pressed) {
                                        val releaseFraction = evaluateSlideCompletionFraction(
                                            accumulatedLogicalPx,
                                            maxTravelPx
                                        )
                                        if (passedSlop &&
                                            releaseFraction >= SLIDE_TO_ANSWER_COMMIT_FRACTION &&
                                            currentCallState.isRinging
                                        ) {
                                            completedCleanly = true
                                        }
                                        activePointerPressed = false
                                        break
                                    }

                                    val deltaX = (change.position.x - change.previousPosition.x) * physicalSign
                                    accumulatedLogicalPx = (accumulatedLogicalPx + deltaX).coerceIn(0f, maxTravelPx)

                                    if (!passedSlop &&
                                        kotlin.math.abs(accumulatedLogicalPx) >= viewConfiguration.touchSlop
                                    ) {
                                        passedSlop = true
                                        isDragging = true
                                        showTapHint = false
                                        if (hapticEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }

                                    if (passedSlop) {
                                        change.consume()
                                        dragOffsetPx = accumulatedLogicalPx
                                        val nowFraction = evaluateSlideCompletionFraction(accumulatedLogicalPx, maxTravelPx)
                                        val crossed = nowFraction >= SLIDE_TO_ANSWER_COMMIT_FRACTION
                                        if (crossed && !passedThresholdHaptic) {
                                            passedThresholdHaptic = true
                                            if (hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                        } else if (!crossed && nowFraction < SLIDE_TO_ANSWER_COMMIT_FRACTION - 0.08f) {
                                            passedThresholdHaptic = false
                                        }
                                    }
                                }
                            } finally {
                                if (completedCleanly && currentCallState.isRinging) {
                                    snappedToEnd = true
                                } else {
                                    dragOffsetPx = 0f
                                    if (!passedSlop && currentCallState.isRinging) {
                                        tapHintNonce++
                                        showTapHint = true
                                    }
                                }
                                isDragging = false
                            }

                            if (completedCleanly && currentCallState.isRinging) {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnSlideComplete()
                            } else {
                                snappedToEnd = false
                            }
                        }
                    }
                    .semantics {
                        contentDescription = "Slide right to answer incoming call"
                        stateDescription = if (isAnswerPending || snappedToEnd) "Answering" else "Waiting"
                        role = Role.Button
                        customActions = buildList {
                            add(CustomAccessibilityAction(answerLabel) {
                                if (currentCallState.isRinging) {
                                    snappedToEnd = true
                                    currentOnSlideComplete()
                                    true
                                } else false
                            })
                            add(CustomAccessibilityAction(declineLabel) {
                                if (currentCallState.isRinging) {
                                    currentOnDecline()
                                    true
                                } else false
                            })
                            add(CustomAccessibilityAction("Remind me") { currentOnRemind(); true })
                            if (canSendQuickReply) {
                                add(CustomAccessibilityAction("Message") { currentOnMessage(); true })
                            }
                            if (hasVoicemailConfigured) {
                                add(CustomAccessibilityAction("Send to Voicemail") { currentOnVoicemail(); true })
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((animatedOffsetPx * physicalSign).roundToInt(), 0)
                        }
                        .size(handleSize)
                        .graphicsLayer {
                            val boost = if (thresholdReached || snappedToEnd) 1.04f else 1f
                            scaleX = tapNudgeScale * boost
                            scaleY = tapNudgeScale * boost
                        }
                        .clip(CircleShape)
                        .background(ViceColors.AnswerCallGreen)
                        .testTag("incoming_slide_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_call_filled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun UnlockedIncomingButtonsStage(
    palette: CallControlPalette,
    hasVoicemailConfigured: Boolean,
    canSendQuickReply: Boolean,
    isAnswerPending: Boolean,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onSendToVoicemail: () -> Unit,
    onOpenQuickReply: () -> Unit,
    onOpenRemindMe: () -> Unit
) {
    val answerLabel = stringResource(R.string.action_answer)
    val declineLabel = stringResource(R.string.action_decline)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 26.dp)
            .testTag("incoming_unlocked_stage"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CallPrimaryGridMetricsBox(modifier = Modifier.fillMaxWidth()) { buttonSize, _, endIconSize, sidePadding, rowSpacing, iconLabelGap, labelSizeSp ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePadding + 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IncomingUtilityActionItem(
                        iconRes = R.drawable.ic_line_reminder,
                        label = "Remind me",
                        ink = palette.inkPrimary,
                        tag = "incoming_remind_me_button",
                        onClick = onOpenRemindMe
                    )
                    if (hasVoicemailConfigured) {
                        IncomingUtilityActionItem(
                            iconRes = R.drawable.ic_line_voicemail,
                            label = "Send to Voicemail",
                            ink = palette.inkPrimary,
                            tag = "incoming_voicemail_button",
                            onClick = onSendToVoicemail
                        )
                    }
                    IncomingUtilityActionItem(
                        iconRes = R.drawable.ic_line_message,
                        label = "Message",
                        ink = palette.inkPrimary,
                        enabled = canSendQuickReply,
                        tag = "incoming_message_button",
                        onClick = onOpenQuickReply
                    )
                }

                Spacer(modifier = Modifier.height(rowSpacing))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePadding + 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = buttonSize)
                            .testTag("incoming_decline_button")
                            .semantics {
                                contentDescription = declineLabel
                                role = Role.Button
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDecline
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(buttonSize)
                                .clip(CircleShape)
                                .background(ViceColors.EndCallRed),
                            contentAlignment = Alignment.Center
                        ) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_call_end_filled,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(endIconSize)
                            )
                        }
                        Spacer(modifier = Modifier.height(iconLabelGap))
                        Text(
                            text = "Decline",
                            fontFamily = NeutralSansFamily,
                            fontSize = labelSizeSp,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(min = buttonSize)
                            .testTag("incoming_answer_button")
                            .semantics {
                                contentDescription = answerLabel
                                role = Role.Button
                            }
                            .clickable(
                                enabled = !isAnswerPending,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onAnswer
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(buttonSize)
                                .clip(CircleShape)
                                .background(ViceColors.AnswerCallGreen)
                                .alpha(if (isAnswerPending) 0.72f else 1f),
                            contentAlignment = Alignment.Center
                        ) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_call_filled,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(endIconSize)
                            )
                        }
                        Spacer(modifier = Modifier.height(iconLabelGap))
                        Text(
                            text = if (isAnswerPending) "Answering…" else "Answer",
                            fontFamily = NeutralSansFamily,
                            fontSize = labelSizeSp,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.horizonScrimBackdrop(panelBg: Color): Modifier =
    this.background(
        Brush.verticalGradient(
            0.0f to panelBg.copy(alpha = 0.68f),
            0.28f to panelBg.copy(alpha = 0.84f),
            0.68f to panelBg.copy(alpha = 0.94f),
            1.0f to panelBg
        )
    )

@Composable
private fun HorizonDivider(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.18f to color.copy(alpha = 0.14f),
                    0.82f to color.copy(alpha = 0.14f),
                    1.0f to Color.Transparent
                )
            )
    )
}

internal enum class CallCircleGlyphKind {
    SPEAKER,
    BLUETOOTH,
    HEADSET,
    MIC,
    MIC_OFF,
    MORE,
    END_CALL,
    KEYPAD
}

private data class MoreCallAction(
    val label: String,
    @DrawableRes val iconRes: Int,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val stateDesc: String? = null,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
internal fun CallCircleGlyph(
    kind: CallCircleGlyphKind,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    when (kind) {
        CallCircleGlyphKind.BLUETOOTH -> LineIcon(
            iconRes = R.drawable.ic_line_bluetooth,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
        CallCircleGlyphKind.HEADSET -> LineIcon(
            iconRes = R.drawable.ic_line_headset,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
        CallCircleGlyphKind.END_CALL -> LineIcon(
            iconRes = R.drawable.ic_line_call_end_filled,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
        CallCircleGlyphKind.SPEAKER -> Canvas(modifier = modifier.size(size).iconInk(tint)) {
            val s = this.size.minDimension / 24f
            val body = Path().apply {
                moveTo(3.2f * s, 9.2f * s)
                lineTo(6.6f * s, 9.2f * s)
                lineTo(11.6f * s, 4.6f * s)
                quadraticTo(12.6f * s, 3.8f * s, 12.6f * s, 5.1f * s)
                lineTo(12.6f * s, 18.9f * s)
                quadraticTo(12.6f * s, 20.2f * s, 11.6f * s, 19.4f * s)
                lineTo(6.6f * s, 14.8f * s)
                lineTo(3.2f * s, 14.8f * s)
                quadraticTo(2.0f * s, 14.8f * s, 2.0f * s, 13.6f * s)
                lineTo(2.0f * s, 10.4f * s)
                quadraticTo(2.0f * s, 9.2f * s, 3.2f * s, 9.2f * s)
                close()
            }
            drawPath(body, color = tint)

            val strokeW = 2.0f * s
            listOf(3.8f, 6.8f, 9.8f).forEach { r ->
                val radius = r * s
                val cx = 12.2f * s
                val cy = 12f * s
                drawArc(
                    color = tint,
                    startAngle = -46f,
                    sweepAngle = 92f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
        }
        CallCircleGlyphKind.MIC, CallCircleGlyphKind.MIC_OFF -> Canvas(modifier = modifier.size(size).iconInk(tint)) {
            val s = this.size.minDimension / 24f
            val strokeW = 1.9f * s
            drawRoundRect(
                color = tint,
                topLeft = Offset(8.8f * s, 3.0f * s),
                size = Size(6.4f * s, 10.6f * s),
                cornerRadius = CornerRadius(3.2f * s, 3.2f * s)
            )
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(6.0f * s, 6.2f * s),
                size = Size(12.0f * s, 10.6f * s),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawLine(
                color = tint,
                start = Offset(12.0f * s, 16.8f * s),
                end = Offset(12.0f * s, 20.5f * s),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(8.4f * s, 20.5f * s),
                end = Offset(15.6f * s, 20.5f * s),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            if (kind == CallCircleGlyphKind.MIC_OFF) {
                drawLine(
                    color = tint,
                    start = Offset(4.2f * s, 4.2f * s),
                    end = Offset(19.8f * s, 19.8f * s),
                    strokeWidth = 2.1f * s,
                    cap = StrokeCap.Round
                )
            }
        }
        CallCircleGlyphKind.MORE -> Canvas(modifier = modifier.size(size).iconInk(tint)) {
            val s = this.size.minDimension / 24f
            val r = 1.85f * s
            listOf(5.5f, 12.0f, 18.5f).forEach { x ->
                drawCircle(color = tint, radius = r, center = Offset(x * s, 12f * s))
            }
        }
        CallCircleGlyphKind.KEYPAD -> Canvas(modifier = modifier.size(size).iconInk(tint)) {
            val s = this.size.minDimension / 24f
            val r = 2.0f * s
            val coords = listOf(5.8f, 12.0f, 18.2f)
            coords.forEach { y ->
                coords.forEach { x ->
                    drawCircle(color = tint, radius = r, center = Offset(x * s, y * s))
                }
            }
        }
    }
}

@Composable
private fun CallControlCircleButton(
    label: String,
    modifier: Modifier = Modifier,
    glyphKind: CallCircleGlyphKind? = null,
    @DrawableRes iconRes: Int? = null,
    buttonSize: Dp,
    iconSize: Dp,
    iconLabelGap: Dp,
    labelSizeSp: androidx.compose.ui.unit.TextUnit,
    selected: Boolean,
    enabled: Boolean,
    palette: CallControlPalette,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    isDestructiveEnd: Boolean = false,
    overrideFillColor: Color? = null,
    destructiveTint: Color? = null,
    semanticContentDescription: String? = null,
    stateDesc: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val surface = LocalAuraPalette.current.secondarySurface
    val defaultFill = remember(palette, surface) {
        if (palette == CallControlPalette.Default) {
            surface.copy(alpha = 0.88f)
        } else {
            lerp(
                palette.chipBg,
                palette.inkPrimary,
                if (palette.isLightPanel) 0.08f else 0.11f
            ).copy(alpha = 0.86f)
        }
    }
    val selectedFill = remember(palette) {
        lerp(palette.pillSelectedBg, palette.accentPrimary, 0.10f)
    }

    val circleFill by animateColorAsState(
        targetValue = when {
            isDestructiveEnd -> if (pressed) Color(0xFFC23043) else ViceColors.EndCallRed
            !enabled -> defaultFill.copy(alpha = 0.42f)
            overrideFillColor != null -> if (pressed) lerp(overrideFillColor, Color.Black, 0.14f) else overrideFillColor
            selected && pressed -> lerp(selectedFill, palette.inkPrimary, 0.10f)
            selected -> selectedFill
            pressed -> lerp(defaultFill, palette.inkPrimary, 0.15f)
            else -> defaultFill
        },
        animationSpec = tween(if (reducedMotion) 1 else 130),
        label = "CallCircleFill"
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            isDestructiveEnd -> Color.White
            !enabled -> palette.inkPrimary.copy(alpha = 0.34f)
            overrideFillColor != null -> Color.White
            selected -> palette.pillSelectedFg
            destructiveTint != null -> destructiveTint
            else -> palette.inkPrimary
        },
        animationSpec = tween(if (reducedMotion) 1 else 130),
        label = "CallCircleIcon"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isDestructiveEnd -> palette.inkPrimary
            !enabled -> palette.inkPrimary.copy(alpha = 0.46f)
            overrideFillColor != null -> palette.inkPrimary
            destructiveTint != null -> destructiveTint
            selected -> palette.inkPrimary
            else -> palette.inkPrimary.copy(alpha = 0.92f)
        },
        animationSpec = tween(if (reducedMotion) 1 else 130),
        label = "CallCircleLabel"
    )

    Column(
        modifier = modifier
            .tactilePressScale(interactionSource, reducedMotion, pressedScale = 0.93f)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                if (semanticContentDescription != null) contentDescription = semanticContentDescription
                if (stateDesc != null) stateDescription = stateDesc
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(circleFill)
                .then(
                    if (focused) {
                        Modifier.border(1.5.dp, palette.accentPrimary, CircleShape)
                    } else if (palette.isLightPanel && !isDestructiveEnd && !selected) {
                        Modifier.border(0.5.dp, palette.panelBorder, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (glyphKind != null) {
                CallCircleGlyph(
                    kind = glyphKind,
                    tint = iconColor,
                    size = iconSize
                )
            } else if (iconRes != null) {
                LineIcon(
                    iconRes = iconRes,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        Spacer(modifier = Modifier.height(iconLabelGap))
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = labelSizeSp,
            lineHeight = (labelSizeSp.value + 4f).sp,
            fontWeight = if (selected && !isDestructiveEnd) FontWeight.SemiBold else FontWeight.Normal,
            letterSpacing = 0.sp,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun CallPrimaryGridMetricsBox(
    modifier: Modifier = Modifier,
    content: @Composable (
        buttonSize: Dp,
        iconSize: Dp,
        endIconSize: Dp,
        sidePadding: Dp,
        rowSpacing: Dp,
        iconLabelGap: Dp,
        labelSizeSp: androidx.compose.ui.unit.TextUnit
    ) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val w = maxWidth
        val buttonSize = (w * 0.20f).coerceIn(62.dp, 88.dp)
        val iconSize = (buttonSize * 0.375f).coerceIn(24.dp, 32.dp)
        val endIconSize = (buttonSize * 0.44f).coerceIn(28.dp, 36.dp)
        val sidePadding = w * 0.035f
        val rowSpacing = if (w < 340.dp) 18.dp else 22.dp
        val iconLabelGap = 8.dp
        val fontScale = LocalDensity.current.fontScale
        val labelSizeSp = if (fontScale > 1.2f || w < 340.dp) 12.5.sp else 14.5.sp
        content(buttonSize, iconSize, endIconSize, sidePadding, rowSpacing, iconLabelGap, labelSizeSp)
    }
}

@Composable
private fun CallPrimaryRow1(
    sidePadding: Dp,
    buttonSize: Dp,
    iconSize: Dp,
    iconLabelGap: Dp,
    labelSizeSp: androidx.compose.ui.unit.TextUnit,
    palette: CallControlPalette,
    reducedMotion: Boolean,
    speakerLabel: String,
    speakerGlyph: CallCircleGlyphKind,
    speakerSelected: Boolean,
    speakerEnabled: Boolean,
    speakerStateDesc: String?,
    onSpeakerClick: () -> Unit,
    addCallEnabled: Boolean,
    addCallStateDesc: String?,
    onAddCallClick: () -> Unit,
    muteLabel: String,
    muteGlyph: CallCircleGlyphKind,
    muteSelected: Boolean,
    muteEnabled: Boolean,
    muteStateDesc: String?,
    onMuteClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = sidePadding),
        verticalAlignment = Alignment.Top
    ) {
        CallControlCircleButton(
            label = speakerLabel,
            glyphKind = speakerGlyph,
            buttonSize = buttonSize,
            iconSize = iconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = speakerSelected,
            enabled = speakerEnabled,
            palette = palette,
            reducedMotion = reducedMotion,
            stateDesc = speakerStateDesc,
            onClick = onSpeakerClick,
            modifier = Modifier.weight(1f).testTag("call_control_speaker")
        )
        CallControlCircleButton(
            label = "Add call",
            iconRes = R.drawable.ic_line_add,
            buttonSize = buttonSize,
            iconSize = iconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = false,
            enabled = addCallEnabled,
            palette = palette,
            reducedMotion = reducedMotion,
            semanticContentDescription = "Add call",
            stateDesc = addCallStateDesc,
            onClick = onAddCallClick,
            modifier = Modifier.weight(1f).testTag("call_control_add")
        )
        CallControlCircleButton(
            label = muteLabel,
            glyphKind = muteGlyph,
            buttonSize = buttonSize,
            iconSize = iconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = muteSelected,
            enabled = muteEnabled,
            palette = palette,
            reducedMotion = reducedMotion,
            stateDesc = muteStateDesc,
            onClick = onMuteClick,
            modifier = Modifier.weight(1f).testTag("call_control_mute")
        )
    }
}

@Composable
private fun CallPrimaryRow2(
    sidePadding: Dp,
    buttonSize: Dp,
    iconSize: Dp,
    endIconSize: Dp,
    iconLabelGap: Dp,
    labelSizeSp: androidx.compose.ui.unit.TextUnit,
    palette: CallControlPalette,
    reducedMotion: Boolean,
    moreSelected: Boolean,
    moreEnabled: Boolean,
    moreContentDesc: String?,
    moreStateDesc: String?,
    onMoreClick: () -> Unit,
    endLabel: String,
    endContentDesc: String?,
    onEndClick: () -> Unit,
    keypadSelected: Boolean,
    keypadEnabled: Boolean,
    keypadContentDesc: String?,
    keypadStateDesc: String?,
    onKeypadClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = sidePadding),
        verticalAlignment = Alignment.Top
    ) {
        CallControlCircleButton(
            label = "More",
            glyphKind = CallCircleGlyphKind.MORE,
            buttonSize = buttonSize,
            iconSize = iconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = moreSelected,
            enabled = moreEnabled,
            palette = palette,
            reducedMotion = reducedMotion,
            semanticContentDescription = moreContentDesc,
            stateDesc = moreStateDesc,
            onClick = onMoreClick,
            modifier = Modifier.weight(1f).testTag("call_control_more")
        )
        CallControlCircleButton(
            label = endLabel,
            glyphKind = CallCircleGlyphKind.END_CALL,
            buttonSize = buttonSize,
            iconSize = endIconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = false,
            enabled = true,
            isDestructiveEnd = true,
            palette = palette,
            reducedMotion = reducedMotion,
            semanticContentDescription = endContentDesc,
            onClick = onEndClick,
            modifier = Modifier.weight(1f).testTag("call_control_end")
        )
        CallControlCircleButton(
            label = "Keypad",
            glyphKind = CallCircleGlyphKind.KEYPAD,
            buttonSize = buttonSize,
            iconSize = iconSize,
            iconLabelGap = iconLabelGap,
            labelSizeSp = labelSizeSp,
            selected = keypadSelected,
            enabled = keypadEnabled,
            palette = palette,
            reducedMotion = reducedMotion,
            semanticContentDescription = keypadContentDesc,
            stateDesc = keypadStateDesc,
            onClick = onKeypadClick,
            modifier = Modifier.weight(1f).testTag("call_control_keypad")
        )
    }
}

@Composable
internal fun CallPreviewControlGrid(
    modifier: Modifier = Modifier,
    palette: CallControlPalette = CallControlPalette.Default
) {
    CallPrimaryGridMetricsBox(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 26.dp)
    ) { buttonSize, iconSize, endIconSize, sidePadding, rowSpacing, iconLabelGap, labelSizeSp ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            CallPrimaryRow1(
                sidePadding = sidePadding,
                buttonSize = buttonSize,
                iconSize = iconSize,
                iconLabelGap = iconLabelGap,
                labelSizeSp = labelSizeSp,
                palette = palette,
                reducedMotion = true,
                speakerLabel = "Speaker",
                speakerGlyph = CallCircleGlyphKind.SPEAKER,
                speakerSelected = false,
                speakerEnabled = true,
                speakerStateDesc = null,
                onSpeakerClick = {},
                addCallEnabled = true,
                addCallStateDesc = null,
                onAddCallClick = {},
                muteLabel = "Mute",
                muteGlyph = CallCircleGlyphKind.MIC_OFF,
                muteSelected = false,
                muteEnabled = true,
                muteStateDesc = null,
                onMuteClick = {}
            )
            CallPrimaryRow2(
                sidePadding = sidePadding,
                buttonSize = buttonSize,
                iconSize = iconSize,
                endIconSize = endIconSize,
                iconLabelGap = iconLabelGap,
                labelSizeSp = labelSizeSp,
                palette = palette,
                reducedMotion = true,
                moreSelected = false,
                moreEnabled = true,
                moreContentDesc = null,
                moreStateDesc = null,
                onMoreClick = {},
                endLabel = "End",
                endContentDesc = null,
                onEndClick = {},
                keypadSelected = false,
                keypadEnabled = true,
                keypadContentDesc = null,
                keypadStateDesc = null,
                onKeypadClick = {}
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
private fun ActiveCallControlPanel(
    call: CallSnapshot,
    secondaryCall: CallSnapshot? = null,
    panelMode: CallPanelMode,
    dtmfDigits: String,
    isMuted: Boolean,
    audioRoute: AudioRoute,
    availableAudioRoutes: Set<AudioRoute>,
    availableEndpoints: List<AudioEndpointInfo> = emptyList(),
    bluetoothDeviceName: String?,
    hasMultipleCalls: Boolean,
    canAddCall: Boolean = true,
    usableViewportHeight: Dp = 760.dp,
    isLandscape: Boolean = false,
    pendingOperations: Map<String, PendingOperation> = emptyMap(),
    roundedCorners: Boolean,
    isLightSurface: Boolean = false,
    hasPosterBackdrop: Boolean = false,
    palette: CallControlPalette = CallControlPalette.Default,
    reducedMotion: Boolean,
    hapticEnabled: Boolean,
    onSpeakerClick: () -> Unit,
    onMuteToggle: () -> Unit,
    onHoldToggle: () -> Unit,
    onAddCall: () -> Unit,
    onSwapCalls: () -> Unit,
    onMergeCalls: () -> Unit,
    onManageConference: () -> Unit = {},
    onOpenNote: () -> Unit,
    onToggleKeypad: () -> Unit,
    onToggleExpand: () -> Unit,
    onDtmfPress: (Char) -> Unit,
    onDtmfRelease: (Char) -> Unit,
    onEndCall: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isDisconnecting = call.state == CallState.DISCONNECTING
    val isConnectedOrHeld = call.state == CallState.ACTIVE || call.state == CallState.ON_HOLD
    val isOnHold = call.state == CallState.ON_HOLD
    val isHoldPending = pendingOperations.values.any {
        (it.kind == PendingActionKind.HOLD || it.kind == PendingActionKind.UNHOLD) && it.targetCallId == call.id
    }
    val isMutePending = pendingOperations.values.any { it.kind == PendingActionKind.MUTE }
    val isAudioPending = pendingOperations.values.any { it.kind == PendingActionKind.AUDIO_ROUTE }
    val isDisconnectPending = pendingOperations.values.any {
        it.kind == PendingActionKind.DISCONNECT && it.targetCallId == call.id
    }

    val speakerLabel = when {
        isAudioPending -> "Routing…"
        audioRoute == AudioRoute.BLUETOOTH -> bluetoothDeviceName?.takeIf { it.isNotBlank() } ?: "Bluetooth"
        audioRoute == AudioRoute.HEADSET -> "Headset"
        else -> "Speaker"
    }
    val speakerGlyph = when (audioRoute) {
        AudioRoute.BLUETOOTH -> CallCircleGlyphKind.BLUETOOTH
        AudioRoute.HEADSET -> CallCircleGlyphKind.HEADSET
        else -> CallCircleGlyphKind.SPEAKER
    }
    val speakerSelected = audioRoute != AudioRoute.EARPIECE
    val canSwitchAudio = !isDisconnecting && (availableAudioRoutes.size > 1 || availableEndpoints.size > 1)
    val canToggleMute = !isDisconnecting && (call.capabilities.canMute || isConnectedOrHeld || call.state.isDialingOrConnecting)
    val canToggleHold = !isDisconnecting && isConnectedOrHeld && (isOnHold || call.capabilities.canHold || call.capabilities.canSupportHold)
    val canAddCallAction = !isDisconnecting && isConnectedOrHeld && canAddCall
    val inkPrimary = palette.inkPrimary
    val inkSecondary = palette.inkSecondary
    val endDesc = stringResource(R.string.action_end_call)

    val moreActions = buildList {
        add(
            MoreCallAction(
                label = when {
                    isHoldPending && isOnHold -> "Resuming…"
                    isHoldPending -> "Holding…"
                    isOnHold -> "Resume"
                    else -> "Hold"
                },
                iconRes = if (isOnHold) R.drawable.ic_line_resume else R.drawable.ic_line_hold,
                selected = isOnHold,
                enabled = canToggleHold,
                stateDesc = if (isOnHold) "On hold" else "Active",
                tag = "call_control_hold",
                onClick = onHoldToggle
            )
        )
        add(
            MoreCallAction(
                label = "Note",
                iconRes = R.drawable.ic_line_note,
                selected = false,
                enabled = call.number.isNotBlank() && !isDisconnecting,
                tag = "call_control_note",
                onClick = onOpenNote
            )
        )
        if (hasMultipleCalls && call.capabilities.canSwap) {
            add(
                MoreCallAction(
                    label = "Swap",
                    iconRes = R.drawable.ic_line_call_swap,
                    selected = false,
                    enabled = !isDisconnecting,
                    tag = "call_control_swap",
                    onClick = onSwapCalls
                )
            )
        }
        if (hasMultipleCalls && call.capabilities.canMerge) {
            add(
                MoreCallAction(
                    label = "Merge",
                    iconRes = R.drawable.ic_line_call_merge,
                    selected = false,
                    enabled = !isDisconnecting,
                    tag = "call_control_merge",
                    onClick = onMergeCalls
                )
            )
        }
    }

    CallPrimaryGridMetricsBox(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (hasPosterBackdrop) Modifier.horizonScrimBackdrop(palette.panelBg) else Modifier)
            .navigationBarsPadding()
    ) { buttonSize, iconSize, endIconSize, sidePadding, rowSpacing, iconLabelGap, labelSizeSp ->
        val bottomPad = if (buttonSize < 70.dp) 18.dp else 28.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bottomPad)
        ) {
            // Multi-call / Held / Waiting Switcher + Conference Bar (shown only when >1 call or conference)
            if ((secondaryCall != null || hasMultipleCalls || call.conferenceParticipants.isNotEmpty()) && panelMode != CallPanelMode.KEYPAD) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (secondaryCall != null) {
                        val secStatusColor = when (secondaryCall.state) {
                            CallState.ON_HOLD -> palette.holdAccent
                            CallState.ACTIVE -> ViceColors.AnswerCallGreen
                            else -> LocalAuraPalette.current.accentPeach
                        }
                        val secStatus = when (secondaryCall.state) {
                            CallState.ON_HOLD -> "On hold"
                            CallState.ACTIVE -> "Active"
                            CallState.DIALING, CallState.CONNECTING -> "Calling"
                            else -> secondaryCall.state.name.lowercase().replaceFirstChar { it.uppercase() }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .then(
                                    if (call.capabilities.canSwap && !isDisconnecting) {
                                        Modifier.clickable(role = Role.Button, onClick = onSwapCalls)
                                    } else Modifier
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(secStatusColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$secStatus · ${secondaryCall.displayName.ifBlank { secondaryCall.number }}",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (call.capabilities.canSwap) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Switch",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentPrimary
                                )
                            }
                        }
                    }
                    if (hasMultipleCalls && (call.capabilities.canSwap || call.capabilities.canMerge)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (call.capabilities.canSwap) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clickable(enabled = !isDisconnecting, role = Role.Button, onClick = onSwapCalls),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LineIcon(R.drawable.ic_line_call_swap, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Swap calls", fontFamily = NeutralSansFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = inkPrimary)
                                }
                            }
                            if (call.capabilities.canMerge) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clickable(enabled = !isDisconnecting, role = Role.Button, onClick = onMergeCalls),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LineIcon(R.drawable.ic_line_call_merge, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Merge", fontFamily = NeutralSansFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = inkPrimary)
                                }
                            }
                        }
                    }
                    if (call.conferenceParticipants.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable(enabled = !isDisconnecting, role = Role.Button, onClick = onManageConference)
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LineIcon(R.drawable.ic_line_person, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Manage conference (${call.conferenceParticipants.size})",
                                fontFamily = NeutralSansFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = inkPrimary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(rowSpacing))
            }

            if (panelMode == CallPanelMode.KEYPAD) {
                // In-Call Circular DTMF Keypad anchored cleanly above Row 2 (End stays at identical bounds)
                val dtmfScroll = rememberScrollState()
                LaunchedEffect(dtmfDigits) {
                    if (dtmfDigits.isNotEmpty()) dtmfScroll.scrollTo(dtmfScroll.maxValue)
                }
                val fontScale = density.fontScale
                val dtmfHeaderHeight = maxOf(48.dp, with(density) { 28.sp.toDp() + 12.dp })
                val row2EstimatedHeight = buttonSize + iconLabelGap + with(density) { (labelSizeSp.value + 6f).sp.toDp() } + bottomPad + rowSpacing
                val minIdentityReserve = if (isLandscape) 88.dp else if (usableViewportHeight < 620.dp) 128.dp else 160.dp
                val availableKeypadHeight = (usableViewportHeight - minIdentityReserve - row2EstimatedHeight).coerceAtLeast(180.dp)

                val idealKeySize = (buttonSize * 0.84f).coerceIn(54.dp, 70.dp)
                val idealHeaderGap = 10.dp
                val idealKeyGap = 10.dp
                val idealTotalHeight = dtmfHeaderHeight + idealHeaderGap + idealKeySize * 4 + idealKeyGap * 3

                val compactGap = 6.dp
                val headerGap: Dp
                val keyGap: Dp
                val dtmfKeySize: Dp
                val needsScroll: Boolean
                if (idealTotalHeight <= availableKeypadHeight) {
                    dtmfKeySize = idealKeySize
                    headerGap = idealHeaderGap
                    keyGap = idealKeyGap
                    needsScroll = false
                } else {
                    val maxFittingKey = (availableKeypadHeight - dtmfHeaderHeight - compactGap * 4) / 4f
                    if (maxFittingKey >= 48.dp) {
                        dtmfKeySize = maxFittingKey.coerceAtMost(idealKeySize)
                        headerGap = compactGap
                        keyGap = compactGap
                        needsScroll = false
                    } else {
                        dtmfKeySize = 52.dp
                        headerGap = compactGap
                        keyGap = compactGap
                        needsScroll = true
                    }
                }

                val digitFontSize = when {
                    dtmfKeySize < 54.dp && fontScale > 1.2f -> 19.sp
                    dtmfKeySize < 56.dp || fontScale > 1.35f -> 21.sp
                    else -> 24.sp
                }
                val lettersFontSize = if (dtmfKeySize < 54.dp && fontScale > 1.2f) 8.sp else 9.sp
                val lettersBoxHeight = maxOf(11.dp, with(density) { (lettersFontSize.value + 2f).sp.toDp() })

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (needsScroll) {
                                Modifier
                                    .heightIn(max = availableKeypadHeight)
                                    .verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(dtmfHeaderHeight)
                            .padding(horizontal = sidePadding + 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(dtmfScroll)
                                .testTag("in_call_dtmf_display"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = dtmfDigits.ifBlank { "Keypad" },
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = if (dtmfDigits.isBlank()) NeutralSansFamily else EditorialSerifFamily,
                                    fontSize = if (dtmfDigits.isBlank()) 15.sp else 21.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = AuraPlatformTextStyle
                                ),
                                color = if (dtmfDigits.isBlank()) inkSecondary else inkPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onToggleKeypad)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Hide",
                                fontFamily = NeutralSansFamily,
                                color = palette.accentPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(headerGap))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sidePadding),
                        verticalArrangement = Arrangement.spacedBy(keyGap)
                    ) {
                        DIALPAD_KEYS.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEach { key ->
                                    val desc = if (key.letters.isNotBlank()) "${key.digit}, ${key.letters}" else "${key.digit}"
                                    val dtmfTag = when (key.digit) {
                                        '*' -> "in_call_dtmf_star"
                                        '#' -> "in_call_dtmf_hash"
                                        else -> "in_call_dtmf_${key.digit}"
                                    }
                                    val keyInteraction = remember { MutableInteractionSource() }
                                    val keyPressed by keyInteraction.collectIsPressedAsState()
                                    val defaultKeyBg = if (palette == CallControlPalette.Default) {
                                        LocalAuraPalette.current.secondarySurface.copy(alpha = 0.88f)
                                    } else {
                                        palette.chipBg.copy(alpha = 0.84f)
                                    }
                                    val keyBg by animateColorAsState(
                                        targetValue = if (keyPressed) lerp(defaultKeyBg, inkPrimary, 0.16f) else defaultKeyBg,
                                        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 90),
                                        label = "DtmfCirclePress"
                                    )
                                    val keyScale by animateFloatAsState(
                                        targetValue = if (keyPressed && !reducedMotion) 0.94f else 1f,
                                        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 80),
                                        label = "DtmfCircleScale"
                                    )
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(dtmfKeySize)
                                                .testTag(dtmfTag)
                                                .graphicsLayer {
                                                    scaleX = keyScale
                                                    scaleY = keyScale
                                                }
                                                .clip(CircleShape)
                                                .background(keyBg)
                                                .pointerInput(key.digit, call.id, call.state) {
                                                    detectTapGestures(
                                                        onPress = {
                                                            if (!call.state.isActive) return@detectTapGestures
                                                            if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            val press = androidx.compose.foundation.interaction.PressInteraction.Press(it)
                                                            keyInteraction.tryEmit(press)
                                                            onDtmfPress(key.digit)
                                                            try {
                                                                tryAwaitRelease()
                                                            } finally {
                                                                keyInteraction.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Release(press))
                                                                onDtmfRelease(key.digit)
                                                            }
                                                        }
                                                    )
                                                }
                                                .semantics {
                                                    contentDescription = desc
                                                    role = Role.Button
                                                    onClick {
                                                        if (call.state.isActive) {
                                                            onDtmfPress(key.digit)
                                                            onDtmfRelease(key.digit)
                                                        }
                                                        true
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = key.digit.toString(),
                                                    style = accentStyle(inkPrimary, enabled = inkPrimary == LocalAuraPalette.current.primaryText, base = androidx.compose.ui.text.TextStyle(
                                                        fontFamily = EditorialSerifFamily,
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = digitFontSize,
                                                        lineHeight = (digitFontSize.value + 2f).sp,
                                                        fontFeatureSettings = "tnum",
                                                        platformStyle = AuraPlatformTextStyle
                                                    )),
                                                    maxLines = 1
                                                )
                                                Box(modifier = Modifier.height(lettersBoxHeight), contentAlignment = Alignment.Center) {
                                                    if (key.letters.isNotBlank()) {
                                                        Text(
                                                            text = key.letters,
                                                            fontFamily = NeutralSansFamily,
                                                            fontSize = lettersFontSize,
                                                            lineHeight = (lettersFontSize.value + 2f).sp,
                                                            letterSpacing = 0.8.sp,
                                                            color = inkSecondary,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(rowSpacing))
            } else {
                // Lightweight More Controls Extension (expands smoothly upward above Row 1 without moving primary controls)
                AnimatedVisibility(
                    visible = panelMode == CallPanelMode.EXPANDED,
                    enter = if (reducedMotion) {
                        fadeIn(tween(1))
                    } else {
                        fadeIn(
                            animationSpec = tween(
                                durationMillis = AuraMotion.FADE_IN_MS,
                                delayMillis = 30,
                                easing = AuraMotion.DecelerateEasing
                            )
                        ) + expandVertically(
                            animationSpec = AuraMotion.expandTween(reducedMotion = false),
                            expandFrom = Alignment.Bottom,
                            clip = true
                        )
                    },
                    exit = if (reducedMotion) {
                        fadeOut(tween(1))
                    } else {
                        fadeOut(
                            animationSpec = tween(
                                durationMillis = AuraMotion.FADE_OUT_MS,
                                easing = FastOutSlowInEasing
                            )
                        ) + shrinkVertically(
                            animationSpec = AuraMotion.collapseTween(reducedMotion = false),
                            shrinkTowards = Alignment.Bottom,
                            clip = true
                        )
                    }
                ) {
                    val slideOffsetPx by transition.animateFloat(
                        transitionSpec = {
                            if (reducedMotion) {
                                tween(1)
                            } else if (targetState == EnterExitState.Visible) {
                                tween(AuraMotion.EXPAND_MS, easing = AuraMotion.DecelerateEasing)
                            } else {
                                tween(AuraMotion.COLLAPSE_MS, easing = FastOutSlowInEasing)
                            }
                        },
                        label = "MoreDrawerSlide"
                    ) { target ->
                        if (target == EnterExitState.Visible) 0f else with(density) { 10.dp.toPx() }
                    }
                    val isDrawerInteractive = panelMode == CallPanelMode.EXPANDED
                    val rows = when {
                        moreActions.size <= 3 -> listOf(moreActions)
                        moreActions.size == 4 -> moreActions.chunked(2)
                        else -> moreActions.chunked(3)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (!reducedMotion) {
                                    translationY = slideOffsetPx
                                }
                            }
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = sidePadding)
                        ) {
                            val cellWidth = maxWidth / 3f
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(rowSpacing)
                            ) {
                                rows.forEach { rowItems ->
                                    if (rowItems.size == 3) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            rowItems.forEach { action ->
                                                CallControlCircleButton(
                                                    label = action.label,
                                                    iconRes = action.iconRes,
                                                    buttonSize = buttonSize,
                                                    iconSize = iconSize,
                                                    iconLabelGap = iconLabelGap,
                                                    labelSizeSp = labelSizeSp,
                                                    selected = action.selected,
                                                    enabled = action.enabled && isDrawerInteractive,
                                                    palette = palette,
                                                    reducedMotion = reducedMotion,
                                                    stateDesc = action.stateDesc,
                                                    onClick = action.onClick,
                                                    modifier = Modifier.weight(1f).testTag(action.tag)
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            rowItems.forEach { action ->
                                                CallControlCircleButton(
                                                    label = action.label,
                                                    iconRes = action.iconRes,
                                                    buttonSize = buttonSize,
                                                    iconSize = iconSize,
                                                    iconLabelGap = iconLabelGap,
                                                    labelSizeSp = labelSizeSp,
                                                    selected = action.selected,
                                                    enabled = action.enabled && isDrawerInteractive,
                                                    palette = palette,
                                                    reducedMotion = reducedMotion,
                                                    stateDesc = action.stateDesc,
                                                    onClick = action.onClick,
                                                    modifier = Modifier.width(cellWidth).testTag(action.tag)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(rowSpacing))
                    }
                }

                // Row 1: Speaker — Add call — Mute
                CallPrimaryRow1(
                    sidePadding = sidePadding,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    speakerLabel = speakerLabel,
                    speakerGlyph = speakerGlyph,
                    speakerSelected = speakerSelected,
                    speakerEnabled = canSwitchAudio,
                    speakerStateDesc = audioRoute.displayName,
                    onSpeakerClick = onSpeakerClick,
                    addCallEnabled = canAddCallAction,
                    addCallStateDesc = if (canAddCallAction) "Available" else "Unavailable",
                    onAddCallClick = onAddCall,
                    muteLabel = if (isMutePending) "Updating…" else if (isMuted) "Unmute" else "Mute",
                    muteGlyph = if (isMuted) CallCircleGlyphKind.MIC_OFF else CallCircleGlyphKind.MIC,
                    muteSelected = isMuted,
                    muteEnabled = canToggleMute,
                    muteStateDesc = if (isMuted) "Muted" else "Unmuted",
                    onMuteClick = onMuteToggle
                )
                Spacer(modifier = Modifier.height(rowSpacing))
            }

            // Row 2: More — End — Keypad (permanently anchored in bottom row)
            val expanded = panelMode == CallPanelMode.EXPANDED
            val keypadActive = panelMode == CallPanelMode.KEYPAD
            val keypadEnabled = call.state.isActive
            CallPrimaryRow2(
                sidePadding = sidePadding,
                buttonSize = buttonSize,
                iconSize = iconSize,
                endIconSize = endIconSize,
                iconLabelGap = iconLabelGap,
                labelSizeSp = labelSizeSp,
                palette = palette,
                reducedMotion = reducedMotion,
                moreSelected = expanded,
                moreEnabled = !isDisconnecting,
                moreContentDesc = if (expanded) "Collapse call controls" else "More call controls",
                moreStateDesc = if (expanded) "Expanded" else null,
                onMoreClick = onToggleExpand,
                endLabel = if (isDisconnectPending || isDisconnecting) "Ending…" else "End",
                endContentDesc = endDesc,
                onEndClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEndCall()
                },
                keypadSelected = keypadActive,
                keypadEnabled = keypadEnabled,
                keypadContentDesc = "Keypad",
                keypadStateDesc = if (keypadActive) "Selected" else null,
                onKeypadClick = onToggleKeypad
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
private fun PostCallControlPanel(
    hasNumber: Boolean,
    isContactSaved: Boolean,
    contactResolutionState: ContactResolutionState? = null,
    isLightSurface: Boolean = false,
    hasPosterBackdrop: Boolean = false,
    palette: CallControlPalette = CallControlPalette.Default,
    onCallBack: () -> Unit,
    onMessage: () -> Unit,
    onOpenContact: () -> Unit,
    onOpenNote: () -> Unit,
    onOpenReminder: () -> Unit,
    onClose: () -> Unit,
    onAnyInteraction: () -> Unit = {}
) {
    val reducedMotion = com.aura.phone.core.designsystem.theme.LocalReducedMotion.current
    val effectiveSaved = isContactSaved || contactResolutionState == ContactResolutionState.SAVED_CONTACT
    val contactTileIconRes = when {
        effectiveSaved -> R.drawable.ic_line_person
        contactResolutionState == ContactResolutionState.UNSAVED_NUMBER -> R.drawable.ic_line_person_add
        contactResolutionState == null -> R.drawable.ic_line_person_add
        else -> R.drawable.ic_line_person
    }
    val contactTileLabel = when {
        effectiveSaved -> "Contact"
        contactResolutionState == ContactResolutionState.UNSAVED_NUMBER -> "Add contact"
        contactResolutionState == null -> "Add contact"
        else -> "Contact"
    }
    val contactTileEnabled = when {
        !hasNumber -> false
        effectiveSaved -> true
        contactResolutionState == ContactResolutionState.UNSAVED_NUMBER -> true
        contactResolutionState == null -> true
        else -> false
    }

    CallPrimaryGridMetricsBox(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (hasPosterBackdrop) Modifier.horizonScrimBackdrop(palette.panelBg) else Modifier)
            .navigationBarsPadding()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            onAnyInteraction()
                        }
                    }
                }
            }
    ) { buttonSize, iconSize, _, sidePadding, rowSpacing, iconLabelGap, labelSizeSp ->
        val bottomPad = if (buttonSize < 70.dp) 18.dp else 28.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePadding)
                .padding(bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            // Row 1: Message — Call back — Contact (exact 3-column iOS-inspired post-call layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                CallControlCircleButton(
                    label = "Message",
                    iconRes = R.drawable.ic_line_message,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = hasNumber,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onMessage,
                    modifier = Modifier.weight(1f).testTag("post_call_message")
                )
                CallControlCircleButton(
                    label = "Call back",
                    iconRes = R.drawable.ic_line_call_filled,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = hasNumber,
                    overrideFillColor = ViceColors.AnswerCallGreen,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onCallBack,
                    modifier = Modifier.weight(1f).testTag("post_call_call_back")
                )
                CallControlCircleButton(
                    label = contactTileLabel,
                    iconRes = contactTileIconRes,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = contactTileEnabled,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onOpenContact,
                    modifier = Modifier.weight(1f).testTag("post_call_contact")
                )
            }

            // Row 2: Note — Close — Remind me
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                CallControlCircleButton(
                    label = "Note",
                    iconRes = R.drawable.ic_line_note,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = hasNumber,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onOpenNote,
                    modifier = Modifier.weight(1f).testTag("post_call_note")
                )
                CallControlCircleButton(
                    label = "Close",
                    iconRes = R.drawable.ic_line_close,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = true,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onClose,
                    modifier = Modifier.weight(1f).testTag("post_call_close")
                )
                CallControlCircleButton(
                    label = "Remind me",
                    iconRes = R.drawable.ic_line_reminder,
                    buttonSize = buttonSize,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSizeSp = labelSizeSp,
                    selected = false,
                    enabled = hasNumber,
                    palette = palette,
                    reducedMotion = reducedMotion,
                    onClick = onOpenReminder,
                    modifier = Modifier.weight(1f).testTag("post_call_remind")
                )
            }
        }
    }
}
