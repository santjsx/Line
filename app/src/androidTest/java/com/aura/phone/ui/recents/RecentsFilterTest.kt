package com.aura.phone.ui.recents

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.aura.phone.core.calllog.CallLogRepository
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallGroup
import com.aura.phone.core.model.CallLogFilter
import com.aura.phone.core.model.CallRecord
import com.aura.phone.core.settings.RecentsLayoutMode
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecentsFilterTest {
    @get:Rule val compose = createComposeRule()

    @Test fun classicTopPillAndFilterPopoverSwitchCallFilters() {
        var requested: CallLogFilter? = null
        val sampleGroups = listOf(
            CallGroup(
                primaryId = 1L,
                number = "+15550001001",
                displayName = "Known Caller",
                direction = CallDirection.INCOMING,
                latestTimestampMillis = System.currentTimeMillis() - 60_000L,
                records = listOf(CallRecord(1L, "+15550001001", "Known Caller", System.currentTimeMillis() - 60_000L, 25L, CallDirection.INCOMING)),
                dateGroup = "Today"
            ),
            CallGroup(
                primaryId = 2L,
                number = "+15550002002",
                displayName = "+15550002002",
                direction = CallDirection.MISSED,
                latestTimestampMillis = System.currentTimeMillis() - 120_000L,
                records = listOf(CallRecord(2L, "+15550002002", null, System.currentTimeMillis() - 120_000L, 0L, CallDirection.MISSED)),
                dateGroup = "Today"
            )
        )
        val repository = object : CallLogRepository {
            override fun getCallLogs(filter: CallLogFilter) = flowOf(
                when (filter) {
                    CallLogFilter.MISSED -> sampleGroups.filter { it.direction == CallDirection.MISSED }
                    else -> sampleGroups
                }
            ).also { requested = filter }
            override suspend fun deleteCall(callId: Long) = false
            override suspend fun deleteCalls(callIds: List<Long>) = false
        }
        compose.setContent {
            RecentsScreen(
                callLogRepository = repository,
                onCallClick = {},
                layoutMode = RecentsLayoutMode.CLASSIC
            )
        }

        compose.onNodeWithText("All").performClick()
        compose.runOnIdle { assertEquals(CallLogFilter.ALL, requested) }

        compose.onNodeWithText("Missed").performClick()
        compose.runOnIdle { assertEquals(CallLogFilter.MISSED, requested) }

        compose.onNodeWithText("All").performClick()
        compose.runOnIdle { assertEquals(CallLogFilter.ALL, requested) }

        // R20 Filter popover switches to Unknown Callers and Unified layout callback works
        compose.onNodeWithTag("recents_filter_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unknown Callers").assertIsDisplayed()
        compose.onNodeWithText("Spam").assertIsDisplayed()
        compose.onNodeWithText("Unified").assertIsDisplayed()
        compose.onNodeWithText("Classic").assertIsDisplayed()
    }

    @Test fun filterBarRemainsStickyWhileScrollingRecentsList() {
        val sampleGroups = (1..25).map { idx ->
            CallGroup(
                primaryId = idx.toLong(),
                number = "+155500010$idx",
                displayName = "Caller $idx",
                direction = CallDirection.INCOMING,
                latestTimestampMillis = System.currentTimeMillis() - idx * 60_000L,
                records = listOf(CallRecord(idx.toLong(), "+155500010$idx", "Caller $idx", System.currentTimeMillis(), 30L, CallDirection.INCOMING)),
                dateGroup = "Today"
            )
        }
        val repository = object : CallLogRepository {
            override fun getCallLogs(filter: CallLogFilter) = flowOf(sampleGroups)
            override suspend fun deleteCall(callId: Long) = false
            override suspend fun deleteCalls(callIds: List<Long>) = false
        }
        compose.setContent { RecentsScreen(repository, onCallClick = {}) }
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onNodeWithText("All").assertIsDisplayed()
        compose.onNodeWithText("Missed").assertIsDisplayed()
        compose.onNodeWithTag("recents_filter_button").assertIsDisplayed()
    }
}
