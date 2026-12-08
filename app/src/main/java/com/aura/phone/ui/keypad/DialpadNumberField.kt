package com.aura.phone.ui.keypad

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.aura.phone.R
import com.aura.phone.core.telecom.PhoneNumberSanitizer
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private const val SINGLE_DIAL_CHARS = "0123456789+*#,;"

/**
 * Inserts dial characters at the active cursor or replaces the selected range while respecting
 * [MAX_KEYPAD_LENGTH] and leading-plus phone number invariants.
 */
internal fun applyDialpadDigitInsert(value: TextFieldValue, chars: String): TextFieldValue {
    if (chars.isEmpty()) return value
    val text = value.text
    var start = value.selection.min.coerceIn(0, text.length)
    var end = value.selection.max.coerceIn(0, text.length)

    if (chars == "+") {
        if (start > 0 || (end == 0 && text.isNotEmpty() && text[0] == '+')) return value
    } else if (start == 0 && end == 0 && text.isNotEmpty() && text[0] == '+') {
        start = 1
        end = 1
    }

    val available = MAX_KEYPAD_LENGTH - (text.length - (end - start))
    if (available <= 0) return value
    val toInsert = chars.take(available)
    val nextText = buildString(text.length + toInsert.length) {
        append(text, 0, start)
        append(toInsert)
        append(text, end, text.length)
    }
    return TextFieldValue(
        text = nextText,
        selection = TextRange(start + toInsert.length)
    )
}

/**
 * Deletes the selected range, or the character immediately preceding the cursor when collapsed.
 */
internal fun applyDialpadBackspace(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val sel = value.selection
    val min = sel.min.coerceIn(0, text.length)
    val max = sel.max.coerceIn(0, text.length)
    return if (min != max) {
        TextFieldValue(
            text = text.removeRange(min, max),
            selection = TextRange(min)
        )
    } else if (min > 0) {
        TextFieldValue(
            text = text.removeRange(min - 1, min),
            selection = TextRange(min - 1)
        )
    } else {
        value
    }
}

/**
 * Clears the authoritative dial string.
 */
internal fun applyDialpadClear(): TextFieldValue = TextFieldValue("", TextRange.Zero)

/**
 * Replaces the entire dial string and places the cursor at the end.
 */
internal fun applyDialpadWholeReplace(target: String): TextFieldValue {
    val bounded = target.take(MAX_KEYPAD_LENGTH)
    return TextFieldValue(bounded, TextRange(bounded.length))
}

/**
 * Validates edits originating from native paste, cut, selection changes, or physical keyboard input
 * against [parsePastedDialString] and dial-string invariants.
 */
internal fun validateDialpadTextChange(
    previous: TextFieldValue,
    incoming: TextFieldValue,
    onInvalidInput: () -> Unit
): TextFieldValue {
    val prevText = previous.text
    val nextText = incoming.text
    if (prevText == nextText) {
        return incoming
    }

    var prefix = 0
    val minLen = minOf(prevText.length, nextText.length)
    while (prefix < minLen && prevText[prefix] == nextText[prefix]) {
        prefix++
    }
    var suffix = 0
    while (suffix < (minLen - prefix) &&
        prevText[prevText.length - 1 - suffix] == nextText[nextText.length - 1 - suffix]
    ) {
        suffix++
    }
    val inserted = nextText.substring(prefix, nextText.length - suffix)
    if (inserted.isEmpty()) {
        // Cut / Backspace / Delete
        return incoming
    }

    if (inserted.length == 1 && inserted[0] in SINGLE_DIAL_CHARS) {
        val ch = inserted[0]
        if ((ch == '+' && prefix > 0) ||
            (prefix == 0 && nextText.length > 1 && nextText[1] == '+') ||
            nextText.length > MAX_KEYPAD_LENGTH
        ) {
            return previous
        }
        return incoming
    }

    val parsed = parsePastedDialString(inserted)
    if (parsed == null) {
        onInvalidInput()
        return previous
    }
    if ('+' in parsed && prefix > 0) {
        onInvalidInput()
        return previous
    }
    val remainingSuffix = nextText.substring(nextText.length - suffix)
    if (remainingSuffix.startsWith('+') && prefix == 0) {
        onInvalidInput()
        return previous
    }
    val combined = nextText.substring(0, prefix) + parsed + remainingSuffix
    if (combined.length > MAX_KEYPAD_LENGTH) {
        onInvalidInput()
        return previous
    }
    return TextFieldValue(
        text = combined,
        selection = TextRange(prefix + parsed.length)
    )
}

