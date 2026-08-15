---
phase: 03-motion-erkennung-session-polish
plan: "02"
subsystem: motion
tags: [auto-start, motion-detection, overtime, listener-pattern, foreground-service]

# Dependency graph
requires:
  - phase: 03-motion-erkennung-session-polish
    provides: "Plan 03-01: MotionDetector, Engine-Hooks (onSetStarted/onSetFinished/startSession), sessionActive-Zustand"
provides:
  - Auto-Start des Rest-Timers beim Aufheben (Set-Zähler +1, Preset-Reset, Running) — der kerninnovative Zero-Tap-Loop
  - TimerEngine implementiert MotionDetector.Listener (onPutDown/onPickUp delegieren an onSetStarted/onSetFinished)
  - setInProgress wird bei jedem Running-Übergang geleert (manuelle + automatische Koexistenz, D-43)
  - Overtime-pro-Set-Verhalten auf allen Pfaden verifiziert (reset/skip/nextSet/Auto-Start)
affects: [03-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Engine implementiert Sensor-Listener-Interface (MotionDetector.Listener) statt Callback-Injection
    - Auto-Start komponiert bestehende Operationen (nextSet + start) statt duplizierter Zustandslogik

key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt

key-decisions:
  - "Auto-Start als Komposition nextSet() + start() — keine duplizierte Zähler-/Startlogik (D-42)"
  - "setInProgress = false in resume() — deckt manuellen Start und Auto-Start ab (D-43)"
  - "Listener-Verdrahtung im FlowtimerApp-Singleton statt in der Activity — überlebt Konfigurationswechsel"

patterns-established:
  - "Sensor-Events laufen ausschließlich über MotionDetector.Listener -> Engine-Hooks"

requirements-completed: [MOTION-02, TIMER-03]

# Metrics
duration: 12min
completed: 2026-08-15
---

# Phase 3 Plan 02: Automatischer Zustandsübergang Set→Rest + Overtime-Tracking Summary

**Pick-up startet den Rest-Timer automatisch: TimerEngine implementiert MotionDetector.Listener, onSetFinished komponiert nextSet()+start() — Zero-Tap-Loop funktional, Overtime pro Set auf allen Pfaden verifiziert**

## Performance

- **Duration:** ca. 12 min
- **Started:** 2026-08-15T17:55:00+02:00
- **Completed:** 2026-08-15T18:07:00+02:00
- **Tasks:** 3 (2 mit Code-Änderung, 1 reiner Verifikations-Task)
- **Files modified:** 2

## Accomplishments
- Aufheben nach dem Set startet den Rest-Timer automatisch: Set-Zähler +1, Timer auf selectedPreset zurückgesetzt, Phase Running, Foreground Service + Notification laufen über den bestehenden start()-Pfad mit hoch (MOTION-02, D-42)
- TimerEngine implementiert MotionDetector.Listener (onPutDown → onSetStarted, onPickUp → onSetFinished); Verdrahtung im FlowtimerApp-Singleton
- Manuelle Buttons koexistieren mit dem Auto-Modus: keine enabled-Sperren, manueller pause()/reset()/skip() überschreibt den Auto-Zustand ohne die Erkennung zu stoppen; „Set läuft" verschwindet bei jedem Running-Übergang (D-43)
- Overtime-pro-Set verifiziert: overtimeSeconds = 0 in reset(), skip() (via reset), nextSet() und dem Auto-Start-Pfad; UI wechselt nach Auto-Start zurück auf Countdown; „+M:SS"-Anzeige (UI Lime + Notification setColorized) unverändert (TIMER-03, D-45)

## Task Commits

Each task was committed atomically:

1. **Task 1: Auto-Start beim Aufheben verdrahten** - `c3083e3` (feat)
2. **Task 2: Manuelle Bedienbarkeit im Auto-Modus sicherstellen** - `56308fd` (feat)
3. **Task 3: Overtime-pro-Set verifizieren** - kein Commit (Verifikations-Task: alle Kriterien bereits durch 03-01/Phase-2-Implementierung erfüllt, keine Code-Änderung nötig; assembleDebug exit 0 verifiziert)

## Files Created/Modified
- `service/TimerEngine.kt` - implementiert MotionDetector.Listener; onSetFinished() mit Auto-Start (nextSet + start bei sessionActive); resume() leert setInProgress
- `FlowtimerApp.kt` - motionDetector-Singleton verdrahtet listener = timerEngine

## Decisions Made
- Auto-Start als Komposition bestehender Operationen (nextSet() + start()) statt neuer Zustandsmaschine — verhindert doppelten Zählerstand und hält den Foreground-Service-Pfad identisch zu manuellem Start
- Listener-Verdrahtung im Application-Singleton — Events gehen nicht durch Activity-Recreation verloren

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Zero-Tap-Loop technisch vollständig: Aufheben → Zähler +1 → Rest-Timer läuft
- Es fehlt die nutzerseitige Aktivierung: „Session starten"/„Beenden" + motionDetector.start()/stop() + Reset-Logik liefert Plan 03-03 (APP-02)

---
*Phase: 03-motion-erkennung-session-polish*
*Completed: 2026-08-15*
