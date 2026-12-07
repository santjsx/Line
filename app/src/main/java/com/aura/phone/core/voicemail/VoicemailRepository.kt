package com.aura.phone.core.voicemail

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.VoicemailContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VoicemailItem(
    val id: Long,
    val number: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val hasContent: Boolean,
    val isRead: Boolean,
    val transcription: String?
) {
    val contentUri: Uri
        get() = ContentUris.withAppendedId(VoicemailContract.Voicemails.CONTENT_URI, id)
}

sealed interface VoicemailLoadState {
    data object Loading : VoicemailLoadState
    data class Loaded(val items: List<VoicemailItem>) : VoicemailLoadState
    data object Unavailable : VoicemailLoadState
}

internal object VoicemailRepository {

    suspend fun loadVoicemails(context: Context): VoicemailLoadState = withContext(Dispatchers.IO) {
        try {
            val projection = arrayOf(
                VoicemailContract.Voicemails._ID,
                VoicemailContract.Voicemails.NUMBER,
                VoicemailContract.Voicemails.DATE,
                VoicemailContract.Voicemails.DURATION,
                VoicemailContract.Voicemails.HAS_CONTENT,
                VoicemailContract.Voicemails.IS_READ,
                VoicemailContract.Voicemails.TRANSCRIPTION
            )
            val list = mutableListOf<VoicemailItem>()
            context.contentResolver.query(
                VoicemailContract.Voicemails.CONTENT_URI,
                projection,
                "${VoicemailContract.Voicemails.DELETED} = 0",
                null,
                "${VoicemailContract.Voicemails.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(VoicemailContract.Voicemails._ID)
                val numIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.NUMBER)
                val dateIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.DATE)
                val durIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.DURATION)
                val hasIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.HAS_CONTENT)
                val readIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.IS_READ)
                val transIdx = cursor.getColumnIndex(VoicemailContract.Voicemails.TRANSCRIPTION)
                while (cursor.moveToNext()) {
                    list.add(
                        VoicemailItem(
                            id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L,
                            number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else "",
                            dateMillis = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                            durationSeconds = if (durIdx >= 0) cursor.getLong(durIdx) else 0L,
                            hasContent = hasIdx >= 0 && cursor.getInt(hasIdx) == 1,
                            isRead = readIdx >= 0 && cursor.getInt(readIdx) == 1,
                            transcription = if (transIdx >= 0) cursor.getString(transIdx)?.takeIf { it.isNotBlank() } else null
                        )
                    )
                }
            }
            VoicemailLoadState.Loaded(list)
        } catch (_: SecurityException) {
            VoicemailLoadState.Unavailable
        } catch (_: Throwable) {
            VoicemailLoadState.Unavailable
        }
    }

    suspend fun markRead(context: Context, voicemailId: Long) = withContext(Dispatchers.IO) {
        runCatching {
            val uri = ContentUris.withAppendedId(VoicemailContract.Voicemails.CONTENT_URI, voicemailId)
            val values = ContentValues().apply { put(VoicemailContract.Voicemails.IS_READ, 1) }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    suspend fun deleteVoicemail(context: Context, voicemailId: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = ContentUris.withAppendedId(VoicemailContract.Voicemails.CONTENT_URI, voicemailId)
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }
}
