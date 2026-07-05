package com.save.uimnotifier.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.save.uimnotifier.MainActivity
import com.save.uimnotifier.R
import com.save.uimnotifier.model.TimerType

object NotificationHelper {
    private const val CHANNEL_ID = "uim_timers"

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "UIM Timers", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Birdhouse, herb, tree, death pile & star alerts"
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    fun notifyTimerDone(context: Context, type: TimerType) {
        ensureChannel(context)
        val intent = PendingIntent.getActivity(
            context, type.ordinal,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val (title, text) = when (type) {
            TimerType.BIRDHOUSE -> "Birdhouses ready!" to "Time to do a birdhouse run."
            TimerType.HERB -> "Herbs are grown!" to "Herb run is up — go collect."
            TimerType.TREE -> "Trees are grown!" to "Tree run is ready."
            TimerType.DEATH_PILE -> "DEATH PILE EXPIRING!" to "Your pile is about to despawn — log in NOW."
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(type.ordinal, notif)
    }
}
