package com.aura.phone.core.designsystem.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle

object Oled {
    val indigo = Color(0xFF3434F5)
    val blue = Color(0xFF5555FF)
    val lavender = Color(0xFFA39BFF)
    val violet = Color(0xFFBD5CF5)
    val pink = Color(0xFFED74D8)
    val orange = Color(0xFFFF8B35)
    val surface = Color(0xFF08080B)
    val raised = Color(0xFF101016)

    val palette = ViceCitySignaturePalette.copy(
        background = Color.Black, callBackground = Color.Black, canvasTop = Color.Black,
        deepSurface = surface, primarySurface = surface, secondarySurface = raised,
        avatarBackground = raised, elevatedSurface = raised, interactiveSurface = Color(0xFF21212B),
        bottomSheet = surface, floatingNav = surface, selectedNav = Color(0xFF1B192B),
        selectedNavText = lavender, primaryText = Color(0xFFF5F4FA),
        secondaryText = Color(0xFFA1A1AC), tertiaryText = Color(0xFF757580),
        orchidBorder = lavender.copy(alpha = 0.32f),
        accentViolet = lavender, accentOrchid = violet, accentPeach = orange,
        accentCoral = pink, characterPink = lavender, oceanAqua = lavender,
        missedCallRed = Color(0xFFFF7382), outgoingLavender = Color(0xFF987AFF),
        incomingMint = Color(0xFF8BAAFF), declinedAmber = Color(0xFFFF628D),
        blockedMauve = Color(0xFFBC95CA), failedCoral = Color(0xFFFF7960),
        confirmedSpamRed = Color(0xFFFF526A), holdAmber = orange,
        speakerLavender = lavender, muteRose = pink, bluetoothCyan = Color(0xFF8BAAFF)
    )

    val signature = Brush.linearGradient(listOf(indigo, blue, lavender, pink))
    // Keep the darkest blue out of thin letter strokes.
    val title = Brush.horizontalGradient(listOf(Color(0xFF8989FF), lavender, pink))
    val sunset = Brush.horizontalGradient(listOf(violet, pink, orange))
    val incoming = Brush.linearGradient(listOf(lavender, Color(0xFF5087FF)))
    val outgoing = Brush.linearGradient(listOf(blue, violet))
    val missed = Brush.linearGradient(listOf(pink, palette.failedCoral))
    val declined = Brush.linearGradient(listOf(palette.declinedAmber, Color(0xFFFF414D)))

    fun brush(ink: Color, fallback: Brush): Brush = when (ink) {
        palette.incomingMint -> incoming
        palette.outgoingLavender -> outgoing
        palette.missedCallRed -> missed
        palette.declinedAmber -> declined
        pink, orange, violet -> sunset
        else -> fallback
    }
}

val ThemeMode.palette get() = if (this == ThemeMode.OLED_GRADIENT) Oled.palette else ViceCitySignaturePalette
val AuraPalette.isOled get() = this === Oled.palette

@Composable
fun accentStyle(
    ink: Color,
    enabled: Boolean = true,
    base: TextStyle = LocalTextStyle.current,
    accent: Color = ink
): TextStyle = if (enabled && LocalAuraPalette.current.isOled) {
    base.copy(brush = Oled.brush(accent, Oled.title), alpha = ink.alpha)
} else base.copy(color = ink)

@Composable
fun Modifier.iconInk(tint: Color): Modifier {
    val p = LocalAuraPalette.current
    if (!p.isOled || tint.alpha < 0.6f) return this
    // Allow only app ink. Poster-derived colors, inverse ink, warnings and call actions stay intact.
    // Match the RGB token only. The source mask already carries the icon opacity.
    val ink = tint.copy(alpha = 1f)
    val brush = when (ink) {
        p.primaryText, p.secondaryText, p.tertiaryText, p.characterPink -> Oled.signature
        p.incomingMint, p.outgoingLavender, p.missedCallRed, p.declinedAmber,
        p.accentPeach, p.accentOrchid, p.accentCoral -> Oled.brush(ink, Oled.signature)
        else -> return this
    }
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            onDrawWithContent {
                drawContent()
                drawRect(brush, blendMode = BlendMode.SrcIn)
            }
        }
}
