package com.aura.phone.ui

import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.core.calllog.CallLogRepository
import com.aura.phone.core.contacts.ContactDetailsFull
import com.aura.phone.core.contacts.ContactGroupItem
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.contacts.EditableContactDraft
import com.aura.phone.core.contacts.MyProfileCard
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallGroup
import com.aura.phone.core.model.CallLogFilter
import com.aura.phone.core.model.CallRecord
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.core.settings.LocalSettingsRepository
import com.aura.phone.core.settings.RecentsLayoutMode
import com.aura.phone.ui.call.ActiveCallScreen
import com.aura.phone.ui.contacts.ContactEditorOverlay
import com.aura.phone.ui.contacts.ContactsScreen
import com.aura.phone.ui.favorites.FavoritesScreen
import com.aura.phone.ui.keypad.KeypadScreen
import com.aura.phone.ui.navigation.FloatingDialerNavigation
import com.aura.phone.ui.navigation.MainDestination
import com.aura.phone.ui.recents.RecentsScreen
import com.aura.phone.ui.settings.SettingsScreen
import com.aura.phone.ui.settings.SettingsSubpage
import com.aura.phone.ui.voicemail.VoicemailScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class ReferenceRedesignUiTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefsName = "ref_redesign_ui_test_${UUID.randomUUID()}"
    private val isolatedCtx = object : ContextWrapper(ctx) {
        override fun getSharedPreferences(name: String, mode: Int) =
            ctx.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    }

    @After
    fun cleanUp() {
        ctx.deleteSharedPreferences(prefsName)
    }

    @Test
    fun classicAndUnifiedLayoutSwitchUpdatesNavigationAndRecentsHeader() {
        var layoutMode by mutableStateOf(RecentsLayoutMode.CLASSIC)
        val contacts = listOf(
            ContactItem(1L, "k1", "Alice Bennett", isStarred = true, phones = listOf(ContactPhone("+1 555 210 1001", "+15552101001")))
        )
        val groups = listOf(
            CallGroup(
                primaryId = 10L,
                number = "+1 555 210 1001",
                displayName = "Alice Bennett",
                direction = CallDirection.OUTGOING,
                latestTimestampMillis = System.currentTimeMillis() - 60_000L,
                records = listOf(CallRecord(10L, "+1 555 210 1001", "Alice Bennett", System.currentTimeMillis() - 60_000L, 12L, CallDirection.OUTGOING)),
                dateGroup = "Today"
            )
        )
        val logRepo = object : CallLogRepository {
            override fun getCallLogs(filter: CallLogFilter) = flowOf(groups)
            override suspend fun deleteCall(callId: Long) = false
            override suspend fun deleteCalls(callIds: List<Long>) = false
        }

        compose.setContent {
            AuraTheme(reducedMotion = true) {
                Box(Modifier.fillMaxSize()) {
                    RecentsScreen(
                        callLogRepository = logRepo,
                        contacts = contacts,
                        favoriteContacts = contacts,
                        layoutMode = layoutMode,
                        onLayoutModeChange = { layoutMode = it },
                        onCallClick = {}
                    )
                    FloatingDialerNavigation(
                        selectedDestination = MainDestination.RECENTS,
                        layoutMode = layoutMode,
                        onSelectDestination = {},
                        onOpenDialpad = {},
                        onOpenSearch = {},
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        // R01 Classic mode shows 5-tab bar + All / Missed top pill
        compose.onNodeWithText("Favourites").assertIsDisplayed()
        compose.onNodeWithText("Voicemail").assertIsDisplayed()
        compose.onNodeWithText("All").assertIsDisplayed()
        compose.onNodeWithText("Missed").assertIsDisplayed()

        // Switch via R20 filter popover to Unified mode
        compose.onNodeWithTag("recents_filter_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unified").performClick()
        compose.waitForIdle()

        // R19 Unified mode shows 3-tab bar ("Calls", "Contacts", "Keypad") + detached Search FAB + "Calls" title
        assertEquals(0, compose.onAllNodesWithText("Favourites").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Voicemail").fetchSemanticsNodes().size)
        compose.onNodeWithTag("nav_search_fab").assertIsDisplayed()
    }

    @Test
    fun recentsMultiSelectAndDeleteCallsBatchRepositoryDelete() {
        var deletedIds: List<Long> = emptyList()
        val groups = listOf(
            CallGroup(
                primaryId = 55L,
                number = "+1 555 210 1001",
                displayName = "Alice Bennett",
                direction = CallDirection.OUTGOING,
                latestTimestampMillis = System.currentTimeMillis() - 60_000L,
                records = listOf(CallRecord(55L, "+1 555 210 1001", "Alice Bennett", System.currentTimeMillis() - 60_000L, 12L, CallDirection.OUTGOING)),
                dateGroup = "Today"
            )
        )
        val logRepo = object : CallLogRepository {
            override fun getCallLogs(filter: CallLogFilter) = flowOf(groups)
            override suspend fun deleteCall(callId: Long) = true
            override suspend fun deleteCalls(callIds: List<Long>): Boolean {
                deletedIds = callIds
                return true
            }
        }

        compose.setContent {
            AuraTheme(reducedMotion = true) {
                RecentsScreen(callLogRepository = logRepo, onCallClick = {})
            }
        }

        compose.onNodeWithTag("recents_edit_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Select").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Select All").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete Selected", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()

        assertEquals(listOf(55L), deletedIds)
    }

    @Test
    fun favoritesEditModeAllowsReorderingAndPersistsOrder() {
        val extras = CallExtrasRepository(isolatedCtx)
        val favFlow = MutableStateFlow(
            listOf(
                ContactItem(1L, "k1", "Alice", isStarred = true, phones = listOf(ContactPhone("5551", "5551"))),
                ContactItem(2L, "k2", "Bob", isStarred = true, phones = listOf(ContactPhone("5552", "5552")))
            )
        )
        val repo = object : ContactsRepository {
            override fun getContacts(): Flow<List<ContactItem>> = favFlow
            override fun getStarredContacts(): Flow<List<ContactItem>> = favFlow
            override suspend fun toggleStar(contactId: Long, isStarred: Boolean): Boolean = true
            override suspend fun isContact(number: String): Boolean = false
            override suspend fun findLookupKeyByNumber(number: String): String? = null
        }

        compose.setContent {
            AuraTheme(reducedMotion = true) {
                FavoritesScreen(
                    contactsRepository = repo,
                    onCallClick = {},
                    callExtrasRepository = extras
                )
            }
        }

        compose.onNodeWithText("Edit").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Done editing favourites").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithContentDescription("Remove Alice").fetchSemanticsNodes().isNotEmpty())
        val actions = compose.onNodeWithContentDescription("Alice")
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnUiThread {
            actions.first { it.label == "Move down" }.action.invoke()
        }
        compose.waitForIdle()

        runBlocking {
            val savedOrder = extras.favoriteOrder.first()
            assertEquals(listOf(2L, 1L), savedOrder)
        }
    }

    @Test
    fun contactEditorShowsExtendedFieldsAndPhotoOptions() {
        val repo = object : ContactsRepository {
            override fun getContacts(): Flow<List<ContactItem>> = flowOf(emptyList())
            override fun getStarredContacts(): Flow<List<ContactItem>> = flowOf(emptyList())
            override suspend fun toggleStar(contactId: Long, isStarred: Boolean) = true
            override suspend fun isContact(number: String): Boolean = false
            override suspend fun findLookupKeyByNumber(number: String): String? = null
            override suspend fun createContact(draft: EditableContactDraft) = 99L
        }

        compose.setContent {
            AuraTheme(reducedMotion = true) {
                ContactEditorOverlay(
                    initialDraft = EditableContactDraft(),
                    contactsRepository = repo,
                    onSaved = {},
                    onDismiss = {}
                )
            }
        }

        compose.onNodeWithText("New Contact").assertIsDisplayed()
        compose.onNodeWithText("Add Photo").assertIsDisplayed()
        compose.onNodeWithText("add phone").assertIsDisplayed()
        compose.onNodeWithText("add email").assertIsDisplayed()
        compose.onNodeWithText("add pronouns").assertIsDisplayed()
        compose.onNodeWithText("Ringtone").assertIsDisplayed()
    }

    @Test
    fun voicemailScreenOpensCustomNumberDialog() {
        var savedNumber: String? = null
        compose.setContent {
            AuraTheme(reducedMotion = true) {
                VoicemailScreen(
                    customVoicemailNumber = "",
                    isDefaultDialer = false,
                    contactsByKey = emptyMap(),
                    onCallVoicemail = {},
                    onCallNumber = {},
                    onSaveVoicemailNumber = { savedNumber = it },
                    onRequestDefaultDialer = {}
                )
            }
        }

        compose.onNodeWithText("Voicemail").assertIsDisplayed()
        compose.onNodeWithText("Call Voicemail").assertIsDisplayed()
        compose.onNodeWithText("Number").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Voicemail number").assertIsDisplayed()
    }

    private fun saveScreenshot(name: String) {
        compose.waitForIdle()
        val bmp = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/aura_redesign")
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun captureRedesignedScreensForVisualReview() {
        var stage by mutableIntStateOf(0)
        val contacts = listOf(
            ContactItem(1L, "k1", "Alice Bennett", isStarred = true, phones = listOf(ContactPhone("+1 555 210 1001", "+15552101001", "Mobile", android.provider.ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE))),
            ContactItem(2L, "k2", "Daniel Brooks", isStarred = true, phones = listOf(ContactPhone("+1 555 210 1002", "+15552101002", "Work", android.provider.ContactsContract.CommonDataKinds.Phone.TYPE_WORK)))
        )
        val now = System.currentTimeMillis()
        val logs = listOf(
            CallGroup(10L, "+1 555 210 1001", "Alice Bennett", now - 600_000L, CallDirection.OUTGOING, "sim1",
                listOf(CallRecord(10L, "+1 555 210 1001", "Alice Bennett", now - 600_000L, 45L, CallDirection.OUTGOING, "sim1")), "Today"),
            CallGroup(11L, "+1 555 830 9944", "+1 555 830 9944", now - 7_200_000L, CallDirection.MISSED, "sim1",
                listOf(CallRecord(11L, "+1 555 830 9944", null, now - 7_200_000L, 0L, CallDirection.MISSED, "sim1")), "Today")
        )
        val logRepo = object : CallLogRepository {
            override fun getCallLogs(filter: CallLogFilter) = flowOf(logs)
            override suspend fun deleteCall(callId: Long) = true
            override suspend fun deleteCalls(callIds: List<Long>) = true
        }
        val contactsRepo = object : ContactsRepository {
            override fun getContacts(): Flow<List<ContactItem>> = flowOf(contacts)
            override fun getStarredContacts(): Flow<List<ContactItem>> = flowOf(contacts)
            override suspend fun toggleStar(contactId: Long, isStarred: Boolean) = true
            override suspend fun isContact(number: String) = false
            override suspend fun findLookupKeyByNumber(number: String): String? = null
        }
        val settingsRepo = LocalSettingsRepository(isolatedCtx)
        val extrasRepo = CallExtrasRepository(isolatedCtx)

        compose.setContent {
            AuraTheme(reducedMotion = true) {
                when (stage) {
                    0 -> Box(Modifier.fillMaxSize()) {
                        RecentsScreen(callLogRepository = logRepo, contacts = contacts, favoriteContacts = contacts, layoutMode = RecentsLayoutMode.CLASSIC, onCallClick = {})
                        FloatingDialerNavigation(MainDestination.RECENTS, layoutMode = RecentsLayoutMode.CLASSIC, onSelectDestination = {}, onOpenDialpad = {}, onOpenSearch = {}, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                    1 -> Box(Modifier.fillMaxSize()) {
                        RecentsScreen(callLogRepository = logRepo, contacts = contacts, favoriteContacts = contacts, layoutMode = RecentsLayoutMode.UNIFIED, onCallClick = {})
                        FloatingDialerNavigation(MainDestination.RECENTS, layoutMode = RecentsLayoutMode.UNIFIED, onSelectDestination = {}, onOpenDialpad = {}, onOpenSearch = {}, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                    2 -> Box(Modifier.fillMaxSize()) {
                        FavoritesScreen(contactsRepository = contactsRepo, allContacts = contacts, callExtrasRepository = extrasRepo, onCallClick = {})
                        FloatingDialerNavigation(MainDestination.FAVOURITES, layoutMode = RecentsLayoutMode.CLASSIC, onSelectDestination = {}, onOpenDialpad = {}, onOpenSearch = {}, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                    3 -> Box(Modifier.fillMaxSize()) {
                        KeypadScreen(initialNumber = "555210", simAccounts = listOf(SimAccount("sim1", "SIM 1", 0)), onPlaceCall = { _, _ -> })
                        FloatingDialerNavigation(MainDestination.KEYPAD, layoutMode = RecentsLayoutMode.CLASSIC, onSelectDestination = {}, onOpenDialpad = {}, onOpenSearch = {}, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                    4 -> Box(Modifier.fillMaxSize()) {
                        VoicemailScreen(customVoicemailNumber = "", isDefaultDialer = false, contactsByKey = emptyMap(), onCallVoicemail = {}, onCallNumber = {}, onSaveVoicemailNumber = {}, onRequestDefaultDialer = {})
                        FloatingDialerNavigation(MainDestination.VOICEMAIL, layoutMode = RecentsLayoutMode.CLASSIC, onSelectDestination = {}, onOpenDialpad = {}, onOpenSearch = {}, modifier = Modifier.align(Alignment.BottomCenter))
                    }
                    5 -> ContactEditorOverlay(initialDraft = EditableContactDraft(), contactsRepository = contactsRepo, onSaved = {}, onDismiss = {})
                    6 -> ActiveCallScreen(
                        call = CallSnapshot("c1", "+1 555 210 1001", "Alice Bennett", CallState.ACTIVE, false, isSavedContact = true),
                        isMuted = false,
                        audioRoute = com.aura.phone.core.model.AudioRoute.EARPIECE,
                        onMuteToggle = {}, onHoldToggle = {}, onAudioRouteToggle = {},
                        onEndCall = {}, onDtmfDigitPress = {}, onDtmfDigitRelease = {}
                    )
                    7 -> SettingsScreen(
                        settingsRepository = settingsRepo,
                        onNavigateBack = {}, onOpenPosterStudio = {}, onOpenSpamShield = {}, onOpenReminders = {}
                    )
                }
            }
        }

        val names = listOf(
            "ref_01_recents_classic",
            "ref_02_recents_unified",
            "ref_03_favourites",
            "ref_04_keypad",
            "ref_05_voicemail",
            "ref_06_contact_editor",
            "ref_07_active_call",
            "ref_08_settings"
        )
        names.forEachIndexed { idx, fileName ->
            stage = idx
            saveScreenshot(fileName)
        }
    }
}
