---
phase: 01-app-grundger-st-manueller-timer
plan: 01-01
subsystem: ui
tags: [android, kotlin, jetpack-compose, material3, gradle, agp9, raleway, canvas]

requires: []
provides:
  - Installierbare Compose-App (Gradle-Scaffold, AGP 9.3, Kotlin 2.4)
  - Dark-Theme (Primary Black #0D0D0D) + Signature Lime #DFFF2F
  - Raleway-Typografie (400/600/700/800) als gebundene Fonts
  - CountdownRing (Canvas, Spring-Animation) + Hero-Timeranzeige
  - PrimaryButton / GhostButton Komponenten
  - TimerViewModel mit Start/Pause/Reset/Skip/Next-Set/Preset
affects: [01-02, ui]

tech-stack:
  added: [jetpack-compose, material3, activity-compose, lifecycle-viewmodel-compose, lifecycle-runtime-compose, datastore-preferences, agp-9.3.0, kotlin-2.4.0]
  patterns:
    - "Version Catalog (gradle/libs.versions.toml) für alle Dependencies"
    - "Built-in Kotlin (AGP 9): kein kotlin-android Plugin, nur org.jetbrains.kotlin.plugin.compose"
    - "Eigenes FlowtimerTheme-Objekt (Colors/Typography/Radius/Spacing) statt Material3-Theme-Override"
    - "Direkter Zugriff auf FlowtimerColors.X in Komponenten"

key-files:
  created:
    - gradle/libs.versions.toml
    - settings.gradle.kts
    - build.gradle.kts
    - app/build.gradle.kts
    - app/src/main/java/com/flowtimer/app/MainActivity.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt
    - app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt
    - app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt
    - app/src/main/java/com/flowtimer/app/ui/components/GhostButton.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerUiState.kt
    - app/src/main/res/font/raleway_*.ttf (4 Gewichte)
    - app/src/main/res/font/raleway_family.xml
  modified: []

key-decisions:
  - "Gradle 9.5.0 statt 8.12 (AGP 9.3.0 verlangt Gradle ≥ 9.5.0 laut Release Notes)"
  - "JDK 17 statt 21 (AGP 9.3 Default/Minimum ist JDK 17; nur JDK 17 vorhanden)"
  - "compileSdk 37 statt 36 (androidx.core:core-ktx 1.19.0 verlangt compileSdk 37)"
  - "Raleway als 4 statische Instanzen aus der Variable Font (Google Fonts liefert nur Variable Font)"

patterns-established:
  - "Canvas-basierter Progress-Ring mit spring() statt externer Circular-Progress-Library"

requirements-completed: [APP-01]

duration: 22min
completed: 2026-08-15
---

# Phase 1 Plan 01-01: App-Scaffold, Dark-Theme & Timer-Screen Summary

**Installierbare Compose-App (AGP 9.3, Kotlin 2.4, Compose BOM 2026.06) mit Primary-Black-Dark-Theme, Lime-Kreis-Progress-Ring, Raleway-Typografie und manuellem Start/Pause/Reset-Timer.**

## Performance

- **Duration:** 22 min
- **Tasks:** 7
- **Files created:** 24 (inkl. 4 Font-Dateien + Gradle-Scaffold)

## Accomplishments

- Gradle-Projekt mit Version Catalog, AGP 9.3.0 (Built-in Kotlin), Kotlin 2.4.0, Compose BOM 2026.06.01 — `./gradlew assembleDebug` liefert installierbare `app-debug.apk` (12.8 MB)
- Dark-Theme: Primary Black #0D0D0D Hintergrund, Signature Lime #DFFF2F als einzige Signalfarbe
- Raleway als 4 gebundene .ttf-Gewichte (400/600/700/800) mit font-family-XML
- Canvas-basierter CountdownRing mit Spring-Animation, Start bei 12 Uhr, runde Stroke-Caps
- TimerViewModel mit StateFlow + Coroutines (Start/Pause/Reset/Skip/Next-Set/selectPreset, Count-up nach 0)
- PrimaryButton (Lime/Pill/56dp) und GhostButton (Outline/Pill)

## Files Created/Modified

- `gradle/libs.versions.toml` — Version Catalog (AGP 9.3.0, Kotlin 2.4.0, Compose BOM, AndroidX)
- `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties` — Build-Scaffold
- `app/src/main/AndroidManifest.xml` — MainActivity, Portrait-Lock, Launcher
- `app/src/main/java/com/flowtimer/app/ui/theme/*.kt` — FlowtimerColors / FlowtimerTypography (Raleway) / FlowtimerTheme (Radius, Spacing, CompositionLocal)
- `app/src/main/java/com/flowtimer/app/ui/components/*.kt` — CountdownRing, PrimaryButton, GhostButton
- `app/src/main/java/com/flowtimer/app/ui/timer/*.kt` — TimerUiState, TimerViewModel, TimerScreen
- `app/src/main/java/com/flowtimer/app/MainActivity.kt` — ComponentActivity, setContent mit FlowtimerTheme
- `app/src/main/res/font/` — raleway_regular/semibold/bold/extrabold.ttf + raleway_family.xml
- `app/src/main/res/values/` — strings.xml, colors.xml, themes.xml; `mipmap-anydpi-v26/ic_launcher.xml` (Adaptive Icon)

## Decisions Made

- **Gradle 9.5.0** statt der im Research genannten 8.12 — die AGP-9.3.0-Release-Notes verlangen Gradle ≥ 9.5.0
- **Built-in Kotlin**: kein `org.jetbrains.kotlin.android`-Plugin (AGP 9.0+ kompiliert Kotlin nativ); nur `org.jetbrains.kotlin.plugin.compose` wird angewendet
- **jvmTarget 17** via `compileOptions` (Built-in Kotlin kennt kein `kotlinOptions`-DSL; JDK 17 ist vorhanden und AGP-9.3-Default)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] Gradle 8.12 → 9.5.0**
- **Found during:** Task 1 (Gradle-Scaffold)
- **Issue:** Research nannte „Gradle 8.12+ kompatibel mit AGP 9.3", die AGP-9.3.0-Release-Notes verlangen aber Gradle ≥ 9.5.0
- **Fix:** `gradle-wrapper.properties` auf gradle-9.5.0-bin.zip gesetzt
- **Verification:** `./gradlew assembleDebug` läuft mit Gradle 9.5.0 durch

