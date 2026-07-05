package com.save.uimnotifier.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.save.uimnotifier.data.TimerRepository
import com.save.uimnotifier.model.TimerState
import com.save.uimnotifier.model.formatMillis
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UimWidget : GlanceAppWidget() {

    companion object {
        suspend fun updateAll(context: Context) = UimWidget().updateAll(context)
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val timers = TimerRepository(context).snapshot()
        val nowSec = System.currentTimeMillis() / 1000
        val stars = com.save.uimnotifier.star.StarRepository(context)
            .starsSnapshot()
            .filter { !it.isStale(nowSec) }
            .take(3)
        provideContent {
            GlanceTheme {
                WidgetContent(timers, stars)
            }
        }
    }

    @Composable
    private fun WidgetContent(
        timers: List<TimerState>,
        stars: List<com.save.uimnotifier.star.Star>
    ) {
        val bg = ColorProvider(Color(0xFF1B1B10))       // OSRS-ish dark
        val gold = ColorProvider(Color(0xFFFFB83F))
        val green = ColorProvider(Color(0xFF7CE87C))
        val grey = ColorProvider(Color(0xFF9E9E8E))
        val red = ColorProvider(Color(0xFFFF6B5E))
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .appWidgetBackground()
                .background(bg)
                .cornerRadius(16.dp)
                .padding(12.dp)
        ) {
            Text(
                "UIM Timers",
                style = TextStyle(color = gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(GlanceModifier.width(4.dp))
            timers.forEach { t ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        t.type.label,
                        style = TextStyle(color = gold, fontSize = 12.sp),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    val status = when {
                        t.paused -> "⏸ ${formatMillis(t.remainingMillis())}"
                        t.running && t.remainingMillis() <= 0 -> "READY"
                        t.running -> "${formatMillis(t.remainingMillis())} · ${fmt.format(Date(t.endTimeMillis))}"
                        else -> "—"
                    }
                    val color = when {
                        t.paused -> grey
                        t.running && t.remainingMillis() <= 0 -> green
                        t.running && t.remainingMillis() < 5 * 60_000 -> red
                        t.running -> green
                        else -> grey
                    }
                    Text(status, style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                }
            }

            if (stars.isNotEmpty()) {
                Text(
                    "Next Stars",
                    style = TextStyle(color = gold, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.padding(top = 8.dp)
                )
                val nowSec = System.currentTimeMillis() / 1000
                stars.forEach { s ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "W${s.world} ${s.regionName()}",
                            style = TextStyle(color = gold, fontSize = 11.sp),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        val landed = s.hasLanded(nowSec)
                        val mins = ((s.minTime - nowSec) / 60).coerceAtLeast(0)
                        Text(
                            if (landed) "LANDED" else "in ${mins}m",
                            style = TextStyle(
                                color = if (landed) green else grey,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }
}
