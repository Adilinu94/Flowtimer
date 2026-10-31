# Flowtimer (Android)

## What This Is

Flowtimer ist eine Workout-Rest-Timer-App für Android. Sie nutzt die Bewegungssensoren des Smartphones, um automatisch zu erkennen, wann das Handy abgelegt wird (Set läuft) und wann es wieder aufgehoben wird (Rest beginnt) — und startet den Rest-Timer dabei völlig ohne Tippen. Zielgruppe: Kraftsportler, die zwischen Sätzen keine Zeit mit der Bedienung einer Stoppuhr verlieren wollen. Der komplette Kern-Loop ist in v1.0 geliefert und im Emulator-UAT end-to-end verifiziert.

## Core Value

Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## Current Milestone: v3.0 Nothing-Redesign

**Goal:** Flowtimer erhält eine komplette UI-Überarbeitung im Nothing-Design-System — Dark-first, Dot-Matrix-Timer, Instrumenten-Ästhetik — bei unverändertem Zero-Tap-Core-Loop.

**Target features:**

- Nothing Dark Contract: OLED-Schwarz, Weiß als Standard-Signal, Rot #D71921 nur für Überzeit/Alarm/Destruktiv
- Font-Stack: Doto (nur Timer-Hero), Space Grotesk (UI), Space Mono (Zahlen/Labels, ALL CAPS)
- Session-Stage im Instrumenten-Stil: Doto-Countdown + segmentierter Balken, „Einrast-Moment" als Signature-Interaction
- Listen-Screens mit Dividers statt Card-Stacks (Home, Übungen, Builder, Verlauf, DONE)
- Settings verdichtet (Segmented Controls, Stepper, Inline-Status), Dock + Notification im Nothing-Stil
- Glas-Optik verbessert und ans Nothing-System angepasst (statt entfernt)
- Light-Mode als gleichwertiger zweiter Modus (technisches Manual #F5F5F5)

**Design-Quellen:** Nothing Design Skill (`G:\AI Agentur\app-designer\App Designer\nothing-design-skill-main\nothing-design\`), App-Designer-Prozess (Konzept → 3 Richtungen → Signature), Richtung 1 „Messinstrument" gewählt; `design/V3-REDESIGN.md` / `design/V4-UMBAU.md` bleiben technische Basis.

## Requirements

### Validated

- [x] Dark-Theme-UI + manuelle Timer-Steuerung + Custom Rest-Presets — Validated in Phase 1
- [x] Rest-Timer läuft im Hintergrund weiter (Foreground Service) + Sperrbildschirm-Notification (Chronometer + Aktionen) — Validated in Phase 2
- [x] Haptik & Sound-Signal (Vibration + Chime, nur über Bluetooth) — Validated in Phase 2
- [x] Automatische Set-/Rest-Erkennung: Handy ablegen zum Trainieren, aufheben zum Resten — Validated in Phase 3 / v1.0
- [x] Overtime-Tracking: Überschreitung der Ziel-Restzeit wird erfasst und angezeigt (pro Set zurückgesetzt) — Validated in Phase 3 / v1.0
- [x] Session-Lebenszyklus: explizites Starten/Beenden mit sauberem Sensor- und Service-Shutdown (kein Leerlauf-Akku) — Validated in Phase 3 / v1.0
- [x] Design-System-Austausch nach UI-Kit (Tokens, Light-Theme, BRAND-SYSTEM.md neu) — Validated in Phase 4 / v1.1
- [x] Timer-Screen-Redesign im Kit-Layout (schwarze Detail-Karte, Lime-CTA) — Validated in Phase 6 / v1.1
- [x] Dashboard/Home: Wochenziel-Ring + Stat-Cards + Streaks — Validated in Phase 7 / v1.1
- [x] Workout Summary nach Session-Ende — Validated in Phase 6 / v1.1
- [x] Session-Historie (Room DB, lokal) + Bottom-Navigation — Validated in Phases 5+7 / v1.1
- [x] Onboarding für den Zero-Tap-Loop — Validated in Phase 8 / v1.1
- [x] Release-Polish (allowBackup=false, Sound-Cleanup, App-Icon) — Validated in Phase 9 / v1.1
- [x] Trainings-Tracking: Übungen (Name + Muskelgruppe), Session mit Gewicht/Wdh-Steppern, Verlauf mit PRs/Targets, Builder, Settings — Validated in Phases 11–16 / v2.0
- [x] V4-Plattformumbau: targetSdk 37, FGS-Vordergrundstart, R8-Release, Dock, Pause/Resume, i18n-Swap, RestTiming, adaptives Layout, Gyro-Put-Down — Validated 2026-09-13 / v2.x

### Active

- [ ] Nothing Dark Contract (ND-DARK): OLED-Schwarz, Weiß-Signal, Rot nur für Überzeit/Alarm — v3.0
- [ ] Nothing Font-Stack (ND-TYPE): Doto-Timer-Hero, Space Grotesk UI, Space Mono Zahlen/Labels — v3.0
- [ ] Instrumenten-Stage (ND-STAGE): Doto-Countdown + Segment-Balken + Einrast-Moment — v3.0
- [ ] Listen-Redesign (ND-LIST): Divider-Listen statt Card-Stacks auf allen Screens — v3.0
- [ ] Settings + Dock + Notification (ND-SHELL): verdichtete Settings, Nothing-Dock, angepasste Notification — v3.0
- [ ] Glas verbessert (ND-GLASS): Glas-Optik ans Nothing-System angepasst — v3.0
- [ ] Light-Mode gleichwertig (ND-LIGHT): technisches Manual #F5F5F5 als zweiter Modus — v3.0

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
- **v2.0 (2026-08-19 bis 2026-08-24, off-book):** Trainings-Tracking ohne Seed — Übungen selbst anlegen (Name + deutsche Muskelgruppe), Session mit Gewicht/Wdh-Steppern + PR-live, Verlauf mit PRs/Targets/Wochenziel-Ring/Streak, Builder mit PlanStore-Draft, Settings mit Auto-Toggle + „Alle Daten löschen". Build + 51 Unit-Tests grün; Geräte-UAT weiter ausstehend.
- **V3/V4 (2026-09-13):** `design/V3-REDESIGN.md` („Distance-First, Trust-First", Dark-First, Stage-Prinzip) + `design/V4-UMBAU.md` (Wellen 1–3 umgesetzt: 165 Tests, targetSdk 37, Dock, Pause/Resume, i18n DE/EN, Gyro-Put-Down, adaptives Layout). Offene Reste: Screenshot-Matrix, M3-Expressive (nachrangig), Geräte-UAT, signiertes Release. Die Nothing-Neugestaltung baut darauf auf, ersetzt aber das visuelle System (Lime → Weiß/Rot, Satoshi → Grotesk/Mono/Doto).
- **v3.0 Design-Entscheidungen (Nutzer, 2026-10-10):** Dark-first, dann Light gleichwertig. Doto für den Timer ja. Glas-Optik nicht entfernen, sondern verbessern und ans Nothing-System anpassen.
- **v4.0 (2026-10-30 bis 2026-10-31):** Rest-Musik-Wellen 1-4 (Phasen 22-25) umgesetzt: Bibliothek, Analyse, Drop-Wiedergabe, Rest-Karte und Settings-Sektion. Welle 5 (Härtung, Phase 26) und der Geräte-UAT bleiben offen.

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
| v2.0: Kein Seed, keine Medien — Nutzer legt Übungen selbst an (Name + Muskelgruppe DE) | Bauplan-Seed (~970 Übungen) reversed 2026-08-19; kein Coil, keine GIFs — schlanke Offline-App | ✓ Good — umgesetzt in Phasen 11–16 |
| V3: Dark-First, Stage-Prinzip, Distance-First/Trust-First | Designabsicht `design/V3-REDESIGN.md`; 4 Tabs bleiben, Session-Signatur-PNG gestrichen | ✓ Good — Basis für v3.0 |
| V4: Adaptiv ≥600dp, targetSdk 37, FGS-Vordergrundstart | Plattform-Analyse `design/V4-UMBAU.md`, Wellen 1–3 umgesetzt | ✓ Good — technische Basis steht |
| v3.0: Nothing-Redesign Richtung „Messinstrument", Dark-first, Doto-Timer, Glas verbessert behalten | Nutzer-Entscheid 2026-10-10; Lime→Weiß/Rot, Satoshi→Grotesk/Mono/Doto; Zero-Tap-Loop unverändert | — Pending — in Umsetzung |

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
*Last updated: 2026-10-31 — v4.0 Phase 25 (UI-Feinschliff) abgeschlossen; v3.0-UAT weiterhin offen*
