package com.aura.phone.core.telecom

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.aura.phone.core.model.AudioRoute

/**
 * Manages proximity sensor screen lock during calls to prevent accidental ear touches
 * when using the physical EARPIECE route. Safely releases when using SPEAKER, BLUETOOTH or when call ends.
 */
class ProximityController(context: Context) {

    companion object {
        private const val TAG = "AuraProximityCtrl"
        private const val WAKE_LOCK_TAG = "aura:proximity_lock"
        const val WAIT_FOR_NO_PROXIMITY_FLAG = 1 // PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY
    }

    // Renew only while the earpiece session is active. A stalled process cannot hold the lock forever.
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val renew = Runnable { renewIfActive() }
    private var requested = false

    @Synchronized
    private fun renewIfActive() {
        if (requested) acquireTimedLock()
    }

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    val isSupported: Boolean
        get() = wakeLock != null

    val isHeld: Boolean
        get() = wakeLock?.isHeld == true

    init {
        try {
            if (powerManager != null && powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    WAKE_LOCK_TAG
                ).apply {
                    setReferenceCounted(false)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Proximity wake lock not supported on this hardware", e)
        }
    }

    @Synchronized
    fun onCallStateOrRouteChanged(isCallActive: Boolean, route: AudioRoute) {
        val shouldLock = isCallActive && route == AudioRoute.EARPIECE
        if (shouldLock) {
            acquire()
        } else {
            release(WAIT_FOR_NO_PROXIMITY_FLAG)
        }
    }

    @Synchronized
    fun releaseImmediately() {
        release(0)
    }

    @Synchronized
    fun acquire() {
        if (!isHeld) acquireTimedLock()
    }

    private fun acquireTimedLock() {
        val lock = wakeLock ?: return
        handler.removeCallbacks(renew)
        try {
            lock.acquire(30 * 60_000L)
            requested = true
            handler.postDelayed(renew, 25 * 60_000L)
        } catch (e: Exception) {
            requested = false
            Log.e(TAG, "Failed to acquire proximity wake lock", e)
        }
    }

    @Synchronized
    fun release(flags: Int = 0) {
        val lock = wakeLock ?: return
        requested = false
        handler.removeCallbacks(renew)
        if (lock.isHeld) {
            try {
                if (flags != 0) {
                    lock.release(flags)
                } else {
                    lock.release()
                }
                Log.d(TAG, "Proximity wake lock released with flags=$flags")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to release proximity wake lock", e)
            }
        }
    }
}
