package com.aura.phone.core.calllog

import androidx.core.content.edit
import android.content.Context
import android.content.SharedPreferences
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallRecord
import com.aura.phone.core.model.estimateRingCountFromDuration
import com.aura.phone.core.telecom.MissedCallRingingData
import kotlin.math.abs

data class MissedCallRingEntry(
    val eventId: String,
    val number: String,
    val isNumberAllowed: Boolean,
    val simAccountId: String?,
    val callStartWallMillis: Long,
    val callEndWallMillis: Long,
    val hasExactCreationTime: Boolean,
    val ringingDurationMillis: Long,
    val estimatedRings: Int,
    val wasSilent: Boolean,
    val matchedCallLogId: Long? = null
)

/**
 * Local persistent store and 1-to-1 CallLog matcher for per-call missed ringing counts.
 *
 * Guarantees:
 * - Persists each incoming missed call's ringing duration and estimated ring count locally in SharedPreferences.
 * - Matches each entry to at most one CallLog.Calls record using number, Dual-SIM account, and timestamp proximity.
 * - Never fabricates counts for older missed calls or calls whose ringing duration was unavailable.
 */
class MissedCallRingRepository(
    context: Context,
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        private const val PREFS_NAME = "aura_missed_call_rings"
        private const val KEY_ENTRIES_JSON = "missed_call_ring_entries_v1"
        private const val MAX_ENTRIES = 500
        private const val RETENTION_MILLIS = 90L * 24L * 60L * 60L * 1000L
        private const val MATCH_WINDOW_BEFORE_MS = 15_000L
        private const val MATCH_WINDOW_AFTER_MS = 15_000L

        internal fun areNumbersEquivalent(n1: String, n2: String): Boolean {
            if (n1.isBlank() || n2.isBlank()) return false
            if (n1 == n2) return true
            val d1 = n1.filter { it.isDigit() }
            val d2 = n2.filter { it.isDigit() }
            if (d1.isEmpty() || d2.isEmpty()) return false
            if (d1 == d2) return true
            if (d1.length >= 10 && d2.length >= 10) {
                return d1.takeLast(10) == d2.takeLast(10)
            }
            val t1 = d1.trimStart('0')
            val t2 = d2.trimStart('0')
            return t1 == t2 && t1.isNotEmpty()
        }
    }

    private data class MatchCandidate(
        val recordIdx: Int,
        val entryIdx: Int,
        val primaryDistMs: Long,
        val endDistMs: Long
    )

    private val lock = Any()
    private val entries = ArrayList<MissedCallRingEntry>()

    init {
        loadFromPrefsLocked()
    }

    fun recordMissedCall(data: MissedCallRingingData): MissedCallRingEntry? {
        val estimatedRings = estimateRingCountFromDuration(data.ringingDurationMillis) ?: return null
        val normalizedNumber = if (data.isNumberAllowed) data.number.trim() else ""
        val entry = MissedCallRingEntry(
            eventId = data.callId,
            number = normalizedNumber,
            isNumberAllowed = data.isNumberAllowed && normalizedNumber.isNotBlank(),
            simAccountId = data.simAccountId?.takeIf { it.isNotBlank() },
            callStartWallMillis = data.callStartWallMillis,
            callEndWallMillis = data.callEndWallMillis.coerceAtLeast(data.callStartWallMillis),
            hasExactCreationTime = data.hasExactCreationTime,
            ringingDurationMillis = data.ringingDurationMillis,
            estimatedRings = estimatedRings,
            wasSilent = data.wasSilent,
            matchedCallLogId = null
        )

        synchronized(lock) {
            entries.firstOrNull { it.eventId == entry.eventId }?.let { return it }
            entries.add(entry)
            pruneLocked()
            saveToPrefsLocked()
        }
        return entry
    }

    fun enrichRecords(records: List<CallRecord>): List<CallRecord> {
        if (records.isEmpty() || records.none { it.direction == CallDirection.MISSED }) {
            return records
        }

        synchronized(lock) {
            if (entries.isEmpty()) return records

            val matchedEntriesByRecordIdx = HashMap<Int, MissedCallRingEntry>()
            val usedEntryIds = HashSet<String>()
            var dirty = false

            // Pass 1: Honor already persisted 1-to-1 CallLog._ID bindings
            for (idx in records.indices) {
                val record = records[idx]
                if (record.direction != CallDirection.MISSED || record.id <= 0L) continue
                val exact = entries.firstOrNull { entry ->
                    entry.eventId !in usedEntryIds && entry.matchedCallLogId == record.id
                }
                if (exact != null) {
                    matchedEntriesByRecordIdx[idx] = exact
                    usedEntryIds.add(exact.eventId)
                }
            }

            // Pass 2: Match remaining missed records to unbound entries by number, SIM, and closest timestamp
            val candidates = ArrayList<MatchCandidate>()
            for (rIdx in records.indices) {
                if (rIdx in matchedEntriesByRecordIdx) continue
                val record = records[rIdx]
                if (record.direction != CallDirection.MISSED || record.timestampMillis <= 0L) continue

                for (eIdx in entries.indices) {
                    val entry = entries[eIdx]
                    if (entry.eventId in usedEntryIds || entry.matchedCallLogId != null) continue

                    val numbersMatch = if (!entry.isNumberAllowed || entry.number.isBlank()) {
                        record.number.isBlank()
                    } else {
                        record.number.isNotBlank() && areNumbersEquivalent(record.number, entry.number)
                    }
                    if (!numbersMatch) continue

                    if (!record.simAccountId.isNullOrBlank() &&
                        !entry.simAccountId.isNullOrBlank() &&
                        record.simAccountId != entry.simAccountId
                    ) {
                        continue
                    }

                    val minAllowed = entry.callStartWallMillis - MATCH_WINDOW_BEFORE_MS
                    val maxAllowed = maxOf(entry.callStartWallMillis, entry.callEndWallMillis) + MATCH_WINDOW_AFTER_MS
                    if (record.timestampMillis !in minAllowed..maxAllowed) continue

                    val startDist = abs(record.timestampMillis - entry.callStartWallMillis)
                    val endDist = abs(record.timestampMillis - entry.callEndWallMillis)
                    val primaryDist = if (entry.hasExactCreationTime) {
                        startDist
                    } else {
                        minOf(startDist, endDist)
                    }
                    candidates.add(MatchCandidate(rIdx, eIdx, primaryDist, endDist))
                }
            }

            if (candidates.isNotEmpty()) {
                candidates.sortWith(compareBy<MatchCandidate>({ it.primaryDistMs }, { it.endDistMs }))
                for (candidate in candidates) {
                    if (candidate.recordIdx in matchedEntriesByRecordIdx) continue
                    val entry = entries[candidate.entryIdx]
                    if (entry.eventId in usedEntryIds) continue

                    val record = records[candidate.recordIdx]
                    val boundEntry = if (record.id > 0L && entry.matchedCallLogId != record.id) {
                        dirty = true
                        entry.copy(matchedCallLogId = record.id).also { entries[candidate.entryIdx] = it }
                    } else {
                        entry
                    }
                    matchedEntriesByRecordIdx[candidate.recordIdx] = boundEntry
                    usedEntryIds.add(boundEntry.eventId)
                }
            }

            if (dirty) {
                saveToPrefsLocked()
            }

            if (matchedEntriesByRecordIdx.isEmpty()) return records

            return records.mapIndexed { idx, record ->
                val matched = matchedEntriesByRecordIdx[idx] ?: return@mapIndexed record
                record.copy(
                    missedRingCount = matched.estimatedRings,
                    missedRingingDurationMillis = matched.ringingDurationMillis,
                    missedRingWasSilent = matched.wasSilent
                )
            }
        }
    }

    internal fun snapshotEntries(): List<MissedCallRingEntry> = synchronized(lock) { entries.toList() }

    private fun pruneLocked() {
        val cutoff = timeProvider() - RETENTION_MILLIS
        entries.removeAll { it.callEndWallMillis in 1L until cutoff }
        if (entries.size > MAX_ENTRIES) {
            entries.sortBy { it.callStartWallMillis }
            val excess = entries.size - MAX_ENTRIES
            repeat(excess) { entries.removeAt(0) }
        }
    }

    private fun loadFromPrefsLocked() {
        entries.clear()
        val raw = prefs.getString(KEY_ENTRIES_JSON, null)?.takeIf { it.isNotBlank() } ?: return
        val parsed = runCatching {
            val arr = CallLogBackupService.PureJsonParser(raw).parseValue() as? List<*> ?: return@runCatching emptyList()
            arr.mapNotNull { item ->
                val obj = item as? Map<*, *> ?: return@mapNotNull null
                val eventId = (obj["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val durationMs = (obj["durMs"] as? Number)?.toLong() ?: return@mapNotNull null
                val rings = (obj["rings"] as? Number)?.toInt() ?: estimateRingCountFromDuration(durationMs) ?: return@mapNotNull null
                if (rings <= 0) return@mapNotNull null
                MissedCallRingEntry(
                    eventId = eventId,
                    number = (obj["num"] as? String).orEmpty(),
                    isNumberAllowed = (obj["allowed"] as? Boolean) ?: true,
                    simAccountId = (obj["sim"] as? String)?.takeIf { it.isNotBlank() },
                    callStartWallMillis = (obj["start"] as? Number)?.toLong() ?: 0L,
                    callEndWallMillis = (obj["end"] as? Number)?.toLong() ?: 0L,
                    hasExactCreationTime = (obj["exact"] as? Boolean) ?: false,
                    ringingDurationMillis = durationMs,
                    estimatedRings = rings,
                    wasSilent = (obj["silent"] as? Boolean) ?: false,
                    matchedCallLogId = (obj["callLogId"] as? Number)?.toLong()?.takeIf { it > 0L }
                )
            }
        }.getOrDefault(emptyList())
        entries.addAll(parsed)
    }

    private fun saveToPrefsLocked() {
        val sb = StringBuilder(entries.size * 160 + 2)
        sb.append('[')
        entries.forEachIndexed { idx, e ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(CallLogBackupService.escapeJson(e.eventId)).append('"')
            sb.append(",\"num\":\"").append(CallLogBackupService.escapeJson(e.number)).append('"')
            sb.append(",\"allowed\":").append(e.isNumberAllowed)
            if (!e.simAccountId.isNullOrBlank()) {
                sb.append(",\"sim\":\"").append(CallLogBackupService.escapeJson(e.simAccountId)).append('"')
            }
            sb.append(",\"start\":").append(e.callStartWallMillis)
            sb.append(",\"end\":").append(e.callEndWallMillis)
            sb.append(",\"exact\":").append(e.hasExactCreationTime)
            sb.append(",\"durMs\":").append(e.ringingDurationMillis)
            sb.append(",\"rings\":").append(e.estimatedRings)
            sb.append(",\"silent\":").append(e.wasSilent)
            if (e.matchedCallLogId != null && e.matchedCallLogId > 0L) {
                sb.append(",\"callLogId\":").append(e.matchedCallLogId)
            }
            sb.append('}')
        }
        sb.append(']')
        prefs.edit { putString(KEY_ENTRIES_JSON, sb.toString()) }
    }
}
