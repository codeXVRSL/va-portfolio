package com.save.uimnotifier.star

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.save.uimnotifier.MainActivity
import com.save.uimnotifier.R
import com.save.uimnotifier.widget.UimWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Live Mode: polls the star feed every 60 seconds, like the RuneLite plugin.
 * Android requires a visible foreground notification for this — it doubles as
 * an always-current "next star" readout in your notification shade.
 */
class StarLiveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureLiveChannel()
        startForeground(FOREGROUND_ID, buildStatusNotification("Live mode on — syncing…"))
        if (pollJob?.isActive != true) {
            pollJob = scope.launch { pollLoop() }
        }
        return START_STICKY
    }

    private suspend fun pollLoop() {
        val repo = StarRepository(applicationContext)
        while (scope.isActive) {
            val settings = repo.settingsSnapshot()
            StarApi.fetchStars(settings.endpoint, settings.sharedKey)
                .onSuccess { fetched ->
                    repo.saveStars(fetched)
                    UimWidget.updateAll(applicationContext)
                    if (settings.notifyOnLanding) {
                        StarNotifier.checkAndNotifyLandings(applicationContext, repo, fetched)
                    }
                    updateStatus(fetched)
                }
                .onFailure {
                    getSystemService(NotificationManager::class.java)
                        .notify(FOREGROUND_ID, buildStatusNotification("Sync failed — retrying in 60s"))
                }
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun updateStatus(stars: List<Star>) {
        val now = System.currentTimeMillis() / 1000
        val next = stars.firstOrNull { !it.isStale(now) }
        val text = if (next == null) {
            "No scouted stars right now"
        } else {
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            val state = if (next.hasLanded(now)) "LANDED" else "~${fmt.format(Date(next.minTime * 1000))}"
            "Next: W${next.world} ${next.regionName()} · $state"
        }
        getSystemService(NotificationManager::class.java)
            .notify(FOREGROUND_ID, buildStatusNotification(text))
    }

    private fun buildStatusNotification(text: String): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this, 3001, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 3002,
            Intent(this, StarLiveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, LIVE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("UIM Notifier — Live star sync")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun ensureLiveChannel() {
        val channel = NotificationChannel(
            LIVE_CHANNEL_ID, "Live Star Sync", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Persistent status while 1-minute live sync is on" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_ID = 42
        private const val LIVE_CHANNEL_ID = "uim_live"
        private const val ACTION_STOP = "com.save.uimnotifier.STOP_LIVE"
        const val POLL_INTERVAL_MS = 60_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, StarLiveService::class.java))
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, StarLiveService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
