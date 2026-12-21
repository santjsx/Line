package com.aura.phone.ui.call

import com.aura.phone.core.designsystem.theme.accentStyle
import com.aura.phone.core.designsystem.theme.isOled
import com.aura.phone.core.designsystem.theme.Oled
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.SimOrCarrierIcon
import com.aura.phone.core.designsystem.theme.AuraPlatformTextStyle
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.LocalReducedMotion
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.ViceColors
import com.aura.phone.core.designsystem.theme.ViceGradients
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.model.formatCallDuration
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterBackground
import com.aura.phone.core.poster.model.safeParseHexColor
import com.aura.phone.core.settings.CallScreenThemeId
import com.aura.phone.core.settings.CallerNameFontStyle
import com.aura.phone.core.settings.CustomCallThemeConfig
import com.aura.phone.core.telecom.PhoneNumberSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Suppress("UNUSED_PARAMETER")
fun isCallScreenThemeLight(
    themeId: CallScreenThemeId,
    customConfig: CustomCallThemeConfig = CustomCallThemeConfig()
): Boolean = false

/**
 * Resolves the formatted display name and formatted phone number for any CallSnapshot.
 */
data class ResolvedCallerIdentity(
    val displayName: String,
    val formattedNumberWithLabel: String,
    val isUnknownNumber: Boolean
)

fun resolveCallerIdentity(call: CallSnapshot): ResolvedCallerIdentity {
    val country = runCatching { Locale.getDefault().country.ifBlank { "US" } }.getOrDefault("US")
    val formattedNum = if (call.number.isNotBlank()) {
        PhoneNumberSanitizer.formatDisplayNumber(call.number, country)
    } else ""

    val rawName = if (call.isSavedContact) {
        call.displayName.ifBlank { formattedNum.ifBlank { "Unknown Caller" } }
    } else {
        call.networkCallerId?.takeIf { it.isNotBlank() }
            ?: call.displayName.ifBlank { formattedNum.ifBlank { "Unknown Caller" } }
    }
    val isUnknown = !call.isSavedContact && (
        call.number.isBlank() ||
            rawName == formattedNum ||
            rawName == call.number ||
            rawName.equals("Unknown Caller", ignoreCase = true) ||
            rawName.equals("Private Number", ignoreCase = true) ||
            rawName.equals("Payphone", ignoreCase = true)
        )

    val subline = buildList {
        val hasCallerId = !call.isSavedContact && !call.networkCallerId.isNullOrBlank() && call.networkCallerId != call.number
        if (hasCallerId) {
            add("Caller ID")
        }
        if (formattedNum.isNotBlank()) add(formattedNum)
        val label = call.numberLabel?.takeIf { it.isNotBlank() }
            ?: if (!hasCallerId && formattedNum.isNotBlank()) "Mobile" else null
        if (label != null) add(label)
    }.joinToString(" · ")

    return ResolvedCallerIdentity(
        displayName = rawName,
        formattedNumberWithLabel = subline,
        isUnknownNumber = isUnknown
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun CallScreenBackground(
    themeId: CallScreenThemeId = CallScreenThemeId.VICE_CITY,
    customConfig: CustomCallThemeConfig = CustomCallThemeConfig(),
    photoUri: String? = null,
    poster: ContactPoster? = null,
    useContactPhoto: Boolean = true,
    callState: CallState = CallState.ACTIVE,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val (targetUpperAccent, targetLowerAccent) = when (callState) {
        CallState.DIALING -> ViceColors.SunsetPeach to ViceColors.Orchid
        CallState.CONNECTING -> ViceColors.Orchid to ViceColors.SunsetPeach
        CallState.RINGING_INCOMING -> ViceColors.FlamingoPink to ViceColors.TwilightViolet
        CallState.DISCONNECTED, CallState.DISCONNECTING -> ViceColors.MutedText to ViceColors.DeepAubergine
        else -> ViceColors.TwilightViolet to ViceColors.CharacterPink
    }
    val upperAccent by animateColorAsState(
        targetValue = targetUpperAccent,
        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 360),
        label = "CallBgUpperAccent"
    )
    val lowerAccent by animateColorAsState(
        targetValue = targetLowerAccent,
        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 360),
        label = "CallBgLowerAccent"
    )

    val customPhotoPath = customConfig.customBackgroundImagePath
    var customPhotoExists by remember(customPhotoPath) { mutableStateOf(false) }
    LaunchedEffect(customPhotoPath) {
        customPhotoExists = if (customPhotoPath.isNullOrBlank()) {
            false
        } else {
            withContext(Dispatchers.IO) { File(customPhotoPath).exists() }
        }
    }

    val posterPhoto = (poster?.background as? PosterBackground.Photo)?.localFilePath
    var posterPhotoExists by remember(posterPhoto) { mutableStateOf(false) }
    LaunchedEffect(posterPhoto) {
        posterPhotoExists = if (posterPhoto.isNullOrBlank()) {
            false
        } else {
            withContext(Dispatchers.IO) { File(posterPhoto).exists() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalAuraPalette.current.callBackground)
    ) {
        when {
            customPhotoExists && !customPhotoPath.isNullOrBlank() -> {
                AsyncImage(
                    model = File(customPhotoPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                VicePosterContrastScrim()
            }
            useContactPhoto && posterPhotoExists && !posterPhoto.isNullOrBlank() -> {
                AsyncImage(
                    model = File(posterPhoto),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                VicePosterContrastScrim()
            }
            poster?.background is PosterBackground.Gradient -> {
                val bg = poster.background as PosterBackground.Gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (bg.horizontal) {
                                Brush.horizontalGradient(listOf(bg.topColor, bg.midColor, bg.bottomColor))
                            } else {
                                Brush.verticalGradient(listOf(bg.topColor, bg.midColor, bg.bottomColor))
                            }
                        )
                )
                VicePosterContrastScrim(subtle = true)
            }
            poster?.background is PosterBackground.Monogram -> {
                val bg = poster.background as PosterBackground.Monogram
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bg.backgroundColor)
                )
                VicePosterContrastScrim(subtle = true)
            }
            LocalAuraPalette.current.isOled -> Unit
            else -> {
                // Seamless Vice City twilight horizon: calm, static atmospheric depth without flashing/pulsing.
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = ViceGradients.twilightCallBackground)

                    val upperGlowCenter = Offset(size.width * 0.5f, size.height * 0.26f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                upperAccent.copy(alpha = if (callState == CallState.DISCONNECTED) 0.08f else 0.14f),
                                ViceColors.TwilightViolet.copy(alpha = 0.07f),
                                Color.Transparent
                            ),
                            center = upperGlowCenter,
                            radius = size.minDimension * 0.90f
                        ),
                        center = upperGlowCenter,
                        radius = size.minDimension * 0.90f
                    )

                    val lowerHorizonCenter = Offset(size.width * 0.5f, size.height * 0.88f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                lowerAccent.copy(alpha = if (callState == CallState.DISCONNECTED) 0.04f else 0.09f),
                                Color.Transparent
                            ),
                            center = lowerHorizonCenter,
                            radius = size.minDimension * 0.85f
                        ),
                        center = lowerHorizonCenter,
                        radius = size.minDimension * 0.85f
                    )
                }
            }
        }
        content()
    }
}

