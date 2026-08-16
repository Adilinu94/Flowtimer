---
phase: 07-dashboard-verlauf
plan: 01
subsystem: history
tags: [history, list, detail, delete]
requires:
  - phase: 06-01
    provides: SummaryScreen als Detail-Komponente
provides:
  - Historie-Tab: Session-Liste (Datum, Dauer, Sätze, Ø-Rest), Detail (Summary-Wiederverwendung), Löschen mit Bestätigung
  - DAO: sessionsWithSets() + deleteSession(id) (FK CASCADE)
affects: []
key-decisions:
  - "Delete ist Nutzeraktion auf finalisierten Zeilen per DAO — der SessionRecorder bleibt Single-Writer für Ereignisse"
requirements-completed: [HIST-01, HIST-02, HIST-03]
duration: 45min
completed: 2026-08-16
---

# 07-01 Summary

**Historie live bewiesen**: Liste mit Karten („Sun, 16. Aug · 16:57", „3 Sätze · 3:36 · Ø 80 s"), Tap → Detail (SummaryScreen: 3:36 / Ø 80 s / Overtime 62 s / Set-Log), Trash → Dialog „Session löschen?" → Löschen entfernt Zeile + Sets, Dashboard/Liste aktualisieren sofort (15→14 Sessions). Empty State bleibt für frische Installs.
