# Flowtimer (Android)

## What This Is

Flowtimer ist eine Workout-Rest-Timer-App für Android. Sie nutzt die Bewegungssensoren des Smartphones, um automatisch zu erkennen, wann das Handy abgelegt wird (Set läuft) und wann es wieder aufgehoben wird (Rest beginnt) — und startet den Rest-Timer dabei völlig ohne Tippen. Zielgruppe: Kraftsportler, die zwischen Sätzen keine Zeit mit der Bedienung einer Stoppuhr verlieren wollen. Der komplette Kern-Loop ist in v1.0 geliefert und im Emulator-UAT end-to-end verifiziert.

## Core Value

Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## Current Milestone: v1.1 Dashboard, Historie & Kit-Redesign

**Goal:** Flowtimer wird vom puren Timer zur App mit Dashboard-Übersicht und Session-Historie — komplett neu designt nach dem UI-Kit-Screenshot — und release-fertig gepolished.

**Target features:**

- Design-System-Austausch nach UI-Kit (Lime #DFFE24, Hellblau-Flächen, Near-Black-Kontrastkarten; Light-Theme)
- Timer-Screen-Redesign im Kit-Layout (Kreis-Timer mit Lime-Ziffern, schwarze Detail-Karte, Lime-CTA)
- Dashboard/Home mit Wochenziel-Ring und Stat-Cards (Sessions, gesamt/Ø-Rest, Overtime, Streaks)
- Workout Summary nach „Beenden" (Session-Zusammenfassung)
- Session-Historie (Room DB, rein lokal) mit Bottom-Navigation Timer ↔ Verlauf
- Onboarding für den Zero-Tap-Loop („Get started", Page-Dots)
- Release-Polish (allowBackup=false, Sound-Datei-Aufräumen, App-Icon im neuen Design)

**Design-Quelle:** Screenshot-Referenz `design/figma/kit-preview.webp`, Analyse in `design/figma/KIT-ANALYSE.md` (gemessene Tokens, Screen-Strukturen, Funktions-Mapping). Kein Figma-Live-Zugang gewünscht.

## Requirements

### Validated

- [x] Dark-Theme-UI + manuelle Timer-Steuerung + Custom Rest-Presets — Validated in Phase 1
- [x] Rest-Timer läuft im Hintergrund weiter (Foreground Service) + Sperrbildschirm-Notification (Chronometer + Aktionen) — Validated in Phase 2
- [x] Haptik & Sound-Signal (Vibration + Chime, nur über Bluetooth) — Validated in Phase 2
- [x] Automatische Set-/Rest-Erkennung: Handy ablegen zum Trainieren, aufheben zum Resten — Validated in Phase 3 / v1.0
- [x] Overtime-Tracking: Überschreitung der Ziel-Restzeit wird erfasst und angezeigt (pro Set zurückgesetzt) — Validated in Phase 3 / v1.0
- [x] Session-Lebenszyklus: explizites Starten/Beenden mit sauberem Sensor- und Service-Shutdown (kein Leerlauf-Akku) — Validated in Phase 3 / v1.0

### Active

- [ ] Design-System-Austausch nach UI-Kit (Tokens, Light-Theme, BRAND-SYSTEM.md neu) — v1.1
- [ ] Timer-Screen-Redesign im Kit-Layout (schwarze Detail-Karte, Lime-CTA) — v1.1
- [ ] Dashboard/Home: Wochenziel-Ring + Stat-Cards + Streaks — v1.1
- [ ] Workout Summary nach Session-Ende — v1.1
- [ ] Session-Historie (Room DB, lokal) + Bottom-Navigation — v1.1
- [ ] Onboarding für den Zero-Tap-Loop — v1.1
- [ ] Release-Polish (allowBackup=false, Sound-Cleanup, App-Icon) — v1.1

### Out of Scope

- Realgerät-Sensitivitäts-Tuning — verschoben, bis Tests auf echter Hardware möglich sind (Emulator kann nur den Accelerometer-Fallback validieren)
- Kit-Funktionen ohne Flowtimer-Pendant: Notification-Bell (keine Push-Benachrichtigungen), Avatar/Profil (kein Account), Aufgaben-/Todo-Verwaltung (Workout-Fokus) — bewusst nicht übernommen
- iOS — Android ist das einzige Ziel dieser Codebase
- Cloud-Sync / Accounts — lokale App ohne INTERNET-Permission

## Context

- **Shipped v1.0** (2026-08-15): ~2.000 LOC Kotlin, 39 Dateien. Tech: Kotlin 2.4, Jetpack Compose (BOM 2026.06), AGP 9.3, minSdk 26, DataStore, Foreground Service (specialUse), SensorManager (STATIONARY_DETECT/PICK_UP_GESTURE-Trigger + Accelerometer-Fallback).
- Kern-Loop im Emulator verifiziert (UAT 10/10); Security-Audit: 6/6 Bedrohungen geschlossen, kein INTERNET-Permission.
- Verbindendes Design-System: `design/BRAND-SYSTEM.md` — Premium Fitness Tech / Editorial Minimalism, Dark-Screen Primary Black #0D0D0D mit Signature Lime #DFFF2F als einziger Signalfarbe, Raleway-Typografie (ersetzt die anfängliche "rote Akzente"-Annahme aus den iOS-Screenshots; ROADMAP Phase 1 trägt noch die legacy-Formulierung).
- Vorlage ist eine existierende iOS-App (nur Screenshots + Feature-Beschreibung in INFO.txt, kein Code verfügbar). Kreis-Progress-Anzeige wie in der Vorlage.
- **v1.1-Design-Referenz:** UI-Kit-Screenshot (`design/figma/kit-preview.webp`, 3 Screens: Onboarding/Dashboard/Timer) — Analyse mit gemessenen Tokens und Funktions-Mapping in `design/figma/KIT-ANALYSE.md`. Ersetzt das bisherige Brand-System (Lime bleibt als Akzent erhalten, Theme wird hell). Screen-3-Texte und Typografie sind in der Design-Phase zu verifizieren.
- Bekanntes Tech-Debt (aus Security-Audit/UAT): `allowBackup="true"` sollte für Release auf false; importierte Sound-Dateien akkumulieren in filesDir/sounds; Hardware-Trigger-Sensoren nur auf echten Geräten testbar (Emulator testete den Accelerometer-Fallback). → v1.1 Release-Polish.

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
| v1.1: Kit-Design (Screenshot-Referenz) ersetzt Lime/Black/Raleway-System komplett | Nutzer entschied sich für vollständige Design-Übernahme inkl. Light-Theme; Kit-Lime #DFFE24 ≈ bisheriges #DFFF2F, Kern-Signalfarbe bleibt also erhalten | ⏳ v1.1 — in Umsetzung (Analyse: `design/figma/KIT-ANALYSE.md`) |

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
*Last updated: 2026-08-15 — Milestone v1.1 gestartet (Dashboard, Historie & Kit-Redesign)*
