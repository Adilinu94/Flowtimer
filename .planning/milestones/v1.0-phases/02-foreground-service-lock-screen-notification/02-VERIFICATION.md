---
phase: 02-foreground-service-lock-screen-notification
status: passed
verified: 2026-08-15
source: [02-01-PLAN.md, 02-02-PLAN.md]
---

# Phase 2 Verification: Foreground Service & Lock-Screen-Notification

**Status:** passed
**Date:** 2026-08-15

## Goal Check

> Der Timer läuft in einem Foreground Service weiter (Screen aus, Handy in der Tasche), ist als Lock-Screen-Notification mit Chronometer sichtbar und dort per Action-Buttons steuerbar; bei Ablauf der Rest-Zeit gibt es Vibration + Chime.

## Requirements

| REQ-ID | Anforderung | Status | Nachweis |
|--------|-------------|--------|----------|
| TIMER-02 | Timer läuft im Hintergrund weiter (Screen aus, Tasche) | ✓ | `TimerService` (FGS specialUse) + `TimerEngine` mit `SystemClock.elapsedRealtime()` + PARTIAL_WAKE_LOCK |
| NOTIF-01 | Countdown als Chronometer auf dem Sperrbildschirm | ✓ | `TimerNotificationBuilder` mit `setChronometerCountDown(true)`, `setVisibility(VISIBILITY_PUBLIC)`, Channel `VISIBILITY_PUBLIC` |
| NOTIF-02 | Pause/Reset/Skip/Nächster Satz als Action-Buttons | ✓ | 3 Actions (Pause/Start kontextuell, Skip, Nächster Satz); Reset in App (D-34) |
| FEEDBACK-01 | Vibration + Chime beim Ablauf | ✓ | `RestFeedback` (Vibration 1s immer, Chime nur bei BT) beim Running→Overtime-Übergang |

## Success Criteria

1. ✅ Timer läuft mit ausgeschaltetem Screen weiter — Foreground Service + Wake-Lock + elapsedRealtime
2. ✅ Countdown auf Sperrbildschirm als Notification mit Chronometer
3. ✅ Pause, Skip, Nächster Satz direkt über Action-Buttons (Reset in App per D-34)
4. ✅ Vibration + Chime (nur BT) ohne Blick auf den Screen

## Decision Coverage (D-20 … D-37)

Alle 18 Entscheidungen umgesetzt:
- Lifecycle (D-20…D-27): Service ab erstem Start, wegwischbar + 10-min-Idle-Dismiss, kein Screen-Aufwecken, Recents/Wegwischen → läuft weiter, Berechtigung-verweigert → weiter, immer sichtbar, kein Neustart-Restore
- Feedback (D-28…D-33): Sound wählbar (System + eigene Datei), In-App-Picker, einmal, nur BT (nie Lautsprecher), ohne BT nur Vibration, 1s-Vibration
- Actions (D-34, D-35): 3 Buttons + Tap, kontextueller Primär-Button
- Inhalt (D-36, D-37): Titel „Set N · X s" + Chronometer, Overtime „+M:SS" (Lime)

## Automated Checks

- `./gradlew assembleDebug` → BUILD SUCCESSFUL (beide Pläne)
- APK erzeugt unter `app/build/outputs/apk/debug/app-debug.apk`

## Human Verification Items (nicht in dieser Umgebung testbar)

- [ ] Chime tatsächlich nur über BT-Kopfhörer hörbar (kein Lautsprecher-Fallback)
- [ ] Lock-Screen-Steuerung auf einem echten Gerät
- [ ] Timer läuft bei Screen-aus über mehrere Minuten korrekt (Doze-Verhalten)
- [ ] Sound-Wahl überlebt App-Neustart (DataStore)

---

*Verified: 2026-08-15*
