<div align="center">

# 🧠 Serene Focus

**A therapeutic, 100% offline digital wellbeing companion for Android — no API, no server, no cloud.**

Track your scrolling, understand your habits, and gently reclaim your attention — with zero cloud dependency and zero data leaving your device.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-24-blue)
![Target SDK](https://img.shields.io/badge/targetSdk-36-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Offline](https://img.shields.io/badge/offline-100%25%2C%20no%20API-success)
![Version](https://img.shields.io/badge/version-2.6.0-informational)

</div>

---

## Screenshots

<div align="center">

| Home | App Management | Focus Insights |
|:---:|:---:|:---:|
| <img src="screenshots/home-light.jpeg" width="220"/> | <img src="screenshots/app-management-light.jpeg" width="220"/> | <img src="screenshots/insights-light.jpeg" width="220"/> |
| <img src="screenshots/home-dark.jpeg" width="220"/> | <img src="screenshots/app-management-dark.jpeg" width="220"/> | <img src="screenshots/insights-dark.jpeg" width="220"/> |

*Light and dark themes shown for the Home dashboard, per-app monitoring, and weekly focus insights.*

</div>

## What is Serene Focus?

Most screen-time apps guilt-trip you with red numbers and shame. Serene Focus takes a different approach: it's built around a **kawaii, calming visual language** and treats mindful phone use as something to nurture, not punish.

Under the hood it uses Android's `AccessibilityService` to watch scroll gestures and foreground time in the apps *you* choose, entirely on-device. There's no server, no analytics SDK phoning home, and no account to create — your usage patterns never leave your phone.

## Core Features

- **Real scroll counting, not naive event counting.** Gesture-based debouncing groups a continuous fling into a single scroll (not 2–3 due to deceleration jitter), with a minimum-movement threshold to ignore elastic bounce-back and stray taps.
- **Home dashboard** with a live Focus Score ring, daily scroll adherence against your ceiling budget, and a rotating "Daily Reflection" quote to keep things calming rather than punitive.
- **Floating overlay pill** that follows you into monitored apps, showing a live count/timer without leaving the app you're in.
- **Full-screen blocking overlay** ("hard stop") once a configured limit is hit, with a grace period tuned to avoid flicker on transient app switches (share sheets, custom tabs, ads, dialogs).
- **Per-app configurable limits** — scroll count, time, or both — with optional daily reset and optional hard-stop enforcement per app, managed from a searchable, category-filterable App Management screen.
- **Focus Insights** — weekly scroll/time habit bars, week-over-week change, session peak, and a computed Mindfulness Score, stored locally in Room.
- **Boot-persistent monitoring** via a `BootReceiver` that restarts tracking after device reboot.
- **Data export** — copy, share, or export your own stats as CSV/JSON directly from Settings.
- **Guided onboarding** that walks through the permissions the accessibility service actually needs, and why.
- **Notifications & nudges** — gentle motivational check-ins, optional weekly digest, optional DND sync — all toggleable from Preferences & Account.
- **Light/Dark/System theming**, persisted via DataStore.

## How It Works

```
AccessibilityService (ScrollTrackerService)
        │  observes TYPE_VIEW_SCROLLED / TYPE_WINDOW_STATE_CHANGED
        ▼
FocusRepository ── Room (AppConfigEntity, DailyStatsEntity) ── DataStore (UserPreferences)
        │
        ▼
OverlayManager ── floating pill (WindowManager) ── full-screen block overlay
        │
        ▼
FocusViewModel ── Jetpack Compose UI (Home / Apps Management / Settings / Onboarding)
```

- **`ScrollTrackerService`** — the accessibility service. Debounces raw scroll events into real gestures using an idle-gap window, filters transient/system packages, and drives the overlay + limit-breach notifications.
- **`OverlayManager`** — owns the floating pill and full-screen block window lifecycle, including which packages are currently monitored.
- **`FocusRepository`** — single source of truth bridging Room DAOs and DataStore preferences, exposed as Flows to the rest of the app.
- **`FocusViewModel`** — Compose-facing state holder for Home, Apps Management, and Settings screens.

## Tech Stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.2.10 |
| UI | Jetpack Compose + Material 3 |
| Local persistence | Room (structured stats/config) + DataStore (preferences) |
| Background tracking | `AccessibilityService` |
| Async | Kotlin Coroutines & Flow |
| Image loading | Coil |
| Testing | JUnit, Espresso, Robolectric, Roborazzi (screenshot tests) |
| Build | Gradle Kotlin DSL, KSP |

> **No `INTERNET` permission is declared in the manifest.** Retrofit/OkHttp/Moshi appear in the dependency graph as unused scaffolding left over from the project template, but the app has no network path available to it at the OS level — this isn't just a design choice, it's enforced by the manifest.

## Project Structure

```
app/src/main/java/com/example/
├── data/
│   ├── local/
│   │   ├── app_db/          # Room database + DAOs
│   │   ├── datastore/       # UserPreferences (DataStore)
│   │   └── entities/        # AppConfigEntity, DailyStatsEntity, LimitType
│   └── repository/          # FocusRepository
├── services/
│   ├── ScrollTrackerService.kt  # AccessibilityService — scroll/time tracking
│   ├── OverlayManager.kt        # Floating pill + block overlay
│   └── BootReceiver.kt          # Re-arms tracking after reboot
├── ui/
│   ├── components/          # Reusable Compose widgets (progress ring, stat cards)
│   ├── screens/
│   │   ├── home/             # Dashboard, weekly trends
│   │   ├── apps_management/  # Per-app limit configuration
│   │   ├── settings/         # Preferences, data export
│   │   └── onboarding/       # Permissions walkthrough
│   └── theme/                # Material 3 theming
├── viewmodel/                # FocusViewModel
└── utils/                    # NotificationHelper
```

## Getting Started

### Prerequisites
- Android Studio (latest stable)
- JDK 11+
- An Android device or emulator running API 24+

### Build & Run
```bash
git clone <repo-url>
cd serene-focus
./gradlew installDebug
```

On first launch, the onboarding flow will explain and request:
- **Accessibility Service access** — required to detect scroll gestures and app switches
- **Display over other apps** — required for the floating pill and block overlay
- **Notifications** — optional, for nudges and daily/weekly summaries
- **Ignore battery optimizations** — optional, improves tracking reliability in the background

### Release builds
Release signing reads from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) with a local `my-upload-key.jks` fallback path — configure these before running `./gradlew assembleRelease`.

## Privacy

Serene Focus is 100% offline — not "offline-first," fully offline, with no API of any kind:
- **No `INTERNET` permission in the manifest**, so the app cannot make network requests even if it tried
- No account, no login, no cloud sync, no analytics/telemetry SDKs
- All scroll/time data is stored locally in Room, on-device only
- Data export (CSV/JSON) is entirely user-initiated, via the device's native share sheet
- `QUERY_ALL_PACKAGES` is used only to populate the list of installed apps for you to choose what to monitor

## Roadmap Ideas

- [ ] Home-screen widget for at-a-glance daily stats
- [ ] Configurable weekly digest content
- [ ] Backup/restore of local stats across devices

## License

*(Add your license here — e.g., MIT, Apache 2.0.)*

---

<div align="center">
Built by <a href="https://web.obrynex.workers.dev">Obrynex</a> — offline-first, privacy-respecting Android apps.
</div>
