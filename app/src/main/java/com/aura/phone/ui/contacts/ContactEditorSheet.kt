package com.aura.phone.ui.contacts

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.aura.phone.R
import com.aura.phone.core.contacts.ContactAccountManager
import com.aura.phone.core.contacts.ContactAccountOption
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.contacts.EditableContactDraft
import com.aura.phone.core.contacts.EditableContactEmail
import com.aura.phone.core.contacts.EditableContactPhone
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.SegmentedListItem
import com.aura.phone.core.designsystem.components.SheetGroupedSurface
import com.aura.phone.core.designsystem.components.SheetHairlineDivider
import com.aura.phone.core.designsystem.components.ViceCircleIconButton
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.core.designsystem.components.safeNavigationAndImePadding
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.ViceColors
import com.aura.phone.core.designsystem.theme.vicePageBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val EDITOR_EMOJI_AVATARS = listOf(
    "🌴", "🕶️", "⚡", "🔥", "🎧", "🚗", "💎", "🌊", "💜", "👑", "🚀", "🎸"
)

/**
 * Full-screen contact editor overlay (R13, R16, R17) with R11 photo crop & filter suggestions,
 * grouped dark-glass field cards, red/green inline add/remove pills, ringtone picker, and
 * full ContactsContract batch persistence across device, SIM, and synced accounts.
 */
