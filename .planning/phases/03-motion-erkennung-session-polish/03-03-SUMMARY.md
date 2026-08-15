---
phase: 03-motion-erkennung-session-polish
plan: "03"
subsystem: motion
tags: [session-flow, service-shutdown, battery, lifecycle, compose-ui]

# Dependency graph
requires:
  - phase: 03-motion-erkennung-session-polish
    provides: "Plan 03-01: MotionDetector + Engine-Hooks; Plan 03-02: Auto-Start-Verdrahtung"
provides:
  - „Session starten"-Button aktiviert Motion-Erkennung (Sensoren registriert)
  - „Beenden"-Button stoppt Sensoren + Foreground Service komplett und setzt Set-Zähler/Overtime/Timer zurück
  - Kein Sensor-/Service-Leerlauf nach Session-Ende (kein Akkuverbrauch)
affects: [milestone-v1-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Eager Singleton-Verdrahtung im Application.onCreate für deterministische Listener-/Detector-Kopplung
    - Idempotente Session-Ende-Operation (null-safe Cancels + stopService-No-Op)

key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/res/values/strings.xml

key-decisions:
  - "Engine hält MotionDetector-Referenz via internal var, gesetzt in FlowtimerApp.lazy — Verdrahtung in onCreate eager initialisiert"
  - "endSession via context.stopService() (Plan-Vorgabe D-38); Wake-Lock-Release läuft über Service-onDestroy"

patterns-established:
  - "Session-Kontrolle oben im Screen (über Set-Zähler), Timer-Steuerung unten — klare visuelle Trennung"

requirements-completed: [APP-02]

# Metrics
duration: 10min
completed: 2026-08-15
---

# Phase 3 Plan 03: Session-Start/-Ende-Flow mit sauberem Sensor- und Service-Shutdown Summary

**„Session starten"/„Beenden"-Flow komplett: Engine finalisiert startSession/endSession mit MotionDetector-Steuerung und stopService, UI-Buttons über dem Set-Zähler, Clean-Shutdown statisch verifiziert (Sensoren deregistriert, Wake-Lock released)**

## Performance

- **Duration:** ca. 10 min
- **Started:** 2026-08-15T18:10:00+02:00
- **Completed:** 2026-08-15T18:20:00+02:00
- **Tasks:** 3 (2 mit Code-Änderung, 1 reiner Verifikations-Task)
- **Files modified:** 5

## Accomplishments
- startSession(): setzt sessionActive, registriert alle Sensoren via MotionDetector.start(); guarded gegen Doppel-Start
- endSession() (D-38): deregistriert Sensoren, stoppt den Foreground Service via stopService, setzt Set-Zähler auf 1, Overtime auf 0, Timer auf Idle mit Preset-Restwert — danach keinerlei Leerlauf-Akkuverbrauch
- UI: „Session starten" (PrimaryButton, Lime) wenn keine Session, „Beenden" (GhostButton) wenn aktiv — oben über dem Set-Zähler, klar vom Timer getrennt
- Clean-Shutdown verifiziert: stop() deregistriert Trigger- UND Accelerometer-Listener; Wake-Lock wird in Service-onDestroy released; doppeltes Start/Ende crasht nicht (APP-02)

## Task Commits

Each task was committed atomically:

1. **Task 1: Session-Start/-Ende in der Engine** - `ab5fc05` (feat)
2. **Task 2: Session-Buttons in der UI** - `e741fe5` (feat)
3. **Task 3: Clean-Shutdown-Verify** - kein Commit (Verifikations-Task: alle Kriterien durch bestehende Implementierung erfüllt; assembleDebug exit 0 verifiziert)

## Files Created/Modified
- `service/TimerEngine.kt` - finalisierte startSession()/endSession() mit Sensor-Steuerung, vollem Reset und stopService; internal motionDetector-Referenz
- `FlowtimerApp.kt` - eager Verdrahtung von listener + motionDetector in onCreate
- `ui/timer/TimerScreen.kt` - Session-Start/-Ende-Buttons über dem Set-Zähler
- `ui/timer/TimerViewModel.kt` - Delegation startSession/endSession
- `res/values/strings.xml` - session_start/session_end

## Decisions Made
- Eager Initialisierung der Detector-Verdrahtung in Application.onCreate — deterministische Kopplung unabhängig von UI-Zugriffsreihenfolge
- Keine zusätzlichen Guards in endSession beyond Idempotenz — null-safe Operationen machen explizite Guards überflüssig

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 3 vollständig: Kern-Loop (ablegen → trainieren → aufheben → Rest-Timer läuft) ist end-to-end implementiert
- Milestone v1-Kern komplett — bereit für /gsd-verify-work 3 und Meilenstein-Abschluss

---
*Phase: 03-motion-erkennung-session-polish*
*Completed: 2026-08-15*
