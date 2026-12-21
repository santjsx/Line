package com.aura.phone.ui.call

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.core.contacts.ContactResolutionState
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.designsystem.theme.ThemeMode
import com.aura.phone.core.model.AudioEndpointInfo
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallCapabilities
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.model.ConferenceParticipant
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterBackground
import com.aura.phone.core.poster.model.PosterTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OledCallerUiRedesignTest : CallerUiRedesignTest() {
    override val theme = ThemeMode.OLED_GRADIENT
}

open class CallerUiRedesignTest {
    protected open val theme = ThemeMode.VICE_CITY
    private val prefix get() = InstrumentationRegistry.getArguments().getString("capturePrefix", "") +
        if (theme == ThemeMode.VICE_CITY) "" else "oled_"


    @get:Rule
    val composeRule = createComposeRule()

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun saveScreenshot(name: String) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        composeRule.waitForIdle()
        val bmp = try {
            composeRule.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        } catch (_: Throwable) {
            Thread.sleep(300)
            composeRule.waitForIdle()
            composeRule.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${prefix}$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/aura_redesign")
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun captureAndVerifyAllCallerStates() {
        var callState by mutableStateOf(
            CallSnapshot(
                id = "call-1",
                number = "+1 (305) 555-0148",
                displayName = "Lucia Caminos",
                state = CallState.DIALING,
                isIncoming = false,
                simAccount = SimAccount("s1", "SIM 1", 0),
                capabilities = CallCapabilities(canHold = true, canMute = true)
            )
        )
        var isContactSaved by mutableStateOf(true)
        var contactResolutionState by mutableStateOf(ContactResolutionState.SAVED_CONTACT)
        var dtmfPressedCount by mutableIntStateOf(0)
        var contactClicks by mutableIntStateOf(0)
        var messageClicks by mutableIntStateOf(0)
        var callBackClicks by mutableIntStateOf(0)
        var endClicks by mutableIntStateOf(0)
        var closeClicks by mutableIntStateOf(0)

        composeRule.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                UnifiedCallScreen(
                    call = callState,
                    isMuted = false,
                    audioRoute = AudioRoute.EARPIECE,
                    isContactSaved = isContactSaved,
                    contactResolutionState = contactResolutionState,
                    frozenDurationSeconds = if (callState.state == CallState.DISCONNECTED) 102L else null,
                    onAnswer = {},
                    onDecline = {},
                    onEndCall = { endClicks++ },
                    onMuteToggle = {},
                    onHoldToggle = {},
                    onAudioRouteSelect = {},
                    onAddCall = {},
                    onDtmfDigitPress = { dtmfPressedCount++ },
                    onDtmfDigitRelease = {},
                    onCallBack = { callBackClicks++ },
                    onMessage = { messageClicks++ },
                    onOpenContact = { contactClicks++ },
                    onClosePostCall = { closeClicks++ }
                )
            }
        }

