package com.aura.phone

import android.app.Application
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import androidx.core.content.ContextCompat
import android.media.AudioManager
import com.aura.phone.core.calllog.CallLogFastCache
import com.aura.phone.core.calllog.CallLogRepository
import com.aura.phone.core.calllog.MissedCallRingRepository
import com.aura.phone.core.calllog.SystemCallLogRepository
import com.aura.phone.core.contacts.ContactsRepository
import com.aura.phone.core.contacts.SystemContactsRepository
import com.aura.phone.core.notification.CallNotificationManager
import com.aura.phone.core.permissions.RoleManagerHelper
import com.aura.phone.core.poster.LocalPosterRepository
import com.aura.phone.core.poster.PosterRepository
import com.aura.phone.core.reminders.LocalReminderRepository
import com.aura.phone.core.reminders.ReminderRepository
import com.aura.phone.core.screening.CallScreeningDecisionCache
import com.aura.phone.core.screening.CallScreeningEngine
import com.aura.phone.core.screening.LocalOnlyReputationProvider
import com.aura.phone.core.screening.LocalSpamShieldRepository
import com.aura.phone.core.screening.NumberReputationProvider
import com.aura.phone.core.screening.ScreeningDiagnostics
import com.aura.phone.core.screening.SpamShieldRepository
import com.aura.phone.core.search.T9SearchEngine
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.core.settings.LocalSettingsRepository
import com.aura.phone.core.settings.SettingsRepository
import com.aura.phone.core.settings.TTSAnnouncer
import com.aura.phone.core.telecom.AndroidForegroundContextDetector
import com.aura.phone.core.telecom.AndroidPresentationSurfaceAdapter
import com.aura.phone.core.telecom.AndroidTelecomController
import com.aura.phone.core.telecom.CallActionDispatcher
import com.aura.phone.core.telecom.CallAudioFeedbackManager
import com.aura.phone.core.telecom.CallPresentationCoordinator
import com.aura.phone.core.telecom.CallRegistry
import com.aura.phone.core.telecom.CallingDiagnostics
import com.aura.phone.core.telecom.PresentationSurfaceAdapter
import com.aura.phone.core.telecom.ProximityController
import com.aura.phone.core.telecom.RingtoneVolumeManager
import com.aura.phone.core.telecom.TelecomController
import com.aura.phone.core.updates.OtaUpdateManager
import com.aura.phone.core.designsystem.components.prewarmPosterImage
import com.aura.phone.core.designsystem.theme.preloadAuraFonts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AuraApplication : Application() {

    // Telecom may start a completely cold process to screen a call. Keep its
    // dependencies independent of the activity, audio and call-history setup.
    val callingDiagnostics by lazy { CallingDiagnostics(this) }
    val callRegistry by lazy {
        val telecom = getSystemService(android.telecom.TelecomManager::class.java)
        CallRegistry(
            accountLabel = { handle ->
                try { telecom?.getPhoneAccount(handle)?.label?.toString() } catch (_: SecurityException) { null }
            },
            bluetoothNameResolver = { device -> safeBluetoothDeviceName(device) },
            diagnostics = callingDiagnostics,
            isDeviceSilentProvider = { isDeviceRingerSilent() },
            onMissedCallCompleted = { data ->
                if (missedCallRingRepository.recordMissedCall(data) != null) {
                    (callLogRepository as? CallLogFastCache)?.refreshCallLogs()
                }
            }
        )
    }
    val telecomController: TelecomController by lazy { AndroidTelecomController(this, callRegistry, callingDiagnostics) }
    val callActionDispatcher by lazy {
        CallActionDispatcher(
            context = this,
            callRegistry = callRegistry,
            telecomController = telecomController,
            diagnostics = callingDiagnostics,
            presentationCoordinator = callPresentationCoordinator
        )
    }
    val callNotificationManager by lazy { CallNotificationManager(this) }
    val presentationSurfaceAdapter: PresentationSurfaceAdapter by lazy {
        AndroidPresentationSurfaceAdapter(
            context = this,
            notificationManager = callNotificationManager,
            diagnostics = callingDiagnostics,
            roleManagerHelper = roleManagerHelper
        )
    }
    val callPresentationCoordinator by lazy {
        CallPresentationCoordinator(
            callRegistry = callRegistry,
            surface = presentationSurfaceAdapter,
            settingsRepository = settingsRepository,
            presentationPreferences = getSharedPreferences("call_presentation", MODE_PRIVATE),
            diagnostics = callingDiagnostics,
            foregroundContextDetector = AndroidForegroundContextDetector(this)
        )
    }
    val proximityController by lazy { ProximityController(this) }
    val callAudioFeedbackManager by lazy { CallAudioFeedbackManager(this) }
    val ringtoneVolumeManager by lazy { RingtoneVolumeManager(this) }
    val roleManagerHelper by lazy { RoleManagerHelper(this) }
    val callLogRepository: CallLogRepository by lazy {
        SystemCallLogRepository(this, missedCallRingRepository = missedCallRingRepository)
    }
    val missedCallRingRepository by lazy { MissedCallRingRepository(this) }
    val contactsRepository: ContactsRepository by lazy { SystemContactsRepository(this) }
    val t9SearchEngine by lazy { T9SearchEngine() }
    val posterRepository: PosterRepository by lazy { LocalPosterRepository(this) }
    val reputationProvider: NumberReputationProvider by lazy { LocalOnlyReputationProvider() }
    val screeningDiagnostics by lazy { ScreeningDiagnostics() }
    val callScreeningCache by lazy { CallScreeningDecisionCache() }
    val spamShieldRepository: SpamShieldRepository by lazy {
        LocalSpamShieldRepository(this, reputationProvider = reputationProvider)
    }
    val callScreeningEngine by lazy {
        CallScreeningEngine(
            spamShieldRepository = spamShieldRepository,
            contactsRepository = contactsRepository,
            reputationProvider = reputationProvider,
            diagnostics = screeningDiagnostics
        )
    }
    val reminderRepository: ReminderRepository by lazy { LocalReminderRepository(this) }
    val settingsRepository: SettingsRepository by lazy { LocalSettingsRepository(this) }
    val callExtrasRepository by lazy { CallExtrasRepository(this) }
    val ttsAnnouncer by lazy { TTSAnnouncer(this) }
    val otaUpdateManager by lazy { OtaUpdateManager(this) }

    private val appScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    override fun onCreate() {
        super.onCreate()
        val users = requireNotNull(getSystemService(UserManager::class.java))
        if (users.isUserUnlocked) {
            prepareForCalls()
            return
        }
        // Direct Boot can load the process, but preferences and contacts must
        // wait for credential storage. Registration and delivery are on main.
        val unlock = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (users.isUserUnlocked) {
                    unregisterReceiver(this)
                    prepareForCalls()
                }
            }
        }
        ContextCompat.registerReceiver(this, unlock, IntentFilter(Intent.ACTION_USER_UNLOCKED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        if (users.isUserUnlocked) {
            unregisterReceiver(unlock)
            prepareForCalls()
        }
    }

    private fun prepareForCalls() {
        // Do not block the main thread before Telecom can bind the screening
        // service. Lazy access still works if a call beats the warm-up.
        appScope.launch {
            callScreeningEngine
            callPresentationCoordinator
        }
        android.os.Looper.myQueue().addIdleHandler {
            ttsAnnouncer
            false
        }
    }

    // A call can be the only reason for this process to exist. Avoid scanning
    // history, contacts and poster images until the dialer itself opens.
    private val dialerWarmup by lazy {
        appScope.launch {
            otaUpdateManager
            preloadAuraFonts(this@AuraApplication)
            (callLogRepository as? CallLogFastCache)?.warmCache()
            (contactsRepository as? SystemContactsRepository)?.warmCache()
            (posterRepository as? LocalPosterRepository)?.let { repo ->
                repo.warmCache()
                repo.listCachedPhotoPosters().forEach { poster ->
                    prewarmPosterImage(this@AuraApplication, poster)
                }
            }
        }
    }

    internal fun warmDialerCaches() {
        dialerWarmup
    }

    private fun isDeviceRingerSilent(): Boolean {
        val am = getSystemService(AudioManager::class.java)
        if (am?.ringerMode == AudioManager.RINGER_MODE_SILENT) return true
        val nm = getSystemService(NotificationManager::class.java)
        return when (nm?.currentInterruptionFilter) {
            NotificationManager.INTERRUPTION_FILTER_NONE,
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> true
            else -> false
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun safeBluetoothDeviceName(device: android.bluetooth.BluetoothDevice?): String? {
        if (device == null) return null
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            device.name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        }
    }
}
