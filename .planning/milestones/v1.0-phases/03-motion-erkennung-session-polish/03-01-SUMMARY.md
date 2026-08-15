---
phase: 03-motion-erkennung-session-polish
plan: "01"
subsystem: motion
tags: [sensors, accelerometer, stationary-detect, pick-up-gesture, datastore, compose]

# Dependency graph
requires:
  - phase: 02-foreground-service-lock-screen-notification
    provides: TimerEngine-Struktur, DataStore-Persistenz (TimerPreferences), SoundPicker-Logik, Brand-Theme
provides:
  - MotionDetector mit Put-down/Pick-up-Erkennung (Trigger-Sensoren + Accelerometer-Fallback)
  - Sensitivitäts-Einstellung (niedrig/mittel/hoch) mit DataStore-Persistenz
  - Mindest-Set-Dauer-Einstellung (0-600 s) mit DataStore-Persistenz
  - SettingsScreen (Sound + Sensitivität + Mindest-Dauer) hinter Zahnrad-Icon
  - setInProgress/sessionActive-Zustände in TimerState + Engine-Hooks
affects: [03-02, 03-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Trigger-Sensor-Re-Registrierung (One-Shot) nach jedem Fire
    - API-Level-gestaffelte Sensorstrategie (STATIONARY_DETECT API 34+, PICK_UP_GESTURE API 30+, Accelerometer-Fallback)
    - Hidden-API-Konstante via roher Sensor-Type-ID umgangen

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/service/MotionDetector.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SensitivitySelector.kt
  modified:
    - app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt
    - app/src/main/java/com/flowtimer/app/service/TimerState.kt
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/res/values/strings.xml

key-decisions:
  - "Sensitivitäts-Default konservativ (niedrig) gegen false positives im Gym (D-44)"
  - "Set-läuft als paralleler Zustand (setInProgress) statt neuer TimerPhase-Wert (D-41)"
  - "TYPE_PICK_UP_GESTURE ist im öffentlichen SDK nicht konstant — rohe Sensor-Type-ID 25 verwenden"

patterns-established:
  - "Sensor-Zugriff defensiv: getDefaultSensor() == null -> Fallback, nie crashen"
  - "Einstellungs-Werte beim Schreiben coercen (saveSensitivity 0..2, saveMinSetDurationSec 0..600)"

requirements-completed: [MOTION-01, MOTION-03]

# Metrics
duration: 30min
completed: 2026-08-15
---

# Phase 3 Plan 01: Sensor-Pipeline mit Zuverlässigkeits-Tuning + Einstellungs-Screen Summary

**MotionDetector mit One-Shot-Trigger-Sensoren (STATIONARY_DETECT/PICK_UP_GESTURE) und Accelerometer-Fallback, Sensitivitäts- und Mindest-Set-Dauer-Einstellungen im neuen SettingsScreen hinter dem Zahnrad**

## Performance

- **Duration:** ca. 30 min
- **Started:** 2026-08-15T17:22:41+02:00
- **Completed:** 2026-08-15T17:52:00+02:00
- **Tasks:** 6
- **Files modified:** 10

## Accomplishments
- Sensor-Pipeline erkennt Ablegen (Set beginnt) und Aufheben (Set endet) API-Level-gestaffelt: TYPE_STATIONARY_DETECT (API 34+), TYPE_PICK_UP_GESTURE (API 30+), Accelerometer-Magnitude-Fallback (API 26+)
- Sensitivität dreistufig (niedrig/mittel/hoch, Default konservativ) und Mindest-Set-Dauer (0-600 s, Schritt 5, Default 0) in DataStore persistiert
- Neuer SettingsScreen ersetzt den direkten SoundPicker hinter dem Zahnrad-Icon (D-39) — Sound, Sensitivität und Mindest-Dauer in einem scrollbaren Dark-Theme-Screen
- „Set läuft"-Zustand (D-41): Lime-Text unter dem Ring + voller Lime-Ring statt Countdown-Progress
- TimerState um setInProgress/sessionActive erweitert; TimerEngine exponiert Sensitivität/Min-Dauer als StateFlow + Session-Hooks (Grundlage für 03-02/03-03)

## Task Commits

Each task was committed atomically:

1. **Task 1: Persistenz für Sensitivität + Mindest-Set-Dauer** - `ec3e2e6` (feat)
2. **Task 2: TimerState erweitern (Set-läuft + Session)** - `50a35df` (feat)
3. **Task 3: MotionDetector (Trigger-Sensoren + Accelerometer-Fallback)** - `7710fd5` (feat) + Fix `910e4ab`
4. **Task 4: Engine-Hooks (setInProgress, Sensitivity, Min-Dauer)** - `309ab15` (feat)
5. **Task 5: Einstellungs-Screen (Sensitivität + Mindest-Dauer + Sound)** - `5be30d0` (feat)
6. **Task 6: Zahnrad-Verdrahtung + „Set läuft"-Zustand in der UI** - `06ae076` (feat)

## Files Created/Modified
- `service/MotionDetector.kt` - Put-down/Pick-up-Erkennung mit Trigger-Sensoren, Accelerometer-Fallback, 3 Sensitivitäts-Sets, Mindest-Set-Dauer-Logik
- `ui/components/SettingsScreen.kt` - Einstellungen: Sound (System/eigene Datei), Sensitivität, Mindest-Set-Dauer
- `ui/components/SensitivitySelector.kt` - 3 Pill-Buttons Niedrig/Mittel/Hoch, selektiert = Lime
- `data/TimerPreferences.kt` - Keys sensitivity + min_set_duration_sec mit coercing save-Funktionen
- `service/TimerState.kt` - setInProgress + sessionActive Felder
- `service/TimerEngine.kt` - sensitivity/minSetDurationSec StateFlows, select*-Funktionen, onSetStarted/onSetFinished, startSession/endSession
- `ui/timer/TimerScreen.kt` - Zahnrad öffnet SettingsScreen; „Set läuft"-Text + voller Lime-Ring
- `ui/timer/TimerViewModel.kt` - Delegation selectSensitivity/selectMinSetDuration
- `FlowtimerApp.kt` - motionDetector-Singleton (lazy)
- `res/values/strings.xml` - settings_*/sensitivity_*/set_in_progress Strings

## Decisions Made
- Sensitivitäts-Default niedrig (konservativ) — false positives im Gym-Umfeld sind teurer als verspätete Erkennung
- setInProgress als paralleles Boolean statt Erweiterung von TimerPhase — Set-läuft ist orthogonal zum Countdown-Zustand
- SoundPicker-Komponente aufgelöst und in SettingsScreen integriert (D-39)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] TYPE_PICK_UP_GESTURE nicht im öffentlichen SDK**
- **Found during:** Task 3 (MotionDetector)
- **Issue:** `Sensor.TYPE_PICK_UP_GESTURE` ist eine Hidden-API-Konstante — Compile-Fehler mit dem öffentlichen SDK
- **Fix:** Rohe Sensor-Type-ID (25) direkt als Int verwendet
- **Files modified:** service/MotionDetector.kt
- **Verification:** `./gradlew compileDebugKotlin` exit 0
- **Committed in:** `910e4ab`

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Notwendig für Kompilierbarkeit. Kein Scope-Creep.

## Issues Encountered
- Executor-Agent wurde nach Task 5 vom Session-Quota-Limit unterbrochen (keine Completion-Signale mehr ab 17:37); Tasks 1-5 waren committet, Task 6-Änderungen lagen uncommittet im Working Tree. Orchestrator hat Task 6 nach Stall-Schwelle (10 min) übernommen, Akzeptanzkriterien verifiziert (assembleDebug exit 0) und committet. Kein Arbeitsverlust.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Sensor-Pipeline steht; MotionDetector-Singleton in FlowtimerApp vorhanden
- Engine-Hooks onSetStarted/onSetFinished/startSession/endSession implementiert, aber noch nicht mit MotionDetector verdrahtet — das leistet Plan 03-02 (Auto-Start) und 03-03 (Session-Flow)

---
*Phase: 03-motion-erkennung-session-polish*
*Completed: 2026-08-15*
