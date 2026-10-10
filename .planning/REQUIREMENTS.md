# Requirements: Flowtimer (Android) — Milestone v3.0 Nothing-Redesign

**Defined:** 2026-10-10
**Core Value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

## v3.0 Requirements

Requirements für Meilenstein v3.0 „Nothing-Redesign". Jede mappt auf genau eine Roadmap-Phase (Traceability unten). Der Zero-Tap-Core-Loop (Sensor → Timer → Notification → Recording) bleibt in allen Phasen funktional unverändert — Redesign ist rein visuell + Motion.

### Dark Contract

- [ ] **ND-DARK-01**: Nutzer sieht alle Screens im Nothing-Dark-System: OLED-Schwarz `#000000`, Surfaces `#111111`/`#1A1A1A`, Borders `#222222`/`#333333`, 4 Graustufen als Hierarchie
- [ ] **ND-DARK-02**: Weiß ist das Standard-Signal (Primary-CTA weiße Pill mit schwarzem Text, aktiver Nav-Zustand, Countdown im Normalzustand); Lime ist vollständig entfernt
- [ ] **ND-DARK-03**: Rot `#D71921` erscheint nur als Interrupt: Overtime-Phase, Fehler-States, destruktive Aktionen — nie als Dekor
- [ ] **ND-DARK-04**: Statusfarben (grün/gelb/rot) kodieren nur Datenwerte (PR, Ziel-Fortschritt), angewendet auf den Wert selbst, nie auf Hintergründe

### Typografie

- [ ] **ND-TYPE-01**: Doto rendert den Rest-Countdown als Hero (72–96sp, 36sp+ Minimum), nie Fließtext
- [ ] **ND-TYPE-02**: Space Grotesk trägt alle UI-Texte (Titel, Body, Buttons); Space Mono trägt alle Zahlen und alle Labels in ALL CAPS mit Tracking
- [ ] **ND-TYPE-03**: Pro Screen gelten max 3 Größen und 2 Weights; Labels sind immer Space Mono ALL CAPS 11–12sp
- [ ] **ND-TYPE-04**: Satoshi ist vollständig ersetzt (Fonts, `FlowtimerTypography`, Ressourcen); keine Satoshi-Referenz bleibt zurück

### Instrumenten-Stage

- [ ] **ND-STAGE-01**: Nutzer sieht im REST-Zustand den Doto-Countdown als Hero-Zahl mit Einheit, darunter einen segmentierten Balken (diskrete Blöcke, 2px Gaps, eckig) plus numerischen Readout
- [ ] **ND-STAGE-02**: Der Balken füllt sich pro Sekunde hart (kein Sweep); die letzte Phase und Overtime sind rot; pausiert friert sichtbar ein
- [ ] **ND-STAGE-03**: Der „Einrast-Moment" existiert als Signature-Interaction: Ablegen = 120ms Invert + `[SET NN FIXIERT]` in Dot-Matrix + Doppel-Tick; Aufheben = Tick-Reset des Balkens + Rest-Start — unter 1s, unterbrechbar, mit Reduced-Motion-Fallback (reiner Crossfade)
- [ ] **ND-STAGE-04**: WORK zeigt Übungsname + `SET n/m` als Hero, Gewicht/Wdh als `< WERT >`-Stepper-Rows, Trust-Zone unten gepinnt (Sensor-bereit + Anker-Warnung)
- [ ] **ND-STAGE-05**: DONE zeigt `FERTIG.` in Doto, 3 Count-up-Stat-Rows, PR-Zeilen mit 2px-Rot-Akzent statt Badges

### Listen-Redesign

- [ ] **ND-LIST-01**: Home zeigt oben Datum/Fakt in Mono-Caps (kein Greeting), einen Hero-Wert (Streak in Doto), weiße Trainings-Pill und Übungen als Divider-Liste (Name + Muskel links, Wert + `[PR]`-Tag rechts)
- [ ] **ND-LIST-02**: Übungen/Builder/Verlauf nutzen Divider-Rows statt Cards; Muskelgruppen und Perioden als technische Segmented Controls (max 4 Segmente, aktiv = invertiert)
- [ ] **ND-LIST-03**: PR-History und Set-Rows rendern als Tabelle (Zahlen rechts in Mono, keine Zebra-Streifen, aktive Zeile mit 2px-Akzent)
- [ ] **ND-LIST-04**: Leere Zustände sind zentriert mit 1 Satz + optionaler Dot-Matrix-Grafik (keine Maskottchen); Laden zeigt `[LADE …]` + Segment-Spinner; Fehler zeigen rote Border + `[FEHLER: …]`

### Shell (Settings, Dock, Notification)

- [ ] **ND-SHELL-01**: Settings sind auf mechanische Rows verdichtet: Rest-Start/Sensitivität als Segmented Controls, Mindest-Satzdauer als `< NS >`-Stepper, physische Switches, Inline-Status (`[GESPEICHERT]`), ent-technisierte Diagnose
- [ ] **ND-SHELL-02**: ActiveSessionDock ist eine Divider-Row mit pulsierendem Punkt + Mono-Countdown + zwei Text-Aktionen
- [ ] **ND-SHELL-03**: Notification nutzt Weiß als Akzent (statt Lime), Overtime als Rot-Vollfläche; ProgressStyle-Segmente bleiben erhalten
- [ ] **ND-SHELL-04**: Der `280`-Preset-Wert ist geklärt (fix auf `240` oder begründet); Presets rendern als Segmented Control

### Glas-System

