---
phase: 06-timer-redesign-workout-summary
plan: 01
subsystem: summary
tags: [workout-summary, read-path, sum]
requires:
  - phase: 05-03
    provides: finalisierte Session-Zeilen + Recorder
provides:
  - SummaryScreen (Dauer/Sätze/Ø-Rest/Overtime + per-Set-Log mit Trigger)
  - SessionWithSets-Read-Pfad (Room-3 @Relation, Plural-Parameter)
  - lastEndedSessionId-StateFlow am Recorder (read-only Hook)
affects: [phase-7-history-detail]
key-decisions:
  - "Recorder veröffentlicht lastEndedSessionId (StateFlow) statt die DB zu pollen — UI liest erst wenn FINALIZE gelandet ist (kein leerer Screen)"
  - "Room-3-@Relation verlangt parentColumns/entityColumns (Plural) — Singular-Parameter war Room-2-Syntax"
requirements-completed: [SUM-01, SUM-02]
duration: 35min
completed: 2026-08-16
---

# 06-01 Summary

**Workout-Summary nach „Beenden" live bewiesen** — Session-Zyklus auf dem Emulator: „Session abgeschlossen", Dauer 0:26, Sätze 1, Ø-Rest 0 s (erstes Set ohne vorangegangenen Rest), Set-Log „Set 1 · Ziel 0 s · Ist 0 s" + „Sensor", „Fertig" → Idle-Timer. 0 Crashes. Screenshot 17-15-42Z.
