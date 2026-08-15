# Flowtimer (Android)

## What This Is

Flowtimer ist eine Workout-Rest-Timer-App für Android. Sie nutzt die Bewegungssensoren des Smartphones, um automatisch zu erkennen, wann das Handy abgelegt wird (Set läuft) und wann es wieder aufgehoben wird (Rest beginnt) — und startet den Rest-Timer dabei völlig ohne Tippen. Zielgruppe: Kraftsportler, die zwischen Sätzen keine Zeit mit der Bedienung einer Stoppuhr verlieren wollen. Der komplette Kern-Loop ist in v1.0 geliefert und im Emulator-UAT end-to-end verifiziert.

## Core Value

Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## Requirements

### Validated

- [x] Dark-Theme-UI + manuelle Timer-Steuerung + Custom Rest-Presets — Validated in Phase 1
- [x] Rest-Timer läuft im Hintergrund weiter (Foreground Service) + Sperrbildschirm-Notification (Chronometer + Aktionen) — Validated in Phase 2
- [x] Haptik & Sound-Signal (Vibration + Chime, nur über Bluetooth) — Validated in Phase 2
- [x] Automatische Set-/Rest-Erkennung: Handy ablegen zum Trainieren, aufheben zum Resten — Validated in Phase 3 / v1.0
- [x] Overtime-Tracking: Überschreitung der Ziel-Restzeit wird erfasst und angezeigt (pro Set zurückgesetzt) — Validated in Phase 3 / v1.0
- [x] Session-Lebenszyklus: explizites Starten/Beenden mit sauberem Sensor- und Service-Shutdown (kein Leerlauf-Akku) — Validated in Phase 3 / v1.0

### Active

(None — nächsten Meilenstein via `/gsd-new-milestone` planen.)

### Out of Scope

- Workout Summary / Historie (Room DB) — für v2 zurückgestellt, um das MVP schlank zu halten
- iOS — Android ist das einzige Ziel dieser Codebase
- Cloud-Sync / Accounts — nicht Teil des MVP, lokale App

## Context

- **Shipped v1.0** (2026-08-15): ~2.000 LOC Kotlin, 39 Dateien. Tech: Kotlin 2.4, Jetpack Compose (BOM 2026.06), AGP 9.3, minSdk 26, DataStore, Foreground Service (specialUse), SensorManager (STATIONARY_DETECT/PICK_UP_GESTURE-Trigger + Accelerometer-Fallback).
- Kern-Loop im Emulator verifiziert (UAT 10/10); Security-Audit: 6/6 Bedrohungen geschlossen, kein INTERNET-Permission.
- Verbindendes Design-System: `design/BRAND-SYSTEM.md` — Premium Fitness Tech / Editorial Minimalism, Dark-Screen Primary Black #0D0D0D mit Signature Lime #DFFF2F als einziger Signalfarbe, Raleway-Typografie (ersetzt die anfängliche "rote Akzente"-Annahme aus den iOS-Screenshots; ROADMAP Phase 1 trägt noch die legacy-Formulierung).
- Vorlage ist eine existierende iOS-App (nur Screenshots + Feature-Beschreibung in INFO.txt, kein Code verfügbar). Kreis-Progress-Anzeige wie in der Vorlage.
- Bekanntes Tech-Debt (aus Security-Audit/UAT): `allowBackup="true"` sollte für Release auf false; importierte Sound-Dateien akkumulieren in filesDir/sounds; Hardware-Trigger-Sensoren nur auf echten Geräten testbar (Emulator testete den Accelerometer-Fallback).

## Constraints

- **Tech stack**: Kotlin + Jetpack Compose — entschieden; Sensoren, Foreground Service und Notification-Kontrolle sind nativ am stärksten
- **Plattform**: Nur Android (min. API 26, Notification-Channels benötigt) — kein Cross-Platform
- **Performance**: Sensordaten müssen stromsparend verarbeitet werden (One-Shot-Trigger wo verfügbar, Accelerometer-Fallback mit Low-Pass-Filter; Session-Ende stoppt Sensoren komplett)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Kotlin + Jetpack Compose (nativ) | Kern der App sind Sensoren + Foreground Service + Lock-Screen-Notifications — native APIs geben hier die meiste Kontrolle | ✓ Good — alle nativen Features (Trigger-Sensoren, FGS, Chronometer-Notification) wie geplant umsetzbar |
| Neubau von Null (kein iOS-Code) | Keine Codebasis vorhanden; nur Screenshots und Feature-Beschreibung als Referenz | ✓ Good — iOS-Konzepte ließen sich 1:1 auf Android-Äquivalente mappen |
| MVP ohne Workout Summary | Kern-Loop zuerst validieren (Erkennung + Timer + Notification); Summary/Historie folgt in v2 | ✓ Good — Kern-Loop validiert, Scope schlank gehalten |
| Brand-System Lime/Black/Raleway statt "rote Akzente" | Nutzer lieferte vollständiges Design-System nach; Lime als einzige Signalfarbe | ✓ Good — konsistent durch alle 3 Phasen umgesetzt |
| One-Shot-Trigger-Sensoren + Accelerometer-Fallback, Sensitivität einstellbar | MOTION-03: Zuverlässigkeit ohne false positives im Gym | ✓ Good — Emulator-Fallback verifiziert; Realgerät-Test der Hardware-Trigger steht aus |
| Session-Ende via ACTION_STOP-Self-Stop | UAT deckte auf: Context.stopService() ist bei startForegroundService-Services ein stilles No-Op | ✓ Good — Fix in UAT verifiziert (Service + Wake-Lock + Notification sauber gestoppt) |
| Kein DI-Framework im MVP | Manuelle Singletons in Application reichen für den Scope | ✓ Good — keine Abstraktionskosten, FlowtimerApp-Wiring funktioniert |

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
*Last updated: 2026-08-15 after v1.0 milestone*
