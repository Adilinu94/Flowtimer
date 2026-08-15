# Phase 2 Research: Foreground Service & Lock-Screen-Notification

**Erstellt:** 2026-08-15
**Zweck:** Technische Grundlagen für die Planung von Phase 2 (TIMER-02, NOTIF-01, NOTIF-02, FEEDBACK-01)

---

## 1. Build-Kontext (aus Phase 1, verifiziert)

| Komponente | Wert |
|---|---|
| compileSdk | **37** (core-ktx 1.19.0 erfordert 37) |
| targetSdk | **36** |
| minSdk | 26 (Android 8.0) |
| AGP / Kotlin | 9.3.0 / 2.4.0 (built-in Kotlin, nur Compose-Compiler-Plugin) |
| JDK | 17 |

**Konsequenz für Phase 2:** targetSdk 36 > 34, d. h. alle Android-14+-Regeln für Foreground Services und Notifications gelten vollständig (Service-Typ-Pflicht, POST_NOTIFICATIONS-Runtime-Permission, ggf. BLUETOOTH_CONNECT).

---

## 2. Foreground Service (TIMER-02)

### Grundprinzip
- `Service` + `startForeground(id, notification)` innerhalb von ~5 s nach `startForegroundService()` — sonst `ForegroundServiceDidNotStartInTimeException`.
- `startForegroundService()` nur aus dem Vordergrund (Activity) erlaubt. Unser Trigger ist der „Start"-Tap in der App → Vordergrund → erlaubt (Android 12+ Background-Start-Restriction betrifft uns nicht).

### Android 14+ (targetSdk ≥ 34): Service-Typ ist Pflicht
- Ein Timer passt in keinen der vordefinierten Typen (`mediaPlayback`, `location`, …) → **`specialUse`**.
- Manifest:
  ```xml
  <service
      android:name=".service.TimerService"
      android:exported="false"
      android:foregroundServiceType="specialUse">
      <property
          android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
          android:value="rest timer countdown" />
  </service>
  ```
- Permissions: `FOREGROUND_SERVICE` (alle API-Level), `FOREGROUND_SERVICE_SPECIAL_USE` (API 34+), `POST_NOTIFICATIONS` (API 33+).

