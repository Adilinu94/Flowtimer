# Walking Skeleton: Flowtimer Phase 1

**Purpose:** Thin end-to-end slice proving the full tech stack works — from Gradle build to interactive timer on device.

## Goal

Installierbare Compose-App mit schwarzem Hintergrund, Raleway-Font, einem ViewModels das Timer-State haelt, und einem Start/Pause-Button der einen sichtbaren Countdown steuert.

## What the Skeleton Proves

1. Gradle-Build kompiliert und deployed auf Emulator/Device (API 26+)
2. Jetpack Compose rendert den Dark-Screen mit Custom-Theme (Primary Black, Raleway Font)
3. TimerViewModel+StateFlow steuert Timer-Logik (Start, Pause, Reset)
4. Canvas-basierter Kreis-ProgressRing animiert smooth waehrend des Countdowns
5. Single-Screen-Architektur funktioniert (keine Navigation noetig)

## Technology Stack (validated by skeleton)

| Component | Choice | Version |
|-----------|--------|---------|
| Language | Kotlin | 2.4.0 |
| Build | AGP | 9.3.0 |
| Gradle | Gradle | 8.12+ |
| JDK | JDK | 21 |
| UI | Jetpack Compose (BOM) | 2026.06.01 |
| Architecture | ViewModel + StateFlow + Coroutines | lifecycle 2.9.0 |
| Persistence | DataStore Preferences | 1.2.1 |
| DI | Manual (no Hilt) | — |

## Skeleton Steps (Execution Order)

### Step 1: Gradle Scaffold
- Version Catalog (`gradle/libs.versions.toml`) mit allen Dependencies
- Projekt- und App-`build.gradle.kts` mit korrekten Plugins, compileSdk 36, minSdk 26
- `AndroidManifest.xml` mit Portrait-Lock, `MainActivity`
- **Verification:** `./gradlew assembleDebug` kompiliert fehlerfrei

### Step 2: Theme + Custom Colors + Font
- `FlowtimerColors` Objekt mit PrimaryBlack, PureWhite, SignatureLime, Surface
- `FlowtimerTheme` CompositionLocal/Objekt
- Raleway .ttf Dateien (400, 600, 700, 800) in `res/font/raleway_family.xml`
- `FlowtimerTypography` mit hero (80sp, ExtraBold) bis smallLabel
- `MainActivity` setzt Theme und Hintergrund auf `#0D0D0D`
- **Verification:** App startet mit schwarzem Hintergrund, Raleway-Text sichtbar

### Step 3: TimerViewModel mit minimalem State
- `TimerUiState` data class (phase, remainingSeconds, selectedPreset, currentSet, overtimeSeconds)
- `TimerPhase` enum (Idle, Running, Paused, Overtime)
- `TimerViewModel` mit `start()`, `pause()`, `reset()` und Coroutine-based `delay(1000L)` Countdown
- `StateFlow<TimerUiState>` exponiert
- **Verification:** ViewModel erzeugt State aenderungen (keine UI noch)

### Step 4: TimerScreen mit Start/Pause + Countdown-Anzeige
- `TimerScreen` Composable collectet `uiState` vom ViewModel
- Riesige Hero-Zahl (`FlowtimerTypography.hero`) zeigt `remainingSeconds` formatiert
- Primary-Button (Lime, Pill-Shape) toggelt: "Start" wenn Idle/Paused, "Pause" wenn Running
- Reset-Button als Ghost-Button
- **Verification:** Tippe "Start" — Zahl zaehlt jede Sekunde herunter. "Pause" haelt an, "Reset" geht zurueck.

### Step 5: Countdown Ring (Canvas)
- `CountdownRing` Composable mit `drawArc` auf `Canvas`
- Background-Track (dezenter Kreis, `Color(0x1AFFFFFF)`)
- Foreground-Bogen (SignatureLime, `StrokeCap.Round`)
- `progress = remainingSeconds.toFloat() / selectedPreset.toFloat()`
- Spring-Animation via `animateFloatAsState(DampingRatioNoBouncy, StiffnessMediumLow)`
- **Verification:** Ring schrumpft smooth von voll auf leer waehrend Countdown

## Not in Skeleton (deferred to Plan 01-01 / 01-02)

- Preset-Auswahl (60/90/120 + free value)
- Skip / Next Set Buttons
- Set-Zaehler-Anzeige ("Set 3 · 90 s")
- Overtime Count-Up nach 0
- DataStore-Persistenz
- Freier Preset-Wert (Slider/Input)

## Estimated Effort

~3-4 hours for Steps 1-5 (covers Skeleton through Plan 01-01 delivery)
