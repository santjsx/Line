package com.aura.phone.core.contacts

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.screening.NormalizedPhoneIdentity
import com.aura.phone.core.screening.PhoneNumberNormalizer
import com.aura.phone.core.settings.ContactNameFormat
import java.util.Locale

data class EditableContactPhone(
    val number: String,
    val type: Int = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
    val label: String = "",
    val isPrimary: Boolean = false,
    val isSuperPrimary: Boolean = false
)

sealed interface AddPhoneResult {
    data class Success(val contactId: Long, val rawContactId: Long) : AddPhoneResult
    data object DuplicateInContact : AddPhoneResult
    data object InvalidNumber : AddPhoneResult
    data object ReadOnlyContact : AddPhoneResult
    data object ContactNotFound : AddPhoneResult
    data object PermissionDenied : AddPhoneResult
    data class Failed(val message: String) : AddPhoneResult
}

data class EditableContactEmail(
    val address: String,
    val type: Int = ContactsContract.CommonDataKinds.Email.TYPE_HOME,
    val label: String = ""
)

data class EditableContactDraft(
    val contactId: Long? = null,
    val rawContactId: Long? = null,
    val lookupKey: String? = null,
    val accountName: String = "",
    val accountType: String = "",
    val prefix: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val surname: String = "",
    val suffix: String = "",
    val nickname: String = "",
    val phones: List<EditableContactPhone> = listOf(EditableContactPhone("")),
    val emails: List<EditableContactEmail> = emptyList(),
    val company: String = "",
    val jobTitle: String = "",
    val address: String = "",
    val notes: String = "",
    val pronouns: String = "",
    val birthday: String = "",
    val customDate: String = "",
    val relatedName: String = "",
    val socialProfile: String = "",
    val instantMessage: String = "",
    val photoUri: String? = null,
    val photoBytes: ByteArray? = null,
    val removePhoto: Boolean = false,
    val customRingtoneUri: String? = null,
    val starred: Boolean = false
)

data class ContactDetailsFull(
    val contactId: Long,
    val lookupKey: String,
    val rawContactId: Long?,
    val displayName: String,
    val draft: EditableContactDraft,
    val isReadOnly: Boolean = false,
    val aggregatedPhoneNumbers: List<String> = emptyList()
)

internal data class RawContactRecord(
    val id: Long,
    val accountName: String,
    val accountType: String,
    val isReadOnly: Boolean,
    val deleted: Boolean = false
)

/**
 * Clean-room ContactsContract read/write batch helper scoped strictly to the target raw contact.
 */
internal object ContactWriteOperations {
    private const val TAG = "AuraContactWriteOps"
    private val READ_ONLY_MESSAGING_ADAPTERS = listOf(
        "whatsapp",
        "telegram",
        "viber",
        "signal",
        "tachyon",
        "wechat",
        "facebook",
        "orca",
        "jp.naver.line"
    )

    fun resolveDefaultCountryIso(context: Context?): String {
        val tm = context?.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val networkIso = runCatching { tm?.networkCountryIso?.trim() }.getOrNull().orEmpty()
        if (networkIso.length == 2) return networkIso.uppercase(Locale.ROOT)
        val simIso = runCatching { tm?.simCountryIso?.trim() }.getOrNull().orEmpty()
        if (simIso.length == 2) return simIso.uppercase(Locale.ROOT)
        return runCatching { Locale.getDefault().country.ifBlank { "US" } }
            .getOrDefault("US")
            .uppercase(Locale.ROOT)
    }

