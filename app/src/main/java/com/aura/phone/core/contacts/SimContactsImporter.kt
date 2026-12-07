package com.aura.phone.core.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.aura.phone.core.screening.PhoneNumberNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SimContactEntry(
    val name: String,
    val number: String
)

data class SimImportResult(
    val totalFound: Int,
    val importedCount: Int,
    val skippedDuplicates: Int,
    val errorMessage: String? = null
)

/**
 * Reads SIM card ADN phonebook entries and imports them into a chosen contact account
 * without duplicating numbers already present in ContactsContract.
 */
object SimContactsImporter {
    private const val TAG = "SimContactsImporter"
    private val SIM_URIS = listOf(
        Uri.parse("content://icc/adn"),
        Uri.parse("content://icc/adn/subId/0"),
        Uri.parse("content://icc/adn/subId/1")
    )

    suspend fun readSimContacts(context: Context): Result<List<SimContactEntry>> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("Contacts permission is required to read SIM contacts."))
        }
        val entries = LinkedHashMap<String, SimContactEntry>()
        for (uri in SIM_URIS) {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf("name", "number"),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    val numIdx = cursor.getColumnIndex("number")
                    while (cursor.moveToNext()) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                        val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                        if (number.isNotBlank()) {
                            val key = PhoneNumberNormalizer.normalize(number).canonicalKey.ifBlank { number }
                            if (!entries.containsKey(key)) {
                                entries[key] = SimContactEntry(name = name.ifBlank { number }, number = number)
                            }
                        }
                    }
                }
            } catch (sec: SecurityException) {
                Log.w(TAG, "SecurityException reading SIM contacts from $uri", sec)
            } catch (e: Exception) {
                Log.d(TAG, "SIM URI unavailable: $uri", e)
            }
        }
        Result.success(entries.values.toList())
    }

    suspend fun importIntoAccount(
        context: Context,
        targetAccount: ContactAccountOption,
        existingPhoneIndex: Set<String>
    ): SimImportResult = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext SimImportResult(0, 0, 0, "Write contacts permission is required.")
        }
        val simListResult = readSimContacts(context)
        val simContacts = simListResult.getOrElse { err ->
            return@withContext SimImportResult(0, 0, 0, err.message ?: "Unable to read SIM card.")
        }
        if (simContacts.isEmpty()) {
            return@withContext SimImportResult(0, 0, 0, "No SIM contacts found on inserted cards.")
        }

        var imported = 0
        var skipped = 0
        for (entry in simContacts) {
            val digits = entry.number.filter(Char::isDigit)
            val tailKey = if (digits.length >= 10) digits.takeLast(10) else digits
            if (existingPhoneIndex.contains(entry.number.trim()) ||
                (tailKey.isNotEmpty() && existingPhoneIndex.contains(tailKey))
            ) {
                skipped++
                continue
            }
            val createdId = ContactWriteOperations.createContact(
                context = context,
                draft = EditableContactDraft(
                    accountName = targetAccount.name,
                    accountType = targetAccount.type,
                    firstName = entry.name,
                    phones = listOf(EditableContactPhone(entry.number))
                )
            )
            if (createdId != null) {
                imported++
            }
        }
        SimImportResult(
            totalFound = simContacts.size,
            importedCount = imported,
            skippedDuplicates = skipped
        )
    }
}
