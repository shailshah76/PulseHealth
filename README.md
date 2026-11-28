# Pulse

A WHOOP-style health dashboard for Android. Pulse reads your wearable data from
[Health Connect](https://developer.android.com/health-and-fitness/guides/health-connect)
(for example a Fitbit Air syncing through the Google Health app). It turns that data into
Sleep, Recovery and Strain scores, a Health Age estimate, trends, and an on-device AI coach.

Everything runs on the phone. Pulse only reads from Health Connect. The coach uses Gemini Nano
through Android AICore, so no health data is uploaded anywhere.

## Features

- **Overview**: Sleep, Recovery and Strain dials, a Strain Coach target, the day's activities,
  key statistics against your 30-day average, heart rate through the day, and sleep stages.
- **Coach**: a daily brief and chat powered by Gemini Nano (ML Kit GenAI Prompt API). It falls
  back to a rule-based coach on phones without AICore.
- **Health Age**: how old your body looks compared with your actual age, plus your pace of
  ageing. Built from published research on VO2 max, resting heart rate, steps, sleep, HRV, BMI
  and optional lab results.
- **Trends**: week, month, 3-month and year charts for every metric, with period-over-period
  changes.
- **Fast sync**: the last history is cached on disk, and later syncs use Health Connect's change
  log to re-read only the days that changed. The header shows when the data was last synced.
- **Context on every number**: each metric shows where it sits in your own 30-day normal range, a
  status ("Above your normal"), a plain-language takeaway, and how it compares with typical adults.
- **Vitals & body and Metabolic screens**: a nightly vitals check that flags 2+ unusual vitals
  together, skin temperature, blood pressure on the AHA bands, weight split into fat and lean, lab
  markers on their cut-off gauges, CGM time in range, and typed lab entry.
- **Appearance**: Dark (Midnight, Black or Slate), Light (Cloud or Sand) or follow System, five accent
  colours, and optional Material You colors.
- **Import range**: choose how far back to read Health Connect: 30 days, 60 days, 1 year (default)
  or a custom start date. Ranges over a year add an "All" view to Trends.
- **Vitals and body**: blood oxygen, respiratory rate, skin temperature, blood pressure, body fat,
  lean mass, total and resting energy, and blood glucose (with time in range for CGM users).
- **Metabolic health**: enter fasting glucose, insulin, triglycerides and HDL from a blood test to
  see HOMA-IR, the TyG index and the TG/HDL ratio as an estimate of insulin resistance.
- **Sample mode**: generated data, so you can explore the app without a wearable.

For how the code is organised and what each file does, see
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

The 1.2 redesign started from an interactive proposal: diagnosis, design principles, a plan for
every metric, phone mockups and a roadmap. It's in
[docs/design/pulse-redesign.html](docs/design/pulse-redesign.html); download it and open it in a
browser ([preview](https://htmlpreview.github.io/?https://github.com/shailshah76/PulseHealth/blob/main/docs/design/pulse-redesign.html)).

## Requirements

| What | Version |
|---|---|
| Android Studio | A recent release that supports Android Gradle Plugin 9.4 |
| JDK | 17 (the JDK bundled with Android Studio works) |
| Android SDK | Platform 37 (compile), build tools installed through the SDK Manager |
| Device | Android 9 (API 28) or newer, physical device or emulator |

You don't need to install Gradle yourself. The project uses the Gradle wrapper (Gradle 9.8.0).

To use **real data**, the phone also needs:

- **Health Connect**: built into Android 14 and newer. On Android 13 and older, install it from
  the Play Store.
- **An app that writes to Health Connect.** For a Fitbit Air, install the Google Health app,
  pair the band, and turn on Health Connect sharing in that app.

To use the **AI coach**, the phone needs AICore with Gemini Nano, available on recent Pixel and
other flagship devices. On any other phone or the emulator, the coach still works in its basic,
rule-based mode.

## Set up and run

### 1. Clone

```bash
git clone https://github.com/shailshah76/PulseHealth.git
cd PulseHealth
```

### 2. Point Gradle at your Android SDK

Android Studio does this automatically when you open the project. From the command line, create
a `local.properties` file in the project root. Git ignores this file.

```properties
sdk.dir=/Users/<you>/Library/Android/sdk
```

Or set the `ANDROID_HOME` environment variable instead.

### 3a. Run from Android Studio

1. **File → Open** and choose the `PulseHealth` folder.
2. Wait for the Gradle sync to finish. If prompted, let it install the missing SDK platform or
   build tools.
3. Select a device and press **Run ▶**.

### 3b. Run from the command line

```bash
# Build a debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug

# Build and install on the connected device or running emulator
./gradlew installDebug

# Launch it
adb shell am start -n com.shail.pulse/.MainActivity
```

To connect a physical phone, turn on **Developer options → USB debugging**, plug it in, and accept
the prompt. Check that it's visible with `adb devices`.

### 4. First launch

1. Pulse asks for Health Connect access. Tap **Connect Health Connect** and allow the data types. Pulse is
   read-only and works with any subset, but more data gives more accurate scores.
2. The first load reads up to a year of history. That can take a little while, and later
   launches are instant thanks to the cache.
3. Open the **You** tab:
   - Add your **birth year and sex** to unlock Health Age (stored only on the phone).
   - Adjust your daily goals.
   - Pick Dark, Light or System appearance, and Material You colors.
4. Open the **Coach** tab. If Gemini Nano still needs to be downloaded, AICore downloads it once,
   and you'll see a progress bar. The basic coach works in the meantime.

### No wearable, or using the emulator?

On the connect screen tap **Explore with sample data**, or turn on **Sample data** in the You
tab. Every screen works with a generated year of realistic data.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Health Connect needs an update / isn't available" | Install or update Health Connect from the Play Store (Android 13 and older). |
| Screens are empty with real data | Check that your wearable's app is sharing to Health Connect, and that Pulse has access under **You → Manage access**. |
| Data looks a bit behind | Pulse can only show what your wearable app has synced. Open the Google Health app to make the band sync, then tap the sync chip in Pulse's header. |
| Coach says **BASIC** | This phone or emulator doesn't have Gemini Nano. Tap **Retry** after an AICore update. |
| Coach stuck on **Setting up on-device AI** | AICore is downloading the model. It may wait for Wi-Fi. Check progress in the logs (below). |
| Health Age card asks for details | Add your birth year and sex in the You tab. It also needs a couple of weeks of heart rate, step or sleep data. |

App logs use the `Pulse` tag:

```bash
adb logcat -s Pulse
```

They show sync timings (full or incremental), Gemini Nano status and download progress, and any
Health Connect read errors.

## Disclaimer

Pulse is a personal wellness project, not a medical device. Recovery, Strain, Sleep and Health
Age are estimates for general wellness only. Health Age is inspired by the metric Apple announced
in September 2026, but uses Pulse's own research-based model, since Apple hasn't published theirs.

## License

Pulse is released under the [MIT License](LICENSE).
