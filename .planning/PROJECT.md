# Flowtimer (Android)

## What This Is

Flowtimer ist eine Workout-Rest-Timer-App für Android. Sie nutzt die Bewegungssensoren des Smartphones, um automatisch zu erkennen, wann das Handy abgelegt wird (Set läuft) und wann es wieder aufgehoben wird (Pause beginnt) — und startet den Rest-Timer dabei völlig ohne Tippen. Zielgruppe: Kraftsportler, die zwischen Sätzen keine Zeit mit der Bedienung einer Stoppuhr verlieren wollen.

## Core Value

Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] Automatische Set-/Rest-Erkennung: Handy ablegen zum Trainieren, aufheben zum Resten
- [ ] Rest-Timer läuft im Hintergrund weiter (Foreground Service) und ist auf dem Sperrbildschirm sichtbar (Notification mit Countdown + Aktionen Pause/Reset/Skip)
- [ ] Overtime-Tracking: Überschreitung der Ziel-Restzeit wird erfasst und angezeigt
- [ ] Custom Rest-Presets: Rest-Zeit einstellen und während des Workouts wechseln
- [ ] Haptik & Sound-Signal, sobald die Rest-Zeit abgelaufen ist

### Out of Scope

- Workout Summary / Historie (Room DB) — für v2 zurückgestellt, um das MVP schlank zu halten
- iOS — Android ist das einzige Ziel dieser Codebase
- Cloud-Sync / Accounts — nicht Teil des MVP, lokale App

## Context

- Vorlage ist eine existierende iOS-App (nur Screenshots + Feature-Beschreibung in INFO.txt, kein Code verfügbar). Kreis-Progress-Anzeige wie in der Vorlage.
- Verbindliches Design-System: `design/BRAND-SYSTEM.md` — Premium Fitness Tech / Editorial Minimalism, Dark-Screen Primary Black #0D0D0D mit Signature Lime #DFFF2F als einziger Signalfarbe, Raleway-Typografie (ersetzt die anfängliche "rote Akzente"-Annahme aus den iOS-Screenshots).
- Android-Äquivalente der iOS-Features: Dynamic Island → Notification mit Chronometer + Action-Buttons auf dem Lock Screen; CoreMotion → SensorManager (Accelerometer, TYPE_STATIONARY_DETECT / Significant Motion).
- Foreground Service ist Pflicht, damit der Timer bei ausgeschaltetem Screen weiterläuft.

## Constraints

- **Tech stack**: Kotlin + Jetpack Compose — entschieden; Sensoren, Foreground Service und Notification-Kontrolle sind nativ am stärksten
- **Plattform**: Nur Android (min. API ~26+, da Notification-Channels benötigt) — kein Cross-Platform
- **Performance**: Sensordaten müssen stromsparend verarbeitet werden (Batching, Significant-Motion-Trigger statt Permanent-Polling wo möglich)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Kotlin + Jetpack Compose (nativ) | Kern der App sind Sensoren + Foreground Service + Lock-Screen-Notifications — native APIs geben hier die meiste Kontrolle | — Pending |
| Neubau von Null (kein iOS-Code) | Keine Codebasis vorhanden; nur Screenshots und Feature-Beschreibung als Referenz | — Pending |
| MVP ohne Workout Summary | Kern-Loop zuerst validieren (Erkennung + Timer + Notification); Summary/Historie folgt in v2 | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-08-15 after initialization*
