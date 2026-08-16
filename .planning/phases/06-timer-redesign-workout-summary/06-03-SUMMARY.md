---
phase: 06-timer-redesign-workout-summary
plan: 03
subsystem: service
tags: [notification, foreground-detection, change-request]
requires:
  - phase: 06-02
    provides: Nav-Struktur
provides:
  - Notification nur im Hintergrund: TimerService startet erst bei ON_STOP mit laufendem Timer, ON_START entfernt ihn
  - RestFeedback im App-Scope (Alarm feuert auch ohne Service)
affects: [phase-9-polish]
key-decisions:
  - "FGS-Start aus ON_STOP heraus funktioniert auf API 35 (Prozess noch 'recently visible') — trotzdem try/catch-Guard gegen OEM-BG-FGS-Blocks; Fallback = Timer läuft weiter, nur Hintergrund-Notification fehlt"
  - "Vordergrund-Tick läuft rein Engine-seitig (kein Service, kein WakeLock nötig — Screen ist an); Hintergrund-Genauigkeit übernimmt der Service + WakeLock wie zuvor"
  - "RestFeedback aus dem Service-Collector in den App-Scope-Collector verlagert: verhindert Doppel-Play wenn Service UND App-Collector aktiv wären"
requirements-completed: [DESIGN-02 (Notification-Anteil)]
duration: 45min
completed: 2026-08-16
---

# 06-03 Summary

**UAT-Change-Request 1 komplett live bewiesen** (emulator-5554, API 35):

1. Vordergrund: Session + Countdown laufen (00:57) — `dumpsys notification` = 0 Flowtimer-Records ✓
2. HOME → Notification erscheint: `FOREGROUND_SERVICE|NO_CLEAR`, `color=0xffdffe24`, `actions=3`, Service 1× ServiceRecord ✓ (kein ForegroundServiceStartNotAllowedException)
3. Rückkehr → Notification = 0, Timer läuft nahtlos weiter (00:02 — Hintergrund-Zeit korrekt gezählt) ✓
4. Hintergrund-Overtime → `android.title=Set 1 · 60 s`, `android.text=+1:18` (wachsend) ✓
5. Crash-Buffer über alle Etappen: 0 ✓

Permission-Diff: nur lifecycle-process-Dependency ergänzt (keine neue uses-permission).
