# Pulse architecture

This guide explains how Pulse is put together and what each file does. To build and run the app,
see the [README](../README.md).

Pulse is a single-module Android app written in Kotlin with Jetpack Compose. It has no backend.
Data comes in from Health Connect, gets scored on the phone, and is drawn by Compose screens. The
AI coach runs Gemini Nano locally through AICore.

```
Health Connect ──► HealthRepository ──► HealthViewModel ──► Scores / HealthAgeModel ──► UI (Compose)
                        ▲    │                 │                                         ▲
             changes token   └──► SyncStore ◄──┘ (disk cache)                            │
                                                         CoachViewModel ──► CoachEngine (Gemini Nano)
                                                                └──► RuleCoach (fallback)
```

All source code lives under `app/src/main/java/com/shail/pulse/`, and the paths below are
relative to that folder.

---

## How data flows

### Loading and syncing

1. `MainActivity` calls `HealthViewModel.onResume()` each time the app comes to the front. That
   starts a sync right away, then checks again every 2 minutes while Pulse stays open.
2. On a cold start, the ViewModel first shows the cached history from `SyncStore`, so the screen
   fills in immediately.
3. It then asks Health Connect what changed since the last sync, using the saved **changes token**
   (`HealthRepository.changesSince`):
   The full history is read **once**, on first run, in stages so the screen never waits on slow reads:
   the last 7 days first (a fraction of a second), then the rest of the import range (a few seconds,
   with all daily totals in one batched aggregate request), then the slow types in the background,
   average heart rate and total energy (`HealthRepository.SLOW_TYPES`, ~20 s each for a year), each
   shown as soon as it's in. If the app closes before they finish, the next sync reads just those.
   After that, only new data is read:
   - **Nothing changed:** no data is re-read, except the new day after midnight.
   - **Some records changed:** Pulse re-reads from the oldest changed day (`loadSince`), and
     `History.mergedWith` swaps those days into the cached history.
   - **Token expired** (unused for ~30 days): Pulse re-reads from the day before the last sync.
   - **Newly allowed data types:** only those types are read, over the whole range (`plusTypes`).
   - **Import range grew:** only the extra older days are read (`withOlder`). A shorter range just
     trims what's loaded (`trimmedTo`).
   A sync that's already running is never restarted; pull-to-refresh just shows its spinner.
4. The raw (unscored) history is written back to disk, and the UI receives a **scored** copy.

### Scoring

`Scores.apply(history, goals, profile)` runs every time new data arrives or settings change. It
adds these derived values to the history:

| Score | Range | Built from |
|---|---|---|
| Sleep score | 0-100 | Time asleep vs goal (55%), deep + REM share (25%), efficiency (20%) |
| Recovery | 0-100 | Last night's sleep (30%), HRV (20%) and resting HR (20%) against your 30-day baseline, weekly sleep debt (15%), yesterday's activity load (15%) |
| Strain | 0-21 | `21 × (1 − e^(−(active kcal + 4 × exercise min) / 730))`, so each extra point takes more effort |
| Health Age | years | See `data/HealthAge.kt` below |

### Coaching

`CoachViewModel` turns the scored history into a compact `CoachSnapshot`, a short text summary of
today's numbers that stays well inside Gemini Nano's ~4,000-token input limit. It sends that
summary with a system prompt to `CoachEngine`, which streams the reply back word by word. When
Gemini Nano isn't available, `RuleCoach` answers from the same snapshot instead, and the UI types
out its answer the same way.

---

## Files

### App entry and state

| File | What it does |
|---|---|
| `MainActivity.kt` | The single activity. Sets up edge-to-edge drawing and the theme, sets the status bar icon color per theme, asks for Health Connect permissions, and chooses between the loading, onboarding and main app screens based on `UiState`. Also opens Health Connect settings or the Play Store listing. |
| `HealthViewModel.kt` | The app's main state holder. Owns the sync process (cache, then change log, then partial or full reload), sync status for the header chip, the selected day and its heart rate detail, goals, appearance and profile. Re-scores the history whenever goals or profile change. Defines `UiState` and `SyncStatus`. |

### `data/`: reading, storing and scoring health data

