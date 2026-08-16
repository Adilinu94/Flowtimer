---
phase: 07-dashboard-verlauf
plan: 02
subsystem: dashboard
tags: [weekly-ring, stats, streaks]
requires:
  - phase: 07-01
    provides: HistoryScreen-Gerüst
provides:
  - Wochenziel-Ring (ISO-Woche ab Montag, lokal) mit Inline-Goal-Picker 1–7 (Default 3, DataStore)
  - Stat-Cards: Sessions gesamt, Ø-Rest, Overtime-Bilanz, Streak aktuell/beste (≥ 2 Sätze, lokale Kalendertage, keine Grace Days)
  - Empty-State-Hinweis bei leerer Historie
affects: []
key-decisions:
  - "Stats rein client-seitig aus der Session-Liste abgeleitet (Gym-Historien sind klein) — Stats.from() als pure Funktion"
  - "Current-Streak-Regel: Run muss HEUTE einschließen (wörtliche Auslegung „keine Grace Days"); Best-Streak = längste konsekutive Run"
  - "Ring-Progress auf 1f geklemmt — bei 15/3 bleibt der Ring voll, Zahl zeigt die Wahrheit"
requirements-completed: [DASH-01, DASH-02, DASH-03]
duration: 40min
completed: 2026-08-16
---

# 07-02 Summary

**Dashboard live bewiesen**: Ring „15/3" + Wochenziel-Label; Tap → Pills 1–7; Ziel 5 gewählt → „15/5" (persistiert via DataStore). Stat-Cards: Sessions 15→14 nach Delete, Ø-Rest 58 s, Overtime 72 s, Streak 1/1 (heutige gültige Session mit 3 Sätzen). Empty-State-String vorhanden (bei 0 Sessions rendered).
