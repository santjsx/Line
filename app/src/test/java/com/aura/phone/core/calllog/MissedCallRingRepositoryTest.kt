package com.aura.phone.core.calllog

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.telecom.Call
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallLogFilter
import com.aura.phone.core.model.CallRecord
import com.aura.phone.core.model.estimateRingCountFromDuration
import com.aura.phone.core.model.formatEstimatedRingCount
import com.aura.phone.core.model.formatMissedCallDisplayLabel
import com.aura.phone.core.model.formatMissedRingSubtitlePart
import com.aura.phone.core.telecom.CallRegistry
import com.aura.phone.core.telecom.MissedCallRingingData
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class MissedCallRingRepositoryTest {

    @Test
    fun estimateAndFormatHelpers_handleValidBriefUnavailableAndGroupedCalls() {
        assertNull(estimateRingCountFromDuration(0L))
        assertNull(estimateRingCountFromDuration(499L))
        assertNull(estimateRingCountFromDuration(-50L))
        assertNull(estimateRingCountFromDuration(300_001L))

        assertEquals(1, estimateRingCountFromDuration(500L))
        assertEquals(1, estimateRingCountFromDuration(4_999L))
        assertEquals(4, estimateRingCountFromDuration(18_500L))
        assertEquals(4, estimateRingCountFromDuration(20_000L))

        assertEquals("Est. 1 ring", formatEstimatedRingCount(1))
        assertEquals("Est. 4 rings", formatEstimatedRingCount(4))
        assertNull(formatEstimatedRingCount(null))
        assertNull(formatEstimatedRingCount(0))

        val olderMissed = CallRecord(1L, "+15550001", "Alice", 1_000L, 0L, CallDirection.MISSED)
        assertEquals("Missed call", formatMissedCallDisplayLabel(olderMissed))
        assertNull(formatMissedRingSubtitlePart(olderMissed, isGroupedMultiple = false))

        val trackedMissed = olderMissed.copy(missedRingCount = 4, missedRingingDurationMillis = 19_000L)
        assertEquals("Missed call · Est. 4 rings", formatMissedCallDisplayLabel(trackedMissed))
        assertEquals("Est. 4 rings", formatMissedRingSubtitlePart(trackedMissed, isGroupedMultiple = false))
        assertEquals("Latest: Est. 4 rings", formatMissedRingSubtitlePart(trackedMissed, isGroupedMultiple = true))

        val silentMissed = trackedMissed.copy(missedRingWasSilent = true)
        assertEquals("Est. 4 rings (silent)", formatMissedRingSubtitlePart(silentMissed, isGroupedMultiple = false))
        assertEquals("Latest: Est. 4 rings (silent)", formatMissedRingSubtitlePart(silentMissed, isGroupedMultiple = true))
    }

    @Test
    fun callRegistry_tracksPerCallRingingForMissedDualSimSilentAndInterruptedCalls() {
        var elapsedMs = 10_000L
        var wallMs = 1_700_000_000_000L
        var silentMode = false
        val captured = mutableListOf<MissedCallRingingData>()

        val registry = CallRegistry(
            elapsedRealtimeProvider = { elapsedMs },
            wallClockProvider = { wallMs },
            isDeviceSilentProvider = { silentMode },
            onMissedCallCompleted = { captured.add(it) }
        )

        // 1. Call on SIM 1 rings 7s, interrupted into CONNECTING for 3s, rings 8s more -> 15s total -> MISSED
        val (sim1Call, sim1Details, getSim1Cb) = mockIncomingCall("+15551110001", simId = "sim1", creationTime = wallMs)
        registry.registerCall(sim1Call)

        // 2. Concurrent call on SIM 2 while in silent mode starts 2s later, rings 20s -> MISSED via direct removal
        elapsedMs += 2_000L
        wallMs += 2_000L
        silentMode = true
        val (sim2Call, sim2Details, _) = mockIncomingCall("+15551110002", simId = "sim2", creationTime = wallMs, simulatedRinging = true)
        registry.registerCall(sim2Call)

        // SIM 1 pauses ringing at t+7s
        elapsedMs += 5_000L // total 7s since SIM 1 started
        silentMode = false
        every { sim1Call.state } returns Call.STATE_CONNECTING
        getSim1Cb().onStateChanged(sim1Call, Call.STATE_CONNECTING)

        // SIM 1 resumes ringing 3s later
        elapsedMs += 3_000L
        every { sim1Call.state } returns Call.STATE_RINGING
        getSim1Cb().onStateChanged(sim1Call, Call.STATE_RINGING)

        // SIM 1 misses 8s later (7 + 8 = 15s ringing)
        elapsedMs += 8_000L
        wallMs += 16_000L
        val missedCause = mockk<DisconnectCause>(relaxed = true).also {
            every { it.code } returns DisconnectCause.MISSED
        }
        every { sim1Call.state } returns Call.STATE_DISCONNECTED
        every { sim1Details.disconnectCause } returns missedCause
        getSim1Cb().onStateChanged(sim1Call, Call.STATE_DISCONNECTED)
        // Subsequent unregisterCall must NOT emit a duplicate
        registry.unregisterCall(sim1Call)

        // SIM 2 disconnects via direct unregisterCall 4s later (2 + 5 + 3 + 8 + 4 -> 20s since SIM 2 started)
        elapsedMs += 4_000L
        wallMs += 4_000L
        every { sim2Call.state } returns Call.STATE_DISCONNECTED
        every { sim2Details.disconnectCause } returns missedCause
        registry.unregisterCall(sim2Call)

        // 3. Answered call and declined call must NEVER emit missed-call ring data
        val (answeredCall, answeredDetails, getAnsweredCb) = mockIncomingCall("+15551110003", simId = "sim1", creationTime = wallMs)
        registry.registerCall(answeredCall)
        elapsedMs += 10_000L
        every { answeredCall.state } returns Call.STATE_ACTIVE
        getAnsweredCb().onStateChanged(answeredCall, Call.STATE_ACTIVE)
        every { answeredCall.state } returns Call.STATE_DISCONNECTED
        every { answeredDetails.disconnectCause } returns missedCause // even if cause were odd, wasEverConnected guards it
        getAnsweredCb().onStateChanged(answeredCall, Call.STATE_DISCONNECTED)

        val (declinedCall, declinedDetails, getDeclinedCb) = mockIncomingCall("+15551110004", simId = "sim1", creationTime = wallMs)
        registry.registerCall(declinedCall)
        elapsedMs += 6_000L
        val rejectedCause = mockk<DisconnectCause>(relaxed = true).also {
            every { it.code } returns DisconnectCause.REJECTED
        }
        every { declinedCall.state } returns Call.STATE_DISCONNECTED
        every { declinedDetails.disconnectCause } returns rejectedCause
        getDeclinedCb().onStateChanged(declinedCall, Call.STATE_DISCONNECTED)

        assertEquals(2, captured.size)
        val first = captured[0]
        assertEquals("+15551110001", first.number)
        assertEquals("sim1", first.simAccountId)
        assertEquals(15_000L, first.ringingDurationMillis)
        assertFalse(first.wasSilent)

        val second = captured[1]
        assertEquals("+15551110002", second.number)
        assertEquals("sim2", second.simAccountId)
        assertEquals(20_000L, second.ringingDurationMillis)
        assertTrue(second.wasSilent)
    }

    @Test
    fun repository_persistsAcrossRestart_matchesConsecutiveAndDualSim_andNeverFabricatesOlderCalls() {
        val backing = mutableMapOf<String, Any?>()
        val prefs = createInMemoryPrefs(backing)
        val ctx = mockk<Context>(relaxed = true)
        val baseTime = 1_700_000_000_000L

        val repo1 = MissedCallRingRepository(ctx, prefs = prefs, timeProvider = { baseTime + 120_000L })

        // Consecutive missed calls from the same number (4 rings then 2 rings)
        repo1.recordMissedCall(
            MissedCallRingingData(
                callId = "c1",
                number = "+1 (555) 210-1001",
                isNumberAllowed = true,
                simAccountId = "sim1",
                callStartWallMillis = baseTime,
                callEndWallMillis = baseTime + 20_000L,
                hasExactCreationTime = true,
                ringingDurationMillis = 20_000L,
                wasSilent = false
            )
        )
        repo1.recordMissedCall(
            MissedCallRingingData(
                callId = "c2",
                number = "5552101001",
                isNumberAllowed = true,
                simAccountId = "sim1",
                callStartWallMillis = baseTime + 30_000L,
                callEndWallMillis = baseTime + 39_000L,
                hasExactCreationTime = true,
                ringingDurationMillis = 9_000L,
                wasSilent = true
            )
        )
        // Same number on SIM 2 at baseTime + 5s (3 rings)
        repo1.recordMissedCall(
            MissedCallRingingData(
                callId = "c3",
                number = "+15552101001",
                isNumberAllowed = true,
                simAccountId = "sim2",
                callStartWallMillis = baseTime + 5_000L,
                callEndWallMillis = baseTime + 20_000L,
                hasExactCreationTime = true,
                ringingDurationMillis = 15_000L,
                wasSilent = false
            )
        )
        // Unavailable/too-brief ringing must NOT be stored or fabricated
        assertNull(
            repo1.recordMissedCall(
                MissedCallRingingData(
                    callId = "c4",
                    number = "+15552109999",
                    isNumberAllowed = true,
                    simAccountId = "sim1",
                    callStartWallMillis = baseTime + 50_000L,
                    callEndWallMillis = baseTime + 50_200L,
                    hasExactCreationTime = true,
                    ringingDurationMillis = 200L,
                    wasSilent = false
                )
            )
        )

        // Simulate app restart by creating a new repository instance over the same SharedPreferences
        val repoAfterRestart = MissedCallRingRepository(ctx, prefs = prefs, timeProvider = { baseTime + 120_000L })

        val records = listOf(
            // Latest consecutive call on sim1
            CallRecord(202L, "+15552101001", "Alice", baseTime + 30_000L, 0L, CallDirection.MISSED, "sim1"),
            // SIM 2 call
            CallRecord(203L, "+15552101001", "Alice", baseTime + 5_000L, 0L, CallDirection.MISSED, "sim2"),
            // Earlier consecutive call on sim1
            CallRecord(201L, "+15552101001", "Alice", baseTime, 0L, CallDirection.MISSED, "sim1"),
            // Older missed call from 1 hour earlier — must NOT get fabricated count
            CallRecord(100L, "+15552101001", "Alice", baseTime - 3_600_000L, 0L, CallDirection.MISSED, "sim1"),
            // Answered call at same timestamp — must NOT match
            CallRecord(204L, "+15552101001", "Alice", baseTime, 45L, CallDirection.INCOMING, "sim1"),
            // Unmatched brief call — must stay null
            CallRecord(205L, "+15552109999", null, baseTime + 50_000L, 0L, CallDirection.MISSED, "sim1")
        )

        val enriched = repoAfterRestart.enrichRecords(records)
        assertEquals(2, enriched[0].missedRingCount)
        assertTrue(enriched[0].missedRingWasSilent)
        assertEquals(3, enriched[1].missedRingCount)
        assertFalse(enriched[1].missedRingWasSilent)
        assertEquals(4, enriched[2].missedRingCount)
        assertFalse(enriched[2].missedRingWasSilent)
        assertNull(enriched[3].missedRingCount)
        assertNull(enriched[4].missedRingCount)
        assertNull(enriched[5].missedRingCount)

        // Verify 1-to-1 CallLog._ID bindings persist across another restart
        val repoThirdLaunch = MissedCallRingRepository(ctx, prefs = prefs, timeProvider = { baseTime + 120_000L })
        val entries = repoThirdLaunch.snapshotEntries()
        assertEquals(201L, entries.first { it.eventId == "c1" }.matchedCallLogId)
        assertEquals(202L, entries.first { it.eventId == "c2" }.matchedCallLogId)
        assertEquals(203L, entries.first { it.eventId == "c3" }.matchedCallLogId)
    }

    @Test
    fun systemCallLogRepository_enrichesMissedCallsAndPersistsInDiskSnapshot() = runTest {
        val tempCache = Files.createTempDirectory("calllog_ring_snapshot").toFile()
        val backing = mutableMapOf<String, Any?>()
        val prefs = createInMemoryPrefs(backing)
        val ctx = mockk<Context>(relaxed = true)
        val resolver = mockk<ContentResolver>(relaxed = true)
        every { ctx.cacheDir } returns tempCache
        every { ctx.contentResolver } returns resolver
        every {
            ctx.checkPermission(android.Manifest.permission.READ_CALL_LOG, any(), any())
        } returns PackageManager.PERMISSION_GRANTED

        val now = 1_733_160_000_000L
        val ringRepo = MissedCallRingRepository(ctx, prefs = prefs, timeProvider = { now })
        ringRepo.recordMissedCall(
            MissedCallRingingData(
                callId = "m1",
                number = "+15559990001",
                isNumberAllowed = true,
                simAccountId = "sim1",
                callStartWallMillis = now,
                callEndWallMillis = now + 20_000L,
                hasExactCreationTime = true,
                ringingDurationMillis = 20_000L,
                wasSilent = false
            )
        )

        val cursor = buildSingleMissedRowCursor(
            id = 77L,
            number = "+15559990001",
            name = "Missed Caller",
            date = now,
            simId = "sim1"
        )
        val mockUri = mockk<Uri>(relaxed = true)
        every { resolver.query(any(), any(), any(), any(), any()) } returns cursor

        val callLogRepo = SystemCallLogRepository(
            context = ctx,
            ioDispatcher = Dispatchers.Unconfined,
            timeProvider = { now },
            missedCallRingRepository = ringRepo
        ).apply {
            callLogContentUriProvider = { mockUri }
        }

        val groups = withTimeout(2_000L) {
            callLogRepo.getCallLogs(CallLogFilter.ALL, true).first { it.isNotEmpty() }
        }
        assertEquals(1, groups.size)
        val record = groups[0].records.single()
        assertEquals(4, record.missedRingCount)
        assertEquals(20_000L, record.missedRingingDurationMillis)

        // Warm cache from disk snapshot after restart without querying ContentResolver
        every { resolver.query(any(), any(), any(), any(), any()) } returns null
        val callLogRepoRestarted = SystemCallLogRepository(
            context = ctx,
            ioDispatcher = Dispatchers.Unconfined,
            timeProvider = { now },
            missedCallRingRepository = MissedCallRingRepository(ctx, prefs = prefs, timeProvider = { now })
        ).apply {
            callLogContentUriProvider = { mockUri }
        }
        callLogRepoRestarted.warmCache()
        val warmed = callLogRepoRestarted.peekCallLogs(CallLogFilter.ALL, true)
        assertNotNull(warmed.firstOrNull())
        assertEquals(4, warmed.first().records.single().missedRingCount)

        // Verify getCallsForNumbers also returns enriched missed-call records
        val contactCursor = buildSingleMissedRowCursor(
            id = 77L,
            number = "+15559990001",
            name = "Missed Caller",
            date = now,
            simId = "sim1"
        )
        every { resolver.query(any(), any(), any(), any(), any()) } returns contactCursor
        val forContact = callLogRepo.getCallsForNumbers(listOf("+15559990001"))
        assertEquals(1, forContact.size)
        assertEquals(4, forContact.single().missedRingCount)
    }

    private fun mockIncomingCall(
        number: String,
        simId: String?,
        creationTime: Long,
        simulatedRinging: Boolean = false
    ): Triple<Call, Call.Details, () -> Call.Callback> {
        val call = mockk<Call>(relaxed = true)
        val details = mockk<Call.Details>(relaxed = true)
        val uri = mockk<Uri>(relaxed = true)
        val accountHandle = simId?.let { id ->
            mockk<PhoneAccountHandle>(relaxed = true).also { every { it.id } returns id }
        }
        every { uri.schemeSpecificPart } returns number
        every { details.handle } returns uri
        every { details.handlePresentation } returns TelecomManager.PRESENTATION_ALLOWED
        every { details.callDirection } returns Call.Details.DIRECTION_INCOMING
        every { details.accountHandle } returns accountHandle
        every { details.creationTimeMillis } returns creationTime
        every { call.details } returns details
        every { call.parent } returns null
        every { call.state } returns if (simulatedRinging) Call.STATE_SIMULATED_RINGING else Call.STATE_RINGING

        val cbSlot = slot<Call.Callback>()
        every { call.registerCallback(capture(cbSlot), any()) } returns Unit
        every { call.registerCallback(capture(cbSlot)) } returns Unit
        return Triple(call, details) { cbSlot.captured }
    }

    private fun buildSingleMissedRowCursor(
        id: Long,
        number: String,
        name: String,
        date: Long,
        simId: String?
    ): Cursor {
        var pos = -1
        return mockk<Cursor>(relaxed = true).also { c ->
            val cols = mapOf(
                android.provider.CallLog.Calls._ID to 0,
                android.provider.CallLog.Calls.NUMBER to 1,
                android.provider.CallLog.Calls.NUMBER_PRESENTATION to 2,
                android.provider.CallLog.Calls.CACHED_NAME to 3,
                android.provider.CallLog.Calls.DATE to 4,
                android.provider.CallLog.Calls.DURATION to 5,
                android.provider.CallLog.Calls.TYPE to 6,
                android.provider.CallLog.Calls.PHONE_ACCOUNT_ID to 7,
                android.provider.CallLog.Calls.GEOCODED_LOCATION to 8
            )
            every { c.getColumnIndex(any()) } answers { cols[firstArg()] ?: -1 }
            every { c.moveToNext() } answers {
                pos++
                pos == 0
            }
            every { c.getLong(0) } returns id
            every { c.getString(1) } returns number
            every { c.getInt(2) } returns android.provider.CallLog.Calls.PRESENTATION_ALLOWED
            every { c.getString(3) } returns name
            every { c.getLong(4) } returns date
            every { c.getLong(5) } returns 0L
            every { c.getInt(6) } returns android.provider.CallLog.Calls.MISSED_TYPE
            every { c.getString(7) } returns simId
            every { c.getString(8) } returns null
        }
    }

    private fun createInMemoryPrefs(backing: MutableMap<String, Any?>): SharedPreferences {
        val prefs = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>()
        every { prefs.contains(any()) } answers { backing.containsKey(firstArg()) }
        every { prefs.getString(any(), any()) } answers { backing[firstArg()] as? String ?: secondArg() }
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } answers {
            val key = firstArg<String>()
            val value = secondArg<String?>()
            if (value == null) backing.remove(key) else backing[key] = value
            editor
        }
        every { editor.remove(any()) } answers { backing.remove(firstArg()); editor }
        every { editor.commit() } returns true
        every { editor.apply() } returns Unit
        return prefs
    }
}
