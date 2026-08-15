---
phase: 02-foreground-service-lock-screen-notification
plan: 02-01
subsystem: service
tags: [android, kotlin, foreground-service, notification, chronometer, stateflow]
requires: [01-02]
provides:
  - Foreground Service (specialUse) der den Timer bei Screen-aus weiterträgt
  - Shared TimerEngine mit elapsedRealtime-Tick (Single Source of Truth)
  - Lock-Screen-Notification mit Countdown-Chronometer (setChronometerCountDown)
  - Notification-Channel (IMPORTANCE_HIGH, VISIBILITY_PUBLIC, ohne Sound)
  - POST_NOTIFICATIONS-Runtime-Permission
  - 10-Minuten-Idle-Auto-Dismiss des Service
affects: [02-02, ui]
tech-stack:
  added: []
  patterns:
    - "Manuelle DI über FlowtimerApp (timerEngine Singleton analog timerPreferences)"
    - "Timer-Logik aus dem ViewModel in TimerEngine (Singleton) verlagert"
    - "SystemClock.elapsedRealtime() als Zeitbasis statt delay-Zählen"
    - "Service abonniert engine.state und baut die Notification bei jeder Änderung neu"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/service/TimerState.kt
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
    - app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt
    - app/src/main/java/com/flowtimer/app/service/TimerService.kt
  modified:
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/MainActivity.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModelFactory.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/res/values/strings.xml
  removed:
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerUiState.kt
key-decisions:
  - "TimerUiState aus ui/timer durch service/TimerState ersetzt (geteilter State)"
  - "TimerViewModel wird zum dünnen Vermittler ohne eigenen Countdown-Job"
  - "Notification-Channel bewusst ohne Sound (Chime wird in 02-02 manuell gesteuert)"
patterns-established:
  - "Foreground-Service-Typ specialUse mit PROPERTY_SPECIAL_USE_FGS_SUBTYPE für Timer"
requirements-completed: [TIMER-02, NOTIF-01]
duration: 25min
completed: 2026-08-15
---

# Phase 2 Plan 02-01: Foreground Service mit Timer-State + Chronometer-Notification

**Der Timer läuft jetzt in einem Foreground Service weiter (Screen aus, Tasche) und ist als Lock-Screen-Notification mit rückwärts zählendem Chronometer sichtbar.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 6
- **Files created:** 4 (Service-Package) + Manifest/Strings erweitert

## Accomplishments

- `TimerState` + `TimerPhase` in ein geteiltes `service`-Package verschoben (Single Source of Truth)
- `TimerEngine` (Singleton via `FlowtimerApp`) treibt den Countdown mit `SystemClock.elapsedRealtime()` statt `delay`-Zählen
- `TimerService` (Foreground, `specialUse`) startet bei Timer-Start, abonniert `engine.state` und baut die Notification bei jeder Änderung neu
- `TimerNotificationBuilder` erzeugt den Channel (IMPORTANCE_HIGH, VISIBILITY_PUBLIC, ohne Sound) und die Notification mit `setChronometerCountDown(true)`, Titel „Set N · X s", Overtime „+M:SS" (Lime)
- 10-Minuten-Idle-Auto-Dismiss (`IDLE_TIMEOUT_MS = 600_000L`); `START_NOT_STICKY` (kein Neustart-Restore)
- `POST_NOTIFICATIONS`-Runtime-Permission in `MainActivity`; `notify()` in try/catch (D-25)
- `TimerViewModel` delegiert vollständig an die Engine; UI bleibt funktional identisch

## Files Created/Modified

- `service/TimerState.kt` — `TimerState` data class + `TimerPhase` enum
- `service/TimerEngine.kt` — geteilter State, Tick-Loop, Aktionen, Service-Start
- `service/TimerNotificationBuilder.kt` — Channel + Chronometer-Notification
- `service/TimerService.kt` — Foreground Service mit State-Collector + Idle-Timeout
- `AndroidManifest.xml` — Service + 5 Permissions (FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, POST_NOTIFICATIONS, VIBRATE, BLUETOOTH_CONNECT)
- `FlowtimerApp.kt` — `timerEngine` Singleton; `MainActivity.kt` — Permission-Request
- `ui/timer/*` — ViewModel/Factory delegieren an Engine; `TimerScreen` Import-Update
- `ui/timer/TimerUiState.kt` — entfernt (durch `service/TimerState` ersetzt)

## Decisions Made

- Notification-Channel ohne Sound/Vibration — der Chime wird in 02-02 manuell und BT-abhängig gesteuert (D-31)
- Chronometer-Countdown über `setWhen + setUsesChronometer + setChronometerCountDown(true)`; Pause/Overtime als statischer Text neu gebaut (Chronometer kann nicht mitten im Countdown angehalten werden)

## Deviations from Plan

### Auto-fixed Issues

**1. [Typo-Fix] `lockScreenVisibility` → `lockscreenVisibility`**
- **Issue:** Kotlin-Property von `NotificationChannel.setLockscreenVisibility(int)` heißt `lockscreenVisibility` (kleines „s" in „screen")
- **Fix:** Property umbenannt
- **Verification:** `./gradlew assembleDebug` BUILD SUCCESSFUL

---

**Total deviations:** 1 (Trivial-Fix)

## Issues Encountered

- `NotificationChannel.lockscreenVisibility` falsch geschrieben (erster Build-Fehler) — behoben

## User Setup Required

None — keine externen Dienste. Runtime-Test auf Gerät/Emulator in dieser Umgebung nicht ausgeführt (kein Emulator); Verifikation ist Build + Statik.

## Next Phase Readiness

- Service + Chronometer-Notification stehen; 02-02 ergänzt Action-Buttons, BT-Chime/Vibration und den Sound-Picker
- Engine-State liegt bereit, um in 02-02 den Running→Overtime-Übergang für das Feedback zu erkennen

---
*Phase: 02-foreground-service-lock-screen-notification*
*Completed: 2026-08-15*
