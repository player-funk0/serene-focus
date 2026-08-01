<div align="center">

# 🧠 Serene Focus

**A gentle nudge back to the present — offline, private, and entirely yours.**

[![Version](https://img.shields.io/badge/version-2.6.5-9E7FFF?style=flat-square)](#)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![Min SDK](https://img.shields.io/badge/minSdk-24%20(Android%207.0)-blue?style=flat-square)](#)
[![Target SDK](https://img.shields.io/badge/targetSdk-36-blue?style=flat-square)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](#)
[![AGP](https://img.shields.io/badge/AGP-9.1.1-02303A?style=flat-square&logo=gradle&logoColor=white)](#)
[![Offline First](https://img.shields.io/badge/offline--first-100%25-success?style=flat-square)](#)
[![License](https://img.shields.io/badge/license-TBD-lightgrey?style=flat-square)](#)

*Built by [Obrynex](https://web.obrynex.workers.dev) — offline-first, privacy-respecting Android software.*

</div>

---

## Table of Contents

- [What is Serene Focus?](#what-is-serene-focus)
- [Why it exists](#why-it-exists)
- [Core concepts](#core-concepts)
- [Feature tour](#feature-tour)
  - [Onboarding](#onboarding)
  - [Home — Focus Score](#home--focus-score)
  - [App Management](#app-management)
  - [The Floating Pill Overlay](#the-floating-pill-overlay)
  - [The Mindful Hard-Stop Screen](#the-mindful-hard-stop-screen)
  - [Focus Insights](#focus-insights)
  - [Motivational Notifications Engine](#motivational-notifications-engine)
  - [Settings](#settings)
- [How the tracking pipeline works](#how-the-tracking-pipeline-works)
  - [Gesture-accurate scroll counting](#gesture-accurate-scroll-counting)
  - [Package-switch handling](#package-switch-handling)
  - [Daily reset & rollover logic](#daily-reset--rollover-logic)
- [Architecture](#architecture)
  - [Layered overview](#layered-overview)
  - [Module-by-module breakdown](#module-by-module-breakdown)
- [Data model](#data-model)
  - [Room schema](#room-schema)
  - [DataStore preferences](#datastore-preferences)
- [Tech stack](#tech-stack)
- [Permissions & privacy](#permissions--privacy)
- [Getting started](#getting-started)
  - [Requirements](#requirements)
  - [Clone & build](#clone--build)
  - [Environment / secrets](#environment--secrets)
  - [Release signing](#release-signing)
  - [First run](#first-run)
- [Project structure](#project-structure)
- [Testing](#testing)
- [Build variants & configuration](#build-variants--configuration)
- [Known limitations](#known-limitations)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)

---

## What is Serene Focus?

Serene Focus is an Android **doomscrolling tracker**. Instead of only measuring how long an app stays open — which is what most "screen time" tools do — it measures the actual reflexive behavior that drains attention: the scroll itself. It counts real, debounced scroll gestures and active foreground time per app, using Android's Accessibility APIs, and shows a live floating progress pill while you're inside a monitored app. When you hit your limit, it can nudge you with a notification or, if you've enabled it, block the app behind a full-screen mindful pause.

Everything — tracking, storage, insights, notifications — runs **entirely on-device**. There is no backend, no account system, no analytics SDK, and no network dependency for any core feature.

## Why it exists

"Time spent" is a coarse and often misleading proxy for how someone actually feels about their phone use. Two people can each spend 40 minutes in the same app: one reading a long article, the other in an endless reflexive scroll loop. Serene Focus targets the second pattern directly by counting **scroll gestures**, not just elapsed minutes, and lets you set a limit that's meaningful in either or both dimensions — "100 scrolls," "30 minutes," or both together.

## Core concepts

| Concept | Meaning |
|---|---|
| **Monitored app** | An app you've explicitly opted into tracking for. Nothing is tracked by default outside this list. |
| **Scroll gesture** | One continuous swipe/fling, counted once regardless of how many raw accessibility events it emits or how long it decelerates for. |
| **Limit type** | `SCROLL`, `TIME`, or `BOTH` — configured per app via `AppConfigEntity.limitType`. |
| **Hard stop** | An optional, per-app setting (`isHardStopEnabled`) that blocks the app with a full-screen mindful pause once its limit is reached, instead of just notifying. |
| **Daily reset** | An optional, per-app setting (`isDailyResetEnabled`) controlling whether a fresh day starts the counter at zero or carries yesterday's total forward. |
| **Pill** | The floating, draggable-position overlay that shows live progress and a reactive "brain" indicator while a monitored app is in the foreground. |
| **Mindfulness score** | A computed 0–100 value in Focus Insights summarizing weekly discipline. |

## Feature tour

### Onboarding
A three-page `HorizontalPager` walkthrough (`OnboardingScreen.kt`) introduces the app and walks through the two permissions it needs to function: Accessibility access (for tracking) and "Display over other apps" (for the pill/overlay). It also nudges toward disabling battery optimization for the app so the background tracking service isn't killed by the OS.

### Home — Focus Score
The home screen (`HomeScreen.kt`) computes an **adherence percentage** in real time:

```
adherencePercent = 1 − (totalScrollsToday / totalScrollLimitAcrossMonitoredApps)
```
clamped to `[0, 1]`, and rendered via a custom `CircularProgressBar` composable. Below it, a **Top Offenders** list (from `FocusViewModel.topOffenders`) surfaces the three monitored apps with the highest scroll count today, each ranked by whichever ratio (scroll, time, or the max of both for `BOTH`-type apps) is most relevant to its configured limit type. A rotating daily quote from `Quotes.kt` (`DigitalMinimalismQuotes`, cycled deterministically by day-of-year) rounds out the screen.

### App Management
`AppsManagementScreen.kt` lists every launchable app on the device (queried live via `PackageManager`, merged with any saved `AppConfigEntity` rows so configuration persists even for apps not currently installed). For each app you can:
- Toggle monitoring on/off
- Set a scroll limit, a time limit (minutes), or both
- Choose the limit type (`SCROLL` / `TIME` / `BOTH`)
- Enable/disable the hard stop
- Enable/disable daily reset

A lightweight built-in categorizer (`getAppCategory()`) buckets apps into groups like *Social Media* and *Productivity* by matching known package/name substrings, purely for UI grouping — no data leaves the device to do this. Apps whose package or app name matches TikTok, Instagram, or YouTube are **auto-suggested as monitored** with sensible defaults (500 scrolls / 30 minutes) the first time they're seen, both via `FocusRepository.getConfigForAppSync()` (on first accessibility contact) and `getAppsWithMergedConfigs()` (on screen load) — you can freely override or turn this off per app.

### The Floating Pill Overlay
Rendered by `OverlayManager.kt` using a `TYPE_APPLICATION_OVERLAY` window (via `SYSTEM_ALERT_WINDOW`), the pill:
- Follows you between monitored apps, appearing only while one is in the foreground.
- Displays either a scroll count (`42 / 100`), a live `MM:SS` timer against a minute limit, or both combined ("`42/100 • 3:15/30m`") depending on the app's `limitType`.
- Shows a **kawaii brain indicator** that swaps between three GIF states (`brain_1`, `brain_2`, `brain_3`) as your usage ratio crosses 0%, 50%, and 100% of the limit — an instant, wordless visual read on how close you are.
- Smoothly **desaturates/shifts color** toward a "decayed" palette as you approach and exceed the limit (interpolated via `lerp()` on both background and text color), rather than snapping abruptly.
- Comes in four background themes, selectable in Settings: **Dark Obsidian**, **Warm Amber**, **Serene Mint**, and **Light Frost** — each a distinct 5-color palette (background, elevated background, accent, secondary text, border).
- Is tappable to jump straight into the app's settings.

### The Mindful Hard-Stop Screen
When an app with `isHardStopEnabled = true` hits its limit, `MindfulOverlayContent` takes over the full screen: a near-opaque black scrim fades and scales in with a spring animation, all touches on the underlying app are consumed/blocked, and the user is offered a clear path back to their home screen instead of the monitored app.

### Focus Insights
Found in Settings, this section (backed by `FocusViewModel.focusInsightsState`) computes, purely from the last 7 days of local `DailyStatsEntity` rows:
- **Improvement percent** — this week's totals vs. last week's, shown as either a positive ("improved by X%") or negative ("increased by X%") message.
- **Daily average** — mean scrolls/day over the window.
- **Session peak** — the single highest time-spent day in the window.
- **Mindfulness score** — a 0–100 composite score.
- **Weekly habit bars** — a 7-day bar chart (`WeeklyHabitBars`) with per-day fill ratios for both scroll count and time spent, normalized against the week's maximum and floored at a minimum visible ratio (`0.12f`) so even light-usage days remain visible on the chart.

### Motivational Notifications Engine
This is one of the more elaborate pieces of logic in the app, implemented in `FocusRepository.checkAndSendMotivationalNotification()`. Once per day (tracked via a `lastMotivationalNotifDate` preference, unless a manual test-trigger forces it), it evaluates your scrolling trend and picks a contextual message:

- **Before 6 PM** (comparing yesterday to the day before, since today is incomplete): if yesterday's scrolls dropped vs. the prior day, sends a *"Positive Focus Trend"* notification with the exact percentage reduction; otherwise sends a neutral *"Daily Focus Intent"* nudge.
- **After 6 PM** (comparing today, now mostly elapsed, to yesterday): picks between *"Mindful Progress"* (scrolls down vs. yesterday, with percent), *"Mindful Screen Time"* (time down vs. yesterday), *"Restful Day Achieved"* (zero scrolls today), or a generic *"Evening Pause"* nudge — in that priority order.
- All comparisons are computed from real local data, gated behind both a global notifications toggle and a dedicated motivational-notifications toggle, and delivered through a dedicated high-importance notification channel (`serene_focus_limits_channel`) with a `BigTextStyle` body and a tap-through back into the app.

### Settings
Beyond pill styling and insights, `SettingsScreen.kt` exposes:
- App theme selection (light/dark/system)
- Notification toggles: overall notifications, gentle nudges, weekly digest, motivational notifications
- Do Not Disturb sync toggle
- Data export (CSV/JSON) of your insights via `FileProvider`-backed share sheet
- History clearing

## How the tracking pipeline works

### Gesture-accurate scroll counting
Naively counting every `TYPE_VIEW_SCROLLED` accessibility event over-counts badly: a single real-world swipe generates a burst of scroll events as the list flings and decelerates, and the gaps between those events *grow* as the fling slows down — often exceeding a few hundred milliseconds near the end. A fixed debounce window therefore tends to split one swipe into two or three counted "scrolls."

`ScrollTrackerService` solves this with a **gesture-idle-gap** approach instead of a fixed-window debounce:

1. For each foreground package, it tracks the timestamp of the *last* scroll event of any kind (`lastScrollEventTimestampMap`).
2. A gesture is only considered "new" once the gap since that last event exceeds `gestureIdleGapMs` (**600 ms**) — absorbing the widening gaps of a single decelerating fling.
3. Within a gesture, raw movement is accumulated per package (`accumulatedDeltaMap`) using `scrollDeltaY` where available (API 28+) or index-delta as a fallback on older APIs, and only counted once accumulated movement clears `minScrollDeltaPx` (**16dp**, converted to pixels via display density) — filtering out elastic bounce-back and stray taps that barely move a list.
4. A `hasCountedGestureMap` flag ensures each qualifying gesture increments the count exactly once, no matter how many events follow before the idle gap resets it.

This event-vs-gesture distinction is the single most load-bearing piece of logic in the app: it's the difference between a scroll count that reflects genuine behavior and one that's just noisy telemetry.

### Package-switch handling
Because accessibility events fire for *every* foreground window — including transient system UI like input methods, volume panels, toasts, and the app's own windows — `ScrollTrackerService` filters these out explicitly (`isInputMethodOrPopup`, `isOwnPackage`, a cached launcher-package check) before treating a `TYPE_WINDOW_STATE_CHANGED` event as a real app switch. On top of that, `OverlayManager` applies a **600 ms grace period** (`switchAwayGraceMs`) before tearing down the pill on an apparent app switch, absorbing brief false switches (ads, custom tabs, share sheets, dialogs) that would otherwise cause a visible flicker of the pill disappearing and immediately reappearing.

### Daily reset & rollover logic
Each app's `isDailyResetEnabled` flag controls what happens when a new calendar day's stats row is first provisioned (`FocusRepository.provisionStatsForAppIfNeeded`):
- **Reset enabled (default):** the new day starts at `0` scrolls / `0` seconds.
- **Reset disabled:** the new day's row is seeded with **yesterday's totals**, so the limit effectively becomes a rolling/cumulative one rather than a daily one.

A companion routine, `provisionNewDayStatsIfNeeded`, proactively provisions today's row for every currently monitored app (rather than waiting for the first scroll event), so home-screen and insights numbers are correct even before any scrolling has happened on a given day.

## Architecture

### Layered overview

```
┌──────────────────────────────────────────────────────────┐
│                      UI (Jetpack Compose)                 │
│  Home · App Management · Settings · Onboarding            │
│  └── observes StateFlow from FocusViewModel                │
├──────────────────────────────────────────────────────────┤
│                      FocusViewModel                        │
│  Combines repository flows into UI-ready, derived state     │
│  (adherence %, top offenders, weekly trends, insights)      │
├──────────────────────────────────────────────────────────┤
│                      FocusRepository                       │
│  Single source of truth for app config, stats, prefs,       │
│  motivational-notification logic, installed-app merging     │
├───────────────────────┬──────────────────────────────────┤
│   Room (SQLite)        │   DataStore (Preferences)         │
│   AppConfigEntity       │   onboarding, theme, pill style,  │
│   DailyStatsEntity      │   notification toggles, etc.      │
├──────────────────────────────────────────────────────────┤
│         Background layer (independent of the UI)           │
│  ScrollTrackerService (AccessibilityService)                │
│    └── OverlayManager (floating pill + hard-stop screen)    │
│  BootReceiver (restarts tracking after reboot)              │
│  NotificationHelper (channel + notification dispatch)       │
└──────────────────────────────────────────────────────────┘
```

The background layer talks to the *same* `FocusRepository` / Room database as the UI layer, so the pill, the hard-stop screen, and the in-app screens are always looking at consistent, live data — there's no separate "service state" that can drift from what the app shows you.

### Module-by-module breakdown

| Path | Responsibility |
|---|---|
| `data/local/entities/AppConfigEntity.kt` | Per-app configuration: limits, limit type, monitoring flag, hard-stop flag, daily-reset flag. Also defines the `LimitType` constants (`SCROLL`, `TIME`, `BOTH`). |
| `data/local/entities/DailyStatsEntity.kt` | One row per (date, package): scroll count and time spent in seconds. |
| `data/local/app_db/AppConfigDao.kt` | Room queries for reading/writing app configuration. |
| `data/local/app_db/DailyStatsDao.kt` | Room queries for reading/writing/incrementing daily stats, including atomic increment queries used by the tracking service. |
| `data/local/app_db/AppDatabase.kt` | Room database singleton (`serene_focus_database`, schema version 3, destructive fallback migration). |
| `data/local/datastore/UserPreferences.kt` | Typed wrapper around a Preferences DataStore (`serene_focus_preferences`) for onboarding state, theme, pill style, and all notification toggles. |
| `data/repository/FocusRepository.kt` | Orchestrates DAOs + preferences + `PackageManager` queries into a single coherent API; owns the motivational-notification decision logic and daily-stats provisioning/rollover. |
| `services/ScrollTrackerService.kt` | The `AccessibilityService`. Listens for scroll and window-state events, runs the gesture-debounce algorithm, tracks per-app foreground time, writes increments to the repository, and drives the overlay. |
| `services/OverlayManager.kt` | Owns the `WindowManager`-attached overlay `ComposeView`s: the floating pill (with brain-state GIF, theme palettes, live text) and the full-screen mindful hard-stop content. |
| `services/BootReceiver.kt` | `BOOT_COMPLETED` / `QUICKBOOT_POWERON` receiver that ensures tracking resumes without the user having to reopen the app. |
| `utils/NotificationHelper.kt` | Creates the notification channel and dispatches notifications with permission checks, a `PendingIntent` back into `MainActivity`, and `BigTextStyle` formatting. |
| `viewmodel/FocusViewModel.kt` | Exposes all repository flows as lifecycle-aware `StateFlow`s, and derives UI-specific state: adherence percentage, top offenders, weekly trends, and the full `FocusInsightsState` (improvement %, daily average, session peak, mindfulness score, per-day habit bars). |
| `ui/screens/*` | Compose screens: `home`, `apps_management`, `settings`, `onboarding`. |
| `ui/components/*` | Reusable composables: `CircularProgressBar`, `AppStatCard`. |
| `ui/theme/*` | Material 3 theme, color palettes, typography. |
| `MainActivity.kt` | Single-activity host; navigation entry point. |

## Data model

### Room schema

**Database:** `serene_focus_database` — version `3`, `exportSchema = false`, destructive-migration fallback (schema changes wipe and recreate tables rather than requiring manual migrations, which is appropriate for local, non-critical usage data).

**`app_config`** (`AppConfigEntity`)

| Column | Type | Default | Meaning |
|---|---|---|---|
| `packageName` | `String` (PK) | — | Android package identifier |
| `appName` | `String` | — | Display name |
| `scrollLimit` | `Int` | `100` | Scroll-count limit |
| `timeLimitInMinutes` | `Int` | `30` | Time limit, in minutes |
| `limitType` | `String` | `"BOTH"` | One of `SCROLL`, `TIME`, `BOTH` |
| `isMonitored` | `Boolean` | `false` | Whether this app is actively tracked |
| `isHardStopEnabled` | `Boolean` | `true` | Whether reaching the limit triggers the full-screen block |
| `isDailyResetEnabled` | `Boolean` | `true` | Whether the counter resets to zero each day vs. rolling forward |

**`daily_stats`** (`DailyStatsEntity`)

| Column | Type | Default | Meaning |
|---|---|---|---|
| `id` | `Long` (PK, autogen) | `0` | Row id |
| `dateString` | `String` | — | `yyyy-MM-dd` |
| `packageName` | `String` | — | Which app this row belongs to |
| `scrollCount` | `Int` | `0` | Gestures counted this day |
| `timeSpentInSeconds` | `Long` | `0` | Foreground time this day |

Scroll and time increments are written via dedicated atomic Room `UPDATE ... SET x = x + :increment` queries (`incrementScrollCount`, `incrementTimeSpent`), avoiding read-modify-write races between the tracking service and any concurrent UI reads.

### DataStore preferences

Stored in a Preferences DataStore named `serene_focus_preferences`:

| Key | Type | Default | Purpose |
|---|---|---|---|
| `has_completed_onboarding` | Boolean | `false` | Gates onboarding vs. main UI |
| `dnd_sync_enabled` | Boolean | `false` | Sync behavior with system Do Not Disturb |
| `notifications_enabled` | Boolean | `true` | Master notification switch |
| `nudges_enabled` | Boolean | `true` | Gentle in-limit nudges |
| `weekly_digest_enabled` | Boolean | `true` | Weekly summary notification |
| `motivational_notifs_enabled` | Boolean | `true` | Enables the trend-based motivational engine |
| `last_motivational_notif_date` | String | — | Prevents duplicate motivational notifications per day |
| `selected_theme` | String | `"system"` | App-wide light/dark/system theme |
| `pill_bg_style` | String | `"dark"` | One of `dark`, `amber`, `emerald`, `frost` |

## Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.2.10 |
| UI toolkit | Jetpack Compose (Material 3), Compose BOM 2024.09.00 |
| Architecture | MVVM — Repository + ViewModel + Kotlin `Flow`/`StateFlow` |
| Local storage | Room (SQLite) + DataStore Preferences |
| Background tracking | `AccessibilityService` |
| Overlay rendering | `SYSTEM_ALERT_WINDOW` + `ComposeView` |
| Image/GIF loading | Coil 2.6.0 (`coil-compose`, `coil-gif`) |
| Networking (optional/local-AI-adjacent code paths) | Retrofit + OkHttp (logging interceptor) + Moshi (incl. codegen via KSP) |
| Cloud/AI (present in dependency graph, unused for core tracking) | Firebase BOM + `firebase-ai` |
| DI-free architecture | Manual construction via a `ViewModelProvider.Factory` (no Hilt/Koin) |
| Build system | Gradle Kotlin DSL, Android Gradle Plugin 9.1.1, KSP for annotation processing |
| Testing | JUnit, Robolectric, Roborazzi (screenshot testing + Compose support), Espresso, Compose UI test |
| Secrets handling | Gradle Secrets Plugin (`.env` / `.env.example`, mirroring the convention used in Obrynex's web projects) |

## Permissions & privacy

| Permission | Why | Notes |
|---|---|---|
| `SYSTEM_ALERT_WINDOW` | Draws the floating progress pill and the mindful hard-stop screen over other apps | User-granted via system settings, requested during onboarding |
| `BIND_ACCESSIBILITY_SERVICE` | Detects scroll gestures (`TYPE_VIEW_SCROLLED`) and foreground app switches (`TYPE_WINDOW_STATE_CHANGED`) | Read-only signal consumption — the service does not read screen *content*, only scroll/window-change event metadata for gesture counting |
| `QUERY_ALL_PACKAGES` | Lists installed launchable apps so you can choose which to monitor | Declared with `tools:ignore="QueryAllPackagesPermission"`; used solely for the app picker |
| `POST_NOTIFICATIONS` | Delivers limit alerts and motivational notifications | Checked at runtime on Android 13+ before every notification dispatch |
| `RECEIVE_BOOT_COMPLETED` | Restarts monitoring after a device reboot, via `BootReceiver` | — |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Keeps the background tracking service alive | Recommended, not strictly required, during onboarding |

**No `INTERNET` permission is required for any core tracking, storage, or insights feature.** Serene Focus does not transmit scroll data, app usage, or any personally identifying information anywhere. All data — app configs, daily stats, and preferences — lives in a local Room database and local DataStore file on-device, fully under your control, with CSV/JSON export available on demand via Settings.

*(Note: the dependency graph includes Retrofit/OkHttp/Moshi and a Firebase BOM + `firebase-ai` artifact, present for optional/experimental local-AI-adjacent tooling. These are not wired into the core scroll-tracking, storage, or notification pipeline described above, which is fully offline by design.)*

## Getting started

### Requirements
- Android Studio (latest stable, compatible with AGP 9.1.1 / Kotlin 2.2.10)
- JDK 11
- Android SDK platform 36 (compileSdk), build tools matching AGP 9.1.1
- A device or emulator running **Android 7.0 (API 24)** or later

### Clone & build

```bash
git clone https://github.com/player-funk0/serene-focus.git
cd serene-focus
./gradlew assembleDebug
```

The debug build type is signed automatically with the bundled `debug.keystore` (`storePassword`/`keyAlias`/`keyPassword` all `android`), so `assembleDebug` works out of the box with no extra setup.

### Environment / secrets

The project uses the Gradle Secrets Plugin, mirroring the `.env` convention from Obrynex's web projects:

```bash
cp .env.example .env
# populate any keys .env.example defines before building features that need them
```

`.env.example` is currently a placeholder with no required keys for core functionality — copy it to `.env` if you plan to wire in optional integrations.

### Release signing

Release builds expect a keystore supplied via environment variables (no keystore is committed for release signing):

```bash
export KEYSTORE_PATH=/path/to/your.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

The `keyAlias` for release builds is fixed to `"upload"` — make sure your keystore has a matching key alias, or adjust `signingConfigs.release` in `app/build.gradle.kts`.

Note that the release build type currently has `isMinifyEnabled = false` and `isCrunchPngs = false` — R8/ProGuard shrinking is configured (`proguard-rules.pro` is wired in) but not enabled by default.

### First run

1. Install the app and step through the three-page onboarding flow.
2. Grant the **Accessibility** permission when prompted — this is the sole mechanism enabling scroll/time tracking.
3. Grant **"Display over other apps"** so the floating pill and mindful hard-stop screen can render.
4. Optionally exempt the app from battery optimization to keep background tracking reliable.
5. Open **App Management**, pick which apps to monitor, and set scroll and/or time limits per app (TikTok, Instagram, and YouTube are pre-suggested with sensible defaults if installed).
6. Customize the pill's look and notification behavior in **Settings**.

## Project structure

```
serene-focus/
├── app/
│   ├── build.gradle.kts              # applicationId, versionCode/Name, deps, signing
│   ├── proguard-rules.pro
│   ├── .gitignore
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/
│       │   │   │   ├── local/
│       │   │   │   │   ├── app_db/
│       │   │   │   │   │   ├── AppConfigDao.kt
│       │   │   │   │   │   ├── AppDatabase.kt
│       │   │   │   │   │   └── DailyStatsDao.kt
│       │   │   │   │   ├── datastore/
│       │   │   │   │   │   └── UserPreferences.kt
│       │   │   │   │   └── entities/
│       │   │   │   │       ├── AppConfigEntity.kt   # + LimitType constants
│       │   │   │   │       └── DailyStatsEntity.kt
│       │   │   │   └── repository/
│       │   │   │       └── FocusRepository.kt
│       │   │   ├── services/
│       │   │   │   ├── ScrollTrackerService.kt      # AccessibilityService
│       │   │   │   ├── OverlayManager.kt            # pill + hard-stop overlay
│       │   │   │   └── BootReceiver.kt
│       │   │   ├── ui/
│       │   │   │   ├── components/
│       │   │   │   │   ├── AppStatCard.kt
│       │   │   │   │   └── CircularProgressBar.kt
│       │   │   │   ├── screens/
│       │   │   │   │   ├── home/
│       │   │   │   │   │   ├── HomeScreen.kt
│       │   │   │   │   │   └── Quotes.kt
│       │   │   │   │   ├── apps_management/
│       │   │   │   │   │   └── AppsManagementScreen.kt
│       │   │   │   │   ├── settings/
│       │   │   │   │   │   └── SettingsScreen.kt
│       │   │   │   │   └── onboarding/
│       │   │   │   │       └── OnboardingScreen.kt
│       │   │   │   └── theme/
│       │   │   │       ├── Color.kt
│       │   │   │       ├── Theme.kt
│       │   │   │       └── Type.kt
│       │   │   ├── utils/
│       │   │   │   └── NotificationHelper.kt
│       │   │   └── viewmodel/
│       │   │       └── FocusViewModel.kt
│       ├── androidTest/java/com/example/
│       │   └── ExampleInstrumentedTest.kt
│       └── test/java/com/example/
│           ├── ExampleUnitTest.kt
│           ├── ExampleRobolectricTest.kt
│           └── GreetingScreenshotTest.kt
├── gradle/
│   └── libs.versions.toml            # centralized version catalog
├── build.gradle.kts                  # root build script
├── settings.gradle.kts
├── gradle.properties
└── .env.example
```

## Testing

| Layer | Tooling | Location |
|---|---|---|
| Unit tests | JUnit | `app/src/test/java/com/example/ExampleUnitTest.kt` |
| Robolectric tests | Robolectric (JVM-based Android framework simulation) | `ExampleRobolectricTest.kt` |
| Screenshot / visual regression | Roborazzi + Roborazzi Compose + Roborazzi JUnit rule | `GreetingScreenshotTest.kt` |
| Instrumented / on-device tests | AndroidX Test, Espresso, Compose UI test | `app/src/androidTest/java/com/example/ExampleInstrumentedTest.kt` |

Run tests with:

```bash
./gradlew test              # unit + Robolectric + Roborazzi (JVM)
./gradlew connectedAndroidTest   # instrumented tests, requires a device/emulator
```

`testOptions.unitTests.isIncludeAndroidResources = true` is set so Robolectric-backed tests can resolve Android resources.

## Build variants & configuration

| Setting | Value |
|---|---|
| `namespace` / package | `com.example` |
| `applicationId` | `com.obrynex.serenefocus.android` |
| `versionCode` | `265` |
| `versionName` | `2.6.5` |
| `compileSdk` | `36` (minor API level `1`) |
| `minSdk` | `24` |
| `targetSdk` | `36` |
| `sourceCompatibility` / `targetCompatibility` | Java 11 |
| Compose | enabled |
| `buildConfig` | enabled |

Build types:
- **`debug`** — signed with the bundled `debug.keystore`, ready to run immediately.
- **`release`** — signed via environment-supplied keystore, ProGuard files wired but minification currently off, PNG crunching disabled.

## Known limitations

- **Accessibility-only tracking** — Serene Focus can only see events that Android's accessibility framework surfaces. Apps that render scrollable content in non-standard ways (some custom-rendered game-engine or WebView-heavy UIs) may under- or over-report scroll counts relative to their true native equivalent.
- **No cross-device sync** — data is local to the device it's collected on; there's currently no backup/restore beyond manual CSV/JSON export.
- **Destructive schema migrations** — the Room database uses `fallbackToDestructiveMigration`, meaning a schema version bump wipes existing `app_config`/`daily_stats` data rather than migrating it. Fine for a locally-stored, non-critical dataset; worth knowing before you rely on long historical trends surviving an update that changes the schema.
- **R8/ProGuard shrinking is off by default** in the release build type.

## Roadmap

- [ ] Weekly/monthly insight comparisons beyond the current 7-day rolling window
- [ ] Per-app scheduling (e.g., stricter limits at night, relaxed limits on weekends)
- [ ] Home-screen widget for at-a-glance daily progress
- [ ] Full settings + history backup/restore (beyond the current CSV/JSON insights export)
- [ ] Optional non-destructive Room migrations for schema changes
- [ ] Enable R8/ProGuard shrinking for release builds

## Contributing

Issues and pull requests are welcome. Please open an issue describing the proposed change before submitting a large PR, and keep new background-tracking logic mindful of the app's offline-first, no-INTERNET-by-default philosophy.

## License

License to be determined — check the repository for the current terms before reuse or redistribution.

---

<div align="center">

Made with 🧠 in Egypt by [Obrynex](https://web.obrynex.workers.dev)

</div>
