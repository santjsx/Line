package com.aura.phone.core.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aura.phone.AuraApplication

/** The registry is in memory only. No contacts, settings or call history before unlock. */
class CallBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        (context.applicationContext as AuraApplication).callRegistry
    }
}