| File | What it does |
|---|---|
| `Models.kt` | Core data types. `Metric` lists every value Pulse tracks, with its unit, chart style, whether it's a daily total, and whether higher is better. Also defines `History` (daily series, nights, workouts, scores, Health Age), `SleepNight`, `Workout`, `DayDetail` and `Goals`. The history types are `Serializable` so they can be cached on disk. |
| `HealthRepository.kt` | All Health Connect access. Reads daily totals in 60-day chunks, plus resting HR, HRV, weight, VO2 max, height, sleep sessions with stages, workouts, SpO2 and the 1.1 vitals, body and glucose records, all in parallel. Total and resting energy are summed from records (one source per day), because Health Connect's own totals are slow and pad missing time with estimates. Sleep sessions from different sources are de-duplicated and split nights joined (`buildNights`). Also gets intraday heart rate for one day, and the newest heart rate sample (the "data through" time). Wraps the changes API (`changesToken`, `changesSince`). Holds the permission list. |
| `SyncStore.kt` | The on-disk cache (`history.bin`) and sync bookkeeping: the changes token, the data types the cache was read with, and the last-synced time. `History.mergedWith()` swaps a freshly read range of days into the cached history, and `trimmedTo()` drops days before the import start. The file starts with a cache version; an older cache is discarded and fully reloaded. |
| `Scores.kt` | Sleep score, Recovery and Strain, plus the strain target for a given recovery and the text labels and advice for each score. Runs Health Age last. |
| `HealthAge.kt` | Pulse's Health Age model. Turns VO2 max, resting HR, steps, sleep duration and regularity, HRV, BMI and optional HbA1c/LDL into years older or younger than your actual age. Effects come from published hazard ratios converted to years (risk roughly doubles every 8 years). Also calculates the 90-day pace of ageing. Defines `Profile`, `Sex`, `AgeFactor` and `HealthAge`. Each factor's research source is cited in its comments. |
| `Insights.kt` | Context for every number, computed from loaded history: your normal range (`band`: 30 days before a day, mean ± 1 SD), a status against it, plain-language takeaways, the biggest movers between periods, the overnight vitals check (flags 2+ clearly unusual vitals), "usual by now" for daily totals, and the weight fat/lean split. |
| `Metabolic.kt` | Insulin resistance estimate from lab results: HOMA-IR, TyG index, TG/HDL ratio, fasting glucose and HbA1c, each with a level against published cut-offs. Lab values only count from the test date on. |
| `Periods.kt` | Groups days into chart buckets for each range (week, month, 3 months, year, and "All" when more than a year is imported) and computes period stats: average, min, max, total, and change vs the previous period. `latest()` finds the most recent value. |
| `Settings.kt` | Settings saved on the phone (SharedPreferences): goals, sample mode, appearance (`ThemeMode`, Material You toggle) profile (birth year, sex, height, dated lab results) and the import range (`ImportRange`). Each one is exposed as a `StateFlow`. |
| `SampleData.kt` | Generates a realistic year of fake data (steps, sleep with stages, heart rate, HRV, VO2 max, workouts...) plus a sample profile, so the whole app works without a wearable. |

### `coach/`: the AI coach

| File | What it does |
|---|---|
| `CoachEngine.kt` | Wraps the ML Kit GenAI Prompt API. Checks whether Gemini Nano is available, follows the download (stopping on completion, with a backup check every few seconds), warms the model up, and streams replies. Uses a system instruction when the device supports one. Reports its state as `ModelStatus` (Checking, Downloading, Ready, Unavailable). |
| `CoachSnapshot.kt` | Pulls the coach's inputs out of the history for today: recovery and what drove it, sleep, strain and target, HRV and RHR against baseline, activity, 7-day averages, week-over-week trends, and Health Age. `toPrompt()` turns that into the compact text the model reads. |
| `CoachViewModel.kt` | Coach state: the daily brief (regenerated only when the key numbers change), chat messages, busy and stop handling. A lock makes requests take turns, since the model handles one at a time. Holds the system and brief prompts. Falls back to `RuleCoach` when the model can't answer. |
| `RuleCoach.kt` | A rule-based coach that needs no model. It writes the daily brief and matches questions by keyword (training, sleep, HRV, resting HR, Health Age, weekly plan) using the same snapshot. |

### `ui/`: app shell and helpers

| File | What it does |
|---|---|
| `PulseApp.kt` | The main shell: four tabs (Overview, Coach, Trends, You), the flat WHOOP-style bottom bar (hidden while the keyboard is open), and the metric detail screen that slides over. Feeds history into the coach, and routes "Ask Coach" taps to the Coach tab with the question filled in. |
| `Format.kt` | Formatting helpers: grouped numbers, `1h 23m` durations, clock times, and per-metric value, unit and change text. |

### `ui/theme/`

| File | What it does |
|---|---|
| `Theme.kt` | The design system. `PulsePalette` holds every color, with `DarkPalette` (default), `LightPalette`, and `withDynamic()` for Material You. Material You takes neutrals and the brand accent from the wallpaper and keeps the metric colors. The `Pulse` object exposes the current palette as tokens (`Pulse.Bg`, `Pulse.TextHi`, `Pulse.ink()` for faint lines, per-metric colors, `score()` colors). It's backed by Compose state, so every screen and chart updates instantly when the theme changes. Also defines the type scale and the condensed `Numeric` font for numbers. |

### `ui/components/`: reusable building blocks

