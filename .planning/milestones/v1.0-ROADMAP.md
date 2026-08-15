# Roadmap: Flowtimer (Android)

## Overview

Flowtimer entsteht in drei vertikalen Phasen: Zuerst ein lauffähiges App-Grundgerüst mit manuell bedienbarem Rest-Timer im Dark-Theme (Start/Pause/Reset/Presets). Dann wird der Timer in einen Foreground Service verlagert und über eine Lock-Screen-Notification mit Chronometer und Action-Buttons auch ohne geöffnete App bedienbar, inklusive Haptik- und Sound-Signal. Zuletzt kommt die Kerninnovation: die motion-basierte Set-/Rest-Erkennung, die den Timer komplett ohne Tippen startet, plus Overtime-Tracking und sauberes Session-Handling. Nach Phase 3 ist der komplette Kern-Loop (ablegen → trainieren → aufheben → Rest-Timer läuft) validierbar.

## Phases

**Phase Numbering:**

- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: App-Grundgerüst & manueller Timer** - Compose-App im Dark-Theme mit Kreis-Progress-Timer, Presets und manuellen Steuerungen (completed 2026-08-15)
- [x] **Phase 2: Foreground Service & Lock-Screen-Notification** - Timer läuft im Hintergrund, Notification mit Chronometer, Action-Buttons, Haptik & Chime (completed 2026-08-15)
- [x] **Phase 3: Motion-Erkennung & Session-Polish** - Automatische Set-/Rest-Erkennung per Sensor, Overtime-Tracking, sauberes Session-Ende (completed 2026-08-15)

## Phase Details

### Phase 1: App-Grundgerüst & manueller Timer

**Goal:** Eine installierbare App mit dunkler UI (rote Akzente), Kreis-Progress-Countdown, wählbaren Rest-Presets und voller manueller Timer-Kontrolle (Start, Pause, Reset, Skip, nächster Satz).
**Mode:** mvp
**Depends on**: Nothing (first phase)
**Requirements**: [APP-01, TIMER-01, TIMER-04]
**Success Criteria** (what must be TRUE):

  1. Nutzer kann eine Rest-Zeit per Preset (60/90/120 s) auswählen und während eines laufenden Timers live wechseln
  2. Nutzer kann den Timer starten, pausieren, zurücksetzen, überspringen und den nächsten Satz manuell starten
  3. App zeigt einen dunklen Screen mit roten Akzenten und Kreis-Progress-Anzeige für den Countdown
  4. App lässt sich auf einem Android-Gerät (API 26+) installieren und ohne Absturz bedienen

**Plans:** 2/2 plans complete
Plans:
**Wave 1**

- [x] 01-01: App-Scaffold (Gradle, Compose, Navigation) + Dark-Theme mit roten Akzenten + Timer-Screen mit Kreis-Progress

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 01-02: Timer-Logik (Countdown-State) + Preset-Auswahl + manuelle Steuerungen (Start/Pause/Reset/Skip/Nächster Satz)

### Phase 2: Foreground Service & Lock-Screen-Notification

**Goal:** Der Timer läuft in einem Foreground Service weiter (Screen aus, Handy in der Tasche), ist als Lock-Screen-Notification mit Chronometer sichtbar und dort per Action-Buttons steuerbar; bei Ablauf der Rest-Zeit gibt es Vibration + Chime.
**Mode:** mvp
**Depends on**: Phase 1
**Requirements**: [TIMER-02, NOTIF-01, NOTIF-02, FEEDBACK-01]
**Success Criteria** (what must be TRUE):

  1. Timer läuft mit ausgeschaltetem Screen und in der Tasche korrekt weiter (Foreground Service)
  2. Nutzer sieht den Countdown auf dem Sperrbildschirm als Notification mit Chronometer, ohne die App zu öffnen
  3. Nutzer kann Pause, Reset, Skip und "nächster Satz" direkt über Action-Buttons in der Notification auslösen
  4. Bei Ablauf der Rest-Zeit spürt/hört der Nutzer Vibration + Chime, ohne auf den Screen zu blicken

**Plans:** 2/2 plans complete
Plans:
**Wave 1**

- [x] 02-01: Foreground Service mit Timer-State (Countdown läuft auch bei ausgeschaltetem Screen) + Notification mit Chronometer auf dem Lock Screen

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 02-02: Notification-Action-Buttons (Pause/Reset/Skip/Nächster Satz) + Haptik- und Sound-Signal bei Timer-Ablauf

### Phase 3: Motion-Erkennung & Session-Polish

**Goal:** Die App erkennt per Accelerometer/Significant-Motion-Sensor das Ablegen (Set beginnt) und Aufheben (Rest beginnt) des Handys, startet den Rest-Timer automatisch, trackt Overtime und beendet Sensornutzung sauber mit der Session.
**Mode:** mvp
**Depends on**: Phase 2
**Requirements**: [MOTION-01, MOTION-02, MOTION-03, TIMER-03, APP-02]
**Success Criteria** (what must be TRUE):

  1. Nutzer kann den Erkennungsmodus starten; legt er das Handy ab, erkennt die App den Set-Beginn
  2. Hebt der Nutzer das Handy nach dem Set wieder auf, startet der Rest-Timer automatisch ohne einen Fingertipp
  3. Erkennung liefert keine false positives bei normalem Gym-Umfeld (Tasche, Bank, kurzes Verrücken)
  4. Bei Überschreitung der Ziel-Rest-Zeit zeigt die App die Overtime an (UI und Notification)
  5. Nutzer kann die Session beenden; Sensoren und Service werden sauber gestoppt (kein Akkuverbrauch im Leerlauf)

**Plans:** 3/3 plans complete
Plans:
**Wave 1**

- [x] 03-01: Sensor-Pipeline (Accelerometer / Significant Motion / Stationary Detection) mit Zuverlässigkeits-Tuning gegen false positives

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 03-02: Automatischer Zustandsübergang Set→Rest (Auto-Start des Timers beim Aufheben) + Overtime-Tracking in UI und Notification

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 03-03: Session-Start/-Ende-Flow mit sauberem Sensor- und Service-Shutdown

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. App-Grundgerüst & manueller Timer | 2/2 | Complete    | 2026-08-15 |
| 2. Foreground Service & Lock-Screen-Notification | 2/2 | Complete    | 2026-08-15 |
| 3. Motion-Erkennung & Session-Polish | 3/3 | Complete   | 2026-08-15 |
