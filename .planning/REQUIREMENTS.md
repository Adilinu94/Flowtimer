# Requirements: Flowtimer (Android) — Milestone v1.1

**Defined:** 2026-08-15
**Core Value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## v1.1 Requirements

Requirements für Meilenstein v1.1 „Dashboard, Historie & Kit-Redesign". Jede mappt auf genau eine Roadmap-Phase (Traceability unten).

### Design

- [x] **DESIGN-01**: Nutzer sieht alle Screens im neuen Kit-Design (Light-Theme, Lime-Akzent #DFFE24, Blau-Weiß-Flächen, Near-Black-Kontrastkarten) — kompletter Theme-Austausch inkl. System-Bars und Notification-Farben
- [x] **DESIGN-02**: Nutzer sieht den Timer-Screen im Kit-Layout: Kreis-Timer auf hellblauem Grund mit Lime-Ziffern, schwarze Detail-Karte mit Set-/Session-Infos, Lime-CTA
- [x] **DESIGN-03**: `design/BRAND-SYSTEM.md` ist die verbindliche Token-Quelle für alle v1.1-Screens — inkl. verifizierter Kit-Typografie und Screen-3-Texte (offene Punkte aus `design/figma/KIT-ANALYSE.md`)

### Session-Aufzeichnung

- [x] **REC-01**: Jede gestartete Session wird lokal aufgezeichnet (Room DB) — auch wenn der Prozess mitten im Workout stirbt (Write-Ahead-Recording + Recovery beim App-Start)
- [x] **REC-02**: Pro Set werden Ziel-Rest, Ist-Rest, Overtime und Trigger-Quelle (automatisch per Sensor vs. manuell) aufgezeichnet
- [x] **REC-03**: Keine Doppel-Einträge bei Rotation/Re-Subscribe; aufgezeichnete Sessions überstehen App-Neustarts vollständig

### Workout Summary

- [x] **SUM-01**: Nach „Beenden" sieht der Nutzer die Session-Zusammenfassung: Dauer, Sätze, Ø-Rest, Overtime-Bilanz
- [x] **SUM-02**: In der Summary ist Ziel-vs-Ist-Rest pro Set sichtbar (per-Set-Log)

### Historie

- [x] **HIST-01**: Nutzer wechselt über die Bottom-Navigation zwischen Timer und Verlauf
- [x] **HIST-02**: Nutzer sieht vergangene Sessions als Liste (Datum, Dauer, Sätze, Ø-Rest) und öffnet eine Detail-Ansicht (Summary-Komponente wiederverwendet)
- [x] **HIST-03**: Nutzer kann eine ganze Session aus der Historie löschen

### Dashboard

- [x] **DASH-01**: Nutzer sieht sein Wochenziel als Kreis-Ring (Sessions diese Woche / Ziel; ISO-Kalenderwoche ab Montag, lokale Zeitzone)
- [x] **DASH-02**: Nutzer kann das Wochenziel per Tap auf den Ring anpassen (Default 3, Bereich 1–7)
- [x] **DASH-03**: Nutzer sieht Stat-Cards — Sessions gesamt, Ø-Rest, Overtime-Bilanz, Streak aktuell/beste (gültige Session ≥ 2 Sätze, lokaler Kalendertag, keine Grace Days) — mit Empty States bei leerer Historie

### Onboarding

- [x] **ONB-01**: Beim ersten Start sieht der Nutzer ein 3-seitiges, überspringbares Onboarding, das den Zero-Tap-Loop erklärt (ablegen = Set, aufheben = Rest)
- [x] **ONB-02**: Die Notification-Permission (Android 13+) wird genau einmal nach dem Onboarding mit Nutzwert-Erklärung abgefragt; v1.0-Bestandsnutzer sehen das Onboarding einmalig

### Release-Polish

- [x] **POL-01**: `allowBackup=false` — die Trainings-Historie bleibt strikt lokal (Privacy-Versprechen, im selben Release wie die DB-Einführung)
- [x] **POL-02**: Importierte Sound-Dateien werden aufgeräumt (keine Akkumulation in `filesDir/sounds`)
- [x] **POL-03**: App-Icon im Kit-Design, adaptiv inkl. Monochrome-Layer (Android 13+)

## v2 Requirements

Zurückgestellt für spätere Meilensteine (nicht in aktueller Roadmap):

### Statistiken & Daten

- **STAT-01**: Zero-Tap-Anteil als Dashboard-Stat (Datenbasis wird ab v1.1 mitgeloggt — Trigger-Quelle pro Set)
- **STAT-02**: Wochenring-Verlaufscharts über Monate
- **STAT-03**: Onboarding-Replay über die Einstellungen
- **DATA-01**: Daten-Export (CSV/JSON) der Session-Historie
- **DATA-02**: Grace Days / Streak-Freezes (nur falls Realgerät-Tests Session-Verluste zeigen)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Übungs-/Gewichts-Logging | Anti-Feature: anderes Produkt (Strong/Hevy-Klon); Flowtimer ist Rest-Disziplin |
| Cloud-Sync / Accounts | Bewusst lokale App ohne INTERNET-Permission (Security-Audit v1.0) |
| Notification-Bell / Push-Benachrichtigungen | Kit-Element ohne Flowtimer-Pendant |
| Avatar / Profil | Kein Account-System |
| Duolingo-artige Streak-Mechanik (Freezes, All-or-Nothing) | Anti-Feature für Trainings-Apps; Wochenring entschärft den Druck strukturell |
| Volume-/PR-Metriken | Keine Gewichtdaten — wäre Fake-Metrik |
| Realgerät-Sensitivitäts-Tuning | Zurückgestellt bis reale Hardware-Tests möglich sind |
| Einzel-Set-Bearbeitung in der Historie | Komplexität ohne klaren Nutzen; nur ganze Sessions löschbar |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| DESIGN-01 | Phase 4 — Design-System & App-Skeleton | Complete |
| DESIGN-02 | Phase 6 — Timer-Redesign & Workout-Summary | Complete |
| DESIGN-03 | Phase 4 — Design-System & App-Skeleton | Complete |
| REC-01 | Phase 5 — Daten-Schicht & Session-Recording | Complete |
| REC-02 | Phase 5 — Daten-Schicht & Session-Recording | Complete |
| REC-03 | Phase 5 — Daten-Schicht & Session-Recording | Complete |
| SUM-01 | Phase 6 — Timer-Redesign & Workout-Summary | Complete |
| SUM-02 | Phase 6 — Timer-Redesign & Workout-Summary | Complete |
| HIST-01 | Phase 7 — Dashboard & Verlauf | Complete |
| HIST-02 | Phase 7 — Dashboard & Verlauf | Complete |
| HIST-03 | Phase 7 — Dashboard & Verlauf | Complete |
| DASH-01 | Phase 7 — Dashboard & Verlauf | Complete |
| DASH-02 | Phase 7 — Dashboard & Verlauf | Complete |
| DASH-03 | Phase 7 — Dashboard & Verlauf | Complete |
| ONB-01 | Phase 8 — Onboarding & Permissions | Complete |
| ONB-02 | Phase 8 — Onboarding & Permissions | Complete |
| POL-01 | Phase 9 — Release-Polish | Complete |
| POL-02 | Phase 9 — Release-Polish | Complete |
| POL-03 | Phase 9 — Release-Polish | Complete |
| STAT-01 | v2 — zurückgestellt | Deferred |
| STAT-02 | v2 — zurückgestellt | Deferred |
| STAT-03 | v2 — zurückgestellt | Deferred |
| DATA-01 | v2 — zurückgestellt | Deferred |
| DATA-02 | v2 — zurückgestellt | Deferred |

**Coverage:**

- v1.1 requirements: 19 total (Korrektur: zuvor als 18 gezählt — Nachzählen ergab 19: 3 DESIGN + 3 REC + 2 SUM + 3 HIST + 3 DASH + 2 ONB + 3 POL)
- Mapped to phases: 19
- Unmapped: 0

---
*Requirements defined: 2026-08-15*
*Last updated: 2026-08-15 — Traceability nach Roadmap-Erstellung (Phasen 4–9, `.planning/ROADMAP.md`)*
