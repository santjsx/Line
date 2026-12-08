package com.aura.phone.ui.keypad

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class DialpadNumberFieldTest {

    @Test
    fun digitInsertRespectsCursorSelectionLeadingPlusAndMaxLength() {
        var value = TextFieldValue("12345", selection = TextRange(2))
        value = applyDialpadDigitInsert(value, "9")
        assertEquals("129345", value.text)
        assertEquals(TextRange(3), value.selection)

        // Replace selected range
        value = value.copy(selection = TextRange(1, 4)) // "293"
        value = applyDialpadDigitInsert(value, "8")
        assertEquals("1845", value.text)
        assertEquals(TextRange(2), value.selection)

        // Reject '+' mid-number
        value = applyDialpadDigitInsert(value, "+")
        assertEquals("1845", value.text)

        // Allow '+' at index 0 when empty
        var emptyValue = TextFieldValue("")
        emptyValue = applyDialpadDigitInsert(emptyValue, "+")
        assertEquals("+", emptyValue.text)
        assertEquals(TextRange(1), emptyValue.selection)

        // Inserting digit when cursor is at 0 before leading '+' places digit after '+'
        emptyValue = emptyValue.copy(selection = TextRange(0))
        emptyValue = applyDialpadDigitInsert(emptyValue, "1")
        assertEquals("+1", emptyValue.text)
        assertEquals(TextRange(2), emptyValue.selection)

        // Enforce MAX_KEYPAD_LENGTH
        val maxValue = TextFieldValue("1".repeat(MAX_KEYPAD_LENGTH), selection = TextRange(MAX_KEYPAD_LENGTH))
        val afterMax = applyDialpadDigitInsert(maxValue, "9")
        assertEquals(MAX_KEYPAD_LENGTH, afterMax.text.length)
    }

    @Test
    fun backspaceRemovesSelectedRangeOrPrecedingChar() {
        var value = TextFieldValue("123456", selection = TextRange(2, 5)) // "345"
        value = applyDialpadBackspace(value)
        assertEquals("126", value.text)
        assertEquals(TextRange(2), value.selection)

        value = applyDialpadBackspace(value)
        assertEquals("16", value.text)
        assertEquals(TextRange(1), value.selection)

        value = applyDialpadBackspace(value)
        assertEquals("6", value.text)
        assertEquals(TextRange(0), value.selection)

        // At index 0, backspace is a safe no-op
        value = applyDialpadBackspace(value)
        assertEquals("6", value.text)
        assertEquals(TextRange(0), value.selection)
    }

    @Test
    fun inputValidationAcceptsFormattedPasteAndRejectsUnsupportedContent() {
        var invalidCount = 0
        val onInvalid: () -> Unit = { invalidCount++ }

        var current = TextFieldValue("")
        current = validateDialpadTextChange(current, TextFieldValue("(202) 555-0142"), onInvalid)
        assertEquals("2025550142", current.text)
        assertEquals(0, invalidCount)

        // Invalid prose paste preserves existing number
        current = validateDialpadTextChange(current, TextFieldValue("Please call 911"), onInvalid)
        assertEquals("2025550142", current.text)
        assertEquals(1, invalidCount)

        // Invalid multi-target paste preserves existing number
        current = validateDialpadTextChange(current, TextFieldValue("911, 112"), onInvalid)
        assertEquals("2025550142", current.text)
        assertEquals(2, invalidCount)

        // Invalid mid-number '+' paste preserves existing number
        current = validateDialpadTextChange(current, TextFieldValue("2025550142+44"), onInvalid)
        assertEquals("2025550142", current.text)
        assertEquals(3, invalidCount)

        // Select-all replacement with valid international number succeeds
        current = validateDialpadTextChange(current, TextFieldValue("+44 20 7946 0123"), onInvalid)
        assertEquals("+442079460123", current.text)
        assertEquals(3, invalidCount)
    }

    @Test
    fun visualTransformationPreservesUssdVerbatimAndMapsAlignedOffsets() {
        val ussd = PhoneNumberVisualTransformation("US").filter(AnnotatedString("*#06#"))
        assertEquals("*#06#", ussd.text.text)
        assertEquals(2, ussd.offsetMapping.originalToTransformed(2))
        assertEquals(2, ussd.offsetMapping.transformedToOriginal(2))
    }
}
