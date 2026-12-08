package com.aura.phone.ui.keypad

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.search.T9SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DialpadClipboardEditingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dialpadBottomSheetSupportsEmptyPasteSelectionCopyCutAndRejectsInvalidInput() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val clipboard = ctx.getSystemService(ClipboardManager::class.java)
        var dialedNumber by mutableStateOf("")
        var placeCallCount = 0
        var imeBottomPx = 0
        val engine = T9SearchEngine().apply {
            updateIndex(
                listOf(
                    ContactItem(
                        id = 1L,
                        lookupKey = "alice",
                        displayName = "Alice Bennett",
                        phones = listOf(ContactPhone("2025550142", "2025550142"))
                    )
                )
            )
        }

        composeRule.setContent {
            val density = LocalDensity.current
            imeBottomPx = WindowInsets.ime.getBottom(density)
            AuraTheme(reducedMotion = true) {
                DialpadBottomSheetOverlay(
                    visible = true,
                    dialedNumber = dialedNumber,
                    onDialedNumberChange = { dialedNumber = it },
                    simAccounts = listOf(SimAccount("s1", "SIM 1", 0)),
                    t9SearchEngine = engine,
                    dialpadTonesEnabled = false,
                    hapticEnabled = false,
                    onPlaceCall = { _, _ -> placeCallCount++ },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        val fieldNode = composeRule.onNodeWithTag("dialpad_number_display")
        fieldNode.assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)

        // 1. Long-press empty field when clipboard has a valid phone number -> no soft IME opens, native Paste works
        composeRule.runOnIdle {
            clipboard.setPrimaryClip(ClipData.newPlainText("num", "(202) 555-0142"))
        }
        fieldNode.performTouchInput { longClick(center) }
        composeRule.waitForIdle()
        assertEquals(0, imeBottomPx)

        fieldNode.performSemanticsAction(SemanticsActions.PasteText) { it() }
        composeRule.waitForIdle()
        assertEquals("2025550142", dialedNumber)
        assertEquals(0, placeCallCount)

        // 2. Partial selection -> Copy copies selected digits without mutating dial string
        // In formatted "(202) 555-0142", visual range (6, 9) corresponds directly to "555"
        fieldNode.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(6, 9, false)
        }
        composeRule.waitForIdle()
        fieldNode.performSemanticsAction(SemanticsActions.CopyText) { it() }
        composeRule.waitForIdle()
        assertEquals("2025550142", dialedNumber)
        assertEquals("555", clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        // 3. Re-select "555" and tap custom keypad digit 9 -> replaces active selection
        fieldNode.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(6, 9, false)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialpad_key_9").performClick()
        composeRule.waitForIdle()
        assertEquals("20290142", dialedNumber)

        // Cursor insertion at index 3 (raw coordinates)
        fieldNode.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(3, 3, true)
        }
        composeRule.onNodeWithTag("dialpad_key_8").performClick()
        composeRule.waitForIdle()
        assertEquals("202890142", dialedNumber)

        // Cut removes selected range and puts it in clipboard ("202890142" has 9 digits -> unformatted, so (3, 5) is "89")
        fieldNode.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(3, 5, true)
        }
        fieldNode.performSemanticsAction(SemanticsActions.CutText) { it() }
        composeRule.waitForIdle()
        assertEquals("2020142", dialedNumber)
        assertEquals("89", clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        // 4. Invalid clipboard paste via native PasteText is rejected and preserves previous valid input
        composeRule.runOnIdle {
            clipboard.setPrimaryClip(ClipData.newPlainText("bad", "Please call 911"))
        }
        fieldNode.performSemanticsAction(SemanticsActions.PasteText) { it() }
        composeRule.waitForIdle()
        assertEquals("2020142", dialedNumber)

        composeRule.runOnIdle {
            clipboard.setPrimaryClip(ClipData.newPlainText("multi", "911, 112"))
        }
        fieldNode.performSemanticsAction(SemanticsActions.PasteText) { it() }
        composeRule.waitForIdle()
        assertEquals("2020142", dialedNumber)

        // 5. Select all + Paste replaces entire number and updates T9 suggestions without opening IME
        composeRule.runOnIdle {
            clipboard.setPrimaryClip(ClipData.newPlainText("alice", "202-555-0142"))
        }
        fieldNode.performSemanticsAction(SemanticsActions.SetSelection) { setSelection ->
            setSelection(0, dialedNumber.length, true)
        }
        fieldNode.performSemanticsAction(SemanticsActions.PasteText) { it() }
        composeRule.waitForIdle()
        assertEquals("2025550142", dialedNumber)
        composeRule.waitUntil(3_000) {
            composeRule.onAllNodes(hasText("Alice Bennett")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, imeBottomPx)
        assertEquals(0, placeCallCount)
    }

    @Test
    fun fullScreenKeypadTabSupportsEditableNumberFieldAndSafeInputValidation() {
        var latestNumber = ""
        var calls = 0
        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                KeypadScreen(
                    initialNumber = "",
                    simAccounts = listOf(SimAccount("s1", "SIM 1", 0)),
                    dialpadTonesEnabled = false,
                    hapticEnabled = false,
                    onPlaceCall = { _, _ -> calls++ },
                    onNumberChange = { latestNumber = it }
                )
            }
        }

        composeRule.waitForIdle()
        val field = composeRule.onNodeWithTag("keypad_number_display")
        field.assertIsDisplayed()
        field.performTextInput("+44 20 7946 0123")
        composeRule.waitForIdle()
        assertEquals("+442079460123", latestNumber)

        // Reject invalid multi-number replacement while keeping +442079460123
        field.performTextReplacement("911, 112")
        composeRule.waitForIdle()
        assertEquals("+442079460123", latestNumber)
        assertTrue(calls == 0)
    }

    @Test
    fun captureVisualVerificationOfSelectionAndNativeClipboardToolbar() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val clipboard = ctx.getSystemService(ClipboardManager::class.java)
        var dialedNumber by mutableStateOf("")

        composeRule.setContent {
            AuraTheme(reducedMotion = true) {
                DialpadBottomSheetOverlay(
                    visible = true,
                    dialedNumber = dialedNumber,
                    onDialedNumberChange = { dialedNumber = it },
                    simAccounts = listOf(SimAccount("s1", "SIM 1", 0)),
                    t9SearchEngine = T9SearchEngine(),
                    dialpadTonesEnabled = false,
                    hapticEnabled = false,
                    onPlaceCall = { _, _ -> },
                    onDismiss = {}
                )
            }
        }

        fun saveScreen(name: String) {
            composeRule.waitForIdle()
            Thread.sleep(350)
            val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/aura_redesign")
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }

        // 1. Long-press empty field -> native Paste contextual action without software keyboard
        composeRule.runOnIdle {
            clipboard.setPrimaryClip(ClipData.newPlainText("num", "(305) 555-0148"))
        }
        composeRule.waitForIdle()
        val fieldNode = composeRule.onNodeWithTag("dialpad_number_display")
        fieldNode.performTouchInput { longClick(center) }
        saveScreen("verify_05_empty_paste_toolbar")

        // 2. Populated number + long-press selection -> selection handles + Copy/Cut/Paste/Select all toolbar
        composeRule.runOnIdle { dialedNumber = "3055550148" }
        composeRule.waitForIdle()
        fieldNode.performTouchInput { longClick(center) }
        saveScreen("verify_04_selected_number_toolbar")
    }
}
