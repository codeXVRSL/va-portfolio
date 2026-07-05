# UIM Notifier — OSRS Widget + Alerts

Home-screen widget and push notifications for UIM grinds:

| Timer | Default | Notes |
|---|---|---|
| Birdhouse Run | 50 min | Editable |
| Herb Run | 80 min | Editable |
| Tree Run | 480 min | Editable (set to your patch cycle) |
| Death Pile | 60 min | **Pausable** — pile only ticks while logged in. Pause when you log out, resume when you log back in. |
| Shooting Stars | LIVE | Real feed from the Star Miners crowdsource server |

## Stack
- Kotlin + Jetpack Compose (Material 3, dark OSRS-ish theme)
- **Glance** (`androidx.glance:glance-appwidget`) for the home-screen widget
- DataStore Preferences for timer persistence
- AlarmManager `setExactAndAllowWhileIdle` for notifications that fire even in Doze
- BootReceiver re-schedules alarms after a phone restart

## Setup
1. Open the `UimNotifier` folder in Android Studio (Koala or newer). It will
   generate the Gradle wrapper and sync automatically.
2. Run on a device with Android 8.0+ (minSdk 26, targetSdk 35).
3. On Android 13+ it will ask for notification permission on first launch.
4. On Android 12+ , if exact alarms are blocked, grant **Alarms & reminders**
   in Settings → Apps → UIM Notifier (otherwise alerts may fire a bit late).
5. Long-press your home screen → Widgets → **UIM Notifier** to add the widget.

## How the widget updates
The widget re-renders whenever you start/pause/reset a timer and when a timer
fires, plus a 30-min baseline refresh. It shows remaining time **and** the
wall-clock end time (e.g. `41:12 · 9:35 PM`), so even between refreshes the
end time is always accurate.

## Shooting Stars — LIVE feed

The app syncs against the **Star Miners crowdsource server** — the same
default endpoint the RuneLite "Star Miners" plugin ships with:

```
GET https://z9smj03u77.execute-api.us-east-1.amazonaws.com/stars
Authorization: global
```

Response: JSON array of `{location, world, minTime, maxTime}` where
`location` is a region id (0=Asgarnia … 13=Wilderness) and the times are
unix seconds for the earliest/latest landing window.

How it works in the app:
- **Live Mode (1-minute sync)** — a toggle in the Stars card starts a
  foreground service (`StarLiveService`) that polls every 60 seconds, same
  cadence as the RuneLite plugins. Android requires a persistent notification
  for this; it doubles as a "next star" readout in your shade, with a Stop
  action. Survives app close and restores after reboot.
- `StarSyncWorker` (WorkManager) is the battery-friendly baseline: every
  15 minutes (an Android OS floor for background jobs — this limit applies
  to all apps, which is why Live Mode uses a foreground service instead),
  plus sync on app open and a manual **Sync** button.
- Stars landing within the next 20 minutes trigger a grouped notification
  (each star only notifies once — tracked by `world+minTime` key).
- The widget shows the 3 soonest stars under your run timers.
- Shared key and endpoint are editable in-app (⚙ in the Stars card). The
  `global` key is what all default-config plugin users report to. If you run
  with a private scouting group, put your group's key in instead.

Caveats worth knowing:
- Data quality depends on plugin scouts using the `global` key; coverage is
  good but not guaranteed on every world.
- The feed has **no tier info** by design (the plugin author rejects tier
  reporting as unverifiable), so you get world + region + landing window.
- This is a community-hosted endpoint run for free. 1-minute polling is
  the same rate the plugin itself uses, so Live Mode is fine — just toggle
  it off when you're not star hunting to save battery. If the endpoint
  ever moves, paste the new URL into the endpoint field, no rebuild needed.

## Ideas for v2
- Preset buttons per patch type (willow vs magic trees, etc.)
- Multiple concurrent death piles (rare, but happens)
- Region/world filters for star alerts (e.g. only F2P worlds, only Fossil Island)
- Wear OS tile
