# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v1.0 — MVP

**Shipped:** 2026-08-15
**Phases:** 3 | **Plans:** 7 | **Tasks:** 37 | **Commits:** 40 (13 feat)
**Timeline:** ~5 Stunden an einem Tag (14:13 → 19:03)

### What Was Built
- Manueller Rest-Timer im Dark-Brand-Theme (Lime #DFFF2F / Black #0D0D0D, Raleway), Kreis-Progress-Ring mit Spring-Animation, Presets mit DataStore-Persistenz
- Foreground Service mit Lock-Screen-Notification (rückwärtszählender Chronometer, Action-Buttons), Vibration + Chime, eigener Sound-Import
- Motion-Erkennung (One-Shot-Trigger-Sensoren + Accelerometer-Fallback) mit Auto-Start beim Aufheben, Sensitivitäts- und Mindest-Set-Dauer-Einstellungen, sauberer Session-Shutdown
- Vollständiger Kern-Loop im Emulator-UAT verifiziert (10/10): ablegen → trainieren → aufheben → Rest-Timer läuft

### What Worked
- Vertikale MVP-Phasen (manuell → Hintergrund → Motion) lieferten nach jeder Phase einen nutzbaren Increment; jede Phase baute sauber auf der vorherigen auf
- Vollständiges Brand-System (BRAND-SYSTEM.md) vor UI-Umsetzung verhinderte Design-Drift über alle 3 Phasen
- UAT mit Sensor-Simulation (`adb emu sensor set acceleration`) machte die Motion-Logik ohne Realgerät testbar — inklusive Timing-Filter (Mindest-Set-Dauer) mit exakten Timestamps
- Emulator-UAT fand einen echten Produktions-Bug (stopService-No-Op), den statische Checks nicht finden

### What Was Inefficient
- Executor-Quota-Abbruch mid-Phase-3 erzwang Stall-Detection + Inline-Übernahme; Dokumentations-Regression in STATE.md musste manuell rekonstruiert werden
- UI-Automatisierungs-Taps verloren gelegentlich Events (~5 von ~25); Bildanalyse halluzinierte UI-Texte — UI-Tree-Dumps (uiautomator) sind das zuverlässige Ground-Truth
- Sensor-Testaufbauten waren anfangs kontaminiert (durchgehende Ruhewert-Grundlinie akkumulierte still-Zeit) — saubere Tests brauchten Bewegungs-Resets und exakte Timestamps

### Patterns Established
- API-gestaffelte Sensorstrategie: Trigger-Sensoren (34+/30+) mit Accelerometer-Fallback, defensive Null-Checks, Re-Arm nach One-Shot-Fire
- Foreground-Service-Stop ausschließlich über Self-Stop-Pfad (ACTION_STOP → stopForeground + stopSelf), nie über Context.stopService()
- Eager Singleton-Verdrahtung in Application.onCreate für Engine ↔ MotionDetector-Kopplung

### Key Lessons
1. `Context.stopService()` matcht per `startForegroundService()` gestartete Services nicht zuverlässig — Foreground-Services immer über ihren eigenen Self-Stop-Pfad beenden
2. UI-Tree-Dumps statt Bildanalyse für UI-Verifikation; adb input tap statt UI-Automator für kritische Taps
3. Sensordaten-Tests brauchen explizite Zustands-Resets (Bewegungsimpulse) und protokollierte Timestamps, sonst testet man kontaminierte Ablegezeiten
4. Async-Executor-Abbrüche früh via Git-Spot-Checks erkennen (Commits + SUMMARY-Existenz), nicht auf Completion-Signale warten

### Cost Observations
- Model mix: inherit (ein Modell, keine Differenzierung)
- Sessions: kompakt — kompletter Milestone in einer zusammenhängenden Arbeitssitzung
- Notable: Inline-Execution nach Quota-Abbruch war trotz Kontext-Verlusts effizienter als erneutes Spawnen