        // 1. Outgoing / Dialing (exact 2x3 circular control grid: Speaker - Add call - Mute / More - End - Keypad)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Calling…").assertIsDisplayed()
        composeRule.onNodeWithText("Lucia Caminos").assertIsDisplayed()
        composeRule.onNodeWithText("SIM 1").assertIsDisplayed()
        composeRule.onNodeWithTag("call_control_speaker").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("call_control_video")).assertCountEquals(0)
        composeRule.onNodeWithTag("call_control_add").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("call_control_mute").assertIsDisplayed()
        composeRule.onNodeWithTag("call_control_more").assertIsDisplayed()
        composeRule.onNodeWithTag("call_control_end").assertIsDisplayed()
        composeRule.onNodeWithTag("call_control_keypad").assertIsDisplayed()
        saveScreenshot("caller_01_dialing")

        // 2. Active ongoing call (status replaced with elapsed timer, exact 2x3 circular geometry)
        composeRule.runOnUiThread {
            callState = callState.copy(
                state = CallState.ACTIVE,
                connectTimeMillis = System.currentTimeMillis() - 102_000L
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("01:", substring = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("On call").fetchSemanticsNodes().size)
        val speakerBounds = composeRule.onNodeWithTag("call_control_speaker").getUnclippedBoundsInRoot()
        val addBounds = composeRule.onNodeWithTag("call_control_add").assertIsEnabled().getUnclippedBoundsInRoot()
        val muteBounds = composeRule.onNodeWithTag("call_control_mute").getUnclippedBoundsInRoot()
        val moreBounds = composeRule.onNodeWithTag("call_control_more").getUnclippedBoundsInRoot()
        val endBounds = composeRule.onNodeWithTag("call_control_end").getUnclippedBoundsInRoot()
        val keypadBounds = composeRule.onNodeWithTag("call_control_keypad").getUnclippedBoundsInRoot()
        assertEquals(speakerBounds.top.value, addBounds.top.value, 1f)
        assertEquals(addBounds.top.value, muteBounds.top.value, 1f)
        assertEquals(moreBounds.top.value, endBounds.top.value, 1f)
        assertEquals(endBounds.top.value, keypadBounds.top.value, 1f)
        assertTrue(moreBounds.right <= endBounds.left && endBounds.right <= keypadBounds.left)
        assertTrue(speakerBounds.bottom < moreBounds.top)
        val activeHeaderBounds = composeRule.onNodeWithTag("caller_identity_card").getUnclippedBoundsInRoot()
        saveScreenshot("caller_02_active")

        // 3. Expanded controls ("More") preserves Hold and Note cleanly without Contact, Block, or duplicate Add call
        composeRule.onNodeWithContentDescription("More call controls").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hold").assertIsDisplayed()
        composeRule.onNodeWithText("Note").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("call_control_add")).assertCountEquals(1)
        assertEquals(0, composeRule.onAllNodesWithText("Contact").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Block").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Video").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Record").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Live Translation", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Hold Assist", substring = true).fetchSemanticsNodes().size)
        saveScreenshot("caller_03_expanded")

        // 4. Open DTMF Keypad while End stays anchored
        composeRule.onNodeWithContentDescription("Collapse call controls").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Keypad").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("in_call_dtmf_4").performClick()
        composeRule.onNodeWithTag("in_call_dtmf_2").performClick()
        composeRule.onNodeWithTag("in_call_dtmf_hash").performClick()
        assertTrue("Expected DTMF callbacks", dtmfPressedCount >= 3)
        saveScreenshot("caller_04_keypad")

        composeRule.onNodeWithContentDescription("Keypad").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("End").performClick()
        assertEquals(1, endClicks)

        // 5. Post-call minimal 3x2 circular summary
        composeRule.runOnUiThread {
            callState = callState.copy(state = CallState.DISCONNECTED)
        }
        composeRule.waitForIdle()
        val postCallHeaderBounds = composeRule.onNodeWithTag("caller_identity_card").getUnclippedBoundsInRoot()
        assertEquals(activeHeaderBounds.top.value, postCallHeaderBounds.top.value, 0.5f)
        assertEquals(activeHeaderBounds.bottom.value, postCallHeaderBounds.bottom.value, 0.5f)
        composeRule.onNodeWithText("Call ended").assertIsDisplayed()
        composeRule.onNodeWithText("01:42").assertIsDisplayed()
        composeRule.onNodeWithText("Call back").assertIsDisplayed()
        composeRule.onNodeWithText("Message").assertIsDisplayed()
        composeRule.onNodeWithText("Contact").assertIsDisplayed()
        composeRule.onNodeWithText("Note").assertIsDisplayed()
        composeRule.onNodeWithText("Remind me").assertIsDisplayed()
        composeRule.onNodeWithText("Close").assertIsDisplayed()
        val pcMsg = composeRule.onNodeWithTag("post_call_message").getUnclippedBoundsInRoot()
        val pcCallBack = composeRule.onNodeWithTag("post_call_call_back").getUnclippedBoundsInRoot()
        val pcContact = composeRule.onNodeWithTag("post_call_contact").getUnclippedBoundsInRoot()
        val pcNote = composeRule.onNodeWithTag("post_call_note").getUnclippedBoundsInRoot()
        val pcClose = composeRule.onNodeWithTag("post_call_close").getUnclippedBoundsInRoot()
        val pcRemind = composeRule.onNodeWithTag("post_call_remind").getUnclippedBoundsInRoot()
        assertEquals(pcMsg.top.value, pcCallBack.top.value, 1f)
        assertEquals(pcCallBack.top.value, pcContact.top.value, 1f)
        assertEquals(pcNote.top.value, pcClose.top.value, 1f)
        assertEquals(pcClose.top.value, pcRemind.top.value, 1f)
        assertTrue(pcMsg.right <= pcCallBack.left && pcCallBack.right <= pcContact.left)
        assertTrue(pcNote.right <= pcClose.left && pcClose.right <= pcRemind.left)
        assertTrue(pcMsg.bottom < pcNote.top)
        saveScreenshot("caller_05_post_call")

        composeRule.onNodeWithText("Call back").performClick()
        composeRule.onNodeWithText("Message").performClick()
        composeRule.onNodeWithText("Contact").performClick()
        assertEquals(1, callBackClicks)
        assertEquals(1, messageClicks)
        assertEquals(1, contactClicks)

        composeRule.runOnUiThread {
            isContactSaved = false
            contactResolutionState = ContactResolutionState.UNSAVED_NUMBER
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add contact").assertIsDisplayed().assertIsEnabled()

        composeRule.onNodeWithText("Close").performClick()
        assertEquals(1, closeClicks)
    }

    @Test
    fun multiCallConferenceAudioRouteAndQuickReplyHonorHorizonDesign() {
        var isIncomingWaiting by mutableStateOf(false)
        var swapClicks by mutableIntStateOf(0)
        var mergeClicks by mutableIntStateOf(0)
        var selectedEndpointId by mutableStateOf("bt-1")

        val primaryActive = CallSnapshot(
            id = "call-main",
            number = "+1 305 555 0101",
            displayName = "Jason Duval",
            state = CallState.ACTIVE,
            isIncoming = false,
            simAccount = SimAccount("s1", "SIM 1", 0),
            connectTimeMillis = 0L,
            capabilities = CallCapabilities(canHold = true, canMute = true, canSwap = true, canMerge = true),
            conferenceParticipants = listOf(
                ConferenceParticipant("p1", "Jason Duval", "+1 305 555 0101", canSeparate = true, canDisconnect = true),
                ConferenceParticipant("p2", "Cal Hampton", "+1 305 555 0172", canSeparate = true, canDisconnect = true)
            )
        )
        val heldSecondary = CallSnapshot(
            id = "call-held",
            number = "+1 305 555 0188",
            displayName = "Boobie Ike",
            state = CallState.ON_HOLD,
            isIncoming = false
        )
        val waitingIncoming = CallSnapshot(
            id = "call-wait",
            number = "+1 305 555 0166",
            displayName = "Dre'Quan Priest",
            state = CallState.RINGING_INCOMING,
            isIncoming = true,
            simAccount = SimAccount("s1", "SIM 1", 0)
        )
        val endpoints = listOf(
            AudioEndpointInfo("ep-1", "Phone earpiece", AudioRoute.EARPIECE, isActive = false),
            AudioEndpointInfo("sp-1", "Speaker", AudioRoute.SPEAKER, isActive = false),
            AudioEndpointInfo("bt-1", "Sony WH-1000XM5", AudioRoute.BLUETOOTH, isActive = true)
        )

        composeRule.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                UnifiedCallScreen(
                    call = if (isIncomingWaiting) waitingIncoming else primaryActive,
                    secondaryCall = heldSecondary,
                    hasMultipleCalls = true,
                    audioRoute = AudioRoute.BLUETOOTH,
                    availableAudioRoutes = setOf(AudioRoute.EARPIECE, AudioRoute.SPEAKER, AudioRoute.BLUETOOTH),
                    availableEndpoints = endpoints,
                    activeEndpointId = selectedEndpointId,
                    bluetoothDeviceName = "Sony WH-1000XM5",
                    hasVoicemailConfigured = true,
                    startIncomingRevealed = true,
                    onAnswer = {},
                    onDecline = {},
                    onEndCall = {},
                    onMuteToggle = {},
                    onHoldToggle = {},
                    onSwapCalls = { swapClicks++ },
                    onMergeCalls = { mergeClicks++ },
                    onAudioRouteSelect = {},
                    onSelectAudioEndpoint = { selectedEndpointId = it.id },
                    onDtmfDigitPress = {},
                    onDtmfDigitRelease = {}
                )
            }
        }

        // 1. Multi-call held + conference Horizon controls
        composeRule.waitForIdle()
        composeRule.onNodeWithText("On hold · Boobie Ike").assertIsDisplayed()
        // The callbacks only count taps. Capture the resting controls before platform ripples start.
        saveScreenshot("caller_07_multicall_conference")
        composeRule.onNodeWithText("Swap calls").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Merge").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Manage conference (2)").assertIsDisplayed()
        assertEquals(1, swapClicks)
        assertEquals(1, mergeClicks)

        // 2. Open Audio Route / Bluetooth selector sheet
        composeRule.onNodeWithTag("call_control_speaker").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Audio route").assertIsDisplayed()
        composeRule.onNodeWithText("Phone earpiece").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sony WH-1000XM5").assertCountEquals(2)
        composeRule.onNodeWithText("Speaker").performClick()
        assertEquals("sp-1", selectedEndpointId)

        // 3. Call waiting / incoming screen with Message
        composeRule.runOnUiThread { isIncomingWaiting = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Incoming call").assertIsDisplayed()
        composeRule.onNodeWithText("Send to Voicemail").assertIsDisplayed()
        saveScreenshot("caller_08_incoming_waiting")
        composeRule.onNodeWithText("Message").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Write a custom message").assertIsDisplayed()
        composeRule.onNodeWithText("Send").assertIsDisplayed()
    }

    @Test
    fun compactViewportLargeFontLongNameAndDisabledControlsStayLegibleAndInteractive() {
        val compactCall = CallSnapshot(
            id = "call-compact",
            number = "+1 305 555 0199",
            displayName = "Alexandria-Montgomery-Whitaker",
            state = CallState.ACTIVE,
            isIncoming = false,
            simAccount = SimAccount("s2", "SIM 2", 1),
            connectTimeMillis = System.currentTimeMillis() - 45_000L,
            capabilities = CallCapabilities(canHold = false, canMute = false)
        )
        val gradientPoster = ContactPoster(
            id = "poster_compact_sunset",
            background = PosterBackground.Gradient(
                topColorHex = "#3A1C3E",
                midColorHex = "#24172C",
                bottomColorHex = "#140D1B"
            ),
            typography = PosterTypography(textColorHex = "#FFF3EB")
        )

        composeRule.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.35f)
                ) {
                    Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                        UnifiedCallScreen(
                            call = compactCall,
                            isMuted = false,
                            audioRoute = AudioRoute.SPEAKER,
                            poster = gradientPoster,
                            onAnswer = {},
                            onDecline = {},
                            onEndCall = {},
                            onMuteToggle = {},
                            onHoldToggle = {},
                            onAudioRouteSelect = {},
                            onAddCall = {},
                            onDtmfDigitPress = {},
                            onDtmfDigitRelease = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_speaker").assertIsDisplayed().assertIsEnabled()
        composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("call_control_video")).assertCountEquals(0)
        composeRule.onNodeWithTag("call_control_add").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("call_control_mute").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("call_control_more").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("call_control_end").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("call_control_keypad").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("End").assertIsDisplayed()
        saveScreenshot("caller_06_compact_poster")
        composeRule.onNodeWithTag("call_control_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_control_hold").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("call_control_note").assertIsDisplayed().assertIsEnabled()
    }
}
