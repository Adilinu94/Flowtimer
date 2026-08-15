# Phase 3 Research: Motion-Erkennung & Session-Polish

**Erstellt:** 2026-08-15
**Zweck:** Technische Grundlagen für die Planung von Phase 3 (MOTION-01..03, TIMER-03, APP-02)

---

## 1. Sensor-Wahl (Put-down / Pick-up)

### Empfohlene Strategie: One-Shot-Trigger-Sensoren zuerst, Accelerometer als Fallback

| Ereignis | Primär-Sensor | API | Alternativen |
|---|---|---|---|
| **Aufheben (Pick-up)** | `Sensor.TYPE_PICK_UP_GESTURE` | 30 (Android 11) | `TYPE_SIGNIFICANT_MOTION` (One-Shot), Accelerometer-Schwelle |
| **Ablegen (stationär)** | `Sensor.TYPE_STATIONARY_DETECT` | 34 (Android 14) | Accelerometer-Ruhe-Erkennung (Magnitude ≈ 9.81 über N s) |

- **`TYPE_PICK_UP_GESTURE`**: One-Shot-Trigger — feuert, wenn das Gerät aufgehoben wird („regardless of wherever it was before: desk, pocket, bag"). Kein Dauer-Polling.
- **`TYPE_STATIONARY_DETECT`**: One-Shot-Trigger — feuert beim Übergang stationär↔bewegt. Das Gegenteil `TYPE_MOVEMENT_DETECT` feuert nach ~5 s Bewegung.
- **`TYPE_SIGNIFICANT_MOTION`**: One-Shot — feuert bei „signifikanter Bewegung" (Gehen, Radfahren, Auto) und deaktiviert sich danach selbst.
- **`TYPE_ACCELEROMETER`**: immer vorhanden, hardware-basiert, ~10× sparsamer als andere Motion-Sensoren. Auf Android 12+ (API 31) rate-limited (max ~200 Hz) — für uns irrelevant (wir brauchen 10–20 Hz).

### Fallback-Kette (minSdk 26)
1. API ≥ 34: `STATIONARY_DETECT` (Ablegen) + `PICK_UP_GESTURE` (Aufheben)
2. API 30–33: `SIGNIFICANT_MOTION`/`PICK_UP_GESTURE` (Aufheben) + Accelerometer-Ruhe (Ablegen)
3. API 26–29: Accelerometer mit Magnituden-Schwelle + Debounce für beides

### Accelerometer-Ruhe-Erkennung (Fallback)
- Magnitude `m = sqrt(x² + y² + z²)`; im Ruhezustand ≈ `9.81 m/s²`.
- „Ablegen": `m` bleibt über N Sekunden nahe 9.81 (Schwelle ±0.3–0.5).
- „Aufheben": `m` weicht kurz stark ab (Schwelle > ~1.5 m/s² Abweichung vom Ruhewert) oder Orientierung ändert sich.
- Low-Pass-Filter (α ≈ 0.8) zur Rauschunterdrückung (offizielles Android-Beispiel).

---

## 2. Power / Batching (Constraint aus PROJECT.md)

- One-Shot-Trigger-Sensoren (`requestTriggerSensor` + `TriggerEventListener`) verbrauchen minimal Akku und deaktivieren sich selbst — ideal.
- Für den Accelerometer-Fallback: `SensorManager.registerListener(listener, sensor, SENSOR_DELAY_NORMAL)` mit `maxReportLatencyUs` (Batching) via `SensorManager.registerListener(..., maxBatchReportLatencyUs)`.
- **Kein** Dauer-High-Frequency-Polling. Sensoren nur **während einer aktiven Session** registriert (APP-02: sauberes Shutdown).

### Permissions
- Accelerometer, `STATIONARY_DETECT`, `PICK_UP_GESTURE`, `SIGNIFICANT_MOTION` benötigen **keine** Runtime-Permission.
- `ACTIVITY_RECOGNITION` wird nur für Step-Counter/-Detector gebraucht — **nicht nötig** für unsere Sensor-Wahl.
- `HIGH_SAMPLING_RATE_SENSORS` (API 31+) nur für >200 Hz — nicht nötig.

---

## 3. Architektur-Integration

### Ist-Zustand (Phase 2)
- `TimerEngine` (Singleton, `StateFlow<TimerState>`, Aktionen `start/pause/resume/reset/skip/nextSet/selectPreset/selectSound`).
- `TimerService` (FGS) abonniert `engine.state`, baut Notification, Wake-Lock, `RestFeedback`.
- `TimerState(phase, remainingSeconds, overtimeSeconds, selectedPreset, currentSet, targetEndElapsed)`.

### Ziel (Phase 3)
- **Sensor-Controller** (neu, z. B. `MotionDetector`) registriert Trigger-/Accelerometer-Sensoren und emittiert zwei Ereignisse: `OnPutDown` (Set beginnt) und `OnPickUp` (Set endet).
- **Auto-Übergang**: `OnPickUp` → `engine.nextSet()`-Logik (Zähler +1) + `engine.start()` (Rest-Timer startet) — entspricht D-42.
- **Session-State** erweitert: `sessionActive: Boolean` (ob Erkennung läuft) im `TimerState` oder einem separaten Session-Halter.
- **Einstellungen**: neue DataStore-Keys `sensitivity` (int 0/1/2) und `min_set_duration_sec` (int, Default 0).

### Zustandsmaschine (vereinfacht)
```
Idle --Session starten--> Ready (Erkennung aktiv)
Ready --Ablegen--> Set läuft (D-41: UI-Zustand)
Set läuft --Aufheben--> Rest läuft (engine.start + Zähler +1)  [D-42]
Rest läuft --0 erreicht--> Overtime (D-45, RestFeedback)
--Session beenden--> Sensoren aus + Service aus + Zähler/Overtime reset  [D-38]
```

---

## 4. Sensitivitäts-Stufen (D-44)

| Stufe | Ablegen (Ruhe-Dauer) | Aufheben (Schwelle) |
|---|---|---|
| niedrig (konservativ, Default) | längere Ruhezeit (z. B. 2 s) | höhere Schwelle |
| mittel | ~1.5 s | mittel |
| hoch (aggressiv) | kürzer (z. B. 0.8 s) | niedrigere Schwelle |

- Default **konservativ** (D-44). Konkrete Schwellwerte sind Claude's Discretion und werden im Code zentral als Konstanten gehalten.

---

## 5. Mindest-Set-Dauer (D-40)

- Default **0** (keine Mindestdauer).
- Wenn `min_set_duration_sec > 0`: ein `OnPickUp` startet den Rest-Timer nur, wenn seit `OnPutDown` mindestens `min_set_duration_sec` vergangen sind (sonst als Rauschen verwerfen).

---

## 6. Neue Dateien / Änderungen (Skizze)

- Neu: `service/MotionDetector.kt` (Sensor-Controller, Trigger-/Accelerometer-Registrierung)
- Neu: `ui/components/SettingsScreen.kt` (Einstellungs-Screen: Sound + Sensitivität + Mindest-Dauer)
- Neu: `ui/components/SensitivitySelector.kt` (optional, 3-Stufen-Auswahl)
- Geändert: `TimerState.kt` (ggf. `sessionActive`, `setRunning`-Zustand), `TimerEngine.kt` (Session-Start/-Ende, Auto-Start), `TimerPreferences.kt` (neue Keys), `TimerScreen.kt` (Session-Buttons + „Set läuft"-Zustand + Zahnrad→Einstellungs-Screen), `TimerService.kt` (Sensor-Shutdown)
- Manifest: keine neuen Permissions nötig (kein ACTIVITY_RECOGNITION).

---

## Referenzen

- [Motion sensors (Android Developers)](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion) — Accelerometer/Significant Motion/Stationary Detect
- [Sensors Overview (Android Developers)](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview)
- [Sensor.java (AOSP)](https://android.googlesource.com/platform/frameworks/base/+/master/core/java/android/hardware/Sensor.java) — TYPE_PICK_UP_GESTURE, TYPE_STATIONARY_DETECT

---

*Research erstellt: 2026-08-15*
*Phase: 3 — Motion-Erkennung & Session-Polish*
