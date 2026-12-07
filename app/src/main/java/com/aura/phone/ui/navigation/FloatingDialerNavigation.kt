package com.aura.phone.ui.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.DotGridKeypadIcon
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.tactilePressScale
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.LocalReducedMotion
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.settings.RecentsLayoutMode

enum class MainDestination(val label: String) {
    RECENTS("Recents"),
    CONTACTS("Contacts"),
    FAVOURITES("Favourites"),
    KEYPAD("Keypad"),
    VOICEMAIL("Voicemail")
}

internal enum class MainBackResolution {
    CLOSE_POSTER_STUDIO,
    CLOSE_SETTINGS,
    CLOSE_SPAM_SHIELD,
    CLOSE_REMINDERS,
    CLOSE_SEARCH,
    CLOSE_DIALPAD,
    NAVIGATE_TO_RECENTS,
    PROMPT_EXIT_APP,
    EXIT_APP
}

internal fun resolveMainBackAction(
    showPosterStudio: Boolean,
    showSettingsScreen: Boolean,
    showSpamShield: Boolean,
    showRemindersSheet: Boolean,
    showSearchScreen: Boolean,
    showDialpad: Boolean,
    currentDestination: MainDestination,
    nowMillis: Long,
    lastExitBackMillis: Long,
    exitConfirmWindowMillis: Long = 2000L
): MainBackResolution = when {
    showPosterStudio -> MainBackResolution.CLOSE_POSTER_STUDIO
    showSettingsScreen -> MainBackResolution.CLOSE_SETTINGS
    showSpamShield -> MainBackResolution.CLOSE_SPAM_SHIELD
    showRemindersSheet -> MainBackResolution.CLOSE_REMINDERS
    showSearchScreen -> MainBackResolution.CLOSE_SEARCH
    showDialpad -> MainBackResolution.CLOSE_DIALPAD
    currentDestination != MainDestination.RECENTS -> MainBackResolution.NAVIGATE_TO_RECENTS
    lastExitBackMillis > 0L && (nowMillis - lastExitBackMillis) in 0L..exitConfirmWindowMillis ->
        MainBackResolution.EXIT_APP
    else -> MainBackResolution.PROMPT_EXIT_APP
}

/**
 * Registers Android 14+ predictive back handling and returns a [Modifier] that interactively scales
 * and translates the screen under gesture-navigation back swipes while executing [onBack] cleanly
 * on gesture completion or 3-button Back presses.
 */
@Composable
fun rememberPredictiveBackModifier(
    enabled: Boolean = true,
    onBack: () -> Unit
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    var dragProgress by remember { mutableFloatStateOf(0f) }

    PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { event ->
                dragProgress = event.progress
            }
            dragProgress = 0f
            onBack()
        } catch (e: CancellationException) {
            dragProgress = 0f
            throw e
        }
    }

    return Modifier.graphicsLayer {
        if (!reducedMotion && dragProgress > 0f) {
            val p = dragProgress.coerceIn(0f, 1f)
            val s = 1f - p * 0.055f
            scaleX = s
            scaleY = s
            translationX = size.width * p * 0.14f
        }
    }
}

