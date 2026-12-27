package com.openjarvis.next.orb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OrbActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val serviceIntent = Intent(context, FloatingOrbService::class.java).apply {
            this.action = action
        }
        when (action) {
            FloatingOrbService.ACTION_EMERGENCY_STOP,
            FloatingOrbService.ACTION_TOGGLE_PAUSE_MIC,
            FloatingOrbService.ACTION_STOP_ORB -> {
                context.startService(serviceIntent)
            }
        }
    }
}
