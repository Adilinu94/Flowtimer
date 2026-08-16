---
phase: 05-daten-schicht-session-recording
plan: 02
subsystem: recording
tags: [session-events, write-ahead, emit-only, single-writer, trigger-attribution]

# Dependency graph
requires:
  - phase: 05-01
    provides: FlowtimerDatabase v1 + SessionDao (insert/upsert/finalize) + DebugDump
provides:
  - Write-Ahead-Recording-Pipeline: TimerEngine → SessionEvents (SharedFlow) → SessionRecorder (Single-Writer) → Room
  - Trigger-Attribution am Engine-Verzweigungspunkt (SENSOR im onSetFinished-Pfad, MANUAL im nextSet-Pfad)
  - Per-Set-Felder Ziel-Rest/Ist-Rest/Overtime/Trigger inkl. Overtime-Ableitung max(0, restActual − restTarget)
affects: [phase-5-recovery, phase-6-summary, phase-7-history]

# Tech tracking
tech-stack:
  added: []
  patterns: [Channel-Fed Single-Consumer Recorder (UNLIMITED-Channel statt paralleler Launches — keine State-Races), MutableSharedFlow(replay=0, extraBufferCapacity=16, DROP_OLDEST) als fire-and-forget-Emit]

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt
    - app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt
  modified:
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt (strikt emit-only)
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt (lazys database/sessionRecorder + einziger Collector)

key-decisions:
  - "Overtime wird NICHT aus state.overtimeSeconds gelesen: Der v1.0-Tick-Exit (phase != Running || targetEndElapsed == null) friert den Wert beim Overtime-Übergang bei ~0 ein (live verifiziert: Anzeige +0:00 trotz 5+ s Overtime). Recording leitet stattdessen ab: overtimeSeconds = max(0, restActualSeconds − restTargetSeconds). Engine-Anzeigeverhalten unangetastet (präexistent, UAT-genehmigt; Phase-6-Thema)."
  - "SessionRecorder mit Channel<SessionEvent>(UNLIMITED) + genau einem Consumer im eigenen IO-Scope — Ereignisfolge bleibt serialisiert, kein paralleler DAO-Zugriff, currentSessionId ohne Synchronisation sicher"
  - "restActual-Konvention (Research „Rest-Flow-Zeitpunkte"): SetCompleted(N) trägt den Rest, der Set N VORAUSSGEHT — Sensor-Pfad = put-down(N) − rest-start, Manual-Pfad = now − rest-start; erstes Set bekommt Nullen. setStartedAt fällt bei manualer Completion ohne put-down auf lastRestStartedAt zurück."
  - "skip()-Konvention: erzeugt KEIN eigenes Event (keine Set-Felder); ein Skip während des Rests erscheint allenfalls als MANUAL-SetCompleted beim folgenden nextSet (Research Open Question 2: MANUAL genügt)"
  - "isDebugBuild-Flag in SessionRecorder (FLAG_DEBUGGABLE am Aufrufer) — DebugDump-Gate beim Recorder statt im FlowtimerApp-Call-Site-Streuen"

patterns-established:
  - "Emit-only-Engine-Hooks: Tracker (lastSetStartedAt/lastRestStartedAt/lastRestTarget/suppressNextSetEmit) + trySend an Verzweigungspunkten; suppressNextSetEmit verhindert Doppel-Fire, weil onSetFinished intern nextSet() ruft"

requirements-completed: [REC-01 (vollständige Aufzeichnung), REC-02 (per-Set-Felder + Trigger)]

# Metrics
duration: 45min
completed: 2026-08-16
---

# Phase 5 / Plan 05-02: Session-Events & Write-Ahead-Recorder Summary

**Write-Ahead-Pipeline (INSERT bei Start → UPSERT je Set → FINALIZE vor Reset) live auf dem Emulator bewiesen; Engine-Diff strikt emit-only; Overtime-Freeze-Bug des v1.0-Displays entlarvt und in der Aufzeichnung korrekt abgeleitet**

## Task 1: SessionEvent + SessionRecorder

- `SessionEvent` (sealed): SessionStarted(startedAt, presetSeconds) / SetCompleted(setIndex, startedAt, restTarget/Actual/Overtime, trigger) / SessionEnded(endedAt); `TriggerSource { SENSOR, MANUAL }`
- `SessionRecorder(dao, isDebugBuild)`: UNLIMITED-Channel + einzelner Consumer im SupervisorJob/IO-Scope; handle() komplett von try/catch umschlossen — Recording kann den Kern-Loop nie crashen (Log.w-Disziplin)
- SessionStarted → insertSession(ACTIVE); SetCompleted → upsertSet; SessionEnded → finalizeSession(COMPLETED) + debug-only DebugDump
- Alle Timestamps `System.currentTimeMillis()` (epoch ms); elapsedRealtime bleibt Engine-intern (P-5-8 vermieden)

