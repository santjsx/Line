package com.aura.phone.ui.call

import com.aura.phone.core.designsystem.theme.accentStyle
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.ViceColors
import com.aura.phone.core.model.CallSnapshot
import kotlin.math.roundToInt

/**
 * Compact Mode C incoming call banner rendered inside Line's non-call UI screens
 * without interrupting with a blocking full-screen Activity or duplicate heads-up notification.
 */
@Composable
fun IncomingCallBanner(
    call: CallSnapshot,
    modifier: Modifier = Modifier,
    photoUri: String? = null,
    useContactPhoto: Boolean = true,
    useDotMatrixAvatar: Boolean = false,
    reducedMotion: Boolean = false,
    isAnswerPending: Boolean = false,
    applyStatusBarPadding: Boolean = true,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 42.dp.toPx() }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val identity = remember(
        call.displayName,
        call.number,
        call.numberLabel,
        call.isSavedContact,
        call.networkCallerId
    ) { resolveCallerIdentity(call) }

    val simLabel = call.simAccount?.let { sim ->
        sim.label.takeIf { it.isNotBlank() } ?: "SIM ${sim.slotIndex + 1}"
    }
    val statusLine = buildString {
        append(if (isAnswerPending) "Answering…" else "Incoming call")
        if (!simLabel.isNullOrBlank()) {
            append(" · ")
            append(simLabel)
        }
    }
    val answerLabel = stringResource(R.string.action_answer)
    val declineLabel = stringResource(R.string.action_decline)

    var dragY by remember(call.id) { mutableFloatStateOf(0f) }
    var dragging by remember(call.id) { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = if (dragging != 0f || reducedMotion) tween(0) else spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "IncomingBannerSwipeY"
    )

    val cardBrush = Brush.verticalGradient(
        colors = listOf(
            LocalAuraPalette.current.elevatedSurface,
            LocalAuraPalette.current.primarySurface
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .offset { IntOffset(0, animatedDragY.roundToInt()) }
            .shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(22.dp))
            .background(cardBrush)
            .border(1.dp, ViceColors.HairlineSeparator, RoundedCornerShape(22.dp))
            .pointerInput(call.id) {
                detectVerticalDragGestures(
                    onDragStart = { dragging = 1f },
                    onDragCancel = {
                        dragging = 0f
                        dragY = 0f
                    },
                    onDragEnd = {
                        val shouldDismiss = dragY <= -dismissThresholdPx
                        dragging = 0f
                        dragY = 0f
                        if (shouldDismiss) {
                            currentOnDismiss()
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val next = (dragY + dragAmount).coerceAtMost(12f)
                        dragY = next
                        if (dragAmount < 0f) {
                            change.consume()
                        }
                    }
                )
            }
            .testTag("incoming_call_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onExpand)
                    .padding(end = 8.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Incoming call from ${identity.displayName}. Tap to open full-screen call controls or swipe up to hide."
                        customActions = listOf(
                            CustomAccessibilityAction(answerLabel) { onAnswer(); true },
                            CustomAccessibilityAction(declineLabel) { onDecline(); true },
                            CustomAccessibilityAction("Dismiss banner") { onDismiss(); true }
                        )
                    }
                    .testTag("incoming_banner_expand"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactAvatar(
                    displayName = identity.displayName,
                    photoUri = if (useContactPhoto) photoUri else null,
                    size = 44.dp,
                    useDotMatrix = useDotMatrixAvatar,
                    isUnknownNumber = identity.isUnknownNumber
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = identity.displayName,
                        fontFamily = NeutralSansFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = accentStyle(LocalAuraPalette.current.primaryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusLine,
                        fontFamily = NeutralSansFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ViceColors.AnswerCallGreen.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ViceColors.EndCallRed)
                        .clickable(role = Role.Button, onClick = onDecline)
                        .semantics {
                            contentDescription = declineLabel
                            role = Role.Button
                        }
                        .testTag("incoming_banner_decline"),
                    contentAlignment = Alignment.Center
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_call_end_filled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ViceColors.AnswerCallGreen)
                        .clickable(enabled = !isAnswerPending, role = Role.Button, onClick = onAnswer)
                        .semantics {
                            contentDescription = answerLabel
                            role = Role.Button
                        }
                        .testTag("incoming_banner_answer"),
                    contentAlignment = Alignment.Center
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_call_filled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}
