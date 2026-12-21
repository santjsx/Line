package com.aura.phone.ui.call

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.designsystem.theme.ThemeMode
import com.aura.phone.core.designsystem.theme.ViceGradients
import com.aura.phone.core.model.CallCapabilities
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterBackground
import com.aura.phone.core.poster.model.PosterTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OledThreeModeIncomingUiTest : ThreeModeIncomingUiTest() {
    override val theme = ThemeMode.OLED_GRADIENT
}

open class ThreeModeIncomingUiTest {
    protected open val theme = ThemeMode.VICE_CITY
    private val prefix get() = if (theme == ThemeMode.OLED_GRADIENT) "oled_" else ""


    @get:Rule
    val compose = createComposeRule()

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun saveScreenshot(name: String) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        compose.waitForIdle()
        val bmp = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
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
    fun modeALockedSlideToAnswerGuardsTapCancelMultiPointerAndTransitionsToModeB() {
        var callId by mutableStateOf("incoming-mode-ab")
        var isLocked by mutableStateOf(true)
        var callState by mutableStateOf(CallState.RINGING_INCOMING)
        var answered by mutableIntStateOf(0)
        var declined by mutableIntStateOf(0)

        compose.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                IncomingCallScreen(
                    call = CallSnapshot(
                        id = callId,
                        number = "+1 (305) 555-0148",
                        displayName = "Lucia Caminos",
                        state = callState,
                        isIncoming = true,
                        simAccount = SimAccount("s1", "SIM 1", 0),
                        capabilities = CallCapabilities(canMute = true)
                    ),
                    isLocked = isLocked,
                    reducedMotion = true,
                    onAnswer = { answered++ },
                    onDecline = { declined++ }
                )
            }
        }

        // Mode A: Locked slide-to-answer + aligned secondary row: Remind me — Decline — Message
        compose.waitForIdle()
        compose.onNodeWithText("Incoming call").assertIsDisplayed()
        compose.onNodeWithText("Lucia Caminos").assertIsDisplayed()
        compose.onNodeWithText("slide to answer").assertIsDisplayed()
        val remindNode = compose.onNodeWithTag("incoming_remind_me_button").assertIsDisplayed()
        val lockedDeclineNode = compose.onNodeWithTag("incoming_locked_decline").assertIsDisplayed()
        val messageNode = compose.onNodeWithTag("incoming_message_button").assertIsDisplayed()
        val track = compose.onNodeWithTag("incoming_slide_to_answer_track").assertIsDisplayed()

        val remindBounds = remindNode.getUnclippedBoundsInRoot()
        val lockedDeclineBounds = lockedDeclineNode.getUnclippedBoundsInRoot()
        val messageBounds = messageNode.getUnclippedBoundsInRoot()
        val bounds = track.getUnclippedBoundsInRoot()
        assertEquals(remindBounds.top.value, lockedDeclineBounds.top.value, 2f)
        assertEquals(lockedDeclineBounds.top.value, messageBounds.top.value, 2f)
        assertTrue(remindBounds.right <= lockedDeclineBounds.left)
        assertTrue(lockedDeclineBounds.right <= messageBounds.left)
        assertTrue((lockedDeclineBounds.bottom - lockedDeclineBounds.top) >= 48.dp)
        assertTrue(lockedDeclineBounds.bottom <= bounds.top)
        saveScreenshot("mode_a_locked_slide")

        // Multi-pointer + incomplete drag must NOT trigger answer
        val widthPx = with(compose.density) { (bounds.right - bounds.left).toPx() }
        track.performTouchInput {
            val start = Offset(centerLeft.x + with(compose.density) { 36.dp.toPx() }, center.y)
            down(0, start)
            down(1, centerRight)
            moveBy(0, Offset(widthPx * 0.40f, 0f), delayMillis = 60)
            up(1)
            up(0)
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, answered) }

        // Mode A -> Mode B unlock transition swaps slider for large circular Decline (left) & Answer (right)
        compose.runOnUiThread { isLocked = false }
        compose.waitForIdle()
        compose.onNodeWithTag("incoming_slide_to_answer_track").assertDoesNotExist()
        val declineBtn = compose.onNodeWithTag("incoming_decline_button").assertIsDisplayed()
        val answerBtn = compose.onNodeWithTag("incoming_answer_button").assertIsDisplayed()
        val declineBounds = declineBtn.getUnclippedBoundsInRoot()
        val answerBounds = answerBtn.getUnclippedBoundsInRoot()
        assertEquals(declineBounds.top.value, answerBounds.top.value, 1f)
        assertTrue(declineBounds.right < answerBounds.left)
        assertTrue((answerBounds.right - answerBounds.left) >= 62.dp)
        saveScreenshot("mode_b_unlocked_fullscreen")

        answerBtn.performClick()
        compose.runOnIdle { assertEquals(1, answered) }

        // New locked call restores slide-to-answer; Decline and deliberate slide-to-answer work
        compose.runOnUiThread {
            callId = "incoming-mode-a2"
            isLocked = true
            callState = CallState.RINGING_INCOMING
        }
        compose.waitForIdle()
        compose.onNodeWithTag("incoming_locked_decline").performClick()
        compose.runOnIdle { assertEquals(1, declined) }

        compose.runOnUiThread { callId = "incoming-mode-a3" }
        compose.waitForIdle()
        val nextTrack = compose.onNodeWithTag("incoming_slide_to_answer_track")
        nextTrack.performTouchInput {
            val start = Offset(centerLeft.x + with(compose.density) { 36.dp.toPx() }, center.y)
            down(start)
            moveBy(Offset(widthPx * 0.88f, 0f), delayMillis = 160)
            up()
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(2, answered) }
    }

    @Test
    fun modeCInAppIncomingBannerSupportsAnswerDeclineExpandAndSwipeDismiss() {
        var answers by mutableIntStateOf(0)
        var declines by mutableIntStateOf(0)
        var expands by mutableIntStateOf(0)
        var dismisses by mutableIntStateOf(0)

        compose.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ViceGradients.twilightCallBackground)
                ) {
                    IncomingCallBanner(
                        call = CallSnapshot(
                            id = "banner-call-1",
                            number = "+1 (305) 555-0192",
                            displayName = "Jason Duval",
                            state = CallState.RINGING_INCOMING,
                            isIncoming = true,
                            simAccount = SimAccount("s2", "SIM 2", 1)
                        ),
                        reducedMotion = true,
                        onAnswer = { answers++ },
                        onDecline = { declines++ },
                        onExpand = { expands++ },
                        onDismiss = { dismisses++ },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Jason Duval").assertIsDisplayed()
        compose.onNodeWithText("Incoming call · SIM 2").assertIsDisplayed()
        val declineBounds = compose.onNodeWithTag("incoming_banner_decline").getUnclippedBoundsInRoot()
        val answerBounds = compose.onNodeWithTag("incoming_banner_answer").getUnclippedBoundsInRoot()
        assertTrue((answerBounds.left - declineBounds.right) >= 12.dp)
        saveScreenshot("mode_c_in_app_banner")

        compose.onNodeWithTag("incoming_banner_expand").performClick()
        compose.onNodeWithTag("incoming_banner_decline").performClick()
        compose.onNodeWithTag("incoming_banner_answer").performClick()
        compose.runOnIdle {
            assertEquals(1, expands)
            assertEquals(1, declines)
            assertEquals(1, answers)
            assertEquals(0, dismisses)
        }

        // Swipe up dismisses banner WITHOUT declining
        val banner = compose.onNodeWithTag("incoming_call_banner")
        banner.performTouchInput {
            down(center)
            moveBy(Offset(0f, -with(compose.density) { 80.dp.toPx() }), delayMillis = 90)
            up()
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, dismisses)
            assertEquals(1, declines)
        }
    }

    @Test
    fun modeALockedPosterAndLargeAccessibilityFontRemainBalancedAndAligned() {
        var declines = 0
        val poster = ContactPoster(
            id = "locked_poster_sunset",
            background = PosterBackground.Gradient(
                topColorHex = "#3A1C3E",
                midColorHex = "#24172C",
                bottomColorHex = "#140D1B"
            ),
            typography = PosterTypography(textColorHex = "#FFF3EB")
        )
        compose.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.4f)) {
                AuraTheme(themeMode = theme, reducedMotion = true) {
                    IncomingCallScreen(
                        call = CallSnapshot(
                            id = "incoming-locked-poster",
                            number = "+1 (305) 555-0148",
                            displayName = "Lucia Caminos",
                            state = CallState.RINGING_INCOMING,
                            isIncoming = true,
                            simAccount = SimAccount("s1", "SIM 1", 0),
                            capabilities = CallCapabilities(canMute = true)
                        ),
                        poster = poster,
                        isLocked = true,
                        reducedMotion = true,
                        onAnswer = {},
                        onDecline = { declines++ }
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("caller_poster_stage").assertIsDisplayed()
        compose.onNodeWithText("Remind me").assertIsDisplayed()
        compose.onNodeWithText("Decline").assertIsDisplayed()
        compose.onNodeWithText("Message").assertIsDisplayed()
        compose.onNodeWithText("slide to answer").assertIsDisplayed()
        saveScreenshot("mode_a_locked_poster")

        compose.onNodeWithTag("incoming_locked_decline").performClick()
        compose.runOnIdle { assertEquals(1, declines) }
    }
}
