package com.aura.phone.core.contacts

import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import com.aura.phone.core.telecom.PhoneNumberSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactAppChannel(
    val packageName: String,
    val appLabel: String,
    val subtitle: String? = null,
    val dataUri: Uri? = null,
    val mimeType: String? = null
)

internal object ContactChannelResolver {

    private data class KnownChannelApp(
        val packageName: String,
        val displayName: String,
        val mimePrefixes: List<String>
    )

    private val KNOWN_APPS = listOf(
        KnownChannelApp("com.whatsapp", "WhatsApp", listOf("vnd.android.cursor.item/vnd.com.whatsapp")),
        KnownChannelApp("com.whatsapp.w4b", "WhatsApp Business", listOf("vnd.android.cursor.item/vnd.com.whatsapp.w4b")),
        KnownChannelApp("com.snapchat.android", "Snapchat", listOf("vnd.android.cursor.item/vnd.com.snapchat")),
        KnownChannelApp("org.telegram.messenger", "Telegram", listOf("vnd.android.cursor.item/vnd.org.telegram")),
        KnownChannelApp("org.thoughtcrime.securesms", "Signal", listOf("vnd.android.cursor.item/vnd.org.thoughtcrime.securesms"))
    )

    suspend fun resolveChannels(
        context: Context,
        contactId: Long,
        phoneNumber: String?
    ): List<ContactAppChannel> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val found = linkedMapOf<String, ContactAppChannel>()

        // 1. Discover ContactsContract.Data third-party app rows linked to this contact
        if (contactId > 0L) {
            runCatching {
                context.contentResolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Data._ID,
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.Data.DATA1,
                        ContactsContract.Data.DATA3
                    ),
                    "${ContactsContract.Data.CONTACT_ID} = ?",
                    arrayOf(contactId.toString()),
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val dataId = cursor.getLong(0)
                        val mime = cursor.getString(1).orEmpty()
                        val data1 = cursor.getString(2).orEmpty()
                        val data3 = cursor.getString(3).orEmpty()
                        val app = KNOWN_APPS.firstOrNull { known ->
                            known.mimePrefixes.any { mime.startsWith(it, ignoreCase = true) }
                        } ?: continue
                        if (!found.containsKey(app.packageName) && isPackageInstalled(pm, app.packageName)) {
                            found[app.packageName] = ContactAppChannel(
                                packageName = app.packageName,
                                appLabel = app.displayName,
                                subtitle = data3.ifBlank { data1 }.takeIf { it.isNotBlank() },
                                dataUri = Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, dataId.toString()),
                                mimeType = mime
                            )
                        }
                    }
                }
            }
        }

        // 2. Also surface installed messaging apps when a phone number exists
        if (!phoneNumber.isNullOrBlank()) {
            for (app in KNOWN_APPS) {
                if (!found.containsKey(app.packageName) && isPackageInstalled(pm, app.packageName)) {
                    found[app.packageName] = ContactAppChannel(
                        packageName = app.packageName,
                        appLabel = app.displayName
                    )
                }
            }
        }

        found.values.toList()
    }

    fun launchChannel(context: Context, channel: ContactAppChannel, phoneNumber: String?): Boolean {
        if (channel.dataUri != null && !channel.mimeType.isNullOrBlank()) {
            val dataIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(channel.dataUri, channel.mimeType)
                setPackage(channel.packageName)
            }
            if (runCatching { context.startActivity(dataIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        val cleanNum = phoneNumber?.let { PhoneNumberSanitizer.sanitizePhoneNumber(it) }.orEmpty()
        if (cleanNum.isNotBlank()) {
            if (channel.packageName.startsWith("com.whatsapp")) {
                val digits = cleanNum.filter { it.isDigit() }
                if (digits.isNotEmpty()) {
                    val waIntent = Intent(Intent.ACTION_VIEW, "https://wa.me/$digits".toUri()).apply {
                        setPackage(channel.packageName)
                    }
                    if (runCatching { context.startActivity(waIntent); true }.getOrDefault(false)) {
                        return true
                    }
                }
            }
            val sendIntent = Intent(Intent.ACTION_SENDTO, PhoneNumberSanitizer.buildSmsUri(cleanNum)).apply {
                setPackage(channel.packageName)
            }
            if (runCatching { context.startActivity(sendIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(channel.packageName) ?: return false
        return runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)
    }
}