- [ ] **ND-GLASS-01**: Glas existiert nur noch auf der Navigations-Schicht (Tab-Bar, Dock, Overlays) — nie auf Content-Cards; Content trennt per 1px-Border statt Blur
- [ ] **ND-GLASS-02**: Glas-Tokens (Alpha, Tint, Border) sind ans Nothing-System angepasst (flach, monochrom, kein Farb-Bloom); Fallback ohne Blur (API <33) ist visuell identisch
- [ ] **ND-GLASS-03**: Alle bisherigen `GlassSurface`-Verwendungen sind auditiert: Nav-Layer behalten, Content-Layer auf Surface+Border umgestellt

### Light-Mode

- [ ] **ND-LIGHT-01**: Light-Mode ist gleichwertig designt (technisches Manual: `#F5F5F5`-Papier, schwarze Tinte, weiße Cards `#FFFFFF` ohne Schatten) — kein invertiertes Dark
- [ ] **ND-LIGHT-02**: Alle ND-DARK/ND-STAGE/ND-LIST/ND-SHELL/ND-GLASS-Verträge gelten im Light-Mode mit gespiegelten Tokens (identische Fonts, Spacing, Formen, Rot-Interrupt)
- [ ] **ND-LIGHT-03**: Kein heller Blitz beim Kaltstart im Dark-Mode (Splash/Start-Theme folgt der gespeicherten Präferenz)

### Motion-System

- [ ] **ND-MOTION-01**: Alle Animationen beantworten „Was hat sich geändert?" — 150–250ms micro, 300–400ms Transitions, ease-out, Opacity statt Position, kein Spring/Bounce, kein gestaffeltes Fade-up
- [ ] **ND-MOTION-02**: Zahlen rollen per `AnimatedContent`/numeric-Transition (vorhandene `RollingNumber` wiederverwendet); letzte 10s Ziffern-Puls, letzte 3s Tick-Haptik, 0s Freeze + Success-Haptik
- [ ] **ND-MOTION-03**: Reduced Motion ersetzt jede Bewegung durch Crossfade; Haptik und Information bleiben erhalten

## v4 Requirements

Zurückgestellt für spätere Meilensteine (nicht in aktueller Roadmap):

### Ausbau

- **ND-PLUS-01**: Segment-Ring (60/90/120 Segmente à 1s) als Alternative zum Einzelbogen — nach Geräte-UAT einsortieren (V3 §0.4/O4)
- **ND-PLUS-02**: M3-Expressive-Motion-Mapping der Motion-Presets bei erhaltenem visuellem Ergebnis (V4 §3.10)
- **ND-PLUS-03**: Glance-Widget mit laufender Restzeit (V4 §3.6, Widget-Teil offen)
- **ND-PLUS-04**: Screenshot-Matrix (Roborazzi/Paparazzi) für hell/dunkel × Font-Scale × Reduced-Motion (V4 §2.8-Rest)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Funktionale Änderungen an Sensor/Service/Recording | Redesign ist rein visuell; Zero-Tap-Loop, Trigger-Pipeline, Write-Ahead-Recording bleiben unangetastet |
| 4-Tab-Struktur ändern | Bewusst entschieden (V3 §0.2): Heute / Übungen / Bauen / Fortschritt bleiben |
| Session-Signatur-PNG / Trophäen | Gestrichen (V3 §0.2): DONE-Screen trägt Kennzahlen bereits |
| Smart Progression | Entfernt (V4 E2) — kein Comeback im Redesign |
| Neue Screens/Features | Keine neuen Produktfähigkeiten; nur Neugestaltung des Bestehenden |
| Cloud-Sync / Accounts | Weiterhin lokale Offline-App ohne INTERNET-Permission |
| iOS | Android bleibt das einzige Ziel |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| ND-DARK-01 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-DARK-02 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-DARK-03 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-DARK-04 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-TYPE-01 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-TYPE-02 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-TYPE-03 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-TYPE-04 | Phase 17 — Nothing Dark Contract + Fonts | Pending |
| ND-STAGE-01 | Phase 18 — Instrumenten-Stage | Pending |
| ND-STAGE-02 | Phase 18 — Instrumenten-Stage | Pending |
| ND-STAGE-03 | Phase 18 — Instrumenten-Stage | Pending |
| ND-STAGE-04 | Phase 18 — Instrumenten-Stage | Pending |
| ND-STAGE-05 | Phase 18 — Instrumenten-Stage | Pending |
| ND-LIST-01 | Phase 19 — Listen-Screens | Pending |
| ND-LIST-02 | Phase 19 — Listen-Screens | Pending |
| ND-LIST-03 | Phase 19 — Listen-Screens | Pending |
| ND-LIST-04 | Phase 19 — Listen-Screens | Pending |
| ND-SHELL-01 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-SHELL-02 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-SHELL-03 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-SHELL-04 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-GLASS-01 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-GLASS-02 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-GLASS-03 | Phase 20 — Shell (Settings, Dock, Notification) | Pending |
| ND-LIGHT-01 | Phase 21 — Light-Mode + Motion-Finish | Pending |
| ND-LIGHT-02 | Phase 21 — Light-Mode + Motion-Finish | Pending |
| ND-LIGHT-03 | Phase 21 — Light-Mode + Motion-Finish | Pending |
| ND-MOTION-01 | Phase 21 — Light-Mode + Motion-Finish | Pending |
| ND-MOTION-02 | Phase 21 — Light-Mode + Motion-Finish | Pending |
| ND-MOTION-03 | Phase 21 — Light-Mode + Motion-Finish | Pending |

**Coverage:**

- v3.0 requirements: 30 total (4 DARK + 4 TYPE + 5 STAGE + 4 LIST + 4 SHELL + 3 GLASS + 3 LIGHT + 3 MOTION)
- Mapped to phases: 30
- Unmapped: 0

---
*Requirements defined: 2026-10-10*
*Last updated: 2026-10-10 after initial definition*
