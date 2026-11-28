# Pulse

A WHOOP-style health dashboard for Android. Pulse reads your wearable data from
[Health Connect](https://developer.android.com/health-and-fitness/guides/health-connect)
(for example a Fitbit Air syncing through the Google Health app). It turns that data into
Sleep, Recovery and Strain scores, a Health Age estimate, trends, and an on-device AI coach.

Everything runs on the phone. Pulse only reads from Health Connect. The coach uses Gemini Nano
through Android AICore, so no health data is uploaded anywhere.

**[Download the latest APK](https://github.com/shailshah76/PulseHealth/releases/latest)**

<p align="center">
  <img src="docs/images/screen-overview.png" width="260" alt="Overview screen">
  &nbsp;
  <img src="docs/images/screen-hrv.png" width="260" alt="HRV detail screen">
  &nbsp;
  <img src="docs/images/screen-vitals.png" width="260" alt="Vitals and body screen">
</p>

> Screens are design mockups with sample numbers, from the
> [redesign proposal](docs/design/pulse-redesign.html) the app is built on. A few elements in them
> are still on the roadmap: an editable Overview, "what moves it for you", age-group percentiles,
> a typical-day glucose profile and lab report scanning.

## How Pulse thinks

Most health apps hand you a number and an average and leave you to work out whether it matters.
Pulse answers three questions first: **how am I doing, is this normal for me, and what should I
do today.**

| Principle | What it looks like |
|---|---|
| **Answer first** | Every screen opens with a verdict in words: "Train as planned. Aim for 13–16 strain." |
| **Every number gets context** | Your own normal range (30-day mean ± 1 SD), a status word, the trend, and a typical adult range where one exists: "53 ms · Above your normal". |
| **One sentence of "so what"** | Each metric gets a plain-language takeaway, written from numbers the app already has. |
| **Draw the metric as it's defined** | Skin temperature as bars around your baseline, blood pressure as a pair on the AHA zones, lab values on their cut-offs. |
| **Never jump** | Slow data loads in the background behind placeholders the size of the final card, with a named progress chip. |
| **Private by design** | Read-only, on-device, no account, no uploads. |

## The app, screen by screen

<table>
<tr>
<td width="290"><img src="docs/images/screen-overview.png" width="270" alt="Overview"></td>
<td>

### Overview: answer first, detail second

- **Dials** for Sleep, Recovery and Strain stay at the top.
- **Today's call** merges the Coach and Strain Coach: one instruction, the strain range that suits
  today's Recovery, how much is left ("3.2 to go, about 35 minutes of brisk walking") and a bar
  showing what built today's Recovery.
- **Overnight tiles** for HRV, resting heart rate, sleep and breathing: the value, a status against
  your normal, a sparkline with your normal band shaded, and the band in numbers.
- **Vitals check** sums up last night ("5 of 5 normal") and flags two or more unusual vitals
  together, an early sign of illness or poor recovery.
- **Today's activity** shows goal bars with a tick for where you usually are by this time of day,
  plus total energy split into resting and active.
- **Your day** puts heart rate, sleep stages and workouts on one 24-hour timeline.
- **Long-term** tiles for Health Age and metabolic health, and a **Body** card for weight, blood
  pressure and glucose.

</td>
</tr>
<tr>
<td><img src="docs/images/screen-trends.png" width="270" alt="Trends"></td>
<td>

### Trends: scan every metric in one screen

- **Week, Month, 3 Months, Year**, and **All** once you've imported more than a year.
- **Group chips** filter to Scores, Sleep, Activity, Heart, Vitals, Body or Metabolic.
- **Biggest movers** ranks changes by how unusual they are for that metric, so a real shift in
  VO2 max outranks a few hundred steps.
- **Compact rows**: name, a sparkline with your normal band, the period average and its change,
  coloured by whether up is good for that metric. Tap any row for the full detail.

</td>
</tr>
<tr>
<td><img src="docs/images/screen-hrv.png" width="270" alt="HRV detail"></td>
<td>

### Metric detail (HRV shown)

Every metric opens to the same template:

- **Status first**: the latest value with a pill such as "Above your normal".
- **Your normal, drawn on the chart**: daily dots, a 7-day average line and your rolling normal
  band.
- **What it means**: one sentence on what the value says and how it's trending.
- **Typical range**: your range against typical adults (age- and sex-matched for HRV and VO2 max
  when you add your birth year and sex).
- **Stats**: highest, lowest, days tracked and day-to-day swing.
- **History**: each day placed inside its own normal range at the time.
- **How it works**: collapsed until you want it.

</td>
</tr>
<tr>
<td><img src="docs/images/screen-vitals.png" width="270" alt="Vitals and body"></td>
<td>

### Vitals & body: ranges, not rows

- **Last night**: blood oxygen, breathing rate, resting heart rate and HRV, each on a strip
  showing your range in colour and the typical adult range in grey.
- **Skin temperature** as nightly bars above and below your baseline, with a ±0.5 °C watch line,
  and whether resting heart rate rose with a warm night.
- **Blood pressure** readings on the AHA category zones (normal, elevated, stage 1, stage 2).
- **Weight** against your normal band, with the 30-day change split into fat and lean when your
  scale logs body fat.

</td>
</tr>
<tr>
<td><img src="docs/images/screen-metabolic.png" width="270" alt="Metabolic health"></td>
<td>

### Metabolic health: insulin resistance from your labs

A wearable can't measure insulin resistance, so Pulse works it out from blood test results:

- **HOMA-IR** (fasting glucose × insulin), the **TyG index** (triglycerides × glucose) and the
  **TG/HDL ratio**, plus fasting glucose and HbA1c against the ADA cut-offs.
- Each marker sits on its **cut-off gauge** with the distance to the next zone ("0.2 from
  borderline").
- **CGM users** see the day's average, time in range split into low, in range and high, and how
  much glucose swings.
- **Lab entry** is a number field per value (glucose, insulin, triglycerides, HDL, HbA1c, LDL) with
  a mg/dL ↔ mmol/L toggle; results update as you type.
  Lab values only count from the test date on.

</td>
</tr>
<tr>
<td><img src="docs/images/screen-loading.png" width="270" alt="Loading"></td>
<td>

### Fast, progressive loading

- The **first screen appears in under a second**: Pulse reads the last week first, then the rest
  of your history (a full year in about 3 seconds on a Pixel 10 Pro).
- The two slow reads, **average heart rate and total energy**, load in the background. Their
  cards show placeholders of the final size, so nothing jumps when the data arrives.
- After the first load, every sync reads **only new or changed data** (about 1.7 seconds).
- Choose how far back to import: **30 days, 60 days, 1 year or a custom date**.

</td>
</tr>
</table>

## The charts

| | |
|---|---|
| <img src="docs/images/chart-personal-band.png" width="300" alt="Personal band chart"> | <img src="docs/images/chart-recovery.png" width="300" alt="Recovery build-up"> |
| **Personal band chart**: daily values, a 7-day line and your rolling normal range. | **Recovery build-up**: what each contributor added, and today's strain against its target. |
| <img src="docs/images/chart-skin-temp.png" width="300" alt="Skin temperature strip"> | <img src="docs/images/chart-blood-pressure.png" width="300" alt="Blood pressure zones"> |
| **Skin temperature**: nightly change from your baseline, with a ±0.5 °C watch line. | **Blood pressure**: systolic and diastolic as a pair on the AHA zones. |
| <img src="docs/images/chart-marker-gauge.png" width="300" alt="Marker gauge"> | |
| **Lab marker gauge**: your value on its published cut-offs. | |

## Every metric

| Group | Metrics | What you get |
|---|---|---|
| **Scores** | Recovery, Strain, Health Age | Recovery from sleep, HRV, resting HR, sleep balance and activity balance against your own baseline. Strain on a 0–21 scale with a daily target. Health Age from fitness, heart, sleep, activity, BMI and labs, plus your pace of ageing. |
| **Sleep** | Sleep score, Sleep | Duration against your goal, deep and REM share, efficiency, stages, naps, and split nights joined across midnight. |
| **Activity** | Steps, Active, Total and Resting energy, Exercise, Distance | Goal bars with your usual pace for the time of day; totals summed from records, without Health Connect's padded estimates. |
| **Heart** | Resting HR, HRV, Average HR, VO2 max, Blood pressure | Personal normal bands, typical adult ranges, VO2 max against your age and sex, blood pressure on AHA zones. |
| **Vitals** | Blood oxygen, Breathing rate, Skin temperature | The overnight vitals check, flagging two or more unusual vitals together. |
| **Body** | Weight, Body fat, Lean mass | Trends against your normal band, and weight change split into fat and lean. |
| **Metabolic** | Glucose, Fasting glucose, Time in range | CGM summaries, and HOMA-IR, TyG and TG/HDL from your lab results. |

## Also in Pulse

- **Coach**: a daily brief and chat powered by Gemini Nano (ML Kit GenAI Prompt API). It sees your
  scores, vitals and lab results, and falls back to a rule-based coach on phones without AICore.
- **Themes**: Dark (Midnight, Black or Slate), Light (Cloud or Sand) or follow System, five accent
  colours, and optional Material You colours.
- **Sample mode**: a generated year of data, so you can explore the app without a wearable.

For how the code is organised and what each file does, see
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). The full interactive design proposal (diagnosis,
principles, a spec for every metric and the roadmap) is in
[docs/design/pulse-redesign.html](docs/design/pulse-redesign.html): download it and open it in a
browser.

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
