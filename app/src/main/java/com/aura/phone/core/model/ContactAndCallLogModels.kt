package com.aura.phone.core.model

import android.provider.CallLog

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    BLOCKED;

    companion object {
        fun fromCallLogType(type: Int): CallDirection {
            return when (type) {
                CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> INCOMING
                CallLog.Calls.OUTGOING_TYPE -> OUTGOING
                CallLog.Calls.MISSED_TYPE -> MISSED
                CallLog.Calls.REJECTED_TYPE -> REJECTED
                CallLog.Calls.BLOCKED_TYPE -> BLOCKED
                else -> INCOMING
            }
        }
    }
}

enum class CallLogFilter {
    ALL,
    MISSED,
    INCOMING,
    OUTGOING
}

data class CallRecord(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val direction: CallDirection,
    val simAccountId: String? = null,
    val geocodedLocation: String? = null,
    val missedRingCount: Int? = null,
    val missedRingingDurationMillis: Long? = null,
    val missedRingWasSilent: Boolean = false
) {
    val displayName: String
        get() = cachedName?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown Caller" }

    val formattedDuration: String
        get() {
            if (durationSeconds <= 0L) return ""
            val hours = durationSeconds / 3600
            val mins = (durationSeconds % 3600) / 60
            val secs = durationSeconds % 60
            return when {
                hours > 0 -> "${hours}h ${mins}m ${secs}s"
                mins > 0 -> "${mins}m ${secs}s"
                else -> "${secs}s"
            }
        }
}

internal const val ESTIMATED_RING_CYCLE_MS = 5_000L
internal const val MIN_VALID_RINGING_MS = 500L
internal const val MAX_VALID_RINGING_MS = 300_000L

/**
 * Estimates ring count from observed ringing duration when actual ringtone-cycle callbacks
 * are unavailable from Android Telecom. Returns null if ringing data is unavailable or too brief.
 */
fun estimateRingCountFromDuration(ringingDurationMillis: Long): Int? {
    if (ringingDurationMillis < MIN_VALID_RINGING_MS || ringingDurationMillis > MAX_VALID_RINGING_MS) {
        return null
    }
    return ((ringingDurationMillis + ESTIMATED_RING_CYCLE_MS / 2L) / ESTIMATED_RING_CYCLE_MS)
        .toInt()
        .coerceAtLeast(1)
}

fun formatEstimatedRingCount(ringCount: Int?): String? {
    if (ringCount == null || ringCount <= 0) return null
    val unit = if (ringCount == 1) "ring" else "rings"
    return "Est. $ringCount $unit"
}

fun formatMissedCallDisplayLabel(record: CallRecord): String {
    if (record.direction != CallDirection.MISSED) return "Missed call"
    val ringLabel = formatEstimatedRingCount(record.missedRingCount) ?: return "Missed call"
    return "Missed call · $ringLabel"
}

fun formatMissedRingSubtitlePart(record: CallRecord?, isGroupedMultiple: Boolean): String? {
    if (record == null || record.direction != CallDirection.MISSED) return null
    val ringLabel = formatEstimatedRingCount(record.missedRingCount) ?: return null
    val withSilent = if (record.missedRingWasSilent) "$ringLabel (silent)" else ringLabel
    return if (isGroupedMultiple) "Latest: $withSilent" else withSilent
}

data class CallGroup(
    val primaryId: Long,
    val number: String,
    val displayName: String,
    val latestTimestampMillis: Long,
    val direction: CallDirection,
    val simAccountId: String? = null,
    val records: List<CallRecord> = emptyList(),
    val dateGroup: String = ""
) {
    val count: Int
        get() = records.size
}

data class ContactPhone(
    val number: String,
    val normalizedNumber: String,
    val label: String = "Mobile",
    val type: Int = 2
)

data class ContactItem(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val photoUri: String? = null,
    val phones: List<ContactPhone> = emptyList(),
    val isStarred: Boolean = false,
    val lastContacted: Long = 0L
) {
    val primaryPhone: ContactPhone?
        get() = phones.firstOrNull()

    val initials: String
        get() {
            val parts = displayName.trim().split("\\s+".toRegex())
            return when {
                parts.size >= 2 -> "${parts[0].firstOrNull()?.uppercaseChar() ?: ""}${parts[1].firstOrNull()?.uppercaseChar() ?: ""}"
                parts.size == 1 && parts[0].isNotEmpty() -> "${parts[0].first().uppercaseChar()}"
                else -> "#"
            }
        }
}

data class T9MatchResult(
    val contact: ContactItem,
    val matchedPhone: ContactPhone,
    val matchType: T9MatchType,
    val highlightStart: Int = -1,
    val highlightLength: Int = 0
)

enum class T9MatchType {
    EXACT_NAME_PREFIX,
    T9_NAME_PREFIX,
    PHONE_NUMBER_MATCH,
    T9_NAME_SUBSTRING
}
