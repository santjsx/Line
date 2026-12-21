package com.aura.phone.ui.contacts

import com.aura.phone.core.designsystem.theme.accentStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.R
import com.aura.phone.core.contacts.ContactWriteOperations
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.SegmentedListItem
import com.aura.phone.core.designsystem.components.ViceCircleIconButton
import com.aura.phone.core.designsystem.components.ViceInlineSearchBar
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.core.designsystem.theme.BottomSheetTopShape
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.search.T9SearchEngine

internal fun filterContactsForNumberPicker(
    contacts: List<ContactItem>,
    query: String
): List<ContactItem> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return contacts
    val foldedQuery = T9SearchEngine.foldForSearch(trimmed)
    val queryDigits = trimmed.filter { it.isDigit() }
    return contacts.filter { contact ->
        val foldedName = T9SearchEngine.foldForSearch(contact.displayName)
        (foldedQuery.isNotEmpty() && foldedName.contains(foldedQuery)) ||
            contact.phones.any { phone ->
                phone.number.contains(trimmed, ignoreCase = true) ||
                    (queryDigits.isNotEmpty() && (
                        phone.number.filter { it.isDigit() }.contains(queryDigits) ||
                            phone.normalizedNumber.filter { it.isDigit() }.contains(queryDigits)
                        ))
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddNumberOptionsSheet(
    phoneNumber: String,
    onCreateNew: () -> Unit,
    onAddToExisting: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val cleanNumber = phoneNumber.trim()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.bottomSheet,
        shape = BottomSheetTopShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .modalTouchBoundary()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("add_number_options_sheet")
        ) {
            Text(
                text = "Save number",
                fontFamily = EditorialSerifFamily,
                fontSize = 24.sp,
                style = accentStyle(palette.primaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (cleanNumber.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = cleanNumber,
                    fontFamily = NeutralSansFamily,
                    fontSize = 13.5.sp,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SegmentedListItem(
                    index = 0,
                    count = 2,
                    containerColor = palette.primarySurface,
                    onClick = onCreateNew
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("option_create_new_contact"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LineIcon(
                            iconRes = R.drawable.ic_line_person_add,
                            contentDescription = null,
                            tint = palette.characterPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Create new contact",
                            fontFamily = NeutralSansFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            style = accentStyle(palette.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SegmentedListItem(
                    index = 1,
                    count = 2,
                    containerColor = palette.primarySurface,
                    onClick = onAddToExisting
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("option_add_to_existing_contact"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LineIcon(
                            iconRes = R.drawable.ic_line_contacts,
                            contentDescription = null,
                            tint = palette.primaryText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Add to existing contact",
                            fontFamily = NeutralSansFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            style = accentStyle(palette.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectExistingContactSheet(
    contacts: List<ContactItem>,
    pendingNumber: String,
    hasContactsPermission: Boolean = true,
    showContactPhotos: Boolean = true,
    useDotMatrixAvatars: Boolean = true,
    isSelectingContact: Boolean = false,
    onRequestPermission: () -> Unit = {},
    onSelectContact: (ContactItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val context = LocalContext.current
    val defaultRegionIso = remember(context) { ContactWriteOperations.resolveDefaultCountryIso(context) }
    var query by rememberSaveable { mutableStateOf("") }
    val filteredContacts = remember(contacts, query) {
        filterContactsForNumberPicker(contacts, query)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                .testTag("select_existing_contact_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add to contact",
                        fontFamily = EditorialSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 22.sp,
                        style = accentStyle(palette.primaryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (pendingNumber.isNotBlank()) {
                        Text(
                            text = pendingNumber.trim(),
                            fontFamily = NeutralSansFamily,
                            fontSize = 12.5.sp,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_close,
                    contentDescription = "Close contact picker",
                    visualSize = 38.dp,
                    onClick = onDismiss
                )
            }

            if (!hasContactsPermission) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Contacts permission required",
                        fontFamily = NeutralSansFamily,
                        fontSize = 15.sp,
                        style = accentStyle(palette.primaryText)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    VicePillButton(
                        label = "Grant Access",
                        onClick = onRequestPermission
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                ViceInlineSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search name or number",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("existing_contact_search_field")
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    when {
                        contacts.isEmpty() -> {
                            item(key = "empty_contacts") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No contacts available",
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 14.sp,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }
                        filteredContacts.isEmpty() -> {
                            item(key = "no_search_results") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching contacts",
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 14.sp,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }
                        else -> {
                            itemsIndexed(
                                items = filteredContacts,
                                key = { _, c -> "existing_${c.id}_${c.lookupKey}" }
                            ) { _, contact ->
                                val alreadyHasNumber = remember(contact.phones, pendingNumber, defaultRegionIso) {
                                    pendingNumber.isNotBlank() && ContactWriteOperations.findDuplicateNumberInContact(
                                        existingNumbers = contact.phones.map { it.normalizedNumber.ifBlank { it.number } } +
                                            contact.phones.map { it.number },
                                        candidateNumber = pendingNumber,
                                        defaultRegionIso = defaultRegionIso
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isSelectingContact, role = Role.Button) {
                                            onSelectContact(contact)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 9.dp)
                                        .testTag("existing_contact_row_${contact.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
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
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 15.5.sp,
                                            style = accentStyle(palette.primaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val primaryNum = contact.primaryPhone?.number?.trim().orEmpty()
                                        if (primaryNum.isNotBlank()) {
                                            Text(
                                                text = primaryNum,
                                                fontFamily = NeutralSansFamily,
                                                fontSize = 12.5.sp,
                                                color = palette.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (alreadyHasNumber) {
                                        Text(
                                            text = "Saved",
                                            fontFamily = NeutralSansFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.tertiaryText,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