### Timer im Service weiterlaufen lassen
- Der Prozess lebt weiter, solange der Foreground Service läuft (auch bei Screen aus).
- **Zeitbasis:** `SystemClock.elapsedRealtime()` als Referenz (`targetEndElapsed = elapsedRealtime() + remainingMs`), NICHT `delay(1000)`-Zählen — vermeidet Drift und übersteht kurze CPU-Schlaf-Phasen. (Hinweis aus 01-RESEARCH „delay()-Drift" aufgegriffen.)
- Optional: `PARTIAL_WAKE_LOCK`, damit der Ticker auch im Doze zuverlässig jede Sekunde die Notification aktualisiert. Für ein 1-Hz-Update ist der FGS-Prozess meist ausreichend; Wake-Lock als Absicherung für die Chime-Pünktlichkeit beim Ablauf.

---

## 3. Notification mit Chronometer-Countdown (NOTIF-01)

### Countdown-Chronometer
- `Notification.Builder.setChronometerCountDown(true)` (API 24+) lässt den Chronometer **rückwärts** zählen.
- Kombination:
  ```kotlin
  Notification.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("Set 3 · 90 s")          // D-36
      .setWhen(targetEndWallClockMillis)          // Zielzeitpunkt (System.currentTimeMillis())
      .setUsesChronometer(true)
      .setChronometerCountDown(true)
      .setShowWhen(true)
      .setOngoing(false)                          // D-21: wegwischbar
      .setVisibility(Notification.VISIBILITY_PUBLIC)  // D-26: immer sichtbar
      .setCategory(Notification.CATEGORY_ALARM)
  ```
- **Overtime (D-37):** Ein Chronometer zählt nicht negativ. Beim Übergang in Overtime die Notification **neu aufbauen** und statt Chronometer einen Text `"+0:07"` setzen (per `setContentText`, `setUsesChronometer(false)`, Lime-Farbakzent über `setColor`/`setColorized`).
- **Pause (D-08/D-20):** Beim Pausieren Chronometer „einfrieren": Notification mit statischem Text der verbleibenden Sekunden neu bauen (Chronometer kann nicht mitten im Countdown angehalten werden) und `setOngoing(false)`/Text „Pausiert" setzen.

### Notification-Kanal
- Eigener Channel (z. B. `timer_channel`, Importance `IMPORTANCE_HIGH` mit `lockScreenVisibility = VISIBILITY_PUBLIC`), erzeugt vor dem ersten `notify()`.
- **Kein Sound auf dem Channel** — der Chime wird bewusst manuell (nur bei BT) gespielt (siehe §5). Sonst würde der System-Sound über den Lautsprecher kommen und D-31 verletzen.

---

## 4. Action-Buttons (NOTIF-02)

- `Notification.Builder.addAction(icon, title, pendingIntent)` — **max. 3** sichtbare Actions.
- PendingIntents für Aktionen entweder:
  - `PendingIntent.getService(context, code, intent, FLAG_IMMUTABLE|FLAG_UPDATE_CURRENT)` mit explizitem `setAction("ACTION_PAUSE")` → Service empfängt in `onStartCommand(intent.action)` und reagiert, oder
  - ein interner `BroadcastReceiver` (Manifest- oder dynamisch registriert), der die Aktion an den Service weiterreicht.
- Empfehlung: **Service-Intents** (kein separater Receiver) — der Service ist ohnehin der State-Eigner.
- **Kontextueller Primär-Button (D-35):** Die Notification wird bei jedem Zustandswechsel neu gebaut; Aktion 0 ist „Pause" bei `Running`, „Start"/„Weiter" bei `Paused`/`Idle`.
- **Tap auf die Notification (D-34):** `contentIntent` = `PendingIntent.getActivity` auf `MainActivity` (öffnet die App).
- Icons: Outline-Icons mit 2dp-Stroke (Brand-System); kleine Vector-Drawables (`ic_pause`, `ic_play`, `ic_skip`, `ic_next`).

---

## 5. Chime nur über Bluetooth, nie Lautsprecher (FEEDBACK-01, D-31/D-32)

### Kernidee
Android erlaubt Apps kein direktes Umschalten des Ausgabegeräts für einen Notification-Sound. Der zuverlässige Weg:
1. **BT-Ausgabegerät erkennen:** `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)` und prüfen, ob ein `AudioDeviceInfo` mit `type == TYPE_BLUETOOTH_A2DP` (bzw. `TYPE_BLUETOOTH_SCO`) **aktiv** ist. (API 31+: für Gerätedetails `BLUETOOTH_CONNECT`-Permission nötig; `getType()` reicht zur Erkennung meist ohne — Permission vorsichtshalber deklarieren.)
2. **Nur wenn BT verbunden:** den Chime manuell abspielen (z. B. `MediaPlayer` mit dem gewählten Ton/URI oder `ToneGenerator`). Der Ton wird dann über das aktive BT-Gerät geroutet.
3. **Ohne BT:** kein Ton — nur Vibration (D-32).

### Warum kein Channel-Sound
Der Channel-Sound würde über die Notification-Stream-Route (ggf. Lautsprecher) laufen und D-31 verletzen. Deshalb Channel **ohne Sound** anlegen und den Chime selbst steuern.

### Stumm/DND (D-31)
- Ein manuell über `MediaPlayer`/`ToneGenerator` gespielter Ton auf einem geeigneten Stream (`STREAM_ALARM` bzw. eigener AudioFocus-Ansatz) ist von „Stumm"-Schaltern weniger betroffen; die exakte DND-Übersteuerung ist geräteabhängig. Researcher-Flag: Die garantierte Übersteuerung von DND ist ohne System-Sonderrechte eingeschränkt — im MVP wird der Ton über einen Alarm-/Media-Stream gespielt, was in den meisten „Stumm"-Fällen hörbar ist; vollständige DND-Übersteuerung ist ein bekanntes OS-Limit.

### Vibration (D-33)
- `Vibrator` + `VibrationEffect.createOneShot(1000, VibrationEffect.DEFAULT_AMPLITUDE)` für „lang anhaltend" (~1 s). Permission `VIBRATE`.
- Vibration läuft **immer** (auch ohne BT), also unabhängig vom Ton.

### Chime-Timing
- Beim Übergang `Running → Overtime` (Timer erreicht 0) im Service auslösen — einmalig (D-30).

---

## 6. Sound-Auswahl (D-28, D-29)

- **In-App-Picker** (Zahnrad auf dem Timer-Screen → kleiner Einstellungs-Dialog/Screen):
  - System-Sounds: `Intent(RingtoneManager.ACTION_RINGTONE_PICKER)` mit `RingtoneManager.TYPE_NOTIFICATION`; Ergebnis-URI zurückbekommen.
  - Eigene Sounds: `ActivityResultContracts.GetContent()` (Audio) → Datei in `filesDir/sounds/` kopieren → `Uri` speichern.
- **Persistenz:** gewählte Sound-URI als String in DataStore (`sound_uri`-Key, analog zu `selected_preset`). Default = ein gebündelter eigener Chime (in `res/raw/`).
- `RingtoneManager`/`MediaPlayer` spielen die URI beim Ablauf ab.

---

## 7. Architektur: Timer-State vom ViewModel in den Service

### Ist-Zustand (Phase 1)
- `TimerViewModel` treibt den Countdown über `viewModelScope` + `delay(1000)` und hält `MutableStateFlow<TimerUiState>`.
- UI (`TimerScreen`) sammelt `viewModel.uiState`.

### Ziel (Phase 2)
- **Single Source of Truth = Service-Ebene.** Ein geteilter Halter (z. B. `TimerEngine` als Singleton/`object`) hält `MutableStateFlow<TimerState>` und die Tick-Logik (auf `elapsedRealtime()`-Basis).
- `TimerService` (Foreground) abonniert den State → baut die Notification bei jeder Änderung neu, startet/stopped `startForeground`, löst Chime/Vibration beim Overtime-Übergang aus.
- `TimerViewModel` wird zum dünnen Vermittler: exponiert `TimerEngine.state` (oder mappt auf `TimerUiState`) und leitet User-Aktionen (`start/pause/reset/skip/nextSet/selectPreset`) an `TimerEngine` + Service-Start weiter.
- **UI bleibt unverändert bedienbar** — gleiche Aktionen, gleiche Anzeige.

### State-Shape (erweitert)
```kotlin
enum class TimerPhase { Idle, Running, Paused, Overtime }
data class TimerState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingSeconds: Int = 90,      // beim Ticken aus elapsedRealtime abgeleitet
    val overtimeSeconds: Int = 0,
    val selectedPreset: Int = 90,
    val currentSet: Int = 1,
    val targetEndElapsed: Long? = null,  // absolute Referenz, null wenn nicht Running
)
```

### Preset-Persistenz
- `TimerPreferences` (DataStore, existiert) bleibt; `TimerEngine` liest/schreibt es. Neuer Key `sound_uri` für den gewählten Sound.

---

## 8. Notification-Lifecycle-Umsetzung (D-20 … D-27)

| Entscheidung | Umsetzung |
|---|---|
| D-20 ab erstem Start dauerhaft | `startForeground()` beim ersten `start()`; bleibt bei Pause/Reset (Notification wird nur aktualisiert, nicht entfernt) |
| D-21 wegwischbar + Auto-Dismiss ~10 min | `setOngoing(false)` + im Service ein Idle-Timer (10 min ohne `Running`) → `stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()` |
| D-22 Screen bleibt aus | kein Full-Screen-Intent, kein `setFullScreenIntent`, kein Wake; nur Ton+Vibration |
| D-23 Recents → weiterlaufen | FGS läuft unabhängig von der Activity |
| D-24 Wegwischen bei laufendem Timer → weiter | Timer läuft im Service weiter; nächster State-Wechsel baut die Notification neu (FGS-Re-Notify) |
| D-25 Berechtigung verweigert | Timer läuft; `notify()` wird übersprungen/abgefangen; dezenter In-App-Hinweis beim Öffnen |
| D-26 immer sichtbar | Channel `lockScreenVisibility = VISIBILITY_PUBLIC` + Notification `setVisibility(VISIBILITY_PUBLIC)` |
| D-27 kein Neustart-Persist | kein `START_STICKY`-Wiederherstellen des Timer-Zustands; nach Neustart Idle |

---

## 9. Neue Dependencies / Permissions

- **Permissions (Manifest):** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `VIBRATE`, `BLUETOOTH_CONNECT` (für BT-Device-Erkennung auf API 31+).
- **Runtime-Permission:** `POST_NOTIFICATIONS` (API 33+) beim ersten Start anfragen.
- **Keine neuen Libraries nötig** — `MediaPlayer`/`Vibrator`/`RingtoneManager`/`AudioManager` sind Framework-APIs. `kotlinx-coroutines` ist bereits transitiv über lifecycle vorhanden (für den Service-Ticker ggf. explizit `kotlinx-coroutines-android` ergänzen, falls nicht aufgelöst).

---

## Referenzen

- [Notification.Builder — setChronometerCountDown](https://developer.android.com/reference/android/app/Notification.Builder#setChronometerCountDown(boolean))
- [Foreground service types (Android 14)](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Foreground service types are required (Android 14 changes)](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [Notification runtime permission (Android 13)](https://developer.android.com/develop/ui/views/notifications/notification-permission)
- [AudioManager.getDevices / AudioDeviceInfo](https://developer.android.com/reference/android/media/AudioManager#getDevices(int))

---

*Research erstellt: 2026-08-15*
*Phase: 2 — Foreground Service & Lock-Screen-Notification*
