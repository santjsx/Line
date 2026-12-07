package com.aura.phone.core.telecom

import android.content.Context
import android.content.Intent
import android.telecom.Call
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallSessionState
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.settings.AppSettings
import com.aura.phone.core.settings.SettingsRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IncomingPresentationPolicyTest {

    private fun fakeSettingsRepo(): SettingsRepository {
        val flow = MutableStateFlow(AppSettings())
        return mockk(relaxed = true) {
            every { settings } returns flow.asStateFlow()
        }
    }

    private class PolicyFakeSurface(
        private val allowFsi: Boolean = true,
        private val allowNotif: Boolean = true
    ) : PresentationSurfaceAdapter {
        var isPopupVisible = false
        var popupUsesFsi = false
        var popupShowCount = 0
        var popupDismissCount = 0
        var fullScreenLaunchCount = 0
        var simulatedFullScreenVisible = false

        override fun canShowIncomingNotifications(): Boolean = allowNotif
        override fun canUseFullScreenIntent(): Boolean = allowFsi

        override fun showIncomingPopup(call: CallSnapshot, generation: Long, useFullScreenIntent: Boolean): Boolean {
            if (!allowNotif) return false
            isPopupVisible = true
            popupUsesFsi = useFullScreenIntent
            popupShowCount++
            return true
        }

        override fun dismissIncomingPopup(expectedCallId: String?, reason: String): Boolean {
            isPopupVisible = false
            popupDismissCount++
            return true
        }

        override fun launchFullScreenCall(callId: String, generation: Long, intentAction: String?): Boolean {
            fullScreenLaunchCount++
            return true
        }

        override fun minimizeFullScreenCall(callId: String, generation: Long): Boolean = true
        override fun syncOngoingService(session: CallSessionState, hasOngoingCall: Boolean) = Unit
        override fun stopAllCallNotifications(reason: String) {
            isPopupVisible = false
        }
    }

    @Suppress("DEPRECATION")
    private fun mockRingingCall(number: String = "+13055550101"): Call {
        val details = mockk<Call.Details>(relaxed = true) {
            every { handle } returns mockk(relaxed = true) {
                every { schemeSpecificPart } returns number
            }
            every { callerDisplayName } returns "Test Caller"
            every { callCapabilities } returns Call.Details.CAPABILITY_HOLD
            every { callProperties } returns 0
            every { connectTimeMillis } returns 0L
            every { creationTimeMillis } returns 5_000L
        }
        return mockk(relaxed = true) {
            every { state } returns Call.STATE_RINGING
            every { getDetails() } returns details
        }
    }

    @Test
    fun usageEventsClassifierDetectsHomeOtherDialerSystemUiAndStale() {
        val now = 1_000_000L
        val launchers = setOf("com.google.android.apps.nexuslauncher")
        val selfPkg = "com.aura.phone"

        assertEquals(
            ForegroundAppContext.HOME_LAUNCHER,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.whatsapp", 1, now - 20_000L),
                    UsageActivitySample("com.whatsapp", 2, now - 10_000L),
                    UsageActivitySample("com.google.android.apps.nexuslauncher", 1, now - 5_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )

        assertEquals(
            ForegroundAppContext.OTHER_APP,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.google.android.apps.nexuslauncher", 2, now - 4_000L),
                    UsageActivitySample("com.android.chrome", 1, now - 2_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )

        assertEquals(
            ForegroundAppContext.DIALER_APP,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.aura.phone", 1, now - 1_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )

        // SystemUI shade / recents -> fail-safe UNKNOWN
        assertEquals(
            ForegroundAppContext.UNKNOWN,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.android.systemui", 1, now - 1_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )

        // Stale event (> 5 min) -> UNKNOWN
        assertEquals(
            ForegroundAppContext.UNKNOWN,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.google.android.apps.nexuslauncher", 1, now - 400_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )

        // Paused latest package with no subsequent resume -> UNKNOWN
        assertEquals(
            ForegroundAppContext.UNKNOWN,
            classifyUsageEvents(
                samples = sequenceOf(
                    UsageActivitySample("com.google.android.apps.nexuslauncher", 1, now - 5_000L),
                    UsageActivitySample("com.google.android.apps.nexuslauncher", 2, now - 1_000L)
                ),
                selfPackageName = selfPkg,
                homeLauncherPackages = launchers,
                nowMillis = now
            )
        )
    }

    @Test
    fun policyMapsLockedUnlockedHomeForegroundAppAndUncertainFallbackDeterministically() {
        val locked = classifyIncomingPresentation(
            isDeviceLocked = true,
            isScreenInteractive = false,
            isDialerInForeground = true,
            canUseFullScreenIntent = true,
            detectedForegroundContext = ForegroundAppContext.OTHER_APP
        )
        assertEquals(IncomingPresentationDecision.LOCKED_FULLSCREEN, locked.decision)
        assertEquals(IncomingBannerTarget.NONE, locked.bannerTarget)
        assertTrue(locked.useFullScreenIntent)

        val lockedNoFsi = classifyIncomingPresentation(
            isDeviceLocked = true,
            isScreenInteractive = true,
            isDialerInForeground = false,
            canUseFullScreenIntent = false
        )
        assertEquals(IncomingPresentationDecision.SAFE_NOTIFICATION_FALLBACK, lockedNoFsi.decision)
        assertEquals(IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER, lockedNoFsi.bannerTarget)
        assertFalse(lockedNoFsi.useFullScreenIntent)

        val unlockedHome = classifyIncomingPresentation(
            isDeviceLocked = false,
            isScreenInteractive = true,
            isDialerInForeground = false,
            canUseFullScreenIntent = true,
            detectedForegroundContext = ForegroundAppContext.HOME_LAUNCHER
        )
        assertEquals(IncomingPresentationDecision.UNLOCKED_HOME_FULLSCREEN, unlockedHome.decision)
        assertEquals(IncomingBannerTarget.NONE, unlockedHome.bannerTarget)
        assertTrue(unlockedHome.useFullScreenIntent)

        val unlockedHomeNoFsi = classifyIncomingPresentation(
            isDeviceLocked = false,
            isScreenInteractive = true,
            isDialerInForeground = false,
            canUseFullScreenIntent = false,
            detectedForegroundContext = ForegroundAppContext.HOME_LAUNCHER
        )
        assertEquals(IncomingPresentationDecision.SAFE_NOTIFICATION_FALLBACK, unlockedHomeNoFsi.decision)
        assertEquals(IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER, unlockedHomeNoFsi.bannerTarget)
        assertFalse(unlockedHomeNoFsi.useFullScreenIntent)

        val unlockedOtherApp = classifyIncomingPresentation(
            isDeviceLocked = false,
            isScreenInteractive = true,
            isDialerInForeground = false,
            canUseFullScreenIntent = true,
            detectedForegroundContext = ForegroundAppContext.OTHER_APP
        )
        assertEquals(IncomingPresentationDecision.FOREGROUND_BANNER, unlockedOtherApp.decision)
        assertEquals(IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER, unlockedOtherApp.bannerTarget)
        assertFalse(unlockedOtherApp.useFullScreenIntent)

        val unlockedDialerApp = classifyIncomingPresentation(
            isDeviceLocked = false,
            isScreenInteractive = true,
            isDialerInForeground = true,
            canUseFullScreenIntent = true,
            detectedForegroundContext = ForegroundAppContext.DIALER_APP
        )
        assertEquals(IncomingPresentationDecision.FOREGROUND_BANNER, unlockedDialerApp.decision)
        assertEquals(IncomingBannerTarget.APP_COMPOSE_BANNER, unlockedDialerApp.bannerTarget)
        assertFalse(unlockedDialerApp.useFullScreenIntent)

        val unlockedUnknown = classifyIncomingPresentation(
            isDeviceLocked = false,
            isScreenInteractive = true,
            isDialerInForeground = false,
            canUseFullScreenIntent = true,
            detectedForegroundContext = ForegroundAppContext.UNKNOWN
        )
        assertEquals(IncomingPresentationDecision.SAFE_NOTIFICATION_FALLBACK, unlockedUnknown.decision)
        assertEquals(IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER, unlockedUnknown.bannerTarget)
        assertFalse(unlockedUnknown.useFullScreenIntent)
    }

    @Test
    fun dialerOpenShowsInAppBannerOnlyAndSwipeDismissHandsOffToNotification() = runTest {
        val registry = CallRegistry()
        val surface = PolicyFakeSurface()
        val coord = CallPresentationCoordinator(
            callRegistry = registry,
            surface = surface,
            settingsRepository = fakeSettingsRepo(),
            diagnostics = CallingDiagnostics(true),
            scope = backgroundScope,
            foregroundContextDetector = ForegroundContextDetector { ForegroundAppContext.DIALER_APP }
        )

        coord.onDeviceStateChanged(isLocked = false, isScreenInteractive = true)
        coord.onDialerForegroundChanged(true)

        val call = mockRingingCall()
        val callId = registry.registerCall(call)
        coord.onCallAdded(callId)

        assertEquals(CallPresentationMode.INCOMING_POPUP, coord.state.value.mode)
        assertEquals(IncomingBannerTarget.APP_COMPOSE_BANNER, coord.state.value.bannerTarget)
        assertTrue(coord.state.value.isInAppBannerVisible)
        assertEquals(0, surface.popupShowCount)
        assertEquals(0, surface.fullScreenLaunchCount)
        assertFalse(coord.state.value.hasSimultaneousPresentationViolation)

        // Swiping up to dismiss in-app banner keeps ringing alive and falls back to system notification
        assertTrue(coord.dismissIncomingPopupByUser(callId))
        assertEquals(IncomingBannerTarget.SYSTEM_NOTIFICATION_BANNER, coord.state.value.bannerTarget)
        assertTrue(surface.isPopupVisible)
        assertEquals(1, surface.popupShowCount)
        assertFalse(surface.popupUsesFsi)
    }

    @Test
    fun answeringUnlockedBannerOrNotificationStaysMinimizedWhileLockedAnswerOpensFullscreen() = runTest {
        // Unlocked popup answer keeps foreground app intact (ACTIVE_MINIMIZED)
        run {
            val registry = CallRegistry()
            val surface = PolicyFakeSurface()
            val coord = CallPresentationCoordinator(
                callRegistry = registry,
                surface = surface,
                settingsRepository = fakeSettingsRepo(),
                scope = backgroundScope,
                foregroundContextDetector = ForegroundContextDetector { ForegroundAppContext.OTHER_APP }
            )
            val controller = mockk<TelecomController>(relaxed = true) {
                every { sessionState } answers { registry.sessionState }
                every { answerCall(any()) } returns true
            }
            val dispatcher = CallActionDispatcher(null, registry, controller, scope = backgroundScope, presentationCoordinator = coord)

            coord.onDeviceStateChanged(isLocked = false, isScreenInteractive = true)
            val call = mockRingingCall()
            val id = registry.registerCall(call)
            coord.onCallAdded(id)
            assertEquals(CallPresentationMode.INCOMING_POPUP, coord.state.value.mode)

            assertTrue(dispatcher.dispatch(CallAction.AnswerCall(id)) is CallActionResult.Dispatched)
            @Suppress("DEPRECATION")
            every { call.state } returns Call.STATE_ACTIVE
            registry.updateCallState()
            advanceUntilIdle()

            assertFalse(surface.isPopupVisible)
            assertEquals(CallPresentationMode.ACTIVE_MINIMIZED, coord.state.value.mode)
            assertEquals(0, surface.fullScreenLaunchCount)

            // User taps ongoing notification or banner -> explicitly expands to full-screen active call UI
            assertTrue(coord.requestExpandMinimizedCall(id))
            assertEquals(1, surface.fullScreenLaunchCount)
            assertEquals(CallPresentationMode.ACTIVE_FULLSCREEN, coord.state.value.mode)
        }

        // Locked notification answer always opens ACTIVE_FULLSCREEN
        run {
            val registry = CallRegistry()
            val surface = PolicyFakeSurface(allowFsi = true)
            val coord = CallPresentationCoordinator(
                callRegistry = registry,
                surface = surface,
                settingsRepository = fakeSettingsRepo(),
                scope = backgroundScope
            )
            coord.onDeviceStateChanged(isLocked = true, isScreenInteractive = true)
            val call = mockRingingCall()
            val id = registry.registerCall(call)
            coord.onCallAdded(id)
            assertEquals(CallPresentationMode.INCOMING_FULLSCREEN, coord.state.value.mode)
            assertEquals(1, surface.fullScreenLaunchCount)

            coord.onAnswerRequested(id, "NOTIFICATION")
            @Suppress("DEPRECATION")
            every { call.state } returns Call.STATE_ACTIVE
            registry.updateCallState()
            advanceUntilIdle()

            assertEquals(CallPresentationMode.ACTIVE_FULLSCREEN, coord.state.value.mode)
        }
    }

    @Test
    fun unlockedHomeLaunchesFullscreenModeBAndNoPopup() = runTest {
        val registry = CallRegistry()
        val surface = PolicyFakeSurface(allowFsi = true)
        val coord = CallPresentationCoordinator(
            callRegistry = registry,
            surface = surface,
            settingsRepository = fakeSettingsRepo(),
            scope = backgroundScope,
            foregroundContextDetector = ForegroundContextDetector { ForegroundAppContext.HOME_LAUNCHER }
        )

        coord.onDeviceStateChanged(isLocked = false, isScreenInteractive = true)
        val call = mockRingingCall()
        val id = registry.registerCall(call)
        coord.onCallAdded(id)

        assertEquals(CallPresentationMode.INCOMING_FULLSCREEN, coord.state.value.mode)
        assertEquals(IncomingPresentationDecision.UNLOCKED_HOME_FULLSCREEN, coord.state.value.presentationDecision)
        assertEquals(IncomingBannerTarget.NONE, coord.state.value.bannerTarget)
        assertEquals(1, surface.fullScreenLaunchCount)
        assertFalse(surface.isPopupVisible)
    }
}
