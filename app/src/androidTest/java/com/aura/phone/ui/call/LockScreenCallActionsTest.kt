package com.aura.phone.ui.call

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.R
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallCapabilities
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.ui.postcall.PostCallSummaryScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LockScreenCallActionsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun activeKeypadKeepsEndCallAnchoredAndDeliversDigits() {
        val events = mutableListOf<String>()
        compose.setContent {
            ActiveCallScreen(
                CallSnapshot("active", "5550101", "Morgan", CallState.ACTIVE, false),
                isMuted = false,
                audioRoute = AudioRoute.EARPIECE,
                onMuteToggle = {},
                onHoldToggle = {},
                onAudioRouteToggle = {},
                onEndCall = { events += "end" },
                onDtmfDigitPress = { events += "press $it" },
                onDtmfDigitRelease = { events += "release $it" }
            )
        }
        val endLabel = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.action_end_call)
        val end = compose.onNodeWithContentDescription(endLabel)
        val initial = end.getUnclippedBoundsInRoot()
        compose.onNodeWithContentDescription("Keypad").performClick()
        assertEquals(initial, end.getUnclippedBoundsInRoot())
        compose.onNodeWithContentDescription("5, JKL").performClick()
        end.performClick()
        compose.runOnIdle { assertEquals(listOf("press 5", "release 5", "end"), events) }
    }

    @Test fun expandedControlsShowFourColumnGridAndAnchorEndCall() {
        compose.setContent {
            ActiveCallScreen(
                CallSnapshot(
                    "active2",
                    "5550101",
                    "Morgan",
                    CallState.ACTIVE,
                    false,
                    capabilities = CallCapabilities(canHold = true, canMute = true, supportsVideo = false)
                ),
                isMuted = false,
                audioRoute = AudioRoute.EARPIECE,
                onMuteToggle = {},
                onHoldToggle = {},
                onAudioRouteToggle = {},
                onEndCall = {},
                onDtmfDigitPress = {},
                onDtmfDigitRelease = {}
            )
        }
        val endLabel = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.action_end_call)
        val end = compose.onNodeWithContentDescription(endLabel)
        val before = end.getUnclippedBoundsInRoot()
        compose.onNodeWithText("Video").assertDoesNotExist()
        compose.onNodeWithText("Add call").assertIsDisplayed()
        compose.onNodeWithContentDescription("More call controls").performClick()
        compose.onNodeWithText("Hold").assertIsDisplayed()
        compose.onNodeWithText("Note").assertIsDisplayed()
        compose.onNodeWithText("Contact").assertDoesNotExist()
        compose.onNodeWithText("Block").assertDoesNotExist()
        compose.onNodeWithText("Record").assertDoesNotExist()
        compose.onNodeWithText("privileged Android system audio permissions", substring = true).assertDoesNotExist()
        assertEquals(before, end.getUnclippedBoundsInRoot())
    }

    @Test fun postCallDisplaysFrozenDurationAndThreeColumnActions() {
        compose.setContent {
            PostCallSummaryScreen(
                call = CallSnapshot("ended", "+15550101", "Morgan", CallState.DISCONNECTED, false),
                frozenDurationSeconds = 75L,
                isContactSaved = true,
                onRedial = {},
                onDismiss = {}
            )
        }
        compose.onNodeWithText("Call ended").assertIsDisplayed()
        compose.onNodeWithText("01:15").assertIsDisplayed()
        compose.onNodeWithText("Call back").assertIsDisplayed()
        compose.onNodeWithText("Message").assertIsDisplayed()
        compose.onNodeWithText("Contact").assertIsDisplayed()
        compose.onNodeWithText("Note").assertIsDisplayed()
        compose.onNodeWithText("Remind me").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test fun lockedIncomingCallHoldRevealsAlignedTargetsAndLiftHides() {
        var answered = 0
        var declined = 0
        compose.setContent {
            IncomingCallScreen(
                call = CallSnapshot("test", "5550101", "AURA Test", CallState.RINGING_INCOMING, true),
                isLocked = true,
                hasVoicemailConfigured = true,
                onAnswer = { answered++ },
                onDecline = { declined++ }
            )
        }
        val track = compose.onNodeWithTag("incoming_slide_to_answer_track")
        val handle = compose.onNodeWithTag("incoming_slide_handle")
        track.assertIsDisplayed()
        handle.assertIsDisplayed()
        compose.onNodeWithText("slide to answer").assertIsDisplayed()
        compose.onNodeWithText("Remind me").assertIsDisplayed()
        compose.onNodeWithText("Message").assertIsDisplayed()

        // Quick tap on slide handle must NEVER trigger answer
        handle.performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, answered); assertEquals(0, declined) }

        // Incomplete horizontal drag (< 82% threshold) & release returns cleanly without answering
        val trackBounds = track.getUnclippedBoundsInRoot()
        val widthPx = with(compose.density) { (trackBounds.right - trackBounds.left).toPx() }
        track.performTouchInput {
            val start = Offset(centerLeft.x + with(compose.density) { 36.dp.toPx() }, center.y)
            down(start)
            moveBy(Offset(widthPx * 0.35f, 0f), delayMillis = 80)
            up()
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, answered); assertEquals(0, declined) }

        // Accessible lock-screen Decline pill works cleanly
        compose.onNodeWithTag("incoming_locked_decline").performClick()
        compose.runOnIdle { assertEquals(0, answered); assertEquals(1, declined) }

        // Full deliberate horizontal slide across the track dispatches Answer once
        track.performTouchInput {
            val start = Offset(centerLeft.x + with(compose.density) { 36.dp.toPx() }, center.y)
            down(start)
            moveBy(Offset(widthPx * 0.85f, 0f), delayMillis = 160)
            up()
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, answered); assertEquals(1, declined) }
    }
}
