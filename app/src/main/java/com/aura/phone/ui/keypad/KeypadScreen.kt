@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.aura.phone.ui.keypad

import com.aura.phone.core.designsystem.theme.accentStyle
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import com.aura.phone.core.telecom.PhoneNumberSanitizer
import com.aura.phone.core.telecom.SpecialCodeDispatcher
import com.aura.phone.core.telecom.SpecialCodeType
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.DIALPAD_KEYS
import com.aura.phone.core.designsystem.components.KeypadKey
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.SimOrCarrierIcon
import com.aura.phone.core.designsystem.theme.AuraPlatformTextStyle
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.LocalReducedMotion
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.vicePageBackground
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.model.T9MatchResult
import com.aura.phone.core.model.T9MatchType
import com.aura.phone.core.search.T9SearchEngine
import com.aura.phone.core.settings.SpeedDialSlot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Full-tab Keypad Screen matching R15 proportions with Vice City surfaces, T9 search,
 * dual-SIM switcher, speed dial, voicemail (long-press 1), secret code detection, and safe paste.
 */
@Composable
fun KeypadScreen(
    modifier: Modifier = Modifier,
    initialNumber: String = "",
    simAccounts: List<SimAccount>,
    t9SearchEngine: T9SearchEngine? = null,
    onPlaceCall: (number: String, simAccount: SimAccount?) -> Unit,
    defaultSimId: String? = null,
    speedDialSlots: Map<Char, SpeedDialSlot> = emptyMap(),
    dialpadTonesEnabled: Boolean = true,
    hapticEnabled: Boolean = true,
    hideDialpadLetters: Boolean = false,
    onSecretCodeDetected: ((String) -> Unit)? = null,
    onAddContact: ((String) -> Unit)? = null,
    onNumberChange: ((String) -> Unit)? = null
) {
    val palette = LocalAuraPalette.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sanitizedInitial = remember(initialNumber) { sanitizeDialedInput(initialNumber) }
    var dialValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(applyDialpadWholeReplace(sanitizedInitial))
    }
    var lastSyncedInitial by rememberSaveable { mutableStateOf(sanitizedInitial) }
    LaunchedEffect(sanitizedInitial) {
        if (sanitizedInitial != lastSyncedInitial) {
            lastSyncedInitial = sanitizedInitial
            if (dialValue.text != sanitizedInitial) {
                dialValue = applyDialpadWholeReplace(sanitizedInitial)
            }
        }
    }
    fun updateDialValue(next: TextFieldValue) {
        val textChanged = next.text != dialValue.text
        dialValue = next
        if (textChanged) {
            onNumberChange?.invoke(next.text)
        }
    }
    val dialedNumber = dialValue.text
    var pastedSecretCode by rememberSaveable { mutableStateOf<String?>(null) }
    val initialSimIdx = remember(simAccounts, defaultSimId) {
        when {
            simAccounts.size <= 1 -> 0
            defaultSimId == null -> 0
            else -> simAccounts.indexOfFirst { it.id == defaultSimId }.coerceAtLeast(0)
        }
    }
    var selectedSimIndex by remember(simAccounts, defaultSimId) { mutableIntStateOf(initialSimIdx) }
    var t9Matches by remember { mutableStateOf<List<T9MatchResult>>(emptyList()) }
    var latestSearchSeq by remember { mutableIntStateOf(0) }

    val selectedSim = simAccounts.getOrNull(selectedSimIndex) ?: simAccounts.firstOrNull()

    val audioManager = remember {
        runCatching { context.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 65) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGenerator?.release() } }
    }

    fun playTone(digit: Char) {
        if (!dialpadTonesEnabled || toneGenerator == null) return
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer == AudioManager.RINGER_MODE_SILENT || ringer == AudioManager.RINGER_MODE_VIBRATE) return
        val tone = when (digit) {
            '0' -> ToneGenerator.TONE_DTMF_0
            '1' -> ToneGenerator.TONE_DTMF_1
            '2' -> ToneGenerator.TONE_DTMF_2
            '3' -> ToneGenerator.TONE_DTMF_3
            '4' -> ToneGenerator.TONE_DTMF_4
            '5' -> ToneGenerator.TONE_DTMF_5
            '6' -> ToneGenerator.TONE_DTMF_6
            '7' -> ToneGenerator.TONE_DTMF_7
            '8' -> ToneGenerator.TONE_DTMF_8
            '9' -> ToneGenerator.TONE_DTMF_9
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        runCatching { toneGenerator.startTone(tone, 90) }
    }

    BackHandler(enabled = dialedNumber.isNotBlank()) {
        updateDialValue(applyDialpadClear())
    }

    LaunchedEffect(dialedNumber) {
        if (dialedNumber == pastedSecretCode) return@LaunchedEffect
        pastedSecretCode = null
        if (dialedNumber.isNotEmpty() && SpecialCodeDispatcher.classify(dialedNumber) == SpecialCodeType.SECRET_CODE) {
            onSecretCodeDetected?.invoke(dialedNumber)
        }
    }

    LaunchedEffect(dialedNumber, t9SearchEngine) {
        val seq = ++latestSearchSeq
        if (t9SearchEngine == null || dialedNumber.isBlank()) {
            t9Matches = emptyList()
            return@LaunchedEffect
        }
        try {
            val results = withContext(Dispatchers.Default) {
                t9SearchEngine.search(dialedNumber)
            }
            if (isActive && seq == latestSearchSeq) {
                t9Matches = results
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (isActive && seq == latestSearchSeq) {
                t9Matches = emptyList()
            }
        }
    }

    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .fillMaxSize()
            .vicePageBackground()
            .statusBarsPadding()
    ) {
        val compact = maxHeight < 680.dp
        val keySize = if (compact) 68.dp else 76.dp
        val rowGap = if (compact) 8.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = navBottomPad + 84.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper Area: T9 Suggestions, SIM Capsule, Number Display, Paste / Add Contact
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (simAccounts.size > 1) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.primarySurface)
                            .border(0.5.dp, palette.subtleOutline, CircleShape)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        simAccounts.forEachIndexed { index, account ->
                            val isSelected = index == selectedSimIndex
                            val label = account.label.ifBlank { "SIM ${index + 1}" }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) palette.selectedNav else Color.Transparent)
                                    .clickable {
                                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedSimIndex = index
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SimOrCarrierIcon(
                                    account = account,
                                    height = 15.dp,
                                    fallbackTint = if (isSelected) palette.characterPink else palette.secondaryText
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    style = accentStyle(if (isSelected) palette.primaryText else palette.secondaryText, enabled = isSelected)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val countryIso = remember {
                    runCatching { Locale.getDefault().country.ifBlank { "US" } }.getOrDefault("US")
                }
                val formatted = remember(dialedNumber, countryIso) {
                    if (dialedNumber.isEmpty()) "" else {
                        PhoneNumberSanitizer.formatDisplayNumber(dialedNumber, countryIso)
                    }
                }
                val numberFontSize = when {
                    formatted.length > 14 -> 26.sp
                    formatted.length > 10 -> 32.sp
                    else -> 38.sp
                }

                DialpadNumberField(
                    value = dialValue,
                    onValueChange = ::updateDialValue,
                    textStyle = TextStyle(
                        fontFamily = EditorialSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = numberFontSize,
                        lineHeight = (numberFontSize.value + 4f).sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = AuraPlatformTextStyle,
                        color = palette.primaryText,
                        textAlign = TextAlign.Center
                    ),
                    selectionAccentColor = palette.characterPink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("keypad_number_display")
                )

                // Fixed-height action row: Paste / Add Number
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    fun pasteFromClipboard() {
                        pasteValidatedNumber(
                            context = context,
                            onSuccess = { next ->
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pastedSecretCode = next.text.takeIf { SpecialCodeDispatcher.classify(it) == SpecialCodeType.SECRET_CODE }
                                updateDialValue(next)
                            },
                            onInvalid = {
                                Toast.makeText(context, R.string.keypad_paste_invalid, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    if (dialedNumber.isNotBlank()) {
                        Text(
                            text = "Add Number",
                            fontFamily = NeutralSansFamily,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.characterPink,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    if (onAddContact != null) {
                                        onAddContact(dialedNumber)
                                    } else {
                                        val insertIntent = Intent(Intent.ACTION_INSERT).apply {
                                            type = ContactsContract.Contacts.CONTENT_TYPE
                                            putExtra(ContactsContract.Intents.Insert.PHONE, dialedNumber)
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                        runCatching { context.startActivity(insertIntent) }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(if (dialedNumber.isEmpty()) R.string.keypad_paste else R.string.keypad_replace),
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.5.sp,
                        color = palette.secondaryText,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = ::pasteFromClipboard)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                // T9 Suggestions Row (fixed height)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (t9Matches.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(t9Matches, key = { "${it.contact.id}_${it.matchedPhone.number}" }) { match ->
                                T9MatchChip(
                                    match = match,
                                    onClick = {
                                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateDialValue(applyDialpadWholeReplace(match.matchedPhone.number))
                                    },
                                    onDirectCall = {
                                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPlaceCall(match.matchedPhone.number, selectedSim)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // R15 3x4 Circular Dialpad Grid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(rowGap),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DIALPAD_KEYS.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { key ->
                            val speedSlot = speedDialSlots[key.digit]
                            AppleKeypadDigitButton(
                                key = key,
                                keySize = keySize,
                                hideLetters = hideDialpadLetters,
                                speedDialHint = speedSlot?.displayName,
                                reducedMotion = reducedMotion,
                                onTap = {
                                    playTone(key.digit)
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    updateDialValue(applyDialpadDigitInsert(dialValue, key.digit.toString()))
                                },
                                onLongPress = {
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    when (key.digit) {
                                        '0' -> updateDialValue(applyDialpadDigitInsert(dialValue, "+"))
                                        '1' -> onPlaceCall("voicemail", selectedSim)
                                        '*' -> updateDialValue(applyDialpadDigitInsert(dialValue, ","))
                                        '#' -> updateDialValue(applyDialpadDigitInsert(dialValue, ";"))
                                        in '2'..'9' -> {
                                            if (speedSlot != null) {
                                                onPlaceCall(speedSlot.number, selectedSim)
                                            } else {
                                                Toast.makeText(context, "Speed dial ${key.digit} not assigned", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // R15 Bottom Action Row: Centered Green Circular Call Button + Backspace
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(56.dp))

                val callDesc = stringResource(R.string.action_place_call)
                Box(
                    modifier = Modifier
                        .size(keySize)
                        .clip(CircleShape)
                        .background(if (dialedNumber.isNotBlank()) palette.callGreen else palette.callGreen.copy(alpha = 0.85f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White),
                            enabled = dialedNumber.isNotBlank()
                        ) {
                            if (dialedNumber.isNotBlank()) {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlaceCall(sanitizeDialedInput(dialedNumber), selectedSim)
                            }
                        }
                        .semantics {
                            this.contentDescription = callDesc
                            this.role = Role.Button
                        },
                    contentAlignment = Alignment.Center
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_call_filled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (dialedNumber.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    role = Role.Button,
                                    onLongClickLabel = "Clear number",
                                    onLongClick = { updateDialValue(applyDialpadClear()) },
                                    onClick = { updateDialValue(applyDialpadBackspace(dialValue)) }
                                )
                                .semantics {
                                    this.contentDescription = "Delete"
                                    this.role = Role.Button
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_backspace,
                                contentDescription = "Backspace",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleKeypadDigitButton(
    key: KeypadKey,
    keySize: Dp,
    hideLetters: Boolean,
    speedDialHint: String?,
    reducedMotion: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = if (pressed) palette.interactiveSurface else palette.primarySurface,
        animationSpec = tween(if (reducedMotion) 1 else 70),
        label = "KeypadCircleBg"
    )
    val subText = when {
        key.digit == '1' -> "VM"
        !speedDialHint.isNullOrBlank() -> speedDialHint.take(5)
        hideLetters -> ""
        else -> key.letters
    }
    val description = if (subText.isNotBlank()) "${key.digit}, $subText" else "${key.digit}"

    Box(
        modifier = modifier
            .size(keySize)
            .clip(CircleShape)
            .background(bg)
            .border(0.5.dp, palette.subtleOutline, CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onLongClick = if (key.digit in "0123456789*#") onLongPress else null,
                onClick = onTap
            )
            .semantics {
                this.contentDescription = description
                this.role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = key.digit.toString(),
                style = accentStyle(palette.primaryText, base = TextStyle(
                    fontFamily = EditorialSerifFamily,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 34.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = AuraPlatformTextStyle
                ))
            )
            if (subText.isNotBlank()) {
                Text(
                    text = subText,
                    fontFamily = NeutralSansFamily,
                    fontSize = 9.5.sp,
                    color = if (!speedDialHint.isNullOrBlank()) palette.characterPink else palette.secondaryText,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun T9MatchChip(
    match: T9MatchResult,
    onClick: () -> Unit,
    onDirectCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val contact = match.contact
    val isPhoneMatch = match.matchType == T9MatchType.PHONE_NUMBER_MATCH

    val annotatedName = buildAnnotatedString {
        val name = contact.displayName
        if (!isPhoneMatch && match.highlightStart >= 0 && match.highlightLength > 0 && match.highlightStart + match.highlightLength <= name.length) {
            append(name.substring(0, match.highlightStart))
            withStyle(SpanStyle(color = palette.characterPink, fontWeight = FontWeight.Bold)) {
                append(name.substring(match.highlightStart, match.highlightStart + match.highlightLength))
            }
            append(name.substring(match.highlightStart + match.highlightLength))
        } else {
            append(name)
        }
    }

    val annotatedPhone = buildAnnotatedString {
        val phoneStr = match.matchedPhone.number
        if (isPhoneMatch && match.highlightStart >= 0 && match.highlightLength > 0 && match.highlightStart + match.highlightLength <= phoneStr.length) {
            append(phoneStr.substring(0, match.highlightStart))
            withStyle(SpanStyle(color = palette.characterPink, fontWeight = FontWeight.Bold)) {
                append(phoneStr.substring(match.highlightStart, match.highlightStart + match.highlightLength))
            }
            append(phoneStr.substring(match.highlightStart + match.highlightLength))
        } else {
            append(phoneStr)
        }
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(palette.primarySurface)
            .border(0.5.dp, palette.subtleOutline, CircleShape)
            .clickable { onClick() }
            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(
            displayName = contact.displayName,
            photoUri = contact.photoUri,
            size = 26.dp
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column {
            Text(
                text = annotatedName,
                fontFamily = NeutralSansFamily,
                fontSize = 13.sp,
                color = palette.primaryText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = annotatedPhone,
                fontFamily = NeutralSansFamily,
                fontSize = 11.sp,
                color = if (isPhoneMatch) palette.primaryText else palette.secondaryText,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        IconButton(
            onClick = onDirectCall,
            modifier = Modifier.size(32.dp)
        ) {
            LineIcon(
                iconRes = R.drawable.ic_line_call_filled,
                contentDescription = "Call ${contact.displayName}",
                tint = palette.callGreen,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Defensive dialer input sanitizer: strips tabs, newlines, zero-width characters,
 * converts international non-ASCII digits (Full-width, Arabic-Indic, Perso-Arabic, Devanagari, Bengali)
 * to standard digits, converts vanity letters to keypad digits (e.g. 1-800-FLOWERS -> 1-800-3569377),
 * and preserves USSD sequences (*#06#) and DTMF pauses (EC-176, EC-205, EC-206, EC-351..EC-375).
 */
internal fun sanitizeDialedInput(input: String): String = PhoneNumberSanitizer.sanitizePhoneNumber(input)

/**
 * Pure display formatter delegation for dialed telephone strings.
 */
internal fun formatDisplayNumber(dialedNumber: String, countryIso: String = "US"): String =
    PhoneNumberSanitizer.formatDisplayNumber(dialedNumber, countryIso)
