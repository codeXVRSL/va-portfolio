package com.save.uimnotifier.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.save.uimnotifier.data.TimerRepository
import com.save.uimnotifier.model.TimerType
import com.save.uimnotifier.notify.NotificationHelper
import com.save.uimnotifier.widget.UimWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_TIMER_ID) ?: return
        val type = TimerType.entries.firstOrNull { it.id == id } ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationHelper.notifyTimerDone(context, type)
                TimerRepository(context).reset(type)
                UimWidget.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