## Task 2: Emit-only Engine-Hooks

- `_sessionEvents: MutableSharedFlow<SessionEvent>` (replay=0, extraBufferCapacity=16, DROP_OLDEST) + readonly `sessionEvents`
- Emit-Punkte: startSession nach sessionActive-Guard (SessionStarted) · onSetFinished Sensor-Pfad vor nextSet() mit suppress-Flag (SetCompleted/SENSOR) · nextSet manuell (SetCompleted/MANUAL) · endSession als ERSTE Anweisung vor motionDetector?.stop() und State-Reset (SessionEnded, P-5-3)
- **Diff-Gate zweimal ausgeführt: `git diff -U0 -- TimerEngine.kt | grep -c "^-[^-]"` = 0 entfernte Code-Zeilen** — strikt emit-only, Zero-Tap-Loop unverändert

## Task 3: Wiring + Live-Verifikation (emulator-5554, Accelerometer-Fallback)

Einziger Collector: `FlowtimerApp.onCreate` → `appScope.launch { timerEngine.sessionEvents.collect { sessionRecorder.onEvent(it) } }` (grep: `sessionEvents` außerhalb des Engine nur in FlowtimerApp.kt).

**Live-Dump (Tag `SessionDb`), 3 Sessions:**

```
session id=2 status=COMPLETED preset=60s          ← Overtime-Fix-Build
  set #1 target=0s   actual=0s   overtime=0s  trigger=SENSOR
  set #2 target=60s  actual=70s  overtime=10s trigger=SENSOR   ← Overtime > 0 ✓
  set #3 target=60s  actual=20s  overtime=0s  trigger=MANUAL
session id=1 status=COMPLETED preset=60s          ← Vor-Fix-Build (Beweis des alten Fehlers)
  set #2 target=60s  actual=80s  overtime=0s  trigger=SENSOR   ← Bug: 80 s Rest, 0 s Overtime
session id=3 status=COMPLETED preset=60s          ← Rotations-Vorprobe
  set #1 target=0s   actual=0s   overtime=0s  trigger=SENSOR
```

- Sensor-Simulation: put-down `emu sensor set acceleration 0:0:9.81` (~12 s), pickup `0:0:0`; MANUAL via „Nächster Satz"-Tap
- **Rotation während des Rests** (2× `emu rotate`): genau 1 neue Session, keine Doppel-Sets/Doppel-Session
- **Bonus-Beweis Persistenz:** Emulator-Reboot mitten im Betrieb (Prozess-Tod, Logcat verloren) — beide Sessions überlebten in Room; Finalize von Session #2 war vor dem Reboot write-ahead persistiert

## Verifikation

| Kriterium | Ergebnis |
|---|---|
| `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL |
| Emit-only-Diff-Gate | 0 entfernte Zeilen in TimerEngine.kt (2× geprüft) |
| Collector-Einzigkeit | grep: `sessionEvents` nur in TimerEngine.kt + FlowtimerApp.kt:51 |
| Live-Dump | 3 Sessions COMPLETED; Trigger SENSOR/SENSOR/MANUAL; Overtime 10 s belegt |
| Rotation | genau 1 Session id=3, 1 Set — keine Duplikate |
| Robustheit | DB überlebte Emulator-Reboot + force-stop/relaunch |

## Deviations from Plan

1. **Overtime-Quelle**: Plan sagte `overtime (state.overtimeSeconds)` — live widerlegt (Wert friert beim Overtime-Übergang ein, Tick-Exit der v1.0). Ersatz: Ableitung `max(0, restActual − restTarget)` in emitSetCompleted. Engine-Display bewusst nicht geändert (emit-only-Disziplin; Anzeige-Freeze ist Phase-6-Stoff).
2. **SessionRecorder-Signatur**: `isDebugBuild`-Parameter ergänzt (DebugDump-Gate im Recorder statt an jeder Call-Site).

## Issues Encountered

- **Overtime-Freeze (v1.0, präexistent):** `state.overtimeSeconds` wächst nach dem Overtime-Phasenübergang nicht weiter, weil der Tick-Loop bei `phase != Running` exitet — Anzeige zeigt dauerhaft „+0:00". Für Phase 6 notiert (UAT-relevant), Aufzeichnung davon unabhängig korrekt.

## Next Phase Readiness

- 05-03 setzt `recoverOpenSessions()` auf openSessions/lastCompletedAt auf und verdrahtet es produktiv in FlowtimerApp.onCreate (vor dem Debug-Dump) — DB-Ebene und Recorder sind bereit; Reboot-Test ist real eingetreten und kann gezielt reproduziert werden

---
*Phase: 05-daten-schicht-session-recording · Plan 05-02 · Completed: 2026-08-16*
