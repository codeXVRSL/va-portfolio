package com.save.uimnotifier.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.save.uimnotifier.data.TimerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Re-schedules alarms for any timers still running after a reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                TimerRepository(context).snapshot()
                    .filter { it.running && !it.paused }
                    .forEach { state ->
                        if (state.endTimeMillis > now) {
                            AlarmScheduler.schedule(context, state.type, state.endTimeMillis)
                        }
                    }
                // Restore 1-min live star sync if it was on before reboot
                val liveMode = com.save.uimnotifier.star.StarRepository(context)
                    .settingsSnapshot().liveMode
                if (liveMode) runCatching { com.save.uimnotifier.star.StarLiveService.start(context) }
            } finally {
                pending.finish()
            }
        }
    }
}
