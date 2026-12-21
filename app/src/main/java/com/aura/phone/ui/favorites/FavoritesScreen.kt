package com.aura.phone.ui.favorites

import com.aura.phone.core.designsystem.theme.accentStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aura.phone.R
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.ViceCircleIconButton
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.core.designsystem.theme.BottomSheetTopShape
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.vicePageBackground
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.ui.contacts.consolidateDisplayPhones
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

internal fun sortFavoritesByPersistedOrder(
    favorites: List<ContactItem>,
    persistedOrder: List<Long>
): List<ContactItem> {
    if (persistedOrder.isEmpty() || favorites.size <= 1) return favorites
    val rank = HashMap<Long, Int>(persistedOrder.size)
    persistedOrder.forEachIndexed { idx, id -> rank[id] = idx }
    return favorites.sortedWith(compareBy<ContactItem> { rank[it.id] ?: Int.MAX_VALUE })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    contactsRepository: ContactsRepository,
    onCallClick: (number: String) -> Unit,
    modifier: Modifier = Modifier,
    allContacts: List<ContactItem> = emptyList(),
    callExtrasRepository: CallExtrasRepository? = null,
    showContactPhotos: Boolean = true,
    useDotMatrixAvatars: Boolean = true,
    applyStatusBarPadding: Boolean = true,
    onOpenContactDetail: (ContactItem) -> Unit = {}
) {
    val palette = LocalAuraPalette.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rawFavorites by remember(contactsRepository) {
        contactsRepository.getStarredContacts()
    }.collectAsState(initial = emptyList())
    val persistedOrder by (callExtrasRepository?.favoriteOrder?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val orderedFavorites = remember(rawFavorites, persistedOrder) {
        sortFavoritesByPersistedOrder(rawFavorites, persistedOrder)
    }

    var isEditMode by rememberSaveable { mutableStateOf(false) }
    var showFavoritePicker by remember { mutableStateOf(false) }
    var multiNumberTarget by remember { mutableStateOf<ContactItem?>(null) }
    var workingOrder by remember(orderedFavorites, isEditMode) { mutableStateOf(orderedFavorites) }
    val displayFavorites = if (isEditMode) workingOrder else orderedFavorites

    LaunchedEffect(orderedFavorites.size) {
        if (orderedFavorites.isEmpty() && isEditMode) {
            isEditMode = false
        }
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex || fromIndex !in workingOrder.indices || toIndex !in workingOrder.indices) return
        val mutable = workingOrder.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        workingOrder = mutable
        callExtrasRepository?.setFavoriteOrder(mutable.map { it.id })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .vicePageBackground()
    ) {
        // R23 / R24 Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditMode) {
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_check,
                    contentDescription = "Done editing favourites",
                    containerColor = palette.characterPink,
                    iconTint = palette.background,
                    showBorder = false,
                    onClick = { isEditMode = false }
                )
            } else {
                VicePillButton(
                    label = "Edit",
                    enabled = displayFavorites.isNotEmpty(),
                    onClick = { isEditMode = true }
                )
            }

            Text(
                text = "Favourites",
                fontFamily = NeutralSansFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                style = accentStyle(palette.primaryText)
            )

            if (isEditMode) {
                Spacer(modifier = Modifier.size(48.dp))
            } else {
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_add,
                    contentDescription = "Add favourite",
                    onClick = { showFavoritePicker = true }
                )
            }
        }

        if (displayFavorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_star,
                        contentDescription = null,
                        tint = palette.tertiaryText,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Favourites",
                        fontFamily = NeutralSansFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        style = accentStyle(palette.primaryText)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add contacts you call often for one-tap access.",
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.5.sp,
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    VicePillButton(
                        label = "Add Favourite",
                        emphasized = true,
                        onClick = { showFavoritePicker = true }
                    )
                }
            }
        } else {
            val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val rowHeightPx = with(LocalDensity.current) { 68.dp.toPx() }
            var draggedIndex by remember { mutableIntStateOf(-1) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = navBottomPad + 96.dp)
            ) {
                itemsIndexed(
                    items = displayFavorites,
                    key = { _, c -> "fav_tab_${c.id}_${c.lookupKey}" }
                ) { idx, contact ->
                    val isDragging = isEditMode && draggedIndex == idx
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                            .background(if (isDragging) palette.secondarySurface.copy(alpha = 0.9f) else Color.Transparent)
                    ) {
                        FavoriteListRow(
                            contact = contact,
                            isEditMode = isEditMode,
                            showContactPhotos = showContactPhotos,
                            useDotMatrixAvatars = useDotMatrixAvatars,
                            onCall = {
                                val callable = consolidateDisplayPhones(contact.phones).filter { it.number.isNotBlank() }
                                when {
                                    callable.isEmpty() -> onOpenContactDetail(contact)
                                    callable.size == 1 -> onCallClick(callable.first().number)
                                    else -> multiNumberTarget = contact
                                }
                            },
                            onInfo = { onOpenContactDetail(contact) },
                            onRemove = {
                                val updated = workingOrder.filterNot { it.id == contact.id }
                                workingOrder = updated
                                callExtrasRepository?.setFavoriteOrder(updated.map { it.id })
                                scope.launch { contactsRepository.toggleStar(contact.id, false) }
                            },
                            onMoveUp = if (idx > 0) ({ moveItem(idx, idx - 1) }) else null,
                            onMoveDown = if (idx < displayFavorites.lastIndex) ({ moveItem(idx, idx + 1) }) else null,
                            dragModifier = if (isEditMode) {
                                Modifier.pointerInput(contact.id, displayFavorites.size) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggedIndex = idx
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount
                                            val current = draggedIndex
                                            if (current in workingOrder.indices) {
                                                if (dragOffsetY > rowHeightPx * 0.6f && current < workingOrder.lastIndex) {
                                                    moveItem(current, current + 1)
                                                    draggedIndex = current + 1
                                                    dragOffsetY -= rowHeightPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (dragOffsetY < -rowHeightPx * 0.6f && current > 0) {
                                                    moveItem(current, current - 1)
                                                    draggedIndex = current - 1
                                                    dragOffsetY += rowHeightPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    )
                                }
                            } else Modifier
                        )
                        if (idx < displayFavorites.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = if (isEditMode) 112.dp else 68.dp, end = 16.dp)
                                    .height(0.5.dp)
                                    .background(palette.subtleOutline)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFavoritePicker) {
        val pickerContacts = remember(allContacts, rawFavorites) {
            if (allContacts.isNotEmpty()) allContacts else rawFavorites
        }
        var query by rememberSaveable { mutableStateOf("") }
        val filtered = remember(pickerContacts, query) {
            val q = query.trim()
            if (q.isEmpty()) pickerContacts else {
                pickerContacts.filter { c ->
                    c.displayName.contains(q, ignoreCase = true) ||
                        c.phones.any { it.number.contains(q, ignoreCase = true) }
                }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showFavoritePicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bottomSheet,
            shape = BottomSheetTopShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .modalTouchBoundary()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Favourites",
                        fontFamily = EditorialSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 22.sp,
                        style = accentStyle(palette.primaryText),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showFavoritePicker = false }, modifier = Modifier.size(48.dp)) {
                        LineIcon(R.drawable.ic_line_close, contentDescription = "Close", tint = palette.secondaryText)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search contacts", color = palette.tertiaryText, fontSize = 14.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.characterPink,
                        unfocusedBorderColor = palette.subtleOutline,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    itemsIndexed(filtered, key = { _, c -> "fav_pick_${c.id}_${c.lookupKey}" }) { _, contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) {
                                    scope.launch { contactsRepository.toggleStar(contact.id, !contact.isStarred) }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactAvatar(
                                displayName = contact.displayName,
                                photoUri = if (showContactPhotos) contact.photoUri else null,
                                size = 36.dp,
                                useDotMatrix = useDotMatrixAvatars
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.displayName,
                                    fontFamily = NeutralSansFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    style = accentStyle(palette.primaryText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                contact.primaryPhone?.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                                    Text(lbl, fontFamily = NeutralSansFamily, fontSize = 12.sp, color = palette.tertiaryText)
                                }
                            }
                            LineIcon(
                                iconRes = if (contact.isStarred) R.drawable.ic_line_star_filled else R.drawable.ic_line_star,
                                contentDescription = if (contact.isStarred) "Starred" else "Add to favourites",
                                tint = if (contact.isStarred) palette.accentPeach else palette.tertiaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    multiNumberTarget?.let { contact ->
        val phones = consolidateDisplayPhones(contact.phones).filter { it.number.isNotBlank() }
        AlertDialog(
            onDismissRequest = { multiNumberTarget = null },
            containerColor = palette.bottomSheet,
            title = { Text("Call ${contact.displayName}", fontFamily = EditorialSerifFamily, color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    phones.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    multiNumberTarget = null
                                    onCallClick(p.number)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.number, fontFamily = NeutralSansFamily, fontSize = 15.sp, color = palette.primaryText)
                                if (p.label.isNotBlank()) {
                                    Text(p.label, fontFamily = NeutralSansFamily, fontSize = 12.sp, color = palette.tertiaryText)
                                }
                            }
                            LineIcon(R.drawable.ic_line_call, contentDescription = null, tint = palette.characterPink, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { multiNumberTarget = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
fun FavoriteListRow(
    contact: ContactItem,
    onCall: () -> Unit,
    modifier: Modifier = Modifier,
    isEditMode: Boolean = false,
    showContactPhotos: Boolean = true,
    useDotMatrixAvatars: Boolean = true,
    onInfo: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    dragModifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val phoneLabel = contact.primaryPhone?.label?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT) ?: "MOBILE"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(
                if (!isEditMode) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = "Call ${contact.displayName}",
                        onClick = onCall
                    )
                } else Modifier
            )
            .padding(start = if (isEditMode) 6.dp else 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .semantics {
                contentDescription = if (isEditMode) contact.displayName else "Call favourite ${contact.displayName}"
                if (isEditMode) {
                    customActions = buildList {
                        onMoveUp?.let { add(CustomAccessibilityAction("Move up") { it(); true }) }
                        onMoveDown?.let { add(CustomAccessibilityAction("Move down") { it(); true }) }
                        onRemove?.let { add(CustomAccessibilityAction("Remove from favourites") { it(); true }) }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isEditMode && onRemove != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemove)
                    .semantics { contentDescription = "Remove ${contact.displayName}" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(palette.endCallRed),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .height(2.dp)
                            .background(Color.White)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
        }

        ContactAvatar(
            displayName = contact.displayName,
            photoUri = if (showContactPhotos) contact.photoUri else null,
            size = 40.dp,
            useDotMatrix = useDotMatrixAvatars
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                fontFamily = NeutralSansFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                style = accentStyle(palette.primaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LineIcon(
                    iconRes = R.drawable.ic_line_call,
                    contentDescription = null,
                    tint = palette.tertiaryText,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = phoneLabel,
                    fontFamily = NeutralSansFamily,
                    fontSize = 12.sp,
                    color = palette.tertiaryText,
                    maxLines = 1
                )
            }
        }

        if (isEditMode) {
            // R23 drag reorder handle (≡)
            Box(
                modifier = dragModifier
                    .size(48.dp)
                    .semantics { contentDescription = "Reorder ${contact.displayName}" },
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(palette.tertiaryText)
                        )
                    }
                }
            }
        } else {
            ViceCircleIconButton(
                iconRes = R.drawable.ic_line_info,
                contentDescription = "Details for ${contact.displayName}",
                visualSize = 30.dp,
                iconSize = 16.dp,
                containerColor = palette.secondarySurface,
                iconTint = palette.characterPink,
                showBorder = false,
                onClick = onInfo ?: onCall
            )
        }
    }
}
