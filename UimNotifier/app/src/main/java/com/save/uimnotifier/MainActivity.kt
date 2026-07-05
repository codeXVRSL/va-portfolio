package com.save.uimnotifier

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.save.uimnotifier.alarm.AlarmScheduler
import com.save.uimnotifier.data.TimerRepository
import com.save.uimnotifier.model.TimerState
import com.save.uimnotifier.model.TimerType
import com.save.uimnotifier.model.formatMillis
import com.save.uimnotifier.notify.NotificationHelper
import com.save.uimnotifier.widget.UimWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        com.save.uimnotifier.star.StarSyncWorker.schedule(this)
        com.save.uimnotifier.star.StarSyncWorker.syncNow(this)
        // Re-attach live mode if it was left on
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            val live = com.save.uimnotifier.star.StarRepository(this@MainActivity)
                .settingsSnapshot().liveMode
            if (live) com.save.uimnotifier.star.StarLiveService.start(this@MainActivity)
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFFFB83F),
                    background = Color(0xFF14140C),
                    surface = Color(0xFF1F1F14)
                )
            ) {
                TimerScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { TimerRepository(context) }
    val scope = rememberCoroutineScope()
    val timers by repo.timers.collectAsState(initial = emptyList())

    // 1-second UI tick
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("UIM Notifier") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(timers, key = { it.type.id }) { state ->
                TimerCard(
                    state = state,
                    now = now,
                    onStart = {
                        scope.launch {
                            repo.start(state.type)
                            val snap = repo.snapshot().first { it.type == state.type }
                            AlarmScheduler.schedule(context, state.type, snap.endTimeMillis)
                            UimWidget.updateAll(context)
                        }
                    },
                    onReset = {
                        scope.launch {
                            repo.reset(state.type)
                            AlarmScheduler.cancel(context, state.type)
                            UimWidget.updateAll(context)
                        }
                    },
                    onPause = {
                        scope.launch {
                            repo.pause(state.type)
                            AlarmScheduler.cancel(context, state.type)
                            UimWidget.updateAll(context)
                        }
                    },
                    onResume = {
                        scope.launch {
                            repo.resume(state.type)
                            val snap = repo.snapshot().first { it.type == state.type }
                            AlarmScheduler.schedule(context, state.type, snap.endTimeMillis)
                            UimWidget.updateAll(context)
                        }
                    },
                    onDurationChange = { minutes ->
                        scope.launch { repo.setDuration(state.type, minutes) }
                    }
                )
            }
            item { StarsSection(now) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun StarsSection(now: Long) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val starRepo = remember { com.save.uimnotifier.star.StarRepository(context) }
    val scope = rememberCoroutineScope()
    val stars by starRepo.stars.collectAsState(initial = emptyList())
    val lastSync by starRepo.lastSync.collectAsState(initial = 0L)
    val settings by starRepo.settings.collectAsState(
        initial = com.save.uimnotifier.star.StarRepository.StarSettings(
            com.save.uimnotifier.star.StarApi.DEFAULT_ENDPOINT,
            com.save.uimnotifier.star.StarApi.DEFAULT_KEY,
            notifyOnLanding = true,
            liveMode = false
        )
    )
    var showSettings by remember { mutableStateOf(false) }
    val nowSec = now / 1000

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Shooting Stars — Live",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { showSettings = !showSettings }) { Text("⚙") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    com.save.uimnotifier.star.StarSyncWorker.syncNow(context)
                }) { Text("Sync") }
            }
            Text(
                if (lastSync == 0L) "Never synced — tap Sync"
                else "Synced ${(now - lastSync) / 60_000} min ago · key \"${settings.sharedKey}\"",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9E9E8E)
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Switch(
                    checked = settings.liveMode,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            starRepo.setLiveMode(enabled)
                            if (enabled) {
                                com.save.uimnotifier.star.StarLiveService.start(context)
                            } else {
                                com.save.uimnotifier.star.StarLiveService.stop(context)
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Live mode — sync every 1 min", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Runs a foreground service (Android's 15-min limit applies to background jobs)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9E9E8E)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            val visible = stars.filter { !it.isStale(nowSec) }.take(10)
            if (visible.isEmpty()) {
                Text(
                    "No scouted stars yet. Auto-syncs every 15 min.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9E9E8E)
                )
            }
            visible.forEach { s ->
                val landed = s.hasLanded(nowSec)
                val minsUntil = ((s.minTime - nowSec) / 60).coerceAtLeast(0)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "W${s.world}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(56.dp)
                    )
                    Text(
                        s.regionName(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (landed) "LANDED" else "in ${minsUntil}m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (landed) Color(0xFF7CE87C) else Color(0xFF9E9E8E)
                    )
                }
            }

            if (showSettings) {
                Spacer(Modifier.height(8.dp))
                var keyText by remember { mutableStateOf(settings.sharedKey) }
                var endpointText by remember { mutableStateOf(settings.endpoint) }
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text("Shared key (default: global)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = endpointText,
                    onValueChange = { endpointText = it },
                    label = { Text("Endpoint URL") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    scope.launch {
                        starRepo.saveSettings(endpointText, keyText, settings.notifyOnLanding)
                        com.save.uimnotifier.star.StarSyncWorker.syncNow(context)
                        showSettings = false
                    }
                }) { Text("Save & Sync") }
            }
        }
    }
}

@Composable
fun TimerCard(
    state: TimerState,
    now: Long,
    onStart: () -> Unit,
    onReset: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDurationChange: (Long) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.type.label,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                val remaining = state.remainingMillis(now)
                Text(
                    when {
                        state.paused -> "⏸ ${formatMillis(remaining)}"
                        state.running && remaining <= 0 -> "READY!"
                        state.running -> formatMillis(remaining)
                        else -> formatMillis(remaining)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = when {
                        state.running && remaining <= 0 -> Color(0xFF7CE87C)
                        state.running && remaining < 5 * 60_000 -> Color(0xFFFF6B5E)
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }

            if (state.type == TimerType.DEATH_PILE) {
                Text(
                    "Pile ticks only while logged in — pause when you log out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9E9E8E)
                )
            }

            Spacer(Modifier.height(8.dp))

            var showEdit by remember(state.type) { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.running) {
                    Button(onClick = onStart) { Text("Start") }
                    if (state.type.editable) {
                        OutlinedButton(onClick = { showEdit = !showEdit }) {
                            Text("${state.durationMinutes}m")
                        }
                    }
                } else {
                    if (state.type.pausable) {
                        if (state.paused) {
                            Button(onClick = onResume) { Text("Resume (logged in)") }
                        } else {
                            Button(onClick = onPause) { Text("Pause (logged out)") }
                        }
                    }
                    OutlinedButton(onClick = onReset) { Text("Reset") }
                }
            }

            if (showEdit && !state.running) {
                Spacer(Modifier.height(8.dp))
                var text by remember(state.type) { mutableStateOf(state.durationMinutes.toString()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Minutes") },
                        modifier = Modifier.width(140.dp),
                        singleLine = true
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        text.toLongOrNull()?.let(onDurationChange)
                        showEdit = false
                    }) { Text("Save") }
                }
            }
        }
    }
}
