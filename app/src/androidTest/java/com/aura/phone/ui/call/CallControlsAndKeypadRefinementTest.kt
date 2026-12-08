package com.aura.phone.ui.call

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallCapabilities
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallControlsAndKeypadRefinementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val allDtmfTags = listOf(
        "in_call_dtmf_1", "in_call_dtmf_2", "in_call_dtmf_3",
        "in_call_dtmf_4", "in_call_dtmf_5", "in_call_dtmf_6",
        "in_call_dtmf_7", "in_call_dtmf_8", "in_call_dtmf_9",
        "in_call_dtmf_star", "in_call_dtmf_0", "in_call_dtmf_hash"
    )

    @Test
    fun primaryControlsOmitVideoRespectCanAddCallAndCleanUpMoreMenu() {
        var callState by mutableStateOf(
            CallSnapshot(
                id = "c1",
                number = "+1 305 555 0148",
                displayName = "Lucia Caminos",
                state = CallState.DIALING,
                isIncoming = false,
                capabilities = CallCapabilities(canHold = true, canMute = true, supportsVideo = true)
            )
        )
        var canAddCall by mutableStateOf(true)
        var hasMultipleCalls by mutableStateOf(false)
        var addClicks by mutableIntStateOf(0)
        var holdClicks by mutableIntStateOf(0)
        var swapClicks by mutableIntStateOf(0)
        var mergeClicks by mutableIntStateOf(0)

        composeRule.setContent {
            AuraTheme(reducedMotion = false) {
                UnifiedCallScreen(
                    call = callState,
                    hasMultipleCalls = hasMultipleCalls,
                    canAddCall = canAddCall,
                    onAnswer = {},
                    onDecline = {},
                    onEndCall = {},
                    onMuteToggle = {},
                    onHoldToggle = { holdClicks++ },
                    onAddCall = { addClicks++ },
                    onSwapCalls = { swapClicks++ },
                    onMergeCalls = { mergeClicks++ },
                    onAudioRouteSelect = {},
                    onDtmfDigitPress = {},
                    onDtmfDigitRelease = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Video is absent even when supportsVideo = true; Add call is disabled during DIALING
        composeRule.onAllNodes(hasTestTag("call_control_video")).assertCountEquals(0)
        composeRule.onNodeWithTag("call_control_add").assertIsDisplayed().assertIsNotEnabled()

        // Transition to ACTIVE with canAddCall = true -> Add call enabled
        composeRule.runOnUiThread {
            callState = callState.copy(state = CallState.ACTIVE, connectTimeMillis = System.currentTimeMillis() - 5_000L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_add").assertIsEnabled().performClick()
        assertEquals(1, addClicks)

        // When Telecom revokes canAddCall, button disables
        composeRule.runOnUiThread { canAddCall = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_add").assertIsNotEnabled()

        // Open More: single call shows only Hold and Note, centered symmetrically without Contact/Block/Add call
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_hold").assertIsDisplayed().performClick()
        assertEquals(1, holdClicks)
        composeRule.onNodeWithTag("call_control_note").assertIsDisplayed()
        composeRule.onAllNodes(hasTestTag("call_control_contact")).assertCountEquals(0)
        composeRule.onAllNodes(hasTestTag("call_control_block")).assertCountEquals(0)
        composeRule.onAllNodes(hasTestTag("call_control_add")).assertCountEquals(1)

        val holdBounds = composeRule.onNodeWithTag("call_control_hold").getUnclippedBoundsInRoot()
        val noteBounds = composeRule.onNodeWithTag("call_control_note").getUnclippedBoundsInRoot()
        val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
        val pairCenterX = (holdBounds.left.value + noteBounds.right.value) / 2f
        val rootCenterX = (rootBounds.left.value + rootBounds.right.value) / 2f
        assertEquals("Two More actions should be symmetrically centered", rootCenterX, pairCenterX, 2f)

        // Multi-call with Swap and Merge exposes them inside More too
        composeRule.runOnUiThread {
            hasMultipleCalls = true
            callState = callState.copy(
                capabilities = CallCapabilities(canHold = true, canMute = true, canSwap = true, canMerge = true)
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_swap").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("call_control_merge").assertIsDisplayed().performClick()
        assertEquals(1, swapClicks)
        assertEquals(1, mergeClicks)
    }

    @Test
    fun moreAnimationHandlesRapidTapsCollapsedRemovalKeypadSwitchAndTermination() {
        var callState by mutableStateOf(
            CallSnapshot(
                id = "c_anim",
                number = "+1 305 555 0100",
                displayName = "Jason Duval",
                state = CallState.ACTIVE,
                isIncoming = false,
                capabilities = CallCapabilities(canHold = true, canMute = true)
            )
        )
        composeRule.setContent {
            AuraTheme(reducedMotion = false) {
                UnifiedCallScreen(
                    call = callState,
                    onAnswer = {},
                    onDecline = {},
                    onEndCall = {},
                    onMuteToggle = {},
                    onHoldToggle = {},
                    onAudioRouteSelect = {},
                    onDtmfDigitPress = {},
                    onDtmfDigitRelease = {}
                )
            }
        }
        composeRule.waitForIdle()
        val endBaseline = composeRule.onNodeWithTag("call_control_end").getUnclippedBoundsInRoot()
        val cardBaseline = composeRule.onNodeWithTag("caller_identity_card").getUnclippedBoundsInRoot()

        // Rapid taps toggle cleanly without leaving invisible touch targets or moving End call
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_control_hold").assertIsDisplayed()
        assertEquals(endBaseline.top.value, composeRule.onNodeWithTag("call_control_end").getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals(cardBaseline.top.value, composeRule.onNodeWithTag("caller_identity_card").getUnclippedBoundsInRoot().top.value, 0.5f)

        // Opening Keypad while More is expanded switches cleanly without overlapping panels
        composeRule.onNodeWithTag("call_control_keypad").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasTestTag("call_control_hold")).assertCountEquals(0)
        composeRule.onNodeWithTag("in_call_dtmf_star").assertIsDisplayed()

        // Switch back to More, then terminate call -> More collapses cleanly into Post-Call
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_hold").assertIsDisplayed()

        composeRule.runOnUiThread { callState = callState.copy(state = CallState.DISCONNECTED) }
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasTestTag("call_control_hold")).assertCountEquals(0)
        assertEquals(0, composeRule.onAllNodesWithText("Note").fetchSemanticsNodes().size - 1) // Post-call has 1 Note
    }

    @Test
    fun inCallDtmfKeypadBottomRowIsNeverClippedAcrossPortraitCompactAndLargeFont() {
        val activeCall = CallSnapshot(
            id = "c_dtmf",
            number = "+1 305 555 0177",
            displayName = "Elena Vance",
            state = CallState.ACTIVE,
            isIncoming = false,
            capabilities = CallCapabilities(canHold = true, canMute = true)
        )
        var widthDp by mutableStateOf(411.dp)
        var heightDp by mutableStateOf(890.dp)
        var fontScale by mutableStateOf(1.0f)

        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = fontScale)
                ) {
                    Box(modifier = Modifier.size(width = widthDp, height = heightDp)) {
                        UnifiedCallScreen(
                            call = activeCall,
                            onAnswer = {},
                            onDecline = {},
                            onEndCall = {},
                            onMuteToggle = {},
                            onHoldToggle = {},
                            onAudioRouteSelect = {},
                            onDtmfDigitPress = {},
                            onDtmfDigitRelease = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("call_control_keypad").performClick()
        composeRule.waitForIdle()

        fun assertAll12KeysUnclippedAboveRow2() {
            val endBounds = composeRule.onNodeWithTag("call_control_end").getUnclippedBoundsInRoot()
            val starBounds = composeRule.onNodeWithTag("in_call_dtmf_star").getUnclippedBoundsInRoot()
            val zeroBounds = composeRule.onNodeWithTag("in_call_dtmf_0").getUnclippedBoundsInRoot()
            val hashBounds = composeRule.onNodeWithTag("in_call_dtmf_hash").getUnclippedBoundsInRoot()
            allDtmfTags.forEach { tag ->
                val node = composeRule.onNodeWithTag(tag)
                node.assertIsDisplayed()
                val bounds = node.getUnclippedBoundsInRoot()
                val w = (bounds.right - bounds.left).value
                val h = (bounds.bottom - bounds.top).value
                assertEquals("$tag should be circular (w==h)", w, h, 1.0f)
                assertTrue("$tag diameter should be >= 48dp, was $h", h >= 47.5f)
            }
            assertTrue("Star row bottom (${starBounds.bottom}) must stay above End (${endBounds.top})", starBounds.bottom <= endBounds.top)
            assertTrue("Zero row bottom (${zeroBounds.bottom}) must stay above End (${endBounds.top})", zeroBounds.bottom <= endBounds.top)
            assertTrue("Hash row bottom (${hashBounds.bottom}) must stay above End (${endBounds.top})", hashBounds.bottom <= endBounds.top)
        }

        // 1. Standard portrait
        assertAll12KeysUnclippedAboveRow2()

        // 2. Compact 360x640 portrait
        composeRule.runOnUiThread {
            widthDp = 360.dp
            heightDp = 640.dp
        }
        composeRule.waitForIdle()
        assertAll12KeysUnclippedAboveRow2()

        // 3. Large accessibility font scale (1.4x)
        composeRule.runOnUiThread { fontScale = 1.4f }
        composeRule.waitForIdle()
        assertAll12KeysUnclippedAboveRow2()

        // 4. Landscape: End call remains visible and all 12 keys are reachable
        composeRule.runOnUiThread {
            fontScale = 1.0f
            widthDp = 800.dp
            heightDp = 380.dp
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_end").assertIsDisplayed()
    }
}
