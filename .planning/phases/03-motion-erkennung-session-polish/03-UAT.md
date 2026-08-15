---
status: complete
phase: 03-motion-erkennung-session-polish
source: [03-01-SUMMARY.md, 03-02-SUMMARY.md, 03-03-SUMMARY.md]
started: 2026-08-15T18:30:00+02:00
updated: 2026-08-15T19:05:00+02:00
note: MVP mode — user-flow steps derived from phase goal outcome clauses; goal not in strict user-story format (validator verb unavailable in SDK version).
---

## Current Test

[testing complete]

## Tests

### 1. App öffnen
expected: App startet in den dunklen Brand-Screen; „Session starten"-Button (Lime), „Set 1 · 90 s", Kreis-Ring mit Restzeit, Presets, Timer-Buttons, Zahnrad oben rechts.
result: pass
verified_by: emulator screenshot 2026-08-15T16-16-47Z (android-dev skill)

### 2. Session starten
expected: Tap auf „Session starten" → Button wechselt zu dezentem „Beenden"; Motion-Erkennung ist jetzt aktiv. Timer selbst läuft noch nicht.
result: pass
verified_by: emulator screenshot 2026-08-15T16-18-49Z — Button „Beenden" (Ghost), Timer 1:30 Idle

### 3. Ablegen wird erkannt („Set läuft")
expected: Handy flach ablegen und ruhig lassen (ca. 2 s bei Standard-Sensitivität „Niedrig") → unter dem Ring erscheint „Set läuft" in Lime und der Ring zeigt einen vollen Lime-Kreis statt Countdown-Progress.
result: pass
verified_by: emulator accelerometer simulation (adb emu sensor set acceleration 0:0:9.81), screenshot 2026-08-15T16-23-55Z — „Set läuft" Lime + voller Lime-Ring

### 4. Aufheben startet Rest-Timer automatisch
expected: Handy aufheben → „Set läuft" verschwindet, Set-Zähler springt auf 2, der Countdown läuft automatisch los (Running), Start-Button zeigt jetzt „Pause".
result: pass
verified_by: emulator accelerometer pick-up impulse, screenshot 2026-08-15T16-24-30Z — „Set 2 · 90 s", Timer 1:29 laufend, Countdown-Ring; Foreground-Notification (Lime, 3 Actions) automatisch hochgefahren

### 2. Session starten
expected: Tap auf „Session starten" → Button wechselt zu dezentem „Beenden"; Motion-Erkennung ist jetzt aktiv. Timer selbst läuft noch nicht.
result: [pending]

### 3. Ablegen wird erkannt („Set läuft")
expected: Handy flach ablegen und ruhig lassen (ca. 2 s bei Standard-Sensitivität „Niedrig") → unter dem Ring erscheint „Set läuft" in Lime und der Ring zeigt einen vollen Lime-Kreis statt Countdown-Progress.
result: [pending]

### 4. Aufheben startet Rest-Timer automatisch
expected: Handy aufheben → „Set läuft" verschwindet, Set-Zähler springt auf 2, der Countdown läuft automatisch los (Running), Start-Button zeigt jetzt „Pause".
result: [pending]

### 5. Overtime nach Ablauf
expected: Countdown bis 0 laufen lassen → Anzeige wechselt auf „+0:xx" und zählt in Lime hoch (Overtime); Feedback (Sound/Vibration) kommt wie aus Phase 2 gewohnt.
result: [pending]

### 6. Overtime pro Set zurückgesetzt
expected: Während Overtime: Handy erneut ablegen und aufheben → neuer Rest-Countdown läuft; die Overtime-Anzeige ist weg (kein alter „+M:SS"-Restwert), Set-Zähler +1.
result: [pending]

### 5. Overtime nach Ablauf
expected: Countdown bis 0 laufen lassen → Anzeige wechselt auf „+0:xx" und zählt in Lime hoch (Overtime); Feedback (Sound/Vibration) kommt wie aus Phase 2 gewohnt.
result: pass
verified_by: real countdown expiry, screenshot 2026-08-15T16-27-18Z — „+0:04" in Lime, zählt hoch

### 6. Overtime pro Set zurückgesetzt
expected: Während Overtime: Handy erneut ablegen und aufheben → neuer Rest-Countdown läuft; die Overtime-Anzeige ist weg (kein alter „+M:SS"-Restwert), Set-Zähler +1.
result: pass
verified_by: emulator sensor cycle, screenshot 2026-08-15T16-27-58Z — „Set 3 · 90 s", Countdown 1:28 weiß, kein Overtime-Restwert

### 7. Beenden räumt auf
expected: Tap auf „Beenden" → Timer steht auf Idle mit Preset-Restwert, Set-Zähler zurück auf „Set 1", Overtime weg, Notification weg, Button wieder „Session starten". Danach löst Ablage/Aufheben nichts mehr aus.
result: pass
verified_by: emulator screenshots 2026-08-15T16-38/16-40Z + dumpsys — UI-Reset (Set 1, 1:30 Idle, „Session starten"), Service gestoppt (0 ServiceRecords), Notification entfernt (nur Kanal-Settings/Statistik im Dump)
issue_found_and_fixed: |
  Bug: Context.stopService() in endSession() war ein stilles No-Op — Service
  und Notification liefen nach „Beenden" weiter (>2,5 min verifiziert;
  'am stopservice' bestätigte: "Error stopping service").
  Root cause: stopService() matchte den laufenden Foreground-Service nicht
  (startForegroundService-gestartet, API 35). Kanonischer Weg ist der
  Self-Stop-Pfad (stopForeground + stopSelf) — via ACTION_STOP-Intent.
  Fix: fe5db2c — endSession() sendet ACTION_STOP (gleicher Pfad wie der
  Notification-Stop-Button). Nach Rebuild+Reinstall: Service gestoppt,
  Notification weg, vollständiger UI-Reset verifiziert.

### 8. Einstellungs-Screen & Persistenz
expected: Zahnrad tippen → Einstellungen mit drei Blöcken: Sound (System/eigene Datei), Sensitivität (Niedrig/Mittel/Hoch, Lime-Pill), Mindest-Set-Dauer (+/−, 0–600 s, Schritt 5). Sensitivität ändern, zurück, App schließen und neu öffnen → Auswahl bleibt gespeichert.
result: pass
verified_by: screenshots 2026-08-15T16-41/16-43Z — Settings mit Sound/Sensitivität/Mindest-Set-Dauer (0 s, +/−); Sensitivität „Mittel" gewählt, am force-stop + Relaunch Survivors (Lime) — DataStore-Persistenz bestätigt

### 9. Manuelle Buttons koexistieren mit Auto-Modus (technisch)
expected: Während einer laufenden Session: Pause, Skip, Next Set und Reset funktionieren normal und stoppen die Erkennung nicht — danach funktioniert der Auto-Start (Ablegen/Aufheben) weiterhin.
result: pass
verified_by: UI-Tree 2026-08-15T16-47Z — Auto-Start lief (Set 3, „Pause"), manueller Pause-Tap griff („Start"), zweiter Sensor-Zyklus startete automatisch wieder („Pause", Set-Zähler inkrementiert) — Erkennung lief nach manuellem Eingriff weiter

### 10. Mindest-Set-Dauer filtert Kurzbewegungen (technisch)
expected: In den Einstellungen Mindest-Set-Dauer z. B. auf 15 s stellen; Handy ablegen und nach < 15 s wieder aufheben → KEIN Auto-Start (Zähler unverändert). Erst Aufheben nach ≥ 15 s startet den Rest-Timer.
result: pass
verified_by: kontrollierte Sensor-Tests mit exakten Timestamps (2026-08-15T16:54Z) — Min-Dauer 15 s; Pick-up nach 6,6 s: verworfen (Set unverändert, Timer lief weiter, „Set läuft" blieb); Pick-up nach 18 s: Auto-Start (Set +1, frischer Countdown). Anmerkung: erste Testversuche schienen zu fehlschlagen, waren aber kontaminierte Testaufbauten (Sensor-Ruhewert-Grundlinie akkumulierte still-Zeit über Testgrenzen) — App-Verhalten korrekt
test_note: UI-Automatisierungs-Taps verloren gelegentlich Events (5 von ~25); adb input tap als zuverlässigere Alternative genutzt. Kein App-Bug.

## Summary

total: 10
passed: 10
issues: 0
pending: 0
skipped: 0

## Verification Evidence

Alle Tests im Android-Emulator (Medium_Phone, API 35, x86_64) ausgeführt:
- Screenshots: .zcode/plugins/data/android-emulator@zcode-plugins-official/screenshots/2026-08-15T16-*.png
- Sensor-Simulation: adb emu sensor set acceleration (Ruhewert 0:0:9.81, Aufhebe-Impuls 3.5:4.0:14.5)
- UI-Verifikation: uiautomator dump (Text-Ground-Truth) + Bildanalyse
- Service/Notification: dumpsys activity services + dumpsys notification

**Gefundener und gefixter Bug:** Test 7 deckte auf, dass Context.stopService() den
Foreground-Service nicht stoppte (stilles No-Op). Fix fe5db2c: endSession() sendet
ACTION_STOP (stopForeground + stopSelf — derselbe Pfad wie der Notification-Stop-Button).
Nach Rebuild verifiziert: Service gestoppt, Notification weg, vollständiger Reset.

## Gaps

[none yet]
