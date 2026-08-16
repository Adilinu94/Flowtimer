---
phase: 09-release-polish
plan: 02
completed: 2026-08-16T19:55:00Z
requirements: [POL-01, POL-02, POL-03]
status: verified-live
verification: emulator-api35-final-build
---

# 09-02: End-QA auf dem finalen Build

Build: `assembleDebug` nach allen Phase-9-Änderungen (Commit-Stand inkl. SoundStore, allowBackup=false, Kit-Icon, Onboarding-Gate aus Phase 8).

## 1. Permission-Diff gegen v1.0 — LEER ✅

Exakt 6 Permissions (FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, POST_NOTIFICATIONS, VIBRATE, BLUETOOTH_CONNECT, WAKE_LOCK). Kein INTERNET (Offline-Versprechen hält). Keine neu hinzugekommenen Permissions seit v1.0.

## 2. Kompletter Zero-Tap-Loop inkl. Screen-Off (W-06-1) ✅

Frischer Datenstand (pm clear in Phase 8), Preset 60 s:

| Schritt | Live-Ergebnis |
|---|---|
| „Session starten" + Ablegen (accel 0:0:9.81) | ✅ „Set läuft" |
| Aufheben (3.5:4.0:14.5) | ✅ „Set 2 · 60 s", Countdown 00:55 läuft automatisch |
| Screen OFF (keyevent 26) während Rest | ✅ FGS-Notification aktiv (id=1, category=alarm, FOREGROUND_SERVICE, 3 Actions, Lime-Farbe) — Timer läuft per Wakelock weiter |
| Countdown läuft bei ausgeschaltetem Screen ab | ✅ nach Wake: „+00:33" — Overtime zählt live hoch, keine Zeit verloren |
| „Beenden" | ✅ Summary erscheint (Dauer 2:20, DB-Zeile session id=1 COMPLETED preset=60s) |

**W-06-1 (Screen-Off-Szenario) damit erledigt**: Der Timer übersteht den kompletten Ablauf inkl. Rest-Ende und Overtime-Übergang bei ausgeschaltetem Display ohne Verlust.

## 3. Crash-Freiheit ✅

Crash-Buffer über die gesamte End-QA (inkl. Onboarding-Durchläufen, Sound-Imports, Icon-Tests, Zero-Tap-Loop): **0 Einträge**.

## 4. Dienst-Hygiene ✅

Nach Session-Ende: keine Notification mehr, Service sauber gestoppt (ACTION_STOP-Pfad aus UAT 03-03 unverändert).

## Dokumentierte Limitationen (keine Blocker, alle bewusst)

1. **Rest-Recording-Konvention**: `SetCompleted(N)` trägt den Rest, der Set N *vorangeht* (Phase-5-Research-Entscheidung, dort verifiziert). Folge: Set 1 zeigt Ziel/Ist 0 s; der letzte Rest einer Session (Beenden während Rest/Overtime) wird nicht mehr aufgezeichnet — im End-QA sichtbar geworden (Set 1 · Ziel 0 s · Ist 0 s, Rest 60+33 s nicht in DB). Kein Regression des Final-Builds (Verhalten identisch seit Phase 5). Verbesserungspfad für v1.2: Flush des laufenden Rests bei SessionEnded + Re-Labeling „Rest nach Set N".
2. **Ghost-Sessions** (langsame Doppel-Tippen auf Start/Beenden erzeugt 0-Set-Rows) — seit Phase 6 bekannt, DB-Integrität unberührt.
3. **Themed-Icon-Rendering** — Emulator-Launcher wendet den Toggle nicht an; Monochrome-Layer im APK bewiesen (siehe 09-01-SUMMARY).
4. **Overtime-Tick-Akku** (W-05-1, 200 ms Poll in Overtime) — dokumentiert, Optimierungspfad 1000 ms.

## Offene Punkte für die menschliche UAT

- Offizielle UAT-Freigabe durch den Nutzer (seit 05-03-SUMMARY outstanding) — Agent-UATs sind Substitute, ersetzen die formale Abnahme nicht.
- Realgerät-Sensor-Test (physisches Ablegen/Aufheben) — seit v1.0 outstanding.
- Themed-Icon-Anzeige auf Realgerät prüfen.
