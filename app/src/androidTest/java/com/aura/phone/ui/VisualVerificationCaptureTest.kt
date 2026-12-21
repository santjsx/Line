package com.aura.phone.ui

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.phone.AuraApplication
import com.aura.phone.core.calllog.CallStatisticsLoadState
import com.aura.phone.core.calllog.CallStatisticsPeriod
import com.aura.phone.core.calllog.RawCallStatRow
import com.aura.phone.core.contacts.EditableContactDraft
import com.aura.phone.core.designsystem.components.BlockOrReportDialog
import com.aura.phone.core.designsystem.components.NumberActionSheet
import com.aura.phone.core.designsystem.components.SimSelectionDialog
import com.aura.phone.ui.contacts.AddNumberOptionsSheet
import com.aura.phone.ui.contacts.ContactCallHistorySheet
import com.aura.phone.ui.contacts.ContactEditorOverlay
import com.aura.phone.ui.contacts.SelectExistingContactSheet
import com.aura.phone.ui.onboarding.DefaultDialerPrompt
import com.aura.phone.ui.reminders.RemindersBottomSheet
import com.aura.phone.ui.settings.AppLanguageFallbackDialog
import com.aura.phone.ui.settings.CallStatisticsOverviewContent
import com.aura.phone.ui.spam.SpamShieldScreen
import com.aura.phone.ui.updates.OtaUpdateScreen
import com.aura.phone.ui.voicemail.VoicemailScreen
import com.aura.phone.core.calllog.CallLogRepository
import com.aura.phone.core.contacts.ContactGroupItem
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.contacts.MyProfileCard
import com.aura.phone.core.designsystem.components.MonochromeMenuItem
import com.aura.phone.core.designsystem.components.MonochromePopupMenu
import com.aura.phone.core.designsystem.theme.AuraTheme
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.ThemeMode
import com.aura.phone.core.model.AudioRoute
import com.aura.phone.core.model.CallCapabilities
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallGroup
import com.aura.phone.core.model.CallLogFilter
import com.aura.phone.core.model.CallRecord
import com.aura.phone.core.model.CallSnapshot
import com.aura.phone.core.model.CallState
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.ContactPhone
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.poster.PosterRepository
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.poster.model.PosterPresets
import com.aura.phone.core.search.T9SearchEngine
import com.aura.phone.core.settings.AppSettings
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.core.settings.CallScreenThemeId
import com.aura.phone.core.settings.LocalSettingsRepository
import com.aura.phone.ui.call.ActiveCallScreen
import com.aura.phone.ui.call.IncomingCallScreen
import com.aura.phone.ui.contacts.ContactDetailContent
import com.aura.phone.ui.contacts.ContactsScreen
import com.aura.phone.ui.keypad.DialpadBottomSheetOverlay
import com.aura.phone.ui.navigation.FloatingDialerNavigation
import com.aura.phone.ui.navigation.MainDestination
import com.aura.phone.ui.postcall.PostCallSummaryScreen
import com.aura.phone.ui.poster.PosterStudioScreen
import com.aura.phone.ui.recents.RecentsScreen
import com.aura.phone.ui.search.SearchScreen
import com.aura.phone.ui.settings.SettingsScreen
import com.aura.phone.ui.settings.SettingsSubpage
import com.aura.phone.ui.settings.SettingsSubpageHost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class OledVisualVerificationCaptureTest : VisualVerificationCaptureTest() {
    override val theme = ThemeMode.OLED_GRADIENT
}

open class VisualVerificationCaptureTest {
    protected open val theme = ThemeMode.VICE_CITY
    private val prefix get() = InstrumentationRegistry.getArguments().getString("capturePrefix", "") +
        if (theme == ThemeMode.VICE_CITY) "" else "oled_"

    @get:Rule val compose = createComposeRule()

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val outDir: File by lazy {
        File(ctx.getExternalFilesDir(null), "redesign_screenshots").apply { mkdirs() }
    }