/**
 * Visual phone-number formatter with exact 1-to-1 [OffsetMapping] so selection handles, cursor
 * positioning, and raw digit copy/cut work seamlessly across formatted punctuation.
 */
internal class PhoneNumberVisualTransformation(
    private val countryIso: String
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val formatted = PhoneNumberSanitizer.formatDisplayNumber(raw, countryIso)
        if (formatted == raw || formatted.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val origToTrans = IntArray(raw.length + 1)
        val transToOrig = IntArray(formatted.length + 1)
        var rawIdx = 0
        var fmtIdx = 0

        while (fmtIdx < formatted.length) {
            val fCh = formatted[fmtIdx]
            if (rawIdx < raw.length && fCh == raw[rawIdx]) {
                origToTrans[rawIdx] = fmtIdx
                transToOrig[fmtIdx] = rawIdx
                rawIdx++
            } else {
                transToOrig[fmtIdx] = rawIdx
            }
            fmtIdx++
        }
        if (rawIdx != raw.length) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        origToTrans[raw.length] = formatted.length
        transToOrig[formatted.length] = raw.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, raw.length)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, formatted.length)]
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

/**
 * Shared editable phone-number input field for normal dialler surfaces.
 *
 * - Borderless, transparent presentation matching Line's editorial number display.
 * - Suppresses the Android software keyboard via [InterceptPlatformTextInput] while remaining
 *   fully editable, focusable, and compatible with native selection handles, Cut/Copy/Paste/Select All,
 *   empty-field long-press Paste, and physical keyboards.
 * - Routes native clipboard paste through [parsePastedClipboard] / [parsePastedDialString].
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DialpadNumberField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    textStyle: TextStyle,
    selectionAccentColor: Color,
    modifier: Modifier = Modifier,
    onInvalidPaste: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val parentClipboard = LocalClipboardManager.current
    val textToolbar = LocalTextToolbar.current
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var emptyPasteToolbarShown by remember { mutableStateOf(false) }
    var fieldBoundsInWindow by remember { mutableStateOf<Rect?>(null) }

    val countryIso = remember {
        runCatching { Locale.getDefault().country.ifBlank { "US" } }.getOrDefault("US")
    }
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val defaultInvalidFeedback: () -> Unit = {
        Toast.makeText(context, R.string.keypad_paste_invalid, Toast.LENGTH_SHORT).show()
    }
    val currentInvalidPaste by rememberUpdatedState(onInvalidPaste ?: defaultInvalidFeedback)

    val validatedClipboard = remember(parentClipboard, context) {
        object : androidx.compose.ui.platform.ClipboardManager {
            override fun hasText(): Boolean = parentClipboard.hasText()

            override fun getText(): AnnotatedString? {
                val systemClipboard = try {
                    context.getSystemService(ClipboardManager::class.java)
                } catch (_: RuntimeException) {
                    null
                }
                val primaryClip = try {
                    systemClipboard?.primaryClip
                } catch (_: RuntimeException) {
                    null
                }
                val validated = if (primaryClip != null) {
                    parsePastedClipboard(primaryClip)
                } else {
                    parentClipboard.getText()?.text?.let(::parsePastedDialString)
                }
                if (validated == null) {
                    currentInvalidPaste()
                    return null
                }
                return AnnotatedString(validated)
            }

            override fun setText(annotatedString: AnnotatedString) {
                parentClipboard.setText(annotatedString)
            }

            override fun getClip(): ClipEntry? = parentClipboard.getClip()

            override fun setClip(clipEntry: ClipEntry?) {
                parentClipboard.setClip(clipEntry)
            }
        }
    }

    val noSoftKeyboardInterceptor = remember {
        PlatformTextInputInterceptor { _, _ ->
            awaitCancellation()
        }
    }

    val visualTransformation = remember(countryIso) {
        PhoneNumberVisualTransformation(countryIso)
    }
    val selectionColors = remember(selectionAccentColor) {
        TextSelectionColors(
            handleColor = selectionAccentColor,
            backgroundColor = selectionAccentColor.copy(alpha = 0.28f)
        )
    }

    LaunchedEffect(value.text, isFocused) {
        if (emptyPasteToolbarShown && (value.text.isNotEmpty() || !isFocused)) {
            emptyPasteToolbarShown = false
            if (textToolbar.status == TextToolbarStatus.Shown) {
                textToolbar.hide()
            }
        }
    }

    CompositionLocalProvider(
        LocalClipboardManager provides validatedClipboard,
        LocalTextSelectionColors provides selectionColors
    ) {
        InterceptPlatformTextInput(interceptor = noSoftKeyboardInterceptor) {
            BasicTextField(
                value = value,
                onValueChange = { incoming ->
                    val validated = validateDialpadTextChange(
                        previous = currentValue,
                        incoming = incoming,
                        onInvalidInput = { currentInvalidPaste() }
                    )
                    currentOnValueChange(validated)
                },
                modifier = modifier
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
                    .onGloballyPositioned { fieldBoundsInWindow = it.boundsInWindow() }
                    .pointerInput(value.text.isEmpty(), validatedClipboard) {
                        if (value.text.isNotEmpty()) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var dragged = false
                            val timedOut = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        dragged = true
                                        break
                                    }
                                }
                                false
                            }
                            if (timedOut == null && !dragged && currentValue.text.isEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                focusRequester.requestFocus()
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                }
                                if (currentValue.text.isEmpty() && validatedClipboard.hasText()) {
                                    val anchor = fieldBoundsInWindow?.let { b ->
                                        val cx = (b.left + b.right) / 2f
                                        Rect(cx - 1f, b.top, cx + 1f, b.bottom)
                                    } ?: Rect(0f, 0f, 1f, 1f)
                                    emptyPasteToolbarShown = true
                                    textToolbar.showMenu(
                                        rect = anchor,
                                        onPasteRequested = {
                                            emptyPasteToolbarShown = false
                                            val pasted = validatedClipboard.getText()?.text
                                            if (pasted != null) {
                                                currentOnValueChange(applyDialpadWholeReplace(pasted))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    .semantics {
                        contentDescription = if (value.text.isEmpty()) {
                            "Phone number input, empty"
                        } else {
                            "Phone number input, ${value.text}"
                        }
                    },
                enabled = true,
                readOnly = false,
                textStyle = textStyle,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.None,
                    autoCorrectEnabled = false
                ),
                singleLine = true,
                visualTransformation = visualTransformation,
                cursorBrush = SolidColor(selectionAccentColor),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        innerTextField()
                    }
                }
            )
        }
    }
}

/**
 * Helper to read and validate clipboard via [readPastedDialStringFromClipboard] cleanly from UI buttons.
 */
internal fun pasteValidatedNumber(
    context: Context,
    onSuccess: (TextFieldValue) -> Unit,
    onInvalid: () -> Unit
) {
    val target = readPastedDialStringFromClipboard(context)
    if (target == null) {
        onInvalid()
    } else {
        onSuccess(applyDialpadWholeReplace(target))
    }
}
