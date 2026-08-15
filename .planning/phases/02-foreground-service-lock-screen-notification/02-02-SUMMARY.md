---
phase: 02-foreground-service-lock-screen-notification
plan: 02-02
subsystem: service
tags: [android, kotlin, notification-actions, bluetooth, vibration, ringtone, datastore]
requires: [02-01]
provides:
  - 3 kontextuelle Notification-Action-Buttons (Pause/Start, Skip, Nächster Satz)
  - RestFeedback: BT-gated Chime + lang anhaltende Vibration (1s)
  - Sound-Auswahl (System-Klingelton + eigene Datei) via In-App-Picker
  - Sound-URI-Persistenz über DataStore
affects: [ui]
tech-stack:
  added: []
  patterns:
    - "PendingIntent.getService auf TimerService mit Action-Strings (kein separater BroadcastReceiver)"
    - "AudioManager.getDevices(GET_DEVICES_OUTPUTS) + AudioDeviceInfo.isSink für BT-Erkennung"
    - "RestFeedback als zustandsloses object (Vibration immer, Ton nur bei BT)"
    - "PARTIAL_WAKE_LOCK im Service nur während TimerPhase.Running"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/service/RestFeedback.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SoundPicker.kt
    - app/src/main/res/drawable/ic_pause.xml
    - app/src/main/res/drawable/ic_play.xml
    - app/src/main/res/drawable/ic_skip.xml
    - app/src/main/res/drawable/ic_next.xml
    - app/src/main/res/drawable/ic_settings.xml
  modified:
    - app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt
    - app/src/main/java/com/flowtimer/app/service/TimerService.kt
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
    - app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/AndroidManifest.xml
key-decisions:
  - "Chime nur bei aktivem BT-Ausgabegerät (isSink) — nie über Lautsprecher"
  - "Default-Sound ist ein ToneGenerator-Beep (kein gebündeltes Audio-Asset); gewählte URIs per MediaPlayer"
  - "PARTIAL_WAKE_LOCK ergänzt (Plan hatte es als optional notiert) für pünktlichen Chime im Doze"
  - "Action-Icons als gefüllte Material-Pfade (fillColor) statt 2dp-Stroke — bei 24dp-Action-Icons besser lesbar"
patterns-established:
  - "Contextualer Primär-Action-Button je nach TimerPhase (Pause ↔ Start/Weiter)"
requirements-completed: [NOTIF-02, FEEDBACK-01]
duration: 20min
completed: 2026-08-15
---

# Phase 2 Plan 02-02: Notification-Action-Buttons + Haptik/Chime + Sound-Picker

**Die Notification ist jetzt vom Sperrbildschirm aus steuerbar (Pause/Start, Skip, Nächster Satz) und signalisiert das Rest-Ende mit Vibration + Chime (nur über Bluetooth-Kopfhörer). Der Sound ist per Zahnrad-Picker wählbar.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 6
- **Files created:** 7 (RestFeedback, SoundPicker, 5 Icons)

## Accomplishments

- 3 Action-Buttons: kontextueller Primär-Button (Pause bei Running, Start/Weiter sonst), Skip, Nächster Satz — Reset bleibt bewusst nur in der App (D-34)
- `RestFeedback`: Vibration (1 s) immer; Chime nur wenn ein BT-A2DP/SCO-Gerät als aktive Ausgabe (`isSink`) verbunden ist — nie über Lautsprecher (D-31/D-32)
- Trigger genau einmal beim Übergang Running → Overtime (D-30); kein Screen-Aufwecken (D-22)
- Sound-Picker (Zahnrad oben rechts): System-Klingelton via `RingtoneManager.ACTION_RINGTONE_PICKER`, eigene Datei via `GetContent` → Kopie nach `filesDir/sounds/`; Persistenz über DataStore `sound_uri` (D-28/D-29)
- PARTIAL_WAKE_LOCK im Service während `Running` für pünktliches Feedback im Doze

## Files Created/Modified

- `service/RestFeedback.kt` — Vibration + BT-gated Sound (`MediaPlayer`/`ToneGenerator`)
- `ui/components/SoundPicker.kt` — Dialog (System-Sound / Eigene Datei)
- `res/drawable/ic_{pause,play,skip,next,settings}.xml` — Action-/Zahnrad-Icons
- `service/TimerNotificationBuilder.kt` — 3 Actions + PendingIntents
- `service/TimerService.kt` — Action-Handling, Overtime-Trigger, Wake-Lock
- `service/TimerEngine.kt` + `data/TimerPreferences.kt` — Sound-URI-State + Persistenz
- `ui/timer/*` — `selectSound`, Zahnrad + Picker-Integration
- `AndroidManifest.xml` — `WAKE_LOCK`-Permission

## Decisions Made

- Chime-Default = `ToneGenerator`-Beep (kein gebündeltes Audio-Asset im MVP); gewählte Sounds per `MediaPlayer` mit `USAGE_ALARM`
- BT-Erkennung über `AudioDeviceInfo.isSink` (aktives Ausgabegerät), nicht bloß „verbunden"

## Deviations from Plan

### Auto-fixed Issues

**1. [Verbesserung] PARTIAL_WAKE_LOCK ergänzt**
- **Plan:** Wake-Lock war als „optional" notiert
- **Fix:** PARTIAL_WAKE_LOCK während `TimerPhase.Running` (pünktlicher Chime bei Screen-aus/Doze)
- **Verification:** Build grün; Wake-Lock in Service collector + onDestroy

**2. [Stil] Action-Icons gefüllt statt 2dp-Stroke**
- **Plan:** Outline-Icons mit 2dp-Stroke
- **Fix:** Material-gefüllte 24dp-Pfade (bei Action-Icons besser lesbar)
- **Verification:** Build grün

**3. [Trivial] `getParcelableExtra` Deprecation-Warnung**
- **Fix:** bewusst auf der Single-Arg-Variante belassen (cross-version kompatibel für minSdk 26)

---

**Total deviations:** 3 (1 Verbesserung, 1 Stil, 1 Trivial)

## Issues Encountered

- Keine Blocking-Issues. Eine Deprecation-Warnung (`getParcelableExtra`) bewusst belassen.

## User Setup Required

None — keine externen Dienste. Runtime-Test (BT-Chime, Lock-Screen-Steuerung) benötigt ein Gerät/Emulator; hier nur Build + Statik.

## Next Phase Readiness

- Phase 2 komplett: Service + Chronometer + Actions + Feedback. Phase 3 (Motion-Erkennung) kann auf `TimerEngine`/`TimerService` aufsetzen.
- Hinweis für Phase 3: `RestFeedback.play` und der Running→Overtime-Übergang sind die Erweiterungspunkte für auto-start auf Sensor-Trigger.

---
*Phase: 02-foreground-service-lock-screen-notification*
*Completed: 2026-08-15*