| File | What it does |
|---|---|
| `Cards.kt` | Basic pieces: `GlassCard` (the flat card used everywhere), icon badges, card headers, big numbers, small stats, metric tiles, legend dots, the staggered entrance animation, the segmented control, change chips, and recovery contributor rows. |
| `Whoop.kt` | WHOOP-style pieces: the `Dial` ring gauge, the 0-21 `StrainGauge` with its target band, `StatRow` for key statistics, `SectionHeader`, the live `SyncChip` ("2M AGO", spins while syncing), and `ThinProgress`. |
| `HealthAgeUi.kt` | The Health Age card, the younger/older chip, `FactorBars` (green bars to the left for younger, red to the right for older), `ProfileEditor` (birth year, sex, height) and `LabEditor` (test date and lab values). Tap any value to type it. |
| `MetabolicUi.kt` | The Overview metabolic health card and the marker list on the You tab. |
| `Viz.kt` | The redesign's charts: band sparklines, range strips (yours vs typical), zone gauges for lab markers, the strain bar, the recovery breakdown, the 24-hour day timeline, the skin temperature strip, the blood pressure chart, the time-in-range bar, the rolling-band detail chart and loading placeholders. |
| `ImportPicker.kt` | The 30 days / 60 days / 1 year / Custom selector and its date picker, used on onboarding and the You tab. |
| `Charts.kt` | Canvas charts: activity rings, weekly bars, the smooth area chart for intraday heart rate, the sleep hypnogram, segment bars, and the sleep stage colors. |
| `TrendCharts.kt` | `TrendChart`, the interactive bar or line chart on Trends and detail screens (tap or drag to inspect, optional goal line), and `ScoreGauge`. |

### `ui/screens/`

| File | What it does |
|---|---|
| `TodayScreen.kt` | The **Overview** tab: header with day picker and sync chip, Sleep/Recovery/Strain dials, Coach brief card, Strain Coach, Health Age card, the day's activities, key statistics, heart rate and sleep cards, and the permission banner. Pull down to refresh. |
| `CoachScreen.kt` | The **Coach** tab: header with model status badge, setup/download or basic-mode card, today's brief with quick stats, suggested questions, chat bubbles with streaming text and typing dots, and the input bar (raised above the keyboard, with send/stop). |
| `TrendsScreen.kt` | The **Trends** tab: range selector and one trend card per metric with data. Defines `TrendMetrics` and `goalFor()`. |
| `MetricDetailScreen.kt` | Full-screen detail for any metric: big chart, stats grid, sleep or recovery breakdowns, Health Age factors and details editor, an explanation of how each score works, day-by-day history (tap a day to open it on Overview), and the "Ask Coach" button. |
| `OverviewCards.kt` | The Overview's cards: Today's call (Coach and Strain Coach in one), Overnight tiles, Vitals check, Today's activity, Your day timeline, Long-term (Health Age and Metabolic), Body, and the loading progress card. |
| `VitalsScreen.kt` | Vitals & body: last night's vitals against your range and the typical range, skin temperature, blood pressure, weight with the fat/lean split. |
| `MetabolicScreen.kt` | Metabolic health: insulin sensitivity with every marker on its gauge, CGM glucose, and typed lab entry in mg/dL or mmol/L. |
| `ProfileScreen.kt` | The **You** tab: summary, Your details (Health Age profile), Appearance (Dark/Light/System, Material You), daily goals, data settings (sample mode, manage access, open Health Connect), and an explanation of the scores. |
| `OnboardingScreen.kt` | The connect, install and unsupported screens shown before Health Connect access, plus the first-load `LoadingScreen`. |
| `Common.kt` | Shared helpers: icons for each metric and workout type, workout colors, ambient glow, status bar scrim, circle icon button, `Pill`, section title and empty-state hint. |

### Other project files

| File | What it does |
|---|---|
| `app/build.gradle.kts` | App module settings (SDK 37/28/36, Java 17, Compose) and dependencies: Compose BOM, Material 3, Lifecycle, Health Connect client, ML Kit GenAI Prompt. |
| `app/src/main/AndroidManifest.xml` | Health Connect read permissions (including history, VO2 max and height), the Health Connect package query, the permission rationale entry points for Android 13 and 14+, and `adjustResize` so the Coach input stays above the keyboard. |
| `app/src/main/res/` | Launcher icon, app name, and the window theme (dark launch background). |
| `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Root Gradle setup: plugin versions (AGP 9.4.1, Kotlin Compose plugin 2.4.20) and repositories. |
| `gradlew`, `gradle/wrapper/` | Gradle wrapper (Gradle 9.8.0), so no local Gradle install is needed. |

---

## Conventions

- **Colors:** use `Pulse.*` tokens rather than literal colors, and `Pulse.ink(alpha)` for faint
  tracks and grid lines, so every theme stays readable.
- **Logging:** log with the `Pulse` tag (`adb logcat -s Pulse`).
- **Privacy:** Pulse only reads health data, never writes it. Nothing leaves the phone. The cache
  and settings live in the app's private storage.
- **Adding a metric:** add it to `Metric` in `Models.kt`, read it in
  `HealthRepository.loadSince`, and register its record type in `RECORD_TYPES` and `PERMISSIONS`
  (and the manifest). Then give it a color in `Pulse.metric()` and an icon in `metricIcon()`.
  Add it to `TrendMetrics` if it should appear on Trends.

## Design

[`docs/design/pulse-redesign.html`](design/pulse-redesign.html) is the interactive proposal the 1.2
redesign was built from: what to keep and fix, principles, the chart vocabulary, a spec for every
metric, phone mockups and a roadmap. Its "Later" items (CGM day profile, age-group percentiles,
"what moves it", lab report scanning, a customisable Overview) aren't built yet.
