# Phase 3: Motion-Erkennung & Session-Polish - Context

**Gathered:** 2026-08-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Die App erkennt per Bewegungssensoren das **Ablegen** (Set beginnt) und **Aufheben** (Rest beginnt) des Handys und startet den Rest-Timer **automatisch ohne Fingertipp**. Es gibt einen expliziten Session-Start/-Ende-Flow, einen „Set läuft"-Zustand, nutzer-einstellbare Sensitivität und Mindest-Set-Dauer sowie Overtime-Anzeige. Kein Workout-Summary (v2), keine Cloud-Features.

Requirements: MOTION-01, MOTION-02, MOTION-03, TIMER-03, APP-02.

</domain>

<decisions>
## Implementation Decisions

### Session-Lifecycle (APP-02)
- **D-38:** Expliziter **„Session starten"** aktiviert die Motion-Erkennung; **„Beenden"** stoppt Sensoren + Service, setzt den Set-Zähler auf 1, die Overtime zurück und den Timer auf Idle (kein Akkuverbrauch im Leerlauf).
- **D-39:** Das **Zahnrad öffnet jetzt einen Einstellungs-Screen** (statt direkt den Sound-Picker) mit: Sound, **Sensitivität** (niedrig/mittel/hoch) und **Mindest-Set-Dauer**.

### Set-/Rest-Erkennung (MOTION-01, MOTION-02)
- **D-40:** **Mindest-Set-Dauer:** Default **0** (ohne Mindestdauer), einstellbar in den Einstellungen.
- **D-41:** **„Set läuft"** ist ein deutlicher Zustand (eigener Text + Ring-Farbwechsel), während das Handy abgelegt ist.
- **D-42:** Set-Zähler **+1 beim Aufheben** (Set abgeschlossen); der Rest-Timer startet dabei automatisch (entspricht „Nächster Satz" + „Start").
- **D-43:** **Manuelle Buttons bleiben im Auto-Modus bedienbar** (Fallback) — Auto-Start und manuelle Steuerung koexistieren.

### False-Positive-Toleranz (MOTION-03)
- **D-44:** **Sensitivität nutzer-einstellbar** (niedrig/mittel/hoch), Default **konservativ** (weniger false positives).

### Overtime-Tracking (TIMER-03)
- **D-45:** Overtime wird **pro Set zurückgesetzt** — nur die aktuelle Überschreitung („+M:SS") wird angezeigt (konsistent mit Phase 1/2).

### Claude's Discretion
- Konkrete Sensor-Wahl (Accelerometer vs. `TYPE_STATIONARY_DETECT` vs. Significant Motion), Filter-/Schwellwert-Implementierung, Debounce-Details.
- Mapping der 3 Sensitivitäts-Stufen auf konkrete Schwellwerte; genaue „Set läuft"-Visualisierung (Farbe/Text).
- Ob Session-Start/Ende den bestehenden Foreground Service neu verwenden oder ergänzen; genaue Persistenz-Keys für Sensitivität/Mindest-Dauer.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Design
- `design/BRAND-SYSTEM.md` — Verbindliches Design-System (Lime `#DFFF2F`, Primary Black, Raleway). Grundlage für Einstellungs-Screen und „Set läuft"-Zustand.
- `INFO.txt` — iOS-Referenz (Motion-Sensoren, „put phone down / pick up", Lock-Screen).

### Planning & Requirements
- `.planning/PROJECT.md` — Projekt-Kontext, Core Value, Constraints (Sensor-Batching, Significant-Motion-Trigger statt Permanent-Polling).
- `.planning/REQUIREMENTS.md` — REQ-IDs dieser Phase: MOTION-01, MOTION-02, MOTION-03, TIMER-03, APP-02.
- `.planning/ROADMAP.md` § Phase 3 — Goal + Success Criteria.

### Prior Phases
- `.planning/phases/01-app-grundger-st-manueller-timer/01-CONTEXT.md` — D-01..D-19 (Timer-Verhalten, Presets, Design).
- `.planning/phases/02-foreground-service-lock-screen-notification/02-CONTEXT.md` — D-20..D-37 (Service, Notification, Feedback).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` — Singleton mit `StateFlow<TimerState>` + Aktionen (`start/pause/resume/reset/skip/nextSet/selectPreset/selectSound`). **Auto-Start = `engine.start()`/`resume()` beim Aufheben.**
- `app/src/main/java/com/flowtimer/app/service/TimerState.kt` — `TimerState(phase, remainingSeconds, overtimeSeconds, selectedPreset, currentSet, targetEndElapsed)` + `TimerPhase { Idle, Running, Paused, Overtime }`.
- `app/src/main/java/com/flowtimer/app/service/TimerService.kt` — FGS, Notification-Update, Wake-Lock, `RestFeedback`-Trigger beim Running→Overtime.
- `app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt` — DataStore (`selected_preset`, `sound_uri`); neue Keys für Sensitivität/Mindest-Dauer nötig.
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt` — Zahnrad öffnet aktuell direkt den Sound-Picker (→ muss Einstellungs-Screen werden).
- `app/src/main/java/com/flowtimer/app/ui/components/SoundPicker.kt` — bestehender Dialog (wird in den Einstellungs-Screen integriert).

### Established Patterns
- Manuelle DI über `FlowtimerApp` (Singletons); Service/ViewModel greifen auf `timerEngine` zu.
- `TimerService` abonniert `engine.state` und baut die Notification bei jeder Änderung neu.
- DataStore für Persistenz (Preset, Sound-URI).

### Integration Points
- **Sensor-Pipeline** (03-01) muss in `TimerEngine`/`TimerService` oder einem eigenen Sensor-Controller leben und beim Aufheben `engine` starten.
- **Session-Start/-Ende** (03-03) muss Sensoren registrieren/deregistrieren und den Service sauber stoppen (kein Leerlauf-Akku).
- **Einstellungs-Screen** ersetzt den direkten Zahnrad→Sound-Picker-Pfad in `TimerScreen`.

</code_context>

<specifics>
## Specific Ideas

- **Default ohne Mindest-Set-Dauer** — aber einstellbar (Nutzer will die Schwelle selbst setzen).
- **Sensitivität nutzer-einstellbar** in drei Stufen; Default konservativ gegen false positives.
- Auto-Start beim Aufheben = quasi automatisches „Nächster Satz" (Zähler +1) + „Start".
- „Set läuft" soll klar sichtbar sein, damit der Nutzer weiß, dass das Ablegen erkannt wurde.

</specifics>

<deferred>
## Deferred Ideas

- **Workout-Summary/Historie** (SUM-01..03, Room DB) → v2.
- **Overtime-Session-Summe** → bewusst verworfen (pro Set); könnte in v2-Summary aufgehen.
- **Feinere Sensitivitäts-Einstellung** (mehr als 3 Stufen / Slider) → später.

</deferred>

---

*Phase: 3-Motion-Erkennung & Session-Polish*
*Context gathered: 2026-08-15*
