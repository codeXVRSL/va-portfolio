package com.save.uimnotifier.star

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.save.uimnotifier.MainActivity
import com.save.uimnotifier.R
import com.save.uimnotifier.notify.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StarNotifier {

    /** Notifies for any stars landing within [leadSeconds] that haven't been notified yet. */
    suspend fun checkAndNotifyLandings(
        context: Context,
        repo: StarRepository,
        stars: List<Star>,
        leadSeconds: Long = 20 * 60
    ) {
        val now = System.currentTimeMillis() / 1000
        val landingSoon = stars.filter { it.minTime <= now + leadSeconds && !it.isStale(now) }
        val fresh = repo.filterUnnotified(landingSoon)
        if (fresh.isNotEmpty()) notify(context, fresh)
    }

    private fun notify(context: Context, stars: List<Star>) {
        NotificationHelper.ensureChannel(context)
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val lines = stars.take(6).map { s ->
            val t = fmt.format(Date(s.minTime * 1000))
            "W${s.world} ${s.regionName()} · ~$t"
        }
        val contentIntent = PendingIntent.getActivity(
            context, 1001,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, "uim_timers")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (stars.size == 1) "Star landing soon!" else "${stars.size} stars landing soon!")
            .setContentText(lines.first())
            .setStyle(NotificationCompat.InboxStyle().also { st -> lines.forEach { st.addLine(it) } })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(2001, notif)
    }
}