@Composable
private fun VicePosterContrastScrim(subtle: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val scrim = Brush.verticalGradient(
                    0.0f to ViceColors.MidnightInk.copy(alpha = if (subtle) 0.44f else 0.62f),
                    0.34f to ViceColors.MidnightInk.copy(alpha = if (subtle) 0.18f else 0.24f),
                    0.66f to ViceColors.DeepAubergine.copy(alpha = if (subtle) 0.36f else 0.48f),
                    1.0f to ViceColors.AmoledBlack.copy(alpha = if (subtle) 0.86f else 0.92f)
                )
                onDrawBehind { drawRect(scrim) }
            }
    )
}

@Composable
fun CallStatusIndicator(
    state: CallState,
    textColor: Color = LocalAuraPalette.current.primaryText,
    modifier: Modifier = Modifier,
    needsAccountSelection: Boolean = false,
    disconnectReason: String? = null
) {
    val palette = LocalAuraPalette.current
    val reducedMotion = LocalReducedMotion.current
    val (targetDotColor, label) = when {
        needsAccountSelection -> palette.accentPeach to "Select SIM"
        state == CallState.RINGING_INCOMING -> palette.accentCoral to "Incoming call"
        state == CallState.CONNECTING -> palette.accentOrchid to "Connecting…"
        state == CallState.DIALING -> palette.accentPeach to "Calling…"
        state == CallState.ACTIVE -> palette.callGreen to "On call"
        state == CallState.ON_HOLD -> palette.holdAmber to "On hold"
        state == CallState.DISCONNECTING -> palette.tertiaryText to "Disconnecting…"
        else -> palette.tertiaryText to (disconnectReason?.takeIf { it.isNotBlank() } ?: "Call ended")
    }
    val dotColor by animateColorAsState(
        targetValue = targetDotColor,
        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 220),
        label = "CallStatusAccent"
    )
    val labelTint = when {
        needsAccountSelection || state == CallState.DIALING -> LocalAuraPalette.current.accentPeach
        state == CallState.DISCONNECTED || state == CallState.DISCONNECTING -> textColor.copy(alpha = 0.72f)
        else -> textColor
    }

    // Typographic borderless Horizon status (no outlined pill or pulsing badge).
    Row(
        modifier = modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.35.sp,
            color = labelTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun CallStatusPill(
    state: CallState,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    needsAccountSelection: Boolean = false,
    disconnectReason: String? = null
) {
    val palette = LocalAuraPalette.current
    CallStatusIndicator(
        state = state,
        textColor = palette.primaryText,
        modifier = modifier,
        needsAccountSelection = needsAccountSelection,
        disconnectReason = disconnectReason
    )
}

@Composable
internal fun CallStatusHeaderBar(
    call: CallSnapshot,
    frozenDurationSeconds: Long?,
    timerColor: Color = LocalAuraPalette.current.primaryText,
    showHorizonDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallStatusPill(
                state = call.state,
                isLight = false,
                needsAccountSelection = call.needsAccountSelection,
                disconnectReason = call.disconnectReason
            )
            CallDurationText(
                call = call,
                frozenDurationSeconds = frozenDurationSeconds,
                textColor = timerColor
            )
        }
        if (showHorizonDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(if (LocalAuraPalette.current.isOled) Oled.sunset else ViceGradients.artDecoHairline(alpha = 0.28f))
            )
        }
    }
}

