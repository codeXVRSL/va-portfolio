package com.save.uimnotifier.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.save.uimnotifier.model.TimerType

object AlarmScheduler {

    const val EXTRA_TIMER_ID = "timer_id"

    private fun pendingIntent(context: Context, type: TimerType): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java)
            .putExtra(EXTRA_TIMER_ID, type.id)
        return PendingIntent.getBroadcast(
            context, type.ordinal, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, type: TimerType, triggerAtMillis: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, type)
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancel(context: Context, type: TimerType) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(pendingIntent(context, type))
    }
}