@Composable
fun ContactEditorOverlay(
    initialDraft: EditableContactDraft,
    contactsRepository: ContactsRepository,
    defaultAccountName: String = "",
    defaultAccountType: String = "",
    hasDefaultAccountChoice: Boolean = false,
    onSaved: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = initialDraft.contactId != null

    var availableAccounts by remember { mutableStateOf<List<ContactAccountOption>>(emptyList()) }
    var selectedAccount by remember {
        mutableStateOf(
            ContactAccountOption(
                name = initialDraft.accountName,
                type = initialDraft.accountType,
                label = if (initialDraft.accountType.isBlank()) "Device only" else initialDraft.accountName
            )
        )
    }
    var showAccountPicker by remember { mutableStateOf(false) }

    LaunchedEffect(initialDraft.contactId, defaultAccountName, defaultAccountType, hasDefaultAccountChoice) {
        val loaded = withContext(Dispatchers.IO) {
            val base = ContactAccountManager.getAvailableAccounts(context)
            val options = if (isEditing) {
                ContactAccountManager.withExistingAccount(base, initialDraft.accountName, initialDraft.accountType)
            } else {
                base
            }
            val cloudDefault = ContactAccountManager.getSystemCloudDefaultAccount(context)
            val idx = if (isEditing) {
                options.indexOfFirst {
                    it.name == initialDraft.accountName && it.type == initialDraft.accountType
                }.coerceAtLeast(0)
            } else {
                ContactAccountManager.selectInitialAccountIndex(
                    accounts = options,
                    savedName = defaultAccountName,
                    savedType = defaultAccountType,
                    hasSavedChoice = hasDefaultAccountChoice,
                    cloudDefaultName = cloudDefault?.name,
                    cloudDefaultType = cloudDefault?.type
                )
            }
            options to options.getOrNull(idx)
        }
        availableAccounts = loaded.first
        loaded.second?.let { selectedAccount = it }
    }

    var prefix by remember(initialDraft) { mutableStateOf(initialDraft.prefix) }
    var firstName by remember(initialDraft) { mutableStateOf(initialDraft.firstName) }
    var middleName by remember(initialDraft) { mutableStateOf(initialDraft.middleName) }
    var surname by remember(initialDraft) { mutableStateOf(initialDraft.surname) }
    var suffix by remember(initialDraft) { mutableStateOf(initialDraft.suffix) }
    var nickname by remember(initialDraft) { mutableStateOf(initialDraft.nickname) }
    var showMoreNameFields by remember(initialDraft) {
        mutableStateOf(
            initialDraft.prefix.isNotBlank() ||
                initialDraft.middleName.isNotBlank() ||
                initialDraft.suffix.isNotBlank() ||
                initialDraft.nickname.isNotBlank()
        )
    }

    var phones by remember(initialDraft) { mutableStateOf(initialDraft.phones) }
    var emails by remember(initialDraft) { mutableStateOf(initialDraft.emails) }
    var company by remember(initialDraft) { mutableStateOf(initialDraft.company) }
    var jobTitle by remember(initialDraft) { mutableStateOf(initialDraft.jobTitle) }
    var pronouns by remember(initialDraft) { mutableStateOf(initialDraft.pronouns) }
    var showPronounsField by remember(initialDraft) { mutableStateOf(initialDraft.pronouns.isNotBlank()) }
    var address by remember(initialDraft) { mutableStateOf(initialDraft.address) }
    var showAddressField by remember(initialDraft) { mutableStateOf(initialDraft.address.isNotBlank()) }
    var birthday by remember(initialDraft) { mutableStateOf(initialDraft.birthday) }
    var showBirthdayField by remember(initialDraft) { mutableStateOf(initialDraft.birthday.isNotBlank()) }
    var customDate by remember(initialDraft) { mutableStateOf(initialDraft.customDate) }
    var showDateField by remember(initialDraft) { mutableStateOf(initialDraft.customDate.isNotBlank()) }
    var relatedName by remember(initialDraft) { mutableStateOf(initialDraft.relatedName) }
    var showRelatedField by remember(initialDraft) { mutableStateOf(initialDraft.relatedName.isNotBlank()) }
    var socialProfile by remember(initialDraft) { mutableStateOf(initialDraft.socialProfile) }
    var showSocialField by remember(initialDraft) { mutableStateOf(initialDraft.socialProfile.isNotBlank()) }
    var instantMessage by remember(initialDraft) { mutableStateOf(initialDraft.instantMessage) }
    var showImField by remember(initialDraft) { mutableStateOf(initialDraft.instantMessage.isNotBlank()) }
    var notes by remember(initialDraft) { mutableStateOf(initialDraft.notes) }
    var customRingtoneUri by remember(initialDraft) { mutableStateOf(initialDraft.customRingtoneUri) }

    var previewPhotoUri by remember(initialDraft) { mutableStateOf(initialDraft.photoUri) }
    var photoBytes by remember(initialDraft) { mutableStateOf(initialDraft.photoBytes) }
    var removePhoto by remember(initialDraft) { mutableStateOf(false) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var showEmojiAvatarDialog by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val ringtoneLabel = remember(customRingtoneUri) {
        val raw = customRingtoneUri?.takeIf { it.isNotBlank() } ?: return@remember "Default"
        runCatching {
            RingtoneManager.getRingtone(context, Uri.parse(raw))?.getTitle(context)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Custom"
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            customRingtoneUri = picked?.toString()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            pendingCropUri = uri
        }
    }

    val canSave = !isSaving && (
        firstName.isNotBlank() ||
            surname.isNotBlank() ||
            nickname.isNotBlank() ||
            company.isNotBlank() ||
            phones.any { it.number.isNotBlank() } ||
            emails.any { it.address.isNotBlank() }
        )

    fun performSave() {
        if (!canSave) return
        val hasWritePerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasWritePerm) {
            Toast.makeText(context, "Contacts write permission required", Toast.LENGTH_SHORT).show()
            return
        }
        isSaving = true
        val draft = initialDraft.copy(
            accountName = selectedAccount.name,
            accountType = selectedAccount.type,
            prefix = prefix.trim(),
            firstName = firstName.trim(),
            middleName = middleName.trim(),
            surname = surname.trim(),
            suffix = suffix.trim(),
            nickname = nickname.trim(),
            phones = phones,
            emails = emails,
            company = company.trim(),
            jobTitle = jobTitle.trim(),
            address = address.trim(),
            notes = notes.trim(),
            pronouns = pronouns.trim(),
            birthday = birthday.trim(),
            customDate = customDate.trim(),
            relatedName = relatedName.trim(),
            socialProfile = socialProfile.trim(),
            instantMessage = instantMessage.trim(),
            photoUri = previewPhotoUri,
            photoBytes = photoBytes,
            removePhoto = removePhoto,
            customRingtoneUri = customRingtoneUri
        )
        scope.launch {
            val savedId: Long? = if (isEditing) {
                if (contactsRepository.updateContact(draft)) initialDraft.contactId else null
            } else {
                contactsRepository.createContact(draft)
            }
            isSaving = false
            if (savedId != null) {
                Toast.makeText(context, if (isEditing) "Contact updated" else "Contact created", Toast.LENGTH_SHORT).show()
                onSaved(savedId)
            } else {
                Toast.makeText(
                    context,
                    if (isEditing) "Failed to update contact" else "Failed to create contact",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val predictiveBackMod = com.aura.phone.ui.navigation.rememberPredictiveBackModifier(enabled = !isSaving) {
        if (pendingCropUri != null) {
            pendingCropUri = null
        } else if (!isSaving) {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .modalTouchBoundary()
            .then(predictiveBackMod)
            .vicePageBackground()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .safeNavigationAndImePadding()
        ) {
            // R13 Header Bar: Close circle — Title — Pink Save/Done pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_close,
                    contentDescription = "Close editor",
                    visualSize = 40.dp,
                    onClick = { if (!isSaving) onDismiss() }
                )
                Text(
                    text = if (isEditing) "Edit contact" else "New Contact",
                    fontFamily = EditorialSerifFamily,
                    fontSize = 21.sp,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                VicePillButton(
                    label = if (isSaving) "Saving…" else "Save",
                    enabled = canSave,
                    containerColor = if (canSave) palette.characterPink else palette.secondarySurface,
                    contentColor = if (canSave) palette.background else palette.tertiaryText,
                    showBorder = false,
                    onClick = { performSave() }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // R13 Avatar Stage + Add/Change Photo Pill + Account badge
                item(key = "avatar_and_account") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(palette.secondarySurface)
                                .border(1.dp, palette.subtleOutline, CircleShape)
                                .clickable(role = Role.Button) { showPhotoSourceDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            if (!removePhoto && !previewPhotoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = previewPhotoUri,
                                    contentDescription = "Contact photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                ContactAvatar(
                                    displayName = firstName.ifBlank { surname }.ifBlank { "?" },
                                    photoUri = null,
                                    size = 104.dp,
                                    useDotMatrix = false
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val hasPhoto = !removePhoto && !previewPhotoUri.isNullOrBlank()
                        VicePillButton(
                            label = if (hasPhoto) "Change photo" else "Add Photo",
                            onClick = { showPhotoSourceDialog = true }
                        )

                        if (!isEditing && availableAccounts.size > 1) {
                            Spacer(Modifier.height(12.dp))
                            SheetGroupedSurface {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) { showAccountPicker = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Save to", fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.secondaryText)
                                    Text(
                                        text = "${selectedAccount.label} ›",
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else if (isEditing) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Account: ${selectedAccount.label}",
                                fontFamily = NeutralSansFamily,
                                fontSize = 12.sp,
                                color = palette.tertiaryText
                            )
                        }
                    }
                }

                // R13 Grouped Name & Company Card
                item(key = "name_fields") {
                    SheetGroupedSurface {
                        InlinePillField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            placeholder = "First name"
                        )
                        SheetHairlineDivider()
                        InlinePillField(
                            value = surname,
                            onValueChange = { surname = it },
                            placeholder = "Last name"
                        )
                        SheetHairlineDivider()
                        InlinePillField(
                            value = company,
                            onValueChange = { company = it },
                            placeholder = "Company"
                        )
                        AnimatedVisibility(visible = showMoreNameFields) {
                            Column {
                                SheetHairlineDivider()
                                InlinePillField(value = prefix, onValueChange = { prefix = it }, placeholder = "Prefix")
                                SheetHairlineDivider()
                                InlinePillField(value = middleName, onValueChange = { middleName = it }, placeholder = "Middle name")
                                SheetHairlineDivider()
                                InlinePillField(value = suffix, onValueChange = { suffix = it }, placeholder = "Suffix")
                                SheetHairlineDivider()
                                InlinePillField(value = nickname, onValueChange = { nickname = it }, placeholder = "Nickname")
                                SheetHairlineDivider()
                                InlinePillField(value = jobTitle, onValueChange = { jobTitle = it }, placeholder = "Job title")
                            }
                        }
                        SheetHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { showMoreNameFields = !showMoreNameFields }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showMoreNameFields) "Hide extra name fields" else "Prefix, middle, suffix, title",
                                fontFamily = NeutralSansFamily,
                                fontSize = 13.5.sp,
                                color = palette.oceanAqua
                            )
                            LineIcon(
                                iconRes = if (showMoreNameFields) R.drawable.ic_line_chevron_up else R.drawable.ic_line_chevron_down,
                                contentDescription = null,
                                tint = palette.oceanAqua,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // R13/R16 Phone Numbers Card (Red (-) remove + type label + green (+) add phone)
                item(key = "phone_fields") {
                    SheetGroupedSurface {
                        phones.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorCircleMinusButton(
                                    contentDescription = "Remove phone",
                                    onClick = { phones = phones.toMutableList().also { it.removeAt(idx) } }
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${phoneTypeLabel(entry.type).lowercase()} ›",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.characterPink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val nextType = cyclePhoneType(entry.type)
                                            phones = phones.toMutableList().also { it[idx] = entry.copy(type = nextType) }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .width(0.75.dp)
                                        .height(22.dp)
                                        .background(palette.subtleOutline)
                                )
                                BareInlineField(
                                    value = entry.number,
                                    onValueChange = { newVal ->
                                        phones = phones.toMutableList().also { it[idx] = entry.copy(number = newVal) }
                                    },
                                    placeholder = "Phone",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            SheetHairlineDivider()
                        }
                        EditorAddPlusRow(label = "add phone") {
                            phones = phones + EditableContactPhone("")
                        }
                    }
                }

                // R13/R16 Emails Card
                item(key = "email_fields") {
                    SheetGroupedSurface {
                        emails.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorCircleMinusButton(
                                    contentDescription = "Remove email",
                                    onClick = { emails = emails.toMutableList().also { it.removeAt(idx) } }
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${emailTypeLabel(entry.type).lowercase()} ›",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.characterPink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val nextType = cycleEmailType(entry.type)
                                            emails = emails.toMutableList().also { it[idx] = entry.copy(type = nextType) }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .width(0.75.dp)
                                        .height(22.dp)
                                        .background(palette.subtleOutline)
                                )
                                BareInlineField(
                                    value = entry.address,
                                    onValueChange = { newVal ->
                                        emails = emails.toMutableList().also { it[idx] = entry.copy(address = newVal) }
                                    },
                                    placeholder = "Email",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            SheetHairlineDivider()
                        }
                        EditorAddPlusRow(label = "add email") {
                            emails = emails + EditableContactEmail("")
                        }
                    }
                }

                // R16 Pronouns Row Card
                item(key = "pronouns_card") {
                    SheetGroupedSurface {
                        if (showPronounsField) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorCircleMinusButton(
                                    contentDescription = "Remove pronouns",
                                    onClick = {
                                        pronouns = ""
                                        showPronounsField = false
                                    }
                                )
                                Spacer(Modifier.width(10.dp))
                                BareInlineField(
                                    value = pronouns,
                                    onValueChange = { pronouns = it },
                                    placeholder = "Pronouns (e.g. they/them)",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            EditorAddPlusRow(label = "add pronouns") { showPronounsField = true }
                        }
                    }
                }

                // R16 Ringtone Card
                item(key = "ringtone_card") {
                    SheetGroupedSurface {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(role = Role.Button) {
                                    val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                        customRingtoneUri?.takeIf { it.isNotBlank() }?.let { raw ->
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(raw))
                                        }
                                    }
                                    runCatching { ringtoneLauncher.launch(pickerIntent) }.onFailure {
                                        Toast.makeText(context, "Unable to open ringtone picker", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ringtone",
                                fontFamily = NeutralSansFamily,
                                fontSize = 15.sp,
                                color = palette.primaryText
                            )
                            Text(
                                text = "$ringtoneLabel ›",
                                fontFamily = NeutralSansFamily,
                                fontSize = 14.5.sp,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // R16/R17 Extended Fields: Address, Birthday, Date, Related Name, Social Profile, Instant Message
                item(key = "extended_fields") {
                    SheetGroupedSurface {
                        ExpandableContactDataRow(
                            expanded = showAddressField,
                            addLabel = "add address",
                            placeholder = "Street, City, Postal Code",
                            value = address,
                            onValueChange = { address = it },
                            onAdd = { showAddressField = true },
                            onRemove = {
                                address = ""
                                showAddressField = false
                            },
                            singleLine = false
                        )
                        SheetHairlineDivider()
                        ExpandableContactDataRow(
                            expanded = showBirthdayField,
                            addLabel = "add birthday",
                            placeholder = "Birthday (YYYY-MM-DD)",
                            value = birthday,
                            onValueChange = { birthday = it },
                            onAdd = { showBirthdayField = true },
                            onRemove = {
                                birthday = ""
                                showBirthdayField = false
                            }
                        )
                        SheetHairlineDivider()
                        ExpandableContactDataRow(
                            expanded = showDateField,
                            addLabel = "add date",
                            placeholder = "Anniversary or date (YYYY-MM-DD)",
                            value = customDate,
                            onValueChange = { customDate = it },
                            onAdd = { showDateField = true },
                            onRemove = {
                                customDate = ""
                                showDateField = false
                            }
                        )
                        SheetHairlineDivider()
                        ExpandableContactDataRow(
                            expanded = showRelatedField,
                            addLabel = "add related name",
                            placeholder = "Related person name",
                            value = relatedName,
                            onValueChange = { relatedName = it },
                            onAdd = { showRelatedField = true },
                            onRemove = {
                                relatedName = ""
                                showRelatedField = false
                            }
                        )
                        SheetHairlineDivider()
                        ExpandableContactDataRow(
                            expanded = showSocialField,
                            addLabel = "add social profile",
                            placeholder = "Profile URL or handle",
                            value = socialProfile,
                            onValueChange = { socialProfile = it },
                            onAdd = { showSocialField = true },
                            onRemove = {
                                socialProfile = ""
                                showSocialField = false
                            }
                        )
                        SheetHairlineDivider()
                        ExpandableContactDataRow(
                            expanded = showImField,
                            addLabel = "add instant message",
                            placeholder = "Instant message handle",
                            value = instantMessage,
                            onValueChange = { instantMessage = it },
                            onAdd = { showImField = true },
                            onRemove = {
                                instantMessage = ""
                                showImField = false
                            }
                        )
                    }
                }

                // R17 Notes Card
                item(key = "notes_card") {
                    SheetGroupedSurface {
                        InlinePillField(
                            value = notes,
                            onValueChange = { notes = it },
                            placeholder = "Notes",
                            singleLine = false
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }

        // R11 Full-Screen Photo Crop + Suggestions Overlay
        pendingCropUri?.let { cropUri ->
            ContactPhotoCropFilterSheet(
                imageUri = cropUri,
                onDismiss = { pendingCropUri = null },
                onChosen = { chosenBytes, previewOut ->
                    photoBytes = chosenBytes
                    previewPhotoUri = previewOut ?: cropUri.toString()
                    removePhoto = false
                    pendingCropUri = null
                }
            )
        }
    }

    if (showAccountPicker) {
        AlertDialog(
            onDismissRequest = { showAccountPicker = false },
            containerColor = palette.bottomSheet,
            title = { Text("Save contact to", fontFamily = EditorialSerifFamily, color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    availableAccounts.forEachIndexed { idx, opt ->
                        SegmentedListItem(
                            index = idx,
                            count = availableAccounts.size,
                            onClick = {
                                selectedAccount = opt
                                showAccountPicker = false
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(opt.label, fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.primaryText)
                                if (opt == selectedAccount) {
                                    Text("Active", fontFamily = NeutralSansFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.characterPink)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountPicker = false }) {
                    Text("Close", color = palette.secondaryText)
                }
            }
        )
    }

    if (showPhotoSourceDialog) {
        val hasExisting = !removePhoto && !previewPhotoUri.isNullOrBlank()
        val count = if (hasExisting) 4 else 3
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            containerColor = palette.bottomSheet,
            title = { Text("Contact photo", fontFamily = EditorialSerifFamily, color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SegmentedListItem(
                        index = 0,
                        count = count,
                        onClick = {
                            showPhotoSourceDialog = false
                            galleryLauncher.launch("image/*")
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            LineIcon(R.drawable.ic_line_photo, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Choose from gallery", fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.primaryText)
                        }
                    }
                    SegmentedListItem(
                        index = 1,
                        count = count,
                        onClick = {
                            showPhotoSourceDialog = false
                            val photoDir = File(context.cacheDir, "contact_photos").apply { mkdirs() }
                            val file = File(photoDir, "capture_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            LineIcon(R.drawable.ic_line_camera, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Take photo", fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.primaryText)
                        }
                    }
                    SegmentedListItem(
                        index = 2,
                        count = count,
                        onClick = {
                            showPhotoSourceDialog = false
                            showEmojiAvatarDialog = true
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            LineIcon(R.drawable.ic_line_style, contentDescription = null, tint = palette.characterPink, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Choose emoji avatar", fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.primaryText)
                        }
                    }
                    if (hasExisting) {
                        SegmentedListItem(
                            index = 3,
                            count = count,
                            onClick = {
                                showPhotoSourceDialog = false
                                previewPhotoUri = null
                                photoBytes = null
                                removePhoto = true
                            }
                        ) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                LineIcon(R.drawable.ic_line_delete, contentDescription = null, tint = palette.missedCallRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(12.dp))
                                Text("Remove photo", fontFamily = NeutralSansFamily, fontSize = 14.sp, color = palette.missedCallRed)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoSourceDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    if (showEmojiAvatarDialog) {
        AlertDialog(
            onDismissRequest = { showEmojiAvatarDialog = false },
            containerColor = palette.bottomSheet,
            title = { Text("Choose emoji avatar", fontFamily = EditorialSerifFamily, color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EDITOR_EMOJI_AVATARS.chunked(4).forEach { rowEmojis ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            rowEmojis.forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(palette.secondarySurface)
                                        .border(0.75.dp, palette.subtleOutline, CircleShape)
                                        .clickable(role = Role.Button) {
                                            showEmojiAvatarDialog = false
                                            val bgArgb = ViceColors.DeepTwilightIndigo.toArgb()
                                            scope.launch {
                                                val (bytes, uriOut) = withContext(Dispatchers.Default) {
                                                    renderTextBadgeAvatarJpeg(context, emoji, bgArgb, fontSizePx = 260f)
                                                }
                                                photoBytes = bytes
                                                previewPhotoUri = uriOut
                                                removePhoto = false
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEmojiAvatarDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun InlinePillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true
) {
    BareInlineField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        singleLine = singleLine,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (singleLine) 50.dp else 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )
}

@Composable
private fun BareInlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true
) {
    val palette = LocalAuraPalette.current
    Box(
        modifier = modifier,
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = NeutralSansFamily,
                fontSize = 15.5.sp,
                color = palette.tertiaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                fontFamily = NeutralSansFamily,
                fontSize = 15.5.sp,
                color = palette.primaryText
            ),
            cursorBrush = SolidColor(palette.characterPink),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EditorCircleMinusButton(
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = LocalAuraPalette.current
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(palette.missedCallRed)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(2.dp)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun EditorAddPlusRow(
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalAuraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.callGreen),
            contentAlignment = Alignment.Center
        ) {
            LineIcon(
                iconRes = R.drawable.ic_line_add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = 15.sp,
            color = palette.primaryText
        )
    }
}

@Composable
private fun ExpandableContactDataRow(
    expanded: Boolean,
    addLabel: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    singleLine: Boolean = true
) {
    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorCircleMinusButton(
                contentDescription = "Remove $placeholder",
                onClick = onRemove
            )
            Spacer(Modifier.width(10.dp))
            BareInlineField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder,
                singleLine = singleLine,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp)
            )
        }
    } else {
        EditorAddPlusRow(label = addLabel, onClick = onAdd)
    }
}

private fun phoneTypeLabel(type: Int): String = when (type) {
    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "Mobile"
    ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Home"
    ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "Work"
    ContactsContract.CommonDataKinds.Phone.TYPE_MAIN -> "Main"
    else -> "Other"
}

private fun cyclePhoneType(current: Int): Int = when (current) {
    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> ContactsContract.CommonDataKinds.Phone.TYPE_HOME
    ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> ContactsContract.CommonDataKinds.Phone.TYPE_WORK
    ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> ContactsContract.CommonDataKinds.Phone.TYPE_MAIN
    ContactsContract.CommonDataKinds.Phone.TYPE_MAIN -> ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
    else -> ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
}

private fun emailTypeLabel(type: Int): String = when (type) {
    ContactsContract.CommonDataKinds.Email.TYPE_HOME -> "Home"
    ContactsContract.CommonDataKinds.Email.TYPE_WORK -> "Work"
    else -> "Other"
}

private fun cycleEmailType(current: Int): Int = when (current) {
    ContactsContract.CommonDataKinds.Email.TYPE_HOME -> ContactsContract.CommonDataKinds.Email.TYPE_WORK
    ContactsContract.CommonDataKinds.Email.TYPE_WORK -> ContactsContract.CommonDataKinds.Email.TYPE_OTHER
    else -> ContactsContract.CommonDataKinds.Email.TYPE_HOME
}