@Composable
internal fun SimChipBadge(
    label: String,
    isLight: Boolean,
    mono: Boolean = false,
    simAccount: SimAccount? = null
) {
    val palette = LocalAuraPalette.current
    val chipInk = if (isLight) {
        Color(0xFF2B2230).copy(alpha = 0.88f)
    } else {
        palette.secondaryText.copy(alpha = 0.90f)
    }
    // Natural inline-style metadata caption without decorative pill borders.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (simAccount != null) {
            SimOrCarrierIcon(
                account = simAccount,
                height = 16.dp,
                fallbackTint = chipInk
            )
        } else {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(LocalAuraPalette.current.accentPeach.copy(alpha = 0.78f))
            )
        }
        Text(
            text = label,
            fontFamily = if (mono) FontFamily.Monospace else NeutralSansFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
            color = chipInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

enum class CallSpamSeverity {
    NONE,
    TRUSTED,
    SUSPECTED_SPAM,
    HIGH_CONFIDENCE_SPAM
}

data class CallSpamDisplayInfo(
    val label: String,
    val detail: String? = null,
    val severity: CallSpamSeverity = CallSpamSeverity.NONE
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun CallSpamNoticeSlot(
    spamInfo: CallSpamDisplayInfo?,
    isLight: Boolean = false,
    modifier: Modifier = Modifier,
    centered: Boolean = false
) {
    val palette = LocalAuraPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart
    ) {
        if (spamInfo != null && spamInfo.severity != CallSpamSeverity.NONE) {
            val isHigh = spamInfo.severity == CallSpamSeverity.HIGH_CONFIDENCE_SPAM
            val isSuspected = spamInfo.severity == CallSpamSeverity.SUSPECTED_SPAM
            val fgColor = when {
                isHigh -> palette.missedCallRed
                isSuspected -> palette.holdAmber
                else -> palette.successGreen
            }
            val iconRes = if (isHigh || isSuspected) R.drawable.ic_line_warning else R.drawable.ic_line_shield_verified
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LineIcon(
                    iconRes = iconRes,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (!spamInfo.detail.isNullOrBlank()) "${spamInfo.label} · ${spamInfo.detail}" else spamInfo.label,
                    fontFamily = NeutralSansFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Isolated duration timer composable with tabular numerals (`tnum`) and reserved width
 * so ticking digits never cause horizontal jitter or sibling movement.
 */
@Composable
fun CallDurationText(
    call: CallSnapshot,
    frozenDurationSeconds: Long?,
    textColor: Color = LocalAuraPalette.current.secondaryText,
    fontFamily: FontFamily = NeutralSansFamily,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Medium,
    contentAlignment: Alignment = Alignment.CenterEnd
) {
    val label = when (call.state) {
        CallState.ACTIVE, CallState.ON_HOLD -> {
            var seconds by remember(call.id, call.connectTimeMillis, call.connectElapsedRealtimeMillis) {
                mutableLongStateOf(call.getDurationSeconds())
            }
            LaunchedEffect(call.id, call.connectTimeMillis, call.connectElapsedRealtimeMillis, call.state) {
                while (true) {
                    seconds = call.getDurationSeconds()
                    delay(1000L)
                }
            }
            formatCallDuration(seconds)
        }
        CallState.DIALING, CallState.CONNECTING, CallState.RINGING_INCOMING -> ""
        CallState.DISCONNECTED, CallState.DISCONNECTING -> {
            val resolved = call.finalDurationSeconds ?: frozenDurationSeconds
            if (resolved != null && resolved > 0L) {
                formatCallDuration(resolved)
            } else {
                ""
            }
        }
    }

    val minWidth = if (label.length > 5) 72.dp else 54.dp
    val slotHeight = if (fontSize.value >= 18f) 26.dp else 20.dp
    Box(
        modifier = modifier
            .widthIn(min = minWidth)
            .height(slotHeight),
        contentAlignment = contentAlignment
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = accentStyle(textColor, enabled = textColor == LocalAuraPalette.current.primaryText ||
                    textColor == LocalAuraPalette.current.secondaryText, base = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value + 4f).sp,
                    fontWeight = fontWeight,
                    fontFeatureSettings = "tnum",
                    platformStyle = AuraPlatformTextStyle
                )),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Unified Vice City — Signature Edition Caller Identity Stage.
 * Fixed geometry across async contact photo, badge, and timer updates to guarantee zero layout shift.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun CallerIdentityStage(
    call: CallSnapshot,
    themeId: CallScreenThemeId = CallScreenThemeId.VICE_CITY,
    photoUri: String?,
    frozenDurationSeconds: Long?,
    useContactPhoto: Boolean = true,
    useDotMatrixAvatar: Boolean = true,
    customConfig: CustomCallThemeConfig = CustomCallThemeConfig(),
    compactMode: Boolean = false,
    isLocked: Boolean = false,
    spamNotice: CallSpamDisplayInfo? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val identity = remember(
        call.displayName,
        call.number,
        call.numberLabel,
        call.isSavedContact,
        call.networkCallerId
    ) { resolveCallerIdentity(call) }

    val nameFontFamily = when (customConfig.callerNameFont) {
        CallerNameFontStyle.SANS -> NeutralSansFamily
        CallerNameFontStyle.MONO -> FontFamily.Monospace
        CallerNameFontStyle.SERIF, CallerNameFontStyle.DOT_MATRIX -> EditorialSerifFamily
    }

    val useUpperLeftHeader = !call.state.isRinging || !isLocked
    val desiredHeight = when {
        useUpperLeftHeader -> if (compactMode) 184.dp else 260.dp
        compactMode -> 260.dp
        else -> 360.dp
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cardHeight = if (maxHeight.value.isFinite() && maxHeight < desiredHeight) {
            maxHeight.coerceAtLeast(160.dp)
        } else {
            desiredHeight
        }
        val effectiveCompact = compactMode || (useUpperLeftHeader && cardHeight < 180.dp) || (!useUpperLeftHeader && cardHeight < 310.dp)
        val horizontalMargin = (maxWidth * 0.09f).coerceIn(20.dp, 48.dp)
        val headerAvatarSize = if (effectiveCompact) {
            (maxWidth * 0.135f).coerceIn(44.dp, 56.dp)
        } else {
            (maxWidth * 0.155f).coerceIn(48.dp, 68.dp)
        }
        val centeredAvatarSize = if (effectiveCompact) 84.dp else 112.dp
        val showPhoto = useContactPhoto && customConfig.showContactPhoto
        val showDotAvatar = useDotMatrixAvatar && customConfig.useDotMatrixAvatar

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .padding(
                    horizontal = if (useUpperLeftHeader) horizontalMargin else 20.dp,
                    vertical = if (useUpperLeftHeader) {
                        if (effectiveCompact) 12.dp else 24.dp
                    } else {
                        if (effectiveCompact) 10.dp else 14.dp
                    }
                )
        ) {
            if (useUpperLeftHeader) {
                val statusFontSize = if (effectiveCompact) 17.sp else 19.sp
                val avatarGap = 14.dp
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ContactAvatar(
                            displayName = identity.displayName,
                            photoUri = if (showPhoto) photoUri else null,
                            size = headerAvatarSize,
                            useDotMatrix = showDotAvatar,
                            isUnknownNumber = identity.isUnknownNumber
                        )
                        Spacer(modifier = Modifier.width(avatarGap))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                when (call.state) {
                                    CallState.RINGING_INCOMING -> {
                                        Text(
                                            text = "Incoming call",
                                            style = TextStyle(
                                                fontFamily = NeutralSansFamily,
                                                fontSize = statusFontSize,
                                                lineHeight = (statusFontSize.value + 4f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                platformStyle = AuraPlatformTextStyle
                                            ),
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CallState.DIALING, CallState.CONNECTING -> {
                                        Text(
                                            text = if (call.needsAccountSelection) "Select SIM" else "Calling…",
                                            style = TextStyle(
                                                fontFamily = NeutralSansFamily,
                                                fontSize = statusFontSize,
                                                lineHeight = (statusFontSize.value + 4f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                platformStyle = AuraPlatformTextStyle
                                            ),
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CallState.ON_HOLD -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "On hold",
                                                style = TextStyle(
                                                    fontFamily = NeutralSansFamily,
                                                    fontSize = statusFontSize,
                                                    lineHeight = (statusFontSize.value + 4f).sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    platformStyle = AuraPlatformTextStyle
                                                ),
                                                color = palette.holdAmber,
                                                maxLines = 1
                                            )
                                            CallDurationText(
                                                call = call,
                                                frozenDurationSeconds = frozenDurationSeconds,
                                                textColor = palette.secondaryText,
                                                fontSize = statusFontSize,
                                                fontWeight = FontWeight.SemiBold,
                                                contentAlignment = Alignment.CenterStart
                                            )
                                        }
                                    }
                                    CallState.ACTIVE -> {
                                        CallDurationText(
                                            call = call,
                                            frozenDurationSeconds = frozenDurationSeconds,
                                            textColor = palette.secondaryText,
                                            fontSize = statusFontSize,
                                            fontWeight = FontWeight.SemiBold,
                                            contentAlignment = Alignment.CenterStart
                                        )
                                    }
                                    CallState.DISCONNECTING -> {
                                        Text(
                                            text = "Disconnecting…",
                                            style = TextStyle(
                                                fontFamily = NeutralSansFamily,
                                                fontSize = statusFontSize,
                                                lineHeight = (statusFontSize.value + 4f).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                platformStyle = AuraPlatformTextStyle
                                            ),
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CallState.DISCONNECTED -> {
                                        val outcomeLabel = call.disconnectReason?.takeIf { it.isNotBlank() } ?: "Call ended"
                                        val resolvedDuration = call.finalDurationSeconds ?: frozenDurationSeconds
                                        val hasDuration = resolvedDuration != null && resolvedDuration > 0L
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = outcomeLabel,
                                                style = TextStyle(
                                                    fontFamily = NeutralSansFamily,
                                                    fontSize = statusFontSize,
                                                    lineHeight = (statusFontSize.value + 4f).sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    platformStyle = AuraPlatformTextStyle
                                                ),
                                                color = palette.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (hasDuration) {
                                                Text(
                                                    text = "·",
                                                    style = TextStyle(
                                                        fontFamily = NeutralSansFamily,
                                                        fontSize = statusFontSize,
                                                        lineHeight = (statusFontSize.value + 4f).sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        platformStyle = AuraPlatformTextStyle
                                                    ),
                                                    color = palette.secondaryText,
                                                    maxLines = 1
                                                )
                                                CallDurationText(
                                                    call = call,
                                                    frozenDurationSeconds = frozenDurationSeconds,
                                                    textColor = palette.secondaryText,
                                                    fontSize = statusFontSize,
                                                    fontWeight = FontWeight.SemiBold,
                                                    contentAlignment = Alignment.CenterStart
                                                )
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                            CallerNameHeadline(
                                displayName = identity.displayName,
                                customConfig = customConfig,
                                fontFamily = nameFontFamily,
                                ink = palette.primaryText,
                                compactMode = effectiveCompact,
                                sizeSp = if (effectiveCompact) 25 else 29,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start,
                                contentAlignment = Alignment.CenterStart
                            )
                        }
                    }

                    val simText = call.simAccount?.label?.takeIf { it.isNotBlank() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = headerAvatarSize + avatarGap, top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (identity.formattedNumberWithLabel.isNotBlank()) {
                            Text(
                                text = identity.formattedNumberWithLabel,
                                style = TextStyle(
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.15.sp,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = AuraPlatformTextStyle
                                ),
                                color = palette.secondaryText.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (simText != null) {
                            SimChipBadge(label = simText, isLight = false, simAccount = call.simAccount)
                        }
                        CallSpamNoticeSlot(
                            spamInfo = spamNotice,
                            isLight = false,
                            centered = false
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CallStatusHeaderBar(
                        call = call,
                        frozenDurationSeconds = frozenDurationSeconds,
                        timerColor = palette.primaryText,
                        showHorizonDivider = false
                    )

                    Spacer(modifier = Modifier.height(if (effectiveCompact) 18.dp else 30.dp))

                    // Restrained, un-pulsed avatar focal anchor
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(centeredAvatarSize)
                    ) {
                        ContactAvatar(
                            displayName = identity.displayName,
                            photoUri = if (showPhoto) photoUri else null,
                            size = centeredAvatarSize,
                            useDotMatrix = showDotAvatar,
                            isUnknownNumber = identity.isUnknownNumber
                        )
                    }

                    Spacer(modifier = Modifier.height(if (effectiveCompact) 14.dp else 20.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (effectiveCompact) 4.dp else 5.dp)
                    ) {
                        CallerNameHeadline(
                            displayName = identity.displayName,
                            customConfig = customConfig,
                            fontFamily = nameFontFamily,
                            ink = palette.primaryText,
                            compactMode = effectiveCompact,
                            sizeSp = if (effectiveCompact) 27 else 34,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        if (identity.formattedNumberWithLabel.isNotBlank()) {
                            Text(
                                text = identity.formattedNumberWithLabel,
                                style = TextStyle(
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.2.sp,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = AuraPlatformTextStyle
                                ),
                                color = palette.secondaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val simText = call.simAccount?.label?.takeIf { it.isNotBlank() }
                        if (simText != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            SimChipBadge(label = simText, isLight = false, simAccount = call.simAccount)
                        }

                        CallSpamNoticeSlot(
                            spamInfo = spamNotice,
                            isLight = false,
                            centered = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallerNameHeadline(
    displayName: String,
    @Suppress("UNUSED_PARAMETER") customConfig: CustomCallThemeConfig,
    fontFamily: FontFamily,
    ink: Color,
    @Suppress("UNUSED_PARAMETER") compactMode: Boolean,
    sizeSp: Int,
    fontWeight: FontWeight = FontWeight.Medium,
    textAlign: TextAlign = TextAlign.Start,
    contentAlignment: Alignment = Alignment.Center
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = contentAlignment
    ) {
        val maxWidthPx = with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
        val candidates = remember(sizeSp) {
            listOf(sizeSp, (sizeSp - 4).coerceAtLeast(22), (sizeSp - 8).coerceAtLeast(20), 19).distinct()
        }
        val chosenSizeSp = remember(displayName, maxWidthPx, fontFamily, fontWeight, candidates) {
            candidates.firstOrNull { candidateSp ->
                val result = measurer.measure(
                    text = displayName,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = candidateSp.sp,
                        lineHeight = (candidateSp + 5).sp,
                        letterSpacing = (-0.5).sp
                    ),
                    maxLines = 2,
                    constraints = Constraints(maxWidth = maxWidthPx)
                )
                if (result.hasVisualOverflow) {
                    false
                } else if (result.lineCount >= 2) {
                    val lastLineLen = result.getLineEnd(1) - result.getLineStart(1)
                    // Avoid leaving a short 1-2 char/digit trailing token orphaned on a huge second line
                    lastLineLen > 3
                } else {
                    true
                }
            } ?: candidates.last()
        }

        Text(
            text = displayName,
            style = accentStyle(ink, enabled = ink == LocalAuraPalette.current.primaryText, base = TextStyle(
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontSize = chosenSizeSp.sp,
                lineHeight = (chosenSizeSp + 5).sp,
                letterSpacing = (-0.5).sp,
                lineBreak = LineBreak.Heading,
                hyphens = Hyphens.None,
                platformStyle = AuraPlatformTextStyle
            )),
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