    private fun saveCapture(
        name: String,
        useUiAutomation: Boolean = false,
        waitForPresentation: Boolean = useUiAutomation
    ) {
        compose.waitForIdle()
        if (waitForPresentation) {
            // Compose idleness can precede SurfaceFlinger presenting a new window or preview.
            Thread.sleep(1000)
            compose.waitForIdle()
        }
        val bmp = if (useUiAutomation) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        } else {
            compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        }
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "${prefix}$name.png")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_PICTURES}/aura_redesign")
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private val sampleContacts = listOf(
        ContactItem(1L, "k1", "Alice Bennett", isStarred = true, phones = listOf(ContactPhone("+1 555 210 1001", "+15552101001"))),
        ContactItem(2L, "k2", "Daniel Brooks", isStarred = true, phones = listOf(ContactPhone("+1 555 210 1002", "+15552101002"))),
        ContactItem(3L, "k3", "Maya Rao", isStarred = false, phones = listOf(ContactPhone("+1 555 210 1003", "+15552101003"))),
        ContactItem(4L, "k4", "రాము", isStarred = false, phones = listOf(ContactPhone("+91 98402 51299", "+919840251299")))
    )

    // Preserve Today/Yesterday grouping with stable local times across captures.
    private val now = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 14)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    private val sampleLogs = listOf(
        CallGroup(101L, "+1 555 210 1001", "Alice Bennett", now - 900_000L, CallDirection.OUTGOING, "sim1",
            listOf(CallRecord(101L, "+1 555 210 1001", "Alice Bennett", now - 900_000L, 42L, CallDirection.OUTGOING, "sim1")), "Today"),
        CallGroup(102L, "+1 555 830 9944", "+1 555 830 9944", now - 7_200_000L, CallDirection.MISSED, "sim1",
            listOf(CallRecord(102L, "+1 555 830 9944", null, now - 7_200_000L, 0L, CallDirection.MISSED, "sim1")), "Today"),
        CallGroup(103L, "+1 555 210 1002", "Daniel Brooks", now - 86_400_000L, CallDirection.INCOMING, "sim2",
            listOf(
                CallRecord(103L, "+1 555 210 1002", "Daniel Brooks", now - 86_400_000L, 128L, CallDirection.INCOMING, "sim2"),
                CallRecord(104L, "+1 555 210 1002", "Daniel Brooks", now - 90_000_000L, 15L, CallDirection.OUTGOING, "sim2")
            ), "Yesterday")
    )

    private val fakeCallLogRepo = object : CallLogRepository {
        override fun getCallLogs(filter: CallLogFilter): Flow<List<CallGroup>> = flowOf(sampleLogs)
        override suspend fun deleteCall(callId: Long) = true
        override suspend fun deleteCalls(callIds: List<Long>) = true
    }

    private val fakeContactsRepo = object : ContactsRepository {
        override fun getContacts() = flowOf(sampleContacts)
        override fun getStarredContacts() = flowOf(sampleContacts.filter { it.isStarred })
        override suspend fun toggleStar(contactId: Long, isStarred: Boolean) = true
        override suspend fun isContact(number: String) = true
        override suspend fun findLookupKeyByNumber(number: String) = "k1"
        override suspend fun getMyProfile() = MyProfileCard("AURA User", null, listOf("+1 555 010 0000"))
        override suspend fun getContactGroups() = listOf(ContactGroupItem(1L, "Family", null), ContactGroupItem(2L, "Work", null))
    }

    @Test
    fun captureSettingsAndOverlays() {
        val app = ctx.applicationContext as AuraApplication
        // Start the isolated screenshot process with an empty timeline, free of boot timestamps.
        if (InstrumentationRegistry.getArguments().getString("capturePrefix") != null) {
            app.callingDiagnostics.clear()
        }
        val pages = SettingsSubpage.entries.filterNot { it == SettingsSubpage.APP_UPDATES }
        val overlays = listOf(
            "language", "sim_choice", "number_actions", "block_report", "save_number",
            "choose_contact", "contacts_permission", "edit_contact", "new_contact",
            "history", "reminders", "default_dialer", "voicemail", "spam", "updates",
            "Blocked calls", "Blocked numbers", "Trusted numbers", "update_source",
            "statistics", "statistics_empty", "statistics_error", "statistics_permission"
        )
        val screens = pages.map { it.name.lowercase() } + overlays
        val number = sampleContacts.first().phones.first().number
        val accounts = listOf(SimAccount("one", "SIM 1", 0), SimAccount("two", "SIM 2", 1))
        val rows = listOf(1, 1, 2, 3, 5, 6).map { RawCallStatRow(it, System.currentTimeMillis(), 60L) }
        var index by mutableIntStateOf(0)
        compose.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                Box(Modifier.fillMaxSize().background(LocalAuraPalette.current.background)) {
                    androidx.compose.runtime.key(index) {
                        val screen = screens[index]
                        if (index < pages.size) {
                            SettingsSubpageHost(pages[index], AppSettings(themeMode = theme),
                                app.settingsRepository, app, {}, {})
                        } else when (screen) {
                            "language" -> AppLanguageFallbackDialog("en", {}, {})
                            "sim_choice" -> SimSelectionDialog(accounts, "one", onSelectSim = { _, _ -> }, onDismiss = {})
                            "number_actions" -> NumberActionSheet("Alice Bennett", number, {}, {}, {}, {}, {})
                            "block_report" -> BlockOrReportDialog("Alice Bennett", number, {}, { _, _ -> })
                            "save_number" -> AddNumberOptionsSheet(number, {}, {}, {})
                            "choose_contact", "contacts_permission" -> SelectExistingContactSheet(
                                sampleContacts, number, hasContactsPermission = screen == "choose_contact",
                                onSelectContact = {}, onDismiss = {}
                            )
                            "edit_contact", "new_contact" -> ContactEditorOverlay(
                                if (screen == "edit_contact") EditableContactDraft(contactId = 1L, firstName = "Alice")
                                else EditableContactDraft(), fakeContactsRepo, onSaved = {}, onDismiss = {}
                            )
                            "history" -> ContactCallHistorySheet(sampleContacts.first(), fakeCallLogRepo, {}, {})
                            "reminders" -> RemindersBottomSheet(app.reminderRepository, {}, {})
                            "default_dialer" -> DefaultDialerPrompt(false, {}, {})
                            "voicemail" -> VoicemailScreen("", false, emptyMap(), {}, {}, {}, {})
                            "spam", "Blocked calls", "Blocked numbers", "Trusted numbers" -> SpamShieldScreen({})
                            "updates", "update_source" -> OtaUpdateScreen(app.otaUpdateManager, {})
                            else -> CallStatisticsOverviewContent(
                                when (screen) {
                                    "statistics_empty" -> CallStatisticsLoadState.Loaded(emptyList())
                                    "statistics_error" -> CallStatisticsLoadState.Error
                                    "statistics_permission" -> CallStatisticsLoadState.PermissionDenied
                                    else -> CallStatisticsLoadState.Loaded(rows)
                                }, CallStatisticsPeriod.ALL_TIME, {}
                            )
                        }
                    }
                }
            }
        }
        screens.forEachIndexed { i, screen ->
            compose.runOnIdle { index = i }
            compose.waitForIdle()
            when (screen) {
                "Blocked calls", "Blocked numbers", "Trusted numbers" ->
                    compose.onNodeWithText(screen).performScrollTo().performClick()
                "update_source" -> compose.onNodeWithText("Source").performClick()
            }
            saveCapture("audit_${screen.lowercase().replace(' ', '_')}", useUiAutomation = true)
        }
    }

    @androidx.compose.runtime.Composable
    private fun SampleRecents() {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            RecentsScreen(
                callLogRepository = fakeCallLogRepo,
                contacts = sampleContacts,
                simAccounts = listOf(SimAccount("sim1", "SIM 1", 0), SimAccount("sim2", "SIM 2", 1)),
                onCallClick = {}
            )
            FloatingDialerNavigation(
                selectedDestination = MainDestination.RECENTS,
                onSelectDestination = {},
                onOpenDialpad = {},
                onOpenSearch = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    @Test
    fun selectEveryThemeFromRecents() {
        var active by androidx.compose.runtime.mutableStateOf(theme)
        var choosing by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            AuraTheme(themeMode = active, reducedMotion = true) {
                SampleRecents()
                if (choosing) {
                    com.aura.phone.ui.settings.ThemeDialog(active, { choosing = false }) {
                        active = it
                        choosing = false
                    }
                }
            }
        }
        ThemeMode.entries.forEachIndexed { i, mode ->
            compose.runOnIdle { choosing = true }
            if (i == 0) saveCapture("theme_picker", useUiAutomation = true)
            compose.onNodeWithText(mode.label).performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(mode, active)
                assertEquals(false, choosing)
            }
            saveCapture("theme_${mode.name.lowercase()}", waitForPresentation = true)
        }
    }

    @Test fun verifyBackupJsonRoundtripAndCaptureScreens() {
        val prefsName = "capture_test_${UUID.randomUUID()}"
        val isolated = object : ContextWrapper(ctx) {
            override fun getSharedPreferences(name: String, mode: Int) = ctx.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        }
        try {
            val extras = CallExtrasRepository(isolated)
            extras.setSpeedDial('2', "+15552101001", "Alice")
            extras.saveNote("+15552101001", "Alice", "Project sync")
            val json = extras.exportBackupJson(AppSettings(themeMode = ThemeMode.VICE_CITY, callScreenTheme = CallScreenThemeId.VICE_CITY, dialpadTones = false))
                .replace("\"VICE_CITY\"", "\"LIGHT\"")
            extras.clearSpeedDial('2')
            val restored = extras.importBackupJson(json, AppSettings())
            assertNotNull(restored)
            assertEquals(ThemeMode.VICE_CITY, restored!!.themeMode)
            assertEquals(CallScreenThemeId.VICE_CITY, restored.callScreenTheme)
            assertFalse(restored.dialpadTones)
            assertEquals("Alice", extras.getSpeedDialForDigit('2')?.displayName)
        } finally {
            ctx.deleteSharedPreferences(prefsName)
        }

        val themePrefsName = "theme_cap_${UUID.randomUUID()}"
        val themeRepo = LocalSettingsRepository(ctx, ctx.getSharedPreferences(themePrefsName, Context.MODE_PRIVATE))
        val incomingCall = CallSnapshot("inc", "+1 555 210 1001", "Alice Bennett", CallState.RINGING_INCOMING, true, SimAccount("s1", "SIM 1 · Carrier", 0))
        val outgoingCall = CallSnapshot("out", "+1 555 210 1001", "Alice Bennett", CallState.DIALING, false, SimAccount("s1", "SIM 1 · Carrier", 0))
        val activeCall = CallSnapshot(
            "act", "+1 555 210 1001", "Alice Bennett", CallState.ACTIVE, false,
            SimAccount("s1", "SIM 1 · Carrier", 0), connectTimeMillis = System.currentTimeMillis() - 15_000L,
            capabilities = CallCapabilities(canHold = true, canMute = true)
        )
        val searchEngine = T9SearchEngine().apply { updateIndex(sampleContacts) }

        var step by mutableIntStateOf(0)

        compose.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                when (step) {
                    0 -> SampleRecents()
                    1 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        DialpadBottomSheetOverlay(
                            visible = true,
                            dialedNumber = "+1555210",
                            onDialedNumberChange = {},
                            simAccounts = listOf(SimAccount("sim1", "SIM 1", 0)),
                            t9SearchEngine = searchEngine,
                            onPlaceCall = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                    2 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        ContactsScreen(
                            contactsRepository = fakeContactsRepo,
                            onCallClick = { _, _ -> },
                            onCustomizePoster = {}
                        )
                        FloatingDialerNavigation(
                            selectedDestination = MainDestination.CONTACTS,
                            onSelectDestination = {},
                            onOpenDialpad = {},
                            onOpenSearch = {},
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                    3 -> SearchScreen(
                        contacts = sampleContacts,
                        suggestedContacts = sampleContacts,
                        t9SearchEngine = searchEngine,
                        onCallClick = {},
                        onSelectContact = {},
                        onNavigateBack = {}
                    )
                    4 -> SettingsScreen(
                        settingsRepository = themeRepo,
                        onNavigateBack = {},
                        onOpenPosterStudio = {},
                        onOpenSpamShield = {},
                        onOpenReminders = {}
                    )
                    5 -> IncomingCallScreen(call = incomingCall, reducedMotion = true, onAnswer = {}, onDecline = {})
                    6 -> IncomingCallScreen(call = incomingCall, reducedMotion = true, hasVoicemailConfigured = true, startRevealed = true, onAnswer = {}, onDecline = {})
                    7 -> ActiveCallScreen(
                        call = outgoingCall, isMuted = false, audioRoute = AudioRoute.EARPIECE,
                        onMuteToggle = {}, onHoldToggle = {}, onAudioRouteToggle = {},
                        onEndCall = {}, onDtmfDigitPress = {}, onDtmfDigitRelease = {}
                    )
                    8 -> ActiveCallScreen(
                        call = activeCall, isMuted = false, audioRoute = AudioRoute.EARPIECE,
                        onMuteToggle = {}, onHoldToggle = {}, onAudioRouteToggle = {},
                        onEndCall = {}, onDtmfDigitPress = {}, onDtmfDigitRelease = {}
                    )
                    9 -> PostCallSummaryScreen(
                        call = activeCall.copy(state = CallState.DISCONNECTED),
                        frozenDurationSeconds = 42L,
                        isContactSaved = true,
                        onRedial = {},
                        onDismiss = {}
                    )
                    10 -> SettingsScreen(
                        settingsRepository = themeRepo,
                        onNavigateBack = {},
                        onOpenPosterStudio = {},
                        onOpenSpamShield = {},
                        onOpenReminders = {}
                    )
                    11 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        ContactsScreen(
                            contactsRepository = fakeContactsRepo,
                            onCallClick = { _, _ -> },
                            onCustomizePoster = {}
                        )
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 80.dp, end = 16.dp)) {
                            MonochromePopupMenu(
                                expanded = true,
                                items = listOf(
                                    MonochromeMenuItem("Settings", Icons.Outlined.Tune) {},
                                    MonochromeMenuItem("Help and feedback", Icons.Outlined.Feedback) {}
                                ),
                                onDismiss = {}
                            )
                        }
                    }
                    12 -> Box(Modifier.width(320.dp).background(Color.Black)) {
                        ActiveCallScreen(
                            call = activeCall, isMuted = false, audioRoute = AudioRoute.EARPIECE,
                            onMuteToggle = {}, onHoldToggle = {}, onAudioRouteToggle = {},
                            onEndCall = {}, onDtmfDigitPress = {}, onDtmfDigitRelease = {}
                        )
                    }
                    13 -> Box(
                        Modifier
                            .fillMaxSize()
                            .background(LocalAuraPalette.current.bottomSheet)
                            .padding(top = 36.dp)
                    ) {
                        ContactDetailContent(
                            contact = ContactItem(
                                id = 1L,
                                lookupKey = "k1",
                                displayName = "Alice Bennett",
                                isStarred = true,
                                phones = listOf(
                                    ContactPhone("+1 555 210 1001", "+15552101001", "Mobile"),
                                    ContactPhone("+15552101001", "+15552101001", "Mobile"),
                                    ContactPhone("+1 555 210 9900", "+15552109900", "Work")
                                )
                            ),
                            existingNote = "Prefers callback after 4 PM",
                            availableSims = listOf(SimAccount("sim1", "Jio", 0), SimAccount("sim2", "Airtel", 1)),
                            preferredSimId = "sim1",
                            onCall = {},
                            onMessage = {},
                            onEdit = {},
                            onShare = {},
                            onStarToggle = {},
                            onCustomizePoster = {},
                            onBlock = {}
                        )
                    }
                    14 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(
                            callLogRepository = fakeCallLogRepo,
                            contacts = sampleContacts,
                            simAccounts = listOf(SimAccount("sim1", "Jio", 0), SimAccount("sim2", "Airtel", 1)),
                            showSuggestedContacts = false,
                            onCallClick = {}
                        )
                    }
                    15 -> SettingsSubpageHost(
                        subpage = SettingsSubpage.APP_INFO,
                        settings = AppSettings(),
                        settingsRepository = themeRepo,
                        app = ctx.applicationContext as AuraApplication,
                        onNavigateBack = {},
                        onOpenPosterStudio = {}
                    )
                    16 -> {
                        val posterRepo = object : PosterRepository {
                            override fun getPosterForContact(lookupKey: String): Flow<ContactPoster?> = flowOf(PosterPresets.VICE_CITY.poster)
                            override fun getGlobalPoster(): Flow<ContactPoster> = flowOf(PosterPresets.VICE_CITY.poster)
                            override fun resolvePoster(lookupKey: String?): Flow<ContactPoster> = flowOf(PosterPresets.VICE_CITY.poster)
                            override suspend fun savePoster(poster: ContactPoster): Boolean = true
                            override suspend fun deletePoster(lookupKey: String): Boolean = true
                            override suspend fun importPhotoAsset(sourceUri: android.net.Uri): String? = null
                        }
                        PosterStudioScreen(
                            posterRepository = posterRepo,
                            contactLookupKey = "k1",
                            contactName = "Alice Bennett",
                            onDismiss = {},
                            onSaved = {}
                        )
                    }
                    17 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        DialpadBottomSheetOverlay(
                            visible = true,
                            dialedNumber = "",
                            onDialedNumberChange = {},
                            simAccounts = listOf(SimAccount("sim1", "SIM 1", 0), SimAccount("sim2", "SIM 2", 1)),
                            t9SearchEngine = searchEngine,
                            onPlaceCall = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                    18 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        val sampleRelease = com.aura.phone.core.updates.OtaReleaseInfo(
                            tagName = "v2.11.0",
                            versionName = "2.11.0",
                            versionCode = 25L,
                            title = "Line v2.11.0",
                            changelog = "Unique Sunset Grid keypad, solid typography across calls, and native in-app updates.",
                            publishedAt = null,
                            assetName = "line-2.11.0-release.apk",
                            downloadUrl = "https://github.com/santjsx/Line/releases/download/v2.11.0/line-2.11.0-release.apk",
                            apiAssetUrl = null,
                            sizeBytes = 14_680_064L,
                            expectedSha256 = "a".repeat(64)
                        )
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        com.aura.phone.ui.updates.UpdatePromptDialog(
                            state = com.aura.phone.core.updates.OtaUpdateState(
                                currentVersionName = "2.10.1",
                                currentVersionCode = 24L,
                                phase = com.aura.phone.core.updates.OtaPhase.UpdateAvailable(sampleRelease),
                                isPromptVisible = true
                            ),
                            onDownload = {},
                            onLater = {},
                            onCancelDownload = {},
                            onInstall = { _, _ -> },
                            onRequestInstallPermission = {},
                            onDismiss = {}
                        )
                    }
                    19 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        val sampleRelease = com.aura.phone.core.updates.OtaReleaseInfo(
                            tagName = "v2.11.0",
                            versionName = "2.11.0",
                            versionCode = 25L,
                            title = "Line v2.11.0",
                            changelog = "",
                            publishedAt = null,
                            assetName = "line-2.11.0-release.apk",
                            downloadUrl = "https://github.com/santjsx/Line/releases/download/v2.11.0/line-2.11.0-release.apk",
                            apiAssetUrl = null,
                            sizeBytes = 14_680_064L,
                            expectedSha256 = "a".repeat(64)
                        )
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        com.aura.phone.ui.updates.UpdatePromptDialog(
                            state = com.aura.phone.core.updates.OtaUpdateState(
                                currentVersionName = "2.10.1",
                                currentVersionCode = 24L,
                                phase = com.aura.phone.core.updates.OtaPhase.Downloading(
                                    release = sampleRelease,
                                    bytesDownloaded = 8_240_000L,
                                    totalBytes = 14_680_064L,
                                    bytesPerSecond = 3_145_728L
                                ),
                                isPromptVisible = true
                            ),
                            onDownload = {},
                            onLater = {},
                            onCancelDownload = {},
                            onInstall = { _, _ -> },
                            onRequestInstallPermission = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        try {
            val names = listOf(
                "01_recent_calls", "02_dialpad_sheet", "03_contacts", "04_search",
                "05_call_theme_selector", "06_incoming_idle", "07_incoming_revealed",
                "08_outgoing_ringing", "09_connected_collapsed", "11_post_call",
                "12_settings", "13_overflow_menu", "14_compact_320dp_call",
                "15_contact_details"
            )
            names.forEachIndexed { index, filename ->
                compose.runOnIdle { step = index }
                saveCapture(filename, useUiAutomation = (index == 11), waitForPresentation = index in listOf(0, 1, 2, 11))
                if (index == 8) {
                    compose.onNodeWithContentDescription("More call controls").performClick()
                    saveCapture("10_connected_expanded")
                }
            }

            compose.runOnIdle { step = 14 }
            compose.onNodeWithContentDescription("Info for Daniel Brooks").performClick()
            compose.waitUntil(3000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Call back")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            Thread.sleep(300)
            saveCapture("16_call_details", useUiAutomation = true)

            compose.runOnIdle { step = 15 }
            saveCapture("17_about_line")

            compose.runOnIdle { step = 16 }
            compose.waitUntil(5000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Background")).fetchSemanticsNodes().isNotEmpty()
            }
            saveCapture("18_poster_studio")
            compose.onNodeWithText("Background").performClick()
            saveCapture("19_poster_background", waitForPresentation = true)
            compose.onNodeWithText("Text").performClick()
            saveCapture("20_poster_text", waitForPresentation = true)
            compose.onNodeWithText("Layout").performClick()
            saveCapture("21_poster_layout", waitForPresentation = true)
            compose.onNodeWithText("Preview").performClick()
            saveCapture("22_poster_live_preview", waitForPresentation = true)

            compose.runOnIdle { step = 17 }
            saveCapture("23_dialpad_empty_dualsim", waitForPresentation = true)
            compose.runOnIdle { step = 18 }
            saveCapture("24_update_prompt_available", useUiAutomation = true)
            compose.runOnIdle { step = 19 }
            saveCapture("25_update_prompt_downloading", useUiAutomation = true)
        } finally {
            ctx.deleteSharedPreferences(themePrefsName)
        }
    }

    @Test
    fun captureFocusedKeypadCallAndUpdateScreens() {
        val sampleRelease = com.aura.phone.core.updates.OtaReleaseInfo(
            tagName = "v2.11.0",
            versionName = "2.11.0",
            versionCode = 25L,
            title = "Line v2.11.0",
            changelog = "Unique Sunset Grid keypad, crisp solid typography across calls, and native in-app updates.",
            publishedAt = null,
            assetName = "line-2.11.0-release.apk",
            downloadUrl = "https://github.com/santjsx/Line/releases/download/v2.11.0/line-2.11.0-release.apk",
            apiAssetUrl = null,
            sizeBytes = 14_680_064L,
            expectedSha256 = "a".repeat(64)
        )
        val activeCall = CallSnapshot(
            "act", "+1 555 210 1001", "Alice Bennett", CallState.ACTIVE, false,
            SimAccount("s1", "SIM 1", 0), connectTimeMillis = 0L,
            capabilities = CallCapabilities(canHold = true, canMute = true)
        )
        val searchEngine = T9SearchEngine().apply { updateIndex(sampleContacts) }
        val themePrefsName = "focused_cap_${UUID.randomUUID()}"
        val themeRepo = LocalSettingsRepository(ctx, ctx.getSharedPreferences(themePrefsName, Context.MODE_PRIVATE))
        var step by mutableIntStateOf(0)

        compose.setContent {
            AuraTheme(themeMode = theme, reducedMotion = true) {
                when (step) {
                    0 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        DialpadBottomSheetOverlay(
                            visible = true,
                            dialedNumber = "",
                            onDialedNumberChange = {},
                            simAccounts = listOf(SimAccount("sim1", "SIM 1", 0), SimAccount("sim2", "SIM 2", 1)),
                            t9SearchEngine = searchEngine,
                            onPlaceCall = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                    1 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        DialpadBottomSheetOverlay(
                            visible = true,
                            dialedNumber = "+1555210",
                            onDialedNumberChange = {},
                            simAccounts = listOf(SimAccount("sim1", "SIM 1", 0)),
                            t9SearchEngine = searchEngine,
                            onPlaceCall = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                    2 -> ActiveCallScreen(
                        call = activeCall,
                        isMuted = false,
                        audioRoute = AudioRoute.EARPIECE,
                        onMuteToggle = {},
                        onHoldToggle = {},
                        onAudioRouteToggle = {},
                        onEndCall = {},
                        onDtmfDigitPress = {},
                        onDtmfDigitRelease = {}
                    )
                    3 -> SettingsSubpageHost(
                        subpage = SettingsSubpage.APP_INFO,
                        settings = AppSettings(),
                        settingsRepository = themeRepo,
                        app = ctx.applicationContext as AuraApplication,
                        onNavigateBack = {},
                        onOpenPosterStudio = {}
                    )
                    4 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        com.aura.phone.ui.updates.UpdatePromptDialog(
                            state = com.aura.phone.core.updates.OtaUpdateState(
                                currentVersionName = "2.10.1",
                                currentVersionCode = 24L,
                                phase = com.aura.phone.core.updates.OtaPhase.UpdateAvailable(sampleRelease),
                                isPromptVisible = true
                            ),
                            onDownload = {},
                            onLater = {},
                            onCancelDownload = {},
                            onInstall = { _, _ -> },
                            onRequestInstallPermission = {},
                            onDismiss = {}
                        )
                    }
                    5 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        com.aura.phone.ui.updates.UpdatePromptDialog(
                            state = com.aura.phone.core.updates.OtaUpdateState(
                                currentVersionName = "2.10.1",
                                currentVersionCode = 24L,
                                phase = com.aura.phone.core.updates.OtaPhase.Downloading(
                                    release = sampleRelease,
                                    bytesDownloaded = 8_240_000L,
                                    totalBytes = 14_680_064L,
                                    bytesPerSecond = 3_145_728L
                                ),
                                isPromptVisible = true
                            ),
                            onDownload = {},
                            onLater = {},
                            onCancelDownload = {},
                            onInstall = { _, _ -> },
                            onRequestInstallPermission = {},
                            onDismiss = {}
                        )
                    }
                    6 -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        RecentsScreen(callLogRepository = fakeCallLogRepo, contacts = sampleContacts, onCallClick = {})
                        com.aura.phone.ui.updates.UpdatePromptDialog(
                            state = com.aura.phone.core.updates.OtaUpdateState(
                                currentVersionName = "2.10.1",
                                currentVersionCode = 24L,
                                phase = com.aura.phone.core.updates.OtaPhase.ReadyToInstall(
                                    release = sampleRelease,
                                    apkFile = File("/data/local/tmp/dummy.apk"),
                                    verification = com.aura.phone.core.updates.OtaVerificationResult(isValid = true, versionCode = 25L)
                                ),
                                isPromptVisible = true
                            ),
                            onDownload = {},
                            onLater = {},
                            onCancelDownload = {},
                            onInstall = { _, _ -> },
                            onRequestInstallPermission = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        try {
            val labels = listOf(
                "focused_01_dialpad_empty_dualsim",
                "focused_02_dialpad_populated",
                "focused_03_active_call_end_solid",
                "focused_04_about_line_check_updates",
                "focused_05_update_available",
                "focused_06_update_downloading",
                "focused_07_update_ready"
            )
            labels.forEachIndexed { idx, label ->
                compose.runOnIdle { step = idx }
                compose.waitForIdle()
                Thread.sleep(200)
                saveCapture(label, useUiAutomation = true)
            }
        } finally {
            ctx.deleteSharedPreferences(themePrefsName)
        }
    }
}