@Composable
fun FloatingDialerNavigation(
    selectedDestination: MainDestination,
    hapticEnabled: Boolean = true,
    onSelectDestination: (MainDestination) -> Unit,
    onOpenDialpad: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    layoutMode: RecentsLayoutMode = RecentsLayoutMode.CLASSIC
) {
    val palette = LocalAuraPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val bottomBackdrop = remember(palette.callBackground) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.45f to palette.callBackground.copy(alpha = 0.68f),
            1.0f to palette.callBackground.copy(alpha = 0.96f)
        )
    }

    val navTabs = remember(layoutMode) {
        when (layoutMode) {
            RecentsLayoutMode.CLASSIC -> listOf(
                MainDestination.FAVOURITES to "Favourites",
                MainDestination.RECENTS to "Recent",
                MainDestination.CONTACTS to "Contacts",
                MainDestination.KEYPAD to "Keypad",
                MainDestination.VOICEMAIL to "Voicemail"
            )
            RecentsLayoutMode.UNIFIED -> listOf(
                MainDestination.RECENTS to "Calls",
                MainDestination.CONTACTS to "Contacts",
                MainDestination.KEYPAD to "Keypad"
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bottomBackdrop)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Floating pill navigation bar matching R01 (5 tabs Classic) / R19 (3 tabs Unified)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .clip(CircleShape)
                    .background(palette.floatingNav)
                    .border(0.5.dp, palette.subtleOutline, CircleShape)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("floating_nav_bar"),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navTabs.forEach { (dest, label) ->
                    val isSelected = dest == selectedDestination
                    val tabInteraction = remember { MutableInteractionSource() }
                    val pressed by tabInteraction.collectIsPressedAsState()

                    val capsuleColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> palette.selectedNav
                            pressed -> palette.interactiveSurface.copy(alpha = 0.55f)
                            else -> Color.Transparent
                        },
                        animationSpec = tween(if (reducedMotion) 1 else 140),
                        label = "NavCapsuleColor"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (isSelected) palette.characterPink else palette.primaryText,
                        animationSpec = tween(if (reducedMotion) 1 else 140),
                        label = "NavContentTint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .then(
                                if (dest == MainDestination.KEYPAD) Modifier.testTag("nav_dialpad_fab")
                                else Modifier
                            )
                            .tactilePressScale(tabInteraction, reducedMotion, pressedScale = 0.96f)
                            .clip(CircleShape)
                            .background(capsuleColor)
                            .clickable(
                                interactionSource = tabInteraction,
                                indication = null,
                                onClick = {
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!isSelected) {
                                        onSelectDestination(dest)
                                    }
                                }
                            )
                            .semantics {
                                selected = isSelected
                                role = Role.Tab
                                contentDescription = label
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            when (dest) {
                                MainDestination.KEYPAD -> DotGridKeypadIcon(
                                    color = contentTint,
                                    size = 18.dp
                                )
                                else -> {
                                    val iconRes = when (dest) {
                                        MainDestination.FAVOURITES -> if (isSelected) R.drawable.ic_line_star_filled else R.drawable.ic_line_star
                                        MainDestination.RECENTS -> if (isSelected) R.drawable.ic_line_recent_selected else R.drawable.ic_line_recent
                                        MainDestination.CONTACTS -> if (isSelected) R.drawable.ic_line_contacts_selected else R.drawable.ic_line_contacts
                                        MainDestination.VOICEMAIL -> R.drawable.ic_line_voicemail
                                        MainDestination.KEYPAD -> R.drawable.ic_line_keypad
                                    }
                                    LineIcon(
                                        iconRes = iconRes,
                                        contentDescription = null,
                                        tint = contentTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                fontFamily = NeutralSansFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) palette.characterPink else palette.secondaryText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }

            // Unified Layout detached circular Search button (matches R19)
            if (layoutMode == RecentsLayoutMode.UNIFIED) {
                val searchInteraction = remember { MutableInteractionSource() }
                val searchPressed by searchInteraction.collectIsPressedAsState()
                val searchBg by animateColorAsState(
                    targetValue = if (searchPressed) palette.interactiveSurface else palette.floatingNav,
                    animationSpec = tween(if (reducedMotion) 1 else 90),
                    label = "SearchNavBg"
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .testTag("nav_search_fab")
                        .tactilePressScale(searchInteraction, reducedMotion, pressedScale = 0.94f, durationMs = 80)
                        .clip(CircleShape)
                        .background(searchBg)
                        .border(0.5.dp, palette.subtleOutline, CircleShape)
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            onClick = {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSearch()
                            }
                        )
                        .semantics {
                            contentDescription = "Search contacts and numbers"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_search,
                        contentDescription = null,
                        tint = palette.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