**2. [Rule 2 - Missing Critical] JDK 21 → 17 / kotlinOptions → compileOptions**
- **Found during:** Task 1 (Gradle-Scaffold)
- **Issue:** Plan verlangte JDK 21 + `kotlinOptions { jvmTarget = "21" }`; nur JDK 17 vorhanden; AGP-9.3-Default ist JDK 17; Built-in Kotlin kennt kein `kotlinOptions`-DSL
- **Fix:** `compileOptions` auf Java 17 gesetzt, `kotlinOptions` weggelassen
- **Verification:** Build erfolgreich unter JDK 17

**3. [Rule 3 - Blocking] compileSdk 36 → 37**
- **Found during:** Build nach Task 1
- **Issue:** `androidx.core:core-ktx:1.19.0` („latest stable" laut Plan) verlangt compileSdk ≥ 37; `checkDebugAarMetadata` schlug fehl
- **Fix:** `compileSdk = 37` (android-37.0 Platform ist installiert, AGP 9.3 unterstützt API 37)
- **Verification:** `./gradlew assembleDebug` BUILD SUCCESSFUL

**4. [Rule 2 - Missing Critical] Raleway als 4 statische Instanzen**
- **Found during:** Task 2 (Raleway Fonts)
- **Issue:** Google Fonts liefert Raleway nur noch als Variable Font (`Raleway[wght].ttf`), keine statischen Gewichte
- **Fix:** Variable Font heruntergeladen, mit fonttools `varLib.instancer` 4 statische Instanzen (400/600/700/800) erzeugt
- **Verification:** 4 .ttf-Dateien in `res/font/`, Build ohne Ressourcenfehler

**5. [Rule 2 - Missing Critical] skip()/nextSet() im ViewModel ergänzt**
- **Found during:** Task 4 (TimerViewModel)
- **Issue:** 01-01-Task-4-Spezifikation listete skip()/nextSet() nicht, aber Research-Referenz und 01-02-Task-2 erwarten sie
- **Fix:** skip()/nextSet() implementiert (skip = cancel + reset; nextSet = Set-Zähler + reset)
- **Verification:** Kompiliert; von 01-02 verwendet

**6. [Rule 2 - Missing Critical] Manifest-Ressourcen ergänzt (Theme, Icon)**
- **Found during:** Task 1 (Gradle-Scaffold)
- **Issue:** Plan listete kein XML-Theme und keinen konkreten Launcher-Icon-Pfad; ohne Theme zeigt die App die System-ActionBar, ohne Icon bricht der Build ab
- **Fix:** `themes.xml` (Theme.Material.NoActionBar, schwarzer Hintergrund), `colors.xml`, adaptives Launcher-Icon (Vektor + Farbe)
- **Verification:** Build erfolgreich, Manifest referenziert `@style/Theme.Flowtimer` und `@mipmap/ic_launcher`

---

**Total deviations:** 6 auto-fixed (5 missing critical, 1 blocking)
**Impact on plan:** Alle Auto-Fixes notwendig für einen erfolgreichen Build unter der realen Toolchain. Kein Scope Creep.

## Issues Encountered

- Erster Build schlug bei `checkDebugAarMetadata` fehl (core-ktx 1.19.0 braucht compileSdk 37) — durch compileSdk-Bump behoben
- Google Fonts liefert Raleway nur als Variable Font — per fonttools in statische Gewichte zerlegt

## User Setup Required

None - keine externen Dienste konfiguriert.

## Next Phase Readiness

- Timer-Screen mit Start/Pause/Reset läuft; ViewModel kapselt den Countdown-State für Phase 2 (Foreground Service)
- 01-02 (Presets, Skip/Next-Set-UI, Overtime-Anzeige, DataStore) baut direkt auf den hier erzeugten Komponenten auf
- Hinweis: Laufzeit-Test auf Gerät/Emulator in dieser Umgebung nicht ausgeführt (kein Emulator); Build- und Statik-Prüfungen grün

---
*Phase: 01-app-grundger-st-manueller-timer*
*Completed: 2026-08-15*
