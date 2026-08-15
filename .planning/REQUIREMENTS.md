# Requirements: Flowtimer (Android)

**Defined:** 2026-08-15
**Core Value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## v1 Requirements

Requirements for initial release. Each maps to roadmap phases.

### Bewegungserkennung

- [x] **MOTION-01**: Nutzer kann den Erkennungsmodus starten; die App erkennt über Accelerometer/Significant-Motion-Sensor, dass das Handy abgelegt wurde (Set beginnt)
- [x] **MOTION-02**: App erkennt, dass das Handy nach dem Set wieder aufgehoben wird, und startet automatisch den Rest-Timer
- [x] **MOTION-03**: Erkennung funktioniert zuverlässig ohne false positives bei normalem Gym-Umfeld (Tasche, Bank, kurzes Verrücken)

### Timer

- [x] **TIMER-01**: Nutzer kann eine Ziel-Rest-Zeit per Preset auswählen (z. B. 60/90/120 s) und während des Workouts live wechseln
- [x] **TIMER-02**: Timer läuft im Hintergrund weiter (Foreground Service), auch bei ausgeschaltetem Screen und in der Tasche
- [x] **TIMER-03**: Bei Ablauf der Ziel-Zeit trackt der Timer die Überschreitung (Overtime) und zeigt sie an
- [x] **TIMER-04**: Nutzer kann den Timer manuell pausieren, zurücksetzen, überspringen und den nächsten Satz starten

### Benachrichtigung & Feedback

- [x] **NOTIF-01**: Countdown ist als Notification mit Chronometer auf dem Sperrbildschirm sichtbar, ohne die App zu öffnen
- [x] **NOTIF-02**: Pause, Reset, Skip und "nächster Satz" sind direkt als Action-Buttons in der Notification bedienbar
- [x] **FEEDBACK-01**: Beim Ablauf der Rest-Zeit gibt es ein haptisches und akustisches Signal (Vibration + Chime), ohne Blick auf den Screen

### App-Grundgerüst

- [x] **APP-01**: Dark-Theme-UI im Stil der iOS-Vorlage (dunkel, rote Akzente, Kreis-Progress für den Countdown) mit Compose
- [x] **APP-02**: Workout-Sitzung kann gestartet und beendet werden; Sensornutzung endet sauber mit der Session (kein Akkuverlust im Leerlauf)

## v2 Requirements

Deferred to future release. Tracked but not in current roadmap.

### Workout Summary

- **SUM-01**: Nutzer kann nach jedem Workout eine Zusammenfassung der Sätze und Rest-Zeiten sehen
- **SUM-02**: Workout-Historie wird persistiert (Room DB) und ist durchsuchbar
- **SUM-03**: Overtime-Trends über mehrere Workouts hinweg einsehbar

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| iOS-Version | Diese Codebase ist Android-only |
| Cloud-Sync / Accounts | Lokale App, kein Backend im MVP |
| Wear OS / Widgets | Nach validiertem Kern-Loop bewerten |
| Übungs-/Gewichts-Tracking | Flowtimer ist ein Rest-Timer, kein Workout-Logger |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| MOTION-01 | Phase 3 | Complete |
| MOTION-02 | Phase 3 | Complete |
| MOTION-03 | Phase 3 | Complete |
| TIMER-01 | Phase 1 | Complete |
| TIMER-02 | Phase 2 | Complete |
| TIMER-03 | Phase 3 | Complete |
| TIMER-04 | Phase 1 | Complete |
| NOTIF-01 | Phase 2 | Complete |
| NOTIF-02 | Phase 2 | Complete |
| FEEDBACK-01 | Phase 2 | Complete |
| APP-01 | Phase 1 | Complete |
| APP-02 | Phase 3 | Complete |

**Coverage:**

- v1 requirements: 12 total
- Mapped to phases: 12
- Unmapped: 0

Hinweis: Ursprünglich wurde von 11 Requirements ausgegangen; die tatsächliche Anzahl der definierten v1-Requirements (MOTION-01..03, TIMER-01..04, NOTIF-01..02, FEEDBACK-01, APP-01..02) ist 12 — alle sind gemappt.

---
*Requirements defined: 2026-08-15*
*Last updated: 2026-08-15 after roadmap creation*