    fun validateNumberForSave(
        rawNumber: String,
        defaultRegionIso: String = resolveDefaultCountryIso(null)
    ): NormalizedPhoneIdentity? {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) return null
        val baseRaw = trimmed.substringBefore(',').substringBefore(';')
        // Reject pure non-numeric strings (e.g. "abc") before PhoneNumberSanitizer maps vanity letters to digits.
        if (baseRaw.none { it.isDigit() }) return null
        val norm = PhoneNumberNormalizer.normalize(trimmed, defaultRegionIso)
        if (norm.originalDialString.isBlank()) return null
        if (norm.isPrivateOrWithheld || norm.isInvalid) return null
        if (norm.digitsOnly.length < 3) return null
        if (norm.canonicalKey.isBlank() || norm.canonicalKey.startsWith("svc:")) return null
        return norm
    }

    fun areNumbersEquivalent(
        a: String,
        b: String,
        defaultRegionIso: String = resolveDefaultCountryIso(null)
    ): Boolean {
        val normA = PhoneNumberNormalizer.normalize(a, defaultRegionIso)
        val normB = PhoneNumberNormalizer.normalize(b, defaultRegionIso)
        if (normA.isPrivateOrWithheld || normB.isPrivateOrWithheld) return false
        if (normA.isInvalid || normB.isInvalid) return false
        return PhoneNumberNormalizer.areCanonicalKeysEquivalent(normA.canonicalKey, normB.canonicalKey)
    }

    fun findDuplicateNumberInContact(
        existingNumbers: Iterable<String>,
        candidateNumber: String,
        defaultRegionIso: String = resolveDefaultCountryIso(null)
    ): Boolean {
        if (candidateNumber.isBlank()) return false
        return existingNumbers.any { existing ->
            existing.isNotBlank() && areNumbersEquivalent(existing, candidateNumber, defaultRegionIso)
        }
    }

    fun findOtherContactWithNumber(
        contacts: List<ContactItem>,
        candidateNumber: String,
        excludeContactId: Long,
        defaultRegionIso: String = resolveDefaultCountryIso(null)
    ): ContactItem? {
        val validated = validateNumberForSave(candidateNumber, defaultRegionIso) ?: return null
        return contacts.firstOrNull { contact ->
            contact.id != excludeContactId && contact.phones.any { phone ->
                val raw = phone.normalizedNumber.ifBlank { phone.number }
                val phoneNorm = PhoneNumberNormalizer.normalize(raw, defaultRegionIso)
                val fallbackNorm = PhoneNumberNormalizer.normalize(phone.number, defaultRegionIso)
                PhoneNumberNormalizer.areCanonicalKeysEquivalent(validated.canonicalKey, phoneNorm.canonicalKey) ||
                    PhoneNumberNormalizer.areCanonicalKeysEquivalent(validated.canonicalKey, fallbackNorm.canonicalKey)
            }
        }
    }

    private fun isKnownMessagingAdapter(accountType: String): Boolean {
        if (accountType.isBlank()) return false
        val lower = accountType.lowercase(Locale.ROOT)
        return READ_ONLY_MESSAGING_ADAPTERS.any { token -> lower.contains(token) }
    }

    fun selectWritableRawContact(
        rawContacts: List<RawContactRecord>,
        uploadableAccountTypes: Set<String> = emptySet()
    ): RawContactRecord? {
        val writable = rawContacts.filter { !it.deleted && !it.isReadOnly }
        if (writable.isEmpty()) return null
        // Prefer device-local or upload-capable non-messaging accounts over third-party messaging adapters.
        return writable.firstOrNull { raw ->
            !isKnownMessagingAdapter(raw.accountType) && (
                ContactAccountManager.isDeviceStorageType(raw.accountType) ||
                    uploadableAccountTypes.isEmpty() ||
                    raw.accountType in uploadableAccountTypes
                )
        } ?: writable.firstOrNull { raw -> !isKnownMessagingAdapter(raw.accountType) }
            ?: writable.firstOrNull { raw ->
                uploadableAccountTypes.isNotEmpty() && raw.accountType in uploadableAccountTypes
            }
    }

    private fun queryUploadableAccountTypes(): Set<String> = runCatching {
        ContentResolver.getSyncAdapterTypes()
            .filter { it.authority == ContactsContract.AUTHORITY && it.supportsUploading() }
            .map { it.accountType }
            .toSet()
    }.getOrDefault(emptySet())

    fun formatStructuredName(
        prefix: String = "",
        firstName: String = "",
        middleName: String = "",
        surname: String = "",
        suffix: String = "",
        nickname: String = "",
        company: String = "",
        format: ContactNameFormat = ContactNameFormat.FIRST_SURNAME
    ): String {
        val pre = prefix.trim()
        val first = firstName.trim()
        val middle = middleName.trim()
        val family = surname.trim()
        val suf = suffix.trim()

        val assembled = when (format) {
            ContactNameFormat.FIRST_SURNAME -> listOf(pre, first, family, suf)
                .filter { it.isNotEmpty() }.joinToString(" ")
            ContactNameFormat.FIRST_MIDDLE_SURNAME -> listOf(pre, first, middle, family, suf)
                .filter { it.isNotEmpty() }.joinToString(" ")
            ContactNameFormat.SURNAME_COMMA_FIRST -> {
                val given = listOf(pre, first, middle, suf).filter { it.isNotEmpty() }.joinToString(" ")
                when {
                    family.isNotEmpty() && given.isNotEmpty() -> "$family, $given"
                    family.isNotEmpty() -> family
                    else -> given
                }
            }
            ContactNameFormat.SURNAME_FIRST -> listOf(family, first, suf)
                .filter { it.isNotEmpty() }.joinToString(" ")
            ContactNameFormat.SURNAME_FIRST_MIDDLE -> listOf(family, first, middle, suf)
                .filter { it.isNotEmpty() }.joinToString(" ")
        }
        return assembled.ifBlank {
            nickname.trim().ifBlank { company.trim() }
        }
    }

    fun loadFullContactDetails(context: Context, contactId: Long): ContactDetailsFull? {
        if (contactId <= 0L) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val resolver = context.contentResolver
        var lookupKey = ""
        var displayName = ""
        var photoUri: String? = null
        var ringtoneUri: String? = null
        var starred = false

        try {
            val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            resolver.query(
                contactUri,
                arrayOf(
                    ContactsContract.Contacts.LOOKUP_KEY,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.PHOTO_URI,
                    ContactsContract.Contacts.CUSTOM_RINGTONE,
                    ContactsContract.Contacts.STARRED
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                lookupKey = cursor.getString(0).orEmpty()
                displayName = cursor.getString(1).orEmpty()
                photoUri = cursor.getString(2)?.takeIf { it.isNotBlank() }
                ringtoneUri = cursor.getString(3)?.takeIf { it.isNotBlank() }
                starred = cursor.getInt(4) == 1
            } ?: return null
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading contact header", e)
            return null
        }

        val rawContacts = queryRawContacts(context, contactId)
        if (rawContacts.isEmpty()) return null

        val uploadableTypes = queryUploadableAccountTypes()
        val writableRaw = selectWritableRawContact(rawContacts, uploadableTypes)
        val isReadOnly = writableRaw == null
        val displayRaw = writableRaw ?: rawContacts.first()
        val rawContactId = displayRaw.id
        val accountName = displayRaw.accountName
        val accountType = displayRaw.accountType

        val aggregatedPhones = queryAggregatedPhoneNumbers(context, contactId)

        var prefix = ""
        var firstName = ""
        var middleName = ""
        var surname = ""
        var suffix = ""
        var nickname = ""
        val phones = mutableListOf<EditableContactPhone>()
        val emails = mutableListOf<EditableContactEmail>()
        var company = ""
        var jobTitle = ""
        var address = ""
        var notes = ""
        var pronouns = ""
        var birthday = ""
        var customDate = ""
        var relatedName = ""
        var socialProfile = ""
        var instantMessage = ""

        val dataSelection = "${ContactsContract.Data.RAW_CONTACT_ID} = ?"
        val dataArgs = arrayOf(rawContactId.toString())

        try {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA2,
                    ContactsContract.Data.DATA3,
                    ContactsContract.Data.DATA4,
                    ContactsContract.Data.DATA5,
                    ContactsContract.Data.DATA6,
                    ContactsContract.Data.DATA7,
                    ContactsContract.Data.IS_PRIMARY,
                    ContactsContract.Data.IS_SUPER_PRIMARY
                ),
                dataSelection,
                dataArgs,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val mime = cursor.getString(0) ?: continue
                    val d1 = cursor.getString(1).orEmpty()
                    val d2 = cursor.getString(2).orEmpty()
                    val d3 = cursor.getString(3).orEmpty()
                    val d4 = cursor.getString(4).orEmpty()
                    val d5 = cursor.getString(5).orEmpty()
                    val d6 = cursor.getString(6).orEmpty()
                    val d7 = cursor.getString(7).orEmpty()
                    val isPrimary = !cursor.isNull(8) && cursor.getInt(8) != 0
                    val isSuperPrimary = !cursor.isNull(9) && cursor.getInt(9) != 0
                    when (mime) {
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            if (firstName.isBlank()) firstName = d2
                            if (surname.isBlank()) surname = d3
                            if (prefix.isBlank()) prefix = d4
                            if (middleName.isBlank()) middleName = d5
                            if (suffix.isBlank()) suffix = d6
                            if (pronouns.isBlank()) pronouns = d7
                        }
                        ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE -> {
                            if (nickname.isBlank()) nickname = d1
                        }
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank()) {
                                val type = d2.toIntOrNull() ?: ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                                phones.add(
                                    EditableContactPhone(
                                        number = d1,
                                        type = type,
                                        label = d3,
                                        isPrimary = isPrimary,
                                        isSuperPrimary = isSuperPrimary
                                    )
                                )
                            }
                        }
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank()) {
                                val type = d2.toIntOrNull() ?: ContactsContract.CommonDataKinds.Email.TYPE_HOME
                                emails.add(EditableContactEmail(address = d1, type = type, label = d3))
                            }
                        }
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            if (company.isBlank()) company = d1
                            if (jobTitle.isBlank()) jobTitle = d4
                        }
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            if (address.isBlank()) address = d1
                        }
                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            if (notes.isBlank()) notes = d1
                        }
                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            val eventType = d2.toIntOrNull()
                            if (eventType == ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY && birthday.isBlank()) {
                                birthday = d1
                            } else if (customDate.isBlank()) {
                                customDate = d1
                            }
                        }
                        ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE -> {
                            if (relatedName.isBlank()) relatedName = d1
                        }
                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                            if (socialProfile.isBlank()) socialProfile = d1
                        }
                        ContactsContract.CommonDataKinds.Im.CONTENT_ITEM_TYPE -> {
                            if (instantMessage.isBlank()) instantMessage = d1
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading contact data rows", e)
        }

        val draft = EditableContactDraft(
            contactId = contactId,
            rawContactId = rawContactId,
            lookupKey = lookupKey,
            accountName = accountName,
            accountType = accountType,
            prefix = prefix,
            firstName = firstName,
            middleName = middleName,
            surname = surname,
            suffix = suffix,
            nickname = nickname,
            phones = phones.ifEmpty { listOf(EditableContactPhone("")) },
            emails = emails,
            company = company,
            jobTitle = jobTitle,
            address = address,
            notes = notes,
            pronouns = pronouns,
            birthday = birthday,
            customDate = customDate,
            relatedName = relatedName,
            socialProfile = socialProfile,
            instantMessage = instantMessage,
            photoUri = photoUri,
            customRingtoneUri = ringtoneUri,
            starred = starred
        )
        return ContactDetailsFull(
            contactId = contactId,
            lookupKey = lookupKey,
            rawContactId = rawContactId,
            displayName = displayName.ifBlank {
                formatStructuredName(prefix, firstName, middleName, surname, suffix, nickname, company)
            }.ifBlank { phones.firstOrNull()?.number ?: "Unnamed" },
            draft = draft,
            isReadOnly = isReadOnly,
            aggregatedPhoneNumbers = aggregatedPhones
        )
    }

    fun createContact(context: Context, draft: EditableContactDraft): Long? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val ops = ArrayList<ContentProviderOperation>()
        val rawBuilder = ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
        if (draft.accountName.isNotBlank() && draft.accountType.isNotBlank()) {
            rawBuilder.withValue(ContactsContract.RawContacts.ACCOUNT_NAME, draft.accountName)
            rawBuilder.withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, draft.accountType)
        } else {
            rawBuilder.withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
            rawBuilder.withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
        }
        rawBuilder.withValue(ContactsContract.RawContacts.STARRED, if (draft.starred) 1 else 0)
        ops.add(rawBuilder.build())

        appendDataInsertOps(
            ops = ops,
            rawContactBackRefIndex = 0,
            rawContactId = null,
            draft = draft,
            includePhoto = draft.photoBytes != null,
            defaultRegionIso = resolveDefaultCountryIso(context)
        )

        return try {
            val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            val rawUri = results.firstOrNull()?.uri ?: return null
            val rawId = ContentUris.parseId(rawUri)
            val contactId = queryContactIdForRawContact(context, rawId)
            if (contactId != null && (!draft.customRingtoneUri.isNullOrBlank() || draft.starred)) {
                updateContactFlags(context, contactId, draft.customRingtoneUri, draft.starred)
            }
            contactId
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating contact", e)
            null
        }
    }

    fun appendPhoneNumberToContact(
        context: Context,
        contactId: Long,
        rawContactId: Long?,
        phone: EditableContactPhone,
        defaultRegionIso: String = resolveDefaultCountryIso(context)
    ): AddPhoneResult {
        if (contactId <= 0L) return AddPhoneResult.ContactNotFound
        val hasRead = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val hasWrite = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!hasRead || !hasWrite) return AddPhoneResult.PermissionDenied

        val validated = validateNumberForSave(phone.number, defaultRegionIso)
            ?: return AddPhoneResult.InvalidNumber

        val rawContacts = try {
            queryRawContactsOrThrow(context, contactId)
        } catch (se: SecurityException) {
            return AddPhoneResult.PermissionDenied
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying raw contacts for $contactId", e)
            return AddPhoneResult.Failed(e.localizedMessage ?: "Failed to load contact")
        }
        if (rawContacts.isEmpty()) return AddPhoneResult.ContactNotFound

        val uploadableTypes = queryUploadableAccountTypes()
        val targetRaw = rawContactId?.let { requestedId ->
            rawContacts.firstOrNull { it.id == requestedId && !it.deleted && !it.isReadOnly }
        } ?: selectWritableRawContact(rawContacts, uploadableTypes)
            ?: return AddPhoneResult.ReadOnlyContact

        val existingNumbers = try {
            queryAggregatedPhoneNumbersOrThrow(context, contactId)
        } catch (se: SecurityException) {
            return AddPhoneResult.PermissionDenied
        } catch (e: Exception) {
            Log.e(TAG, "Failed checking existing numbers for $contactId", e)
            return AddPhoneResult.Failed(e.localizedMessage ?: "Failed to verify existing numbers")
        }
        if (findDuplicateNumberInContact(existingNumbers, validated.originalDialString, defaultRegionIso)) {
            return AddPhoneResult.DuplicateInContact
        }

        val insertBuilder = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValue(ContactsContract.Data.RAW_CONTACT_ID, targetRaw.id)
            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, validated.originalDialString)
            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
            .withValue(ContactsContract.Data.IS_PRIMARY, 0)
            .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 0)
        if (phone.type == ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM && phone.label.isNotBlank()) {
            insertBuilder.withValue(ContactsContract.CommonDataKinds.Phone.LABEL, phone.label.trim())
        }

        return try {
            val results = context.contentResolver.applyBatch(
                ContactsContract.AUTHORITY,
                arrayListOf(insertBuilder.build())
            )
            if (results.firstOrNull()?.uri != null) {
                AddPhoneResult.Success(contactId = contactId, rawContactId = targetRaw.id)
            } else {
                AddPhoneResult.Failed("Could not save phone number")
            }
        } catch (_: SecurityException) {
            AddPhoneResult.PermissionDenied
        } catch (e: Exception) {
            Log.e(TAG, "Failed appending phone number to contact $contactId", e)
            AddPhoneResult.Failed(e.localizedMessage ?: "Failed to save phone number")
        }
    }

    fun updateContact(context: Context, draft: EditableContactDraft): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        val targetContactId = draft.contactId ?: return false
        val rawContacts = queryRawContacts(context, targetContactId)
        if (rawContacts.isEmpty()) return false
        val uploadableTypes = queryUploadableAccountTypes()
        val targetRaw = draft.rawContactId?.let { requestedId ->
            rawContacts.firstOrNull { it.id == requestedId && !it.deleted && !it.isReadOnly }
        } ?: selectWritableRawContact(rawContacts, uploadableTypes)
            ?: return false
        val targetRawId = targetRaw.id

        val ops = ArrayList<ContentProviderOperation>()
        val replaceableMimes = buildList {
            add(ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
            add(ContactsContract.CommonDataKinds.Im.CONTENT_ITEM_TYPE)
            if (draft.removePhoto || draft.photoBytes != null) {
                add(ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
            }
        }
        val placeholders = replaceableMimes.joinToString(",") { "?" }
        ops.add(
            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN ($placeholders)",
                    arrayOf(targetRawId.toString()) + replaceableMimes.toTypedArray()
                )
                .build()
        )

        appendDataInsertOps(
            ops = ops,
            rawContactBackRefIndex = null,
            rawContactId = targetRawId,
            draft = draft,
            includePhoto = draft.photoBytes != null && !draft.removePhoto,
            defaultRegionIso = resolveDefaultCountryIso(context)
        )

        return try {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            updateContactFlags(context, targetContactId, draft.customRingtoneUri, draft.starred)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating contact $targetContactId", e)
            false
        }
    }

    fun deleteContact(context: Context, contactId: Long): Boolean {
        if (contactId <= 0L) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        return try {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            context.contentResolver.delete(uri, null, null) > 0
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting contact $contactId", e)
            false
        }
    }

    fun updateContactRingtone(context: Context, contactId: Long, ringtoneUri: String?): Boolean {
        if (contactId <= 0L) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        return try {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.CUSTOM_RINGTONE, ringtoneUri?.takeIf { it.isNotBlank() })
            }
            context.contentResolver.update(uri, values, null, null) > 0
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating ringtone for contact $contactId", e)
            false
        }
    }

    fun updateContactPhoto(context: Context, contactId: Long, photoBytes: ByteArray): Boolean {
        if (contactId <= 0L || photoBytes.isEmpty()) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        val rawId = queryWritableRawContactId(context, contactId) ?: return false
        val ops = arrayListOf(
            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                    arrayOf(rawId.toString(), ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                )
                .build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                .build()
        )
        return try {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating photo for contact $contactId", e)
            false
        }
    }

    private fun updateContactFlags(
        context: Context,
        contactId: Long,
        ringtoneUri: String?,
        starred: Boolean
    ) {
        runCatching {
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
                put(ContactsContract.Contacts.CUSTOM_RINGTONE, ringtoneUri?.takeIf { it.isNotBlank() })
            }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    private fun queryContactIdForRawContact(context: Context, rawId: Long): Long? {
        return try {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts.CONTACT_ID),
                "${ContactsContract.RawContacts._ID} = ?",
                arrayOf(rawId.toString()),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0).takeIf { it > 0L } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryRawContacts(context: Context, contactId: Long): List<RawContactRecord> {
        return try {
            queryRawContactsOrThrow(context, contactId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying raw contacts", e)
            emptyList()
        }
    }

    private fun queryRawContactsOrThrow(context: Context, contactId: Long): List<RawContactRecord> {
        val rawRows = mutableListOf<Triple<Long, String, String>>()
        context.contentResolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(
                ContactsContract.RawContacts._ID,
                ContactsContract.RawContacts.ACCOUNT_NAME,
                ContactsContract.RawContacts.ACCOUNT_TYPE
            ),
            "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
            arrayOf(contactId.toString()),
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(ContactsContract.RawContacts._ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
            val typeIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
            while (cursor.moveToNext()) {
                val rawId = if (idIdx != -1) cursor.getLong(idIdx) else continue
                val accName = if (nameIdx != -1) cursor.getString(nameIdx).orEmpty() else ""
                val accType = if (typeIdx != -1) cursor.getString(typeIdx).orEmpty() else ""
                rawRows.add(Triple(rawId, accName, accType))
            }
        }
        if (rawRows.isEmpty()) return emptyList()

        // RAW_CONTACT_IS_READ_ONLY is not exposed directly on RawContacts.CONTENT_URI on all Android versions
        // (e.g. API 36 throws IllegalArgumentException), so read it from Data.CONTENT_URI safely.
        val readOnlyRawIds = queryReadOnlyRawContactIds(context, contactId)
        return rawRows.map { (rawId, accName, accType) ->
            RawContactRecord(
                id = rawId,
                accountName = accName,
                accountType = accType,
                isReadOnly = rawId in readOnlyRawIds
            )
        }
    }

    private fun queryReadOnlyRawContactIds(context: Context, contactId: Long): Set<Long> {
        val readOnlyIds = HashSet<Long>()
        val queries = listOf(
            ContactsContract.Data.CONTENT_URI to arrayOf(
                ContactsContract.Data.RAW_CONTACT_ID,
                ContactsContract.RawContacts.RAW_CONTACT_IS_READ_ONLY
            ),
            ContactsContract.RawContactsEntity.CONTENT_URI to arrayOf(
                ContactsContract.RawContactsEntity._ID,
                ContactsContract.RawContacts.RAW_CONTACT_IS_READ_ONLY
            )
        )
        for ((uri, projection) in queries) {
            val found = runCatching {
                context.contentResolver.query(
                    uri,
                    projection,
                    "${ContactsContract.Data.CONTACT_ID} = ?",
                    arrayOf(contactId.toString()),
                    null
                )?.use { cursor ->
                    val roIdx = cursor.getColumnIndex(ContactsContract.RawContacts.RAW_CONTACT_IS_READ_ONLY)
                    if (roIdx == -1) return@use false
                    while (cursor.moveToNext()) {
                        if (!cursor.isNull(roIdx) && cursor.getInt(roIdx) != 0) {
                            readOnlyIds.add(cursor.getLong(0))
                        }
                    }
                    true
                } ?: false
            }.getOrDefault(false)
            if (found) break
        }
        return readOnlyIds
    }

    private fun queryAggregatedPhoneNumbers(context: Context, contactId: Long): List<String> {
        return try {
            queryAggregatedPhoneNumbersOrThrow(context, contactId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying aggregated phones for $contactId", e)
            emptyList()
        }
    }

    private fun queryAggregatedPhoneNumbersOrThrow(context: Context, contactId: Long): List<String> {
        val numbers = mutableListOf<String>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() }?.let { numbers.add(it) }
            }
        }
        return numbers
    }

    private fun queryWritableRawContactId(context: Context, contactId: Long): Long? {
        return selectWritableRawContact(queryRawContacts(context, contactId), queryUploadableAccountTypes())?.id
    }

    private fun appendDataInsertOps(
        ops: MutableList<ContentProviderOperation>,
        rawContactBackRefIndex: Int?,
        rawContactId: Long?,
        draft: EditableContactDraft,
        includePhoto: Boolean,
        defaultRegionIso: String = resolveDefaultCountryIso(null)
    ) {
        fun newDataInsert(mimeType: String): ContentProviderOperation.Builder {
            return ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).apply {
                if (rawContactBackRefIndex != null) {
                    withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawContactBackRefIndex)
                } else if (rawContactId != null) {
                    withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                }
                withValue(ContactsContract.Data.MIMETYPE, mimeType)
            }
        }

        val hasAnyName = draft.prefix.isNotBlank() ||
            draft.firstName.isNotBlank() ||
            draft.middleName.isNotBlank() ||
            draft.surname.isNotBlank() ||
            draft.suffix.isNotBlank() ||
            draft.pronouns.isNotBlank()
        if (hasAnyName) {
            val fullName = formatStructuredName(
                prefix = draft.prefix,
                firstName = draft.firstName,
                middleName = draft.middleName,
                surname = draft.surname,
                suffix = draft.suffix
            )
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, fullName)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.PREFIX, draft.prefix.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, draft.firstName.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME, draft.middleName.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, draft.surname.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.SUFFIX, draft.suffix.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.PHONETIC_GIVEN_NAME, draft.pronouns.trim())
                    .build()
            )
        }

        if (draft.nickname.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Nickname.NAME, draft.nickname.trim())
                    .build()
            )
        }

        val keptPhones = mutableListOf<EditableContactPhone>()
        for (rawPhone in draft.phones) {
            val trimmed = rawPhone.number.trim()
            if (trimmed.isEmpty()) continue
            val isDup = keptPhones.any { existing ->
                areNumbersEquivalent(existing.number, trimmed, defaultRegionIso) || existing.number == trimmed
            }
            if (!isDup) {
                keptPhones.add(rawPhone.copy(number = trimmed))
            }
        }
        keptPhones.forEach { phone ->
            val builder = newDataInsert(ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
                .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
                .withValue(ContactsContract.Data.IS_PRIMARY, if (phone.isPrimary) 1 else 0)
                .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, if (phone.isSuperPrimary) 1 else 0)
            if (phone.type == ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM && phone.label.isNotBlank()) {
                builder.withValue(ContactsContract.CommonDataKinds.Phone.LABEL, phone.label.trim())
            }
            ops.add(builder.build())
        }

        draft.emails
            .mapNotNull { email -> email.address.trim().takeIf { it.isNotEmpty() }?.let { email.copy(address = it) } }
            .distinctBy { it.address }
            .forEach { email ->
                val builder = newDataInsert(ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.address)
                    .withValue(ContactsContract.CommonDataKinds.Email.TYPE, email.type)
                if (email.type == ContactsContract.CommonDataKinds.Email.TYPE_CUSTOM && email.label.isNotBlank()) {
                    builder.withValue(ContactsContract.CommonDataKinds.Email.LABEL, email.label.trim())
                }
                ops.add(builder.build())
            }

        if (draft.company.isNotBlank() || draft.jobTitle.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, draft.company.trim())
                    .withValue(ContactsContract.CommonDataKinds.Organization.TITLE, draft.jobTitle.trim())
                    .withValue(ContactsContract.CommonDataKinds.Organization.TYPE, ContactsContract.CommonDataKinds.Organization.TYPE_WORK)
                    .build()
            )
        }

        if (draft.address.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS, draft.address.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredPostal.TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME)
                    .build()
            )
        }

        if (draft.notes.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Note.NOTE, draft.notes.trim())
                    .build()
            )
        }

        if (draft.birthday.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, draft.birthday.trim())
                    .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY)
                    .build()
            )
        }

        if (draft.customDate.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, draft.customDate.trim())
                    .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_OTHER)
                    .build()
            )
        }

        if (draft.relatedName.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Relation.NAME, draft.relatedName.trim())
                    .withValue(ContactsContract.CommonDataKinds.Relation.TYPE, ContactsContract.CommonDataKinds.Relation.TYPE_RELATIVE)
                    .build()
            )
        }

        if (draft.socialProfile.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Website.URL, draft.socialProfile.trim())
                    .withValue(ContactsContract.CommonDataKinds.Website.TYPE, ContactsContract.CommonDataKinds.Website.TYPE_PROFILE)
                    .build()
            )
        }

        if (draft.instantMessage.isNotBlank()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Im.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Im.DATA, draft.instantMessage.trim())
                    .withValue(ContactsContract.CommonDataKinds.Im.TYPE, ContactsContract.CommonDataKinds.Im.TYPE_OTHER)
                    .withValue(ContactsContract.CommonDataKinds.Im.PROTOCOL, ContactsContract.CommonDataKinds.Im.PROTOCOL_CUSTOM)
                    .withValue(ContactsContract.CommonDataKinds.Im.CUSTOM_PROTOCOL, "Message")
                    .build()
            )
        }

        val photoBytes = draft.photoBytes
        if (includePhoto && photoBytes != null && photoBytes.isNotEmpty()) {
            ops.add(
                newDataInsert(ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                    .build()
            )
        }
    }
}
