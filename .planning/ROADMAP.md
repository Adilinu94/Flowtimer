# Roadmap: Flowtimer (Android)

## Milestones

- ✅ **v1.0 MVP** — Phases 1-3 (shipped 2026-08-15)
- ✅ **v1.1 Dashboard, Historie & Kit-Redesign** — Phases 4-9 (shipped 2026-08-16)
- ✅ **v2.0 Trainings-Tracking** — Phases 11-16 (code komplett 2026-08-24, off-book; V4-Plattformumbau 2026-09-13; Bauplan: `milestones/v2.0-BAUPLAN.md`)
- 🚧 **v3.0 Nothing-Redesign** — Phases 17-21 (geplant)
- 🚧 **v4.0 Rest-Musik mit Drop-Synchronisation** — Phases 22-26 (Phases 22-25 komplett, Geräte-UAT offen; Bauplan: [docs/BAUPLAN_REST_MUSIK_DROP_SYNC_2026-10-30.md](../docs/BAUPLAN_REST_MUSIK_DROP_SYNC_2026-10-30.md))

## Phases

<details>
<summary>✅ v1.0 MVP (Phases 1-3) — SHIPPED 2026-08-15</summary>

- [x] Phase 1: App-Grundgerüst & manueller Timer (2/2 plans) — completed 2026-08-15
- [x] Phase 2: Foreground Service & Lock-Screen-Notification (2/2 plans) — completed 2026-08-15
- [x] Phase 3: Motion-Erkennung & Session-Polish (3/3 plans) — completed 2026-08-15

Voller Phasen-Verlauf (Goals, Success Criteria, Decisions): siehe
[.planning/milestones/v1.0-ROADMAP.md](./milestones/v1.0-ROADMAP.md)

</details>

### v1.1 „Dashboard, Historie & Kit-Redesign" (Phases 4-9)

- [x] **Phase 4: Design-System & App-Skeleton** — Kit-Tokens als verbindliche Quelle, kompletter Theme-Austausch auf Light, Bottom-Navigation-Skeleton und Room-Gradle-Setup inkl. Smoke-Test (completed 2026-08-16)
- [x] **Phase 5: Daten-Schicht & Session-Recording** — Room-DB und robustes Recording im TimerEngine (Write-Ahead, Recovery, duplikatfrei): die Datenbasis für Summary, Historie und Dashboard (completed 2026-08-16)
- [x] **Phase 6: Timer-Redesign & Workout-Summary** — Timer-Screen im Kit-Layout (Kreis-Timer mit Lime-Ziffern, schwarze Detail-Karte, Lime-CTA) plus Session-Zusammenfassung direkt nach „Beenden" (completed 2026-08-16)
- [x] **Phase 7: Dashboard & Verlauf** — Wochenziel-Ring (editierbar), Stat-Cards mit Streaks und komplette Session-Historie (Liste, Detail, Löschen) über die Bottom-Navigation (completed 2026-08-16)
- [x] **Phase 8: Onboarding & Permissions** — 3-seitiges, überspringbares Onboarding für den Zero-Tap-Loop inkl. einmaliger Notification-Permission-Abfrage nach dem Onboarding (completed 2026-08-16)
- [x] **Phase 9: Release-Polish** — allowBackup=false, Sound-Datei-Cleanup, Kit-App-Icon mit Monochrome-Layer und End-QA (completed 2026-08-16)

### v2.0 „Trainings-Tracking" (Phases 11-16)

Detaillierter Bauplan: [.planning/milestones/v2.0-BAUPLAN.md](./milestones/v2.0-BAUPLAN.md)

- [x] **Phase 11: Daten + Domain** — Schema v3 (exercises/set_logs/sessions/session_sets/targets), KEIN Seed (Übung = Name + Muskelgruppe), PR/Streak/WeekAgg/Session-Engine + Tests (29 grün) — abgeschlossen 2026-08-19
- [x] **Phase 12: Übungsliste + Detail** — Suche + Muskel-Filter (deutsch), eigene Übungen anlegen/löschen, PR-Badges — implementiert + On-Device-UAT grün
- [x] **Phase 13: Session** — Gewicht/Wdh-Stepper, PR live, Rest-Timer (Service/Notification), Auto-Modus (A) — implementiert + Build/33 Tests grün (On-Device-UAT ausstehend)
- [x] **Phase 14: Verlauf/Progress** — PRs, Targets, Wochenziel-Ring, Streak, Historie (ohne Volume-Chart) — implementiert + Build/33 Tests grün (On-Device-UAT ausstehend)
- [x] **Phase 15: Builder + Settings** — BuilderScreen (Reihenfolge/Set-Stepper/Name/Picker), PlanStore-Draft in TimerPreferences, Auto-Modus-Toggle + „Alle Daten löschen" (2-Tap) in Settings — abgeschlossen 2026-08-24 (Build + Unit-Tests grün)
- [x] **Phase 16: Polish + QA** — Alt-Code geräumt (TimerScreen/SummaryScreen/PresetSelector/HistoryPlaceholder + tote Strings), statische QA (Permissions unverändert, kein INTERNET) — abgeschlossen 2026-08-24; V4-Umbauwellen 1–3 (2026-09-13) + Konsolidierung (2026-08-29): 165 Tests, targetSdk 37, Dock, Pause/Resume, i18n, Gyro, adaptives Layout — **Geräte-UAT weiter ausstehend** (kein Gerät verbunden)

### v3.0 „Nothing-Redesign" (Phases 17-21)

Design-System: Nothing Skill (OLED-Schwarz, Weiß-Signal, Rot-Interrupt, Doto/Space Grotesk/Space Mono, segmentierte Balken, 3-Layer-Hierarchie). Richtung: „Messinstrument" (App-Designer). Nutzer-Entscheidungen 2026-10-10: Dark-first → Light gleichwertig; Doto-Timer ja; Glas verbessert behalten. Zero-Tap-Loop bleibt funktional unverändert — alle Phasen sind rein visuell + Motion.

- [ ] **Phase 17: Nothing Dark Contract + Fonts** — Token-Layer (OLED, Weiß, Rot), Font-Bundling (Doto/Grotesk/Mono), Typo-Skala, Satoshi-Entfernung, Dark-Mode-Default + Splash ohne Hell-Blitz
- [ ] **Phase 18: Instrumenten-Stage** — REST mit Doto-Hero + Segment-Balken, Einrast-Moment (Signature), WORK mit Stepper-Rows + gepinnter Trust-Zone, DONE mit Doto + Stat-Rows
- [ ] **Phase 19: Listen-Screens** — Home (Mono-Datum, Doto-Streak, Divider-Übungsliste), Übungen/Builder/Verlauf als Divider-Listen + Segmented Controls, Tabellen für PR/Set-Rows, Nothing-State-Patterns
- [ ] **Phase 20: Shell (Settings, Dock, Notification)** — Settings verdichtet, Dock als Divider-Row, Notification Weiß/Rot, 280-Preset geklärt, Glas-System angepasst (nur Nav-Layer)
- [ ] **Phase 21: Light-Mode + Motion-Finish** — Light-Mode gleichwertig, Motion-System (250/400ms, ease-out, numerisch, Puls/Tick), Reduced-Motion-Fallback, End-QA (Build/Tests/Lint, Kontrast-Checks)

### v4.0 „Rest-Musik mit Drop-Synchronisation" (Phases 22-26)

Bauplan: [docs/BAUPLAN_REST_MUSIK_DROP_SYNC_2026-10-30.md](../docs/BAUPLAN_REST_MUSIK_DROP_SYNC_2026-10-30.md)

In der Pause läuft ein Song vom Handy; der zuvor markierte Drop endet exakt mit dem Countdown, und die Auswahl kommt danach wieder. Die fünf Phasen entsprechen den Wellen aus §10 des Bauplans — die Requirements-IDs und die Success Criteria entstehen in der Phasenplanung.

- [x] **Phase 22: Fundament (Welle 1)** — Modul `:audio-core` (leer, kompilierend), Room v10 + Migration `9→10` + `10.json`, DataStore-Keys, `TrackImporter` (kopieren, Dauer lesen, ohne Analyse), Bibliotheks-Screen ohne Editor — completed 2026-10-30
- [x] **Phase 23: Analyse (Welle 2)** — Wellenform, Bass-Split, Frame-Energie, Drop-Erkennung + Verfeinerung, synthetische Fixtures, Analyse beim Import mit Fortschritt, Editor ohne Vorhören — completed 2026-10-30 (Dekodierpfad nur kompiliert, Geräte-UAT offen)
- [x] **Phase 24: Wiedergabe (Welle 3)** — ExoPlayer, Audio-Fokus, Orchestrator, `FlowtimerApp`-Wiring, Latenz-Offset, Vorhören im Editor (completed 2026-10-30)
- [x] **Phase 25: UI-Feinschliff (Welle 4)** — Rest-Karte, Settings-Sektion, Moduswechsel, Hinweis-Zustände, Dark/Light, reduzierte Bewegung (completed 2026-10-31)
- [ ] **Phase 26: Härtung (Welle 5)** — Messung der realen Abweichung, Manifest/FGS-Typ, Prozess-Tod, Fokusverlust, defekte Dateien, sehr lange Songs (2 Pläne, ausgeführt 2026-10-31; Messung -9 ms und Prozess-Tod bestanden, Fokusverlust/Kopfhörer/zweites Gerät offen)

**Vorbedingung erfüllt:** Der Bauplan verlangt für Welle 1 den Quick-Task `261026-2A` (Room v8→v9). Er ist gelandet — `SessionDb` steht auf `version = 9`, `9.json` ist exportiert.

**Verhältnis zu v3.0:** v4.0 läuft seit 2026-10-30 (Phases 22-26 ausgeführt, Phase 26 Checkpoint offen). Der aktive Meilenstein bleibt v3.0 (Phases 17-21), bis er abgeschlossen ist; der v4.0-Geräte-UAT läuft parallel.

## Phase Details

### Phase 4: Design-System & App-Skeleton

**Goal**: Die App erscheint vollständig im neuen Kit-Design (Light-Theme), und alle Folge-Phasen bauen auf einer verbindlichen Token-Quelle und fertigen Gradle-/Navigations-Fundament auf
**Mode**: mvp-style execution
**Depends on**: Nothing (erste Phase des Meilensteins — baut auf geliefertem v1.0 auf)
**Requirements**: DESIGN-01, DESIGN-03
**Success Criteria** (what must be TRUE):

  1. Nutzer sieht alle bestehenden v1.0-Screens (Timer, Settings) im hellen Kit-Design — Light-Theme, Lime-Akzent #DFFE24, Blau-Weiß-Flächen, Near-Black-Kontrastkarten; kein Rest des alten Dark-Themes
  2. System-Bars, Edge-to-Edge-Hintergrund und Notification-Farben passen zum neuen hellen Theme
  3. Der Zero-Tap-Loop funktioniert nach dem Theme-Austausch unverändert (ablegen = Set, aufheben = Rest) — Core-Value-Regressionstest bleibt grün
  4. `design/BRAND-SYSTEM.md` ist als verbindliche Token-Quelle neu gefasst: Kit-Typografie und Screen-3-Texte verifiziert, offene Punkte aus `design/figma/KIT-ANALYSE.md` geschlossen
  5. Nutzer sieht die Bottom-Navigation mit den Tabs „Timer" und „Verlauf" (Verlauf als Platzhalter; funktionaler Ausbau in Phase 7)

**Plans**: 7 plansPlans:
**Wave 1**

- [x] 04-01-PLAN.md — Kit-Token-Layer: Satoshi-Fonts, FlowtimerColors/Typography-Neubau, M3-Theme-Bridge, helles Window-Theme (Welle 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 04-02-PLAN.md — Komponenten-Restyle: CountdownRing-Kit-Geometrie (D-57/D-58), Buttons/Pills auf Kit-Tokens (Welle 2)
- [x] 04-03-PLAN.md — Screen-Restyle (Timer/Settings), String-Ressourcen, Edge-to-Edge Light, Notification-Lime-Konstante (Welle 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 04-04-PLAN.md — Bottom-Nav-Skeleton, Verlauf-Empty-State, Tab-Icons + planübergreifendes Compile-Gate (Welle 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 04-05-PLAN.md — Room-Gradle-Fundament (Room 3.0.1/KSP 2.3.11) + Smoke-Test mit Schema-Export (Welle 4)
- [x] 04-06-PLAN.md — BRAND-SYSTEM.md-Neubau, F-3 Screen-3-Textverifikation, F-4 Maßverifikation (Welle 4)

**Wave 5** *(blocked on Wave 4 completion)*

- [x] 04-07-PLAN.md — End-Audit „kein Dark-Rest", Permission-Diff, Zero-Tap-UAT-Checkpoint (Welle 5) — Audit CLEAN; UAT-Checkpoint brachte 4 Change Requests (2 sofort umgesetzt: Presets 60/120/180/280 + Tap/Long-Press auf Countdown; 3 strukturelle an Phase 6 delegiert, siehe unten); Nutzer bestätigte am 2026-08-16 mit „approved"

**UI hint**: yes

### Phase 5: Daten-Schicht & Session-Recording

**Goal**: Jede gestartete Trainingssession wird vollständig, duplikatfrei und über App-/Prozess-Neustarts hinweg lokal aufgezeichnet — die Datenbasis für Summary, Historie und Dashboard existiert
**Mode**: mvp-style execution
**Depends on**: Phase 4 (Room-Gradle-Setup inkl. Smoke-Test)
**Requirements**: REC-01, REC-02, REC-03
**Success Criteria** (what must be TRUE):

  1. Nach einer beendeten Session existiert genau ein vollständiger Session-Datensatz in der lokalen Room-DB (Start/Ende, Dauer, Sets) — per Debug-Seed/DB-Inspektion prüfbar
  2. Pro gesetztem Set sind Ziel-Rest, Ist-Rest, Overtime und Trigger-Quelle (automatisch per Sensor vs. manuell) im Datensatz enthalten
  3. Stirbt der Prozess mitten im Workout (z. B. Swipe-away), ist die Session beim nächsten App-Start per Recovery vollständig erhalten — kein Session-Verlust
  4. Rotation, Re-Subscribe oder Doppel-Tipp erzeugen keine doppelten oder halben Session-Einträge
  5. Aufgezeichnete Sessions überstehen App-Neustarts vollständig (Write-Ahead-Recording: INSERT bei Session-Start, Updates pro Set, FINALIZE vor dem State-Reset)

**Plans**: 3 plans (vertikale Slices, mvp-style):
**Wave 1**

- [x] 05-01-PLAN.md — Room-Schema sessions/sets (UNIQUE(sessionId, setIndex), FK CASCADE), FlowtimerDatabase v1 mit Schema-Export, Debug-Dump-Werkzeug, kompletter Smoke-Test-Verschnitt (Welle 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 05-02-PLAN.md — Emit-only Engine-Hooks (SessionEvents mit Trigger-Attribution am Verzweigungspunkt), SessionRecorder als Single-Writer (INSERT/UPSERT/FINALIZE, IO-Scope), Wiring in FlowtimerApp + Live-Verifikation (Welle 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 05-03-PLAN.md — Recovery offener Sessions beim App-Start (RECOVERED), Robustheits-Szenarien (Prozess-Tod/Doppel-Tapp/Rotation/Neustart) + Zero-Tap-UAT-Re-Run als menschlicher Checkpoint (Welle 3)

**UI hint**: no (reine Daten-Schicht; Verlauf-Tab bleibt Empty-State bis Phase 7)

### Phase 6: Timer-Redesign & Workout-Summary

**Goal**: Nutzer trainiert auf dem neu designten Timer-Screen im Kit-Layout und erhält direkt nach „Beenden" eine vollständige Session-Zusammenfassung mit per-Set-Log
**Mode**: mvp-style execution
**Depends on**: Phase 4 (Kit-Tokens), Phase 5 (Session-Daten aus dem Recording-Layer)

**Change Requests aus Phase-4-UAT (2026-08-16, Nutzer) — in der Phase-6-Planung berücksichtigen:**

1. **Notification nur im Hintergrund:** Keine Notification bei Start/Preset-Wechsel während die App im Vordergrund ist; Notification erscheint erst bei App-Wechsel/Hintergrund. Achtung: berührt TimerService/Notification-Posting (Phase-4-Blacklist) → braucht eigenen Plan mit Foreground-Detection (z. B. ProcessLifecycleOwner) und vollem Notification-UAT inkl. Overtime-Alarm.
2. **Settings als dritter Tab:** Einstellungen-Icon unten in der Leiste (Timer, Verlauf, Einstellungen) statt/zusätzlich zum Gear oben.
3. **Einklappbare Bottom-Leiste:** Timer/Verlauf/Einstellungen-Leiste standardmäßig versteckt (mehr UI-Platz oben), Einblenden per Swipe vom unteren Rand nach oben, Slide-In/Out-Animation.

**Requirements**: DESIGN-02, SUM-01, SUM-02
**Success Criteria** (what must be TRUE):

  1. Nutzer sieht den Timer-Screen im Kit-Layout: Kreis-Timer auf hellblauem Grund mit Lime-Ziffern, schwarze Detail-Karte mit Set-/Session-Infos, Lime-CTA
  2. Der Zero-Tap-Loop funktioniert auf dem neu designten Screen unverändert (UAT-Re-Run inkl. Accelerometer-Fallback im Emulator)
  3. Nach „Beenden" sieht der Nutzer die Session-Zusammenfassung: Dauer, Sätze, Ø-Rest und Overtime-Bilanz
  4. In der Summary ist Ziel-vs-Ist-Rest pro Set nachvollziehbar (per-Set-Log)

**Plans**: TBD
**UI hint**: yes

### Phase 7: Dashboard & Verlauf

**Goal**: Nutzer behält seine Trainingsdisziplin im Blick — Wochenziel-Ring, Stat-Cards mit Streaks und die komplette Session-Historie sind über die Bottom-Navigation erreichbar
**Mode**: mvp-style execution
**Depends on**: Phase 4 (Kit-Tokens), Phase 5 (Session-Daten), Phase 6 (Summary-Komponente wird als History-Detail wiederverwendet)
**Requirements**: HIST-01, HIST-02, HIST-03, DASH-01, DASH-02, DASH-03
**Success Criteria** (what must be TRUE):

  1. Nutzer wechselt über die Bottom-Navigation zwischen Timer und Verlauf; der aktive Tab ist klar kenntlich
  2. Nutzer sieht vergangene Sessions als Liste (Datum, Dauer, Sätze, Ø-Rest) und öffnet per Tap die Detail-Ansicht — die Summary-Komponente aus Phase 6 wird wiederverwendet
  3. Nutzer kann eine ganze Session aus der Historie löschen; sie verschwindet aus Liste und Statistiken
  4. Nutzer sieht sein Wochenziel als Kreis-Ring (Sessions diese Woche / Ziel; ISO-Kalenderwoche ab Montag, lokale Zeitzone) und kann es per Tap auf den Ring anpassen (Default 3, Bereich 1–7)
  5. Nutzer sieht Stat-Cards — Sessions gesamt, Ø-Rest, Overtime-Bilanz, Streak aktuell/beste (gültige Session ≥ 2 Sätze, lokaler Kalendertag, keine Grace Days) — mit Empty States bei leerer Historie

**Plans**: TBD
**UI hint**: yes

### Phase 8: Onboarding & Permissions

**Goal**: Neue (und einmalig Bestands-)Nutzer verstehen den Zero-Tap-Loop ab dem ersten Start und geben die Notification-Permission informiert und genau einmal
**Mode**: mvp-style execution
**Depends on**: Phase 4 (Kit-Tokens), Phase 5 (DataStore-Keys: Onboarding-Flag)
**Requirements**: ONB-01, ONB-02
**Success Criteria** (what must be TRUE):

  1. Beim ersten Start sieht der Nutzer ein 3-seitiges Onboarding mit Page-Dots, das den Zero-Tap-Loop erklärt (ablegen = Set, aufheben = Rest) und per „Get started" oder Skip verlassen werden kann
  2. Nach „Get started" oder Skip landet der Nutzer direkt in der App und sieht das Onboarding bei künftigen Starts nie wieder (kein Flash-of-Wrong-Screen beim Start)
  3. Auf Android 13+ wird die Notification-Permission genau einmal nach dem Onboarding mit Nutzwert-Erklärung abgefragt — kein Ask davor, kein zweites Ask
  4. v1.0-Bestandsnutzer sehen das Onboarding nach dem Update genau einmal

**Plans**: TBD
**UI hint**: yes

### Phase 9: Release-Polish

**Goal**: Die App ist release-fertig — Privacy-Versprechen eingehalten, Speicher sauber, App-Icon im Kit-Design
**Mode**: mvp-style execution
**Depends on**: Phase 8 (alle funktionalen Phasen abgeschlossen — Polish zuletzt, damit nichts re-brochen wird)
**Requirements**: POL-01, POL-02, POL-03
**Success Criteria** (what must be TRUE):

  1. Die Trainings-Historie landet in keinem Cloud-Backup (`allowBackup=false` im Manifest — im selben Release wie die DB-Einführung)
  2. Importierte Sound-Dateien akkumulieren nicht mehr in `filesDir/sounds` — Bestand wird aufgeräumt, künftige Sound-Wechsel hinterlassen keinen Müll
  3. Nutzer sieht das App-Icon im Kit-Design — adaptiv inkl. Monochrome-Layer für Themed Icons (Android 13+)
  4. End-QA grün: keine neuen Permissions gegenüber v1.0 (Permission-Diff leer) und der komplette UAT inkl. Zero-Tap-Loop besteht auf dem finalen Build

**Plans**: TBD

### Phase 17: Nothing Dark Contract + Fonts

**Goal**: Die App läuft im Nothing-Dark-System mit dem neuen Font-Stack — OLED-Schwarz, Weiß als Signal, Rot als Interrupt, Doto/Grotesk/Mono statt Satoshi
**Mode**: mvp-style execution
**Depends on**: Phase 16 (V4-Basis steht; Umbau rein visuell)
**Requirements**: ND-DARK-01, ND-DARK-02, ND-DARK-03, ND-DARK-04, ND-TYPE-01, ND-TYPE-02, ND-TYPE-03, ND-TYPE-04
**Success Criteria** (what must be TRUE):

  1. Nutzer sieht alle Screens auf OLED-Schwarz mit Weiß-Signal und ohne einen einzigen Lime-Pixel — inkl. System-Bars und Splash ohne Hell-Blitz
  2. Der Rest-Countdown rendert in Doto als Hero-Zahl; alle UI-Texte in Space Grotesk; alle Zahlen/Labels in Space Mono ALL CAPS
  3. Rot erscheint nur bei Überzeit, Fehlern und destruktiven Aktionen — Screenshots aller Screens belegen null Rot im Normalzustand
  4. Satoshi ist aus Fonts, Typografie-Objekt und Ressourcen vollständig entfernt (Grep leer)
  5. Der Zero-Tap-Loop funktioniert nach dem Token-Austausch unverändert (Build + Unit-Tests grün, UAT-Re-Run)

**Plans**: 6 plans
**Wave 1**

- [x] 17-01-PLAN.md — Token-Layer: FlowtimerColors-Rewrite (Nothing-Dark), M3-Dark-Mapping plus Radien/Spacing, AmbientBackground-Flattening, Notification-Weiss-Rename, Splash-/System-Bar-Verifikation (Welle 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 17-02-PLAN.md — Font-Stack: Doto/Grotesk/Mono lokal bundeln, Satoshi loeschen, Typo-Rewrite auf 11 Rollen, CountdownRing-Default-Swap, WeekBars-Mono-Typeface (Welle 2)

**Wave 3** *(blocked on Wave 2 completion; 17-03 und 17-04 parallel, disjunkte Dateien)*

- [x] 17-03-PLAN.md — Session-Remap: Overtime-Sonderregel plus Farb-/Typo-/Radius-/Spacing-Remap in SessionScreen, SetDots, StatRow, WeekStrip, FlowtimerCard, GhostButton (Welle 3)
- [x] 17-04-PLAN.md — Komponenten-Remap: PrimaryButton, SensitivitySelector, MinSetDurationSelector, GlassIconButton, SettingsScreen, WeekBars auf Nothing-Tokens (Welle 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 17-05-PLAN.md — Rest-Screens-Remap: AppTab, AdaptiveScaffold, ActiveSessionDock, OnboardingScreen, HomeScreen, DashboardSection, HistoryScreen, SessionDetailScreen, BuilderScreen, ExercisesScreen, ExerciseDetailScreen (Welle 4)

**Wave 5** *(blocked on Wave 4 completion)*

- [~] 17-06-PLAN.md — Abschluss: Eliminierungs-Gates (Lime/Satoshi/Gradient/tnum), Glas-Audit-Deklaration plus Ziel-Token-KDoc, Build-/Test-/Lint-Gates, Zero-Tap-UAT-Re-Run als Checkpoint (Welle 5) — autonom: nein (human-verify Checkpoint). Stand 2026-10-19: Gates gruen, Bottom-Nav auf Icon-only umgestellt (Nutzerentscheid), **menschliche UAT-Freigabe steht aus**
**UI hint**: yes (UI-SPEC vor Planung)

### Phase 18: Instrumenten-Stage

**Goal**: Die Session-Bühne ist ein Messinstrument — Doto-Countdown mit Segment-Balken, Einrast-Moment als Signature, WORK/DONE im gleichen System
**Mode**: mvp-style execution
**Depends on**: Phase 17 (Dark-Contract + Fonts)
**Requirements**: ND-STAGE-01, ND-STAGE-02, ND-STAGE-03, ND-STAGE-04, ND-STAGE-05
**Success Criteria** (what must be TRUE):

  1. Nutzer sieht im REST den Doto-Countdown mit Einheit, segmentiertem Balken und numerischem Readout — Balken füllt hart pro Sekunde, Overtime ist rot
  2. Ablegen löst den Einrast-Moment aus (120ms Invert + `[SET NN FIXIERT]` + Doppel-Tick); Aufheben startet den Rest per Tick-Reset — unter 1s, mit Reduced-Motion-Fallback
  3. WORK zeigt Übungsname + `SET n/m` als Hero, Stepper-Rows für Gewicht/Wdh, gepinnte Trust-Zone (Sensor-bereit + Anker-Warnung ohne Scroll)
  4. DONE zeigt `FERTIG.` in Doto, 3 Count-up-Stat-Rows und PR-Zeilen mit 2px-Akzent
  5. Aus 1,5m sind Countdown, Phase und Überzeit erkennbar (Distanz-Check auf Gerät/Emulator)

**Plans**: TBD
**UI hint**: yes

### Phase 19: Listen-Screens

**Goal**: Alle Listen-Screens folgen dem Nothing-System — Divider statt Cards, eine Hero-Zahl, Segmented Controls, Tabellen für Daten
**Mode**: mvp-style execution
**Depends on**: Phase 17 (Dark-Contract + Fonts)
**Requirements**: ND-LIST-01, ND-LIST-02, ND-LIST-03, ND-LIST-04
**Success Criteria** (what must be TRUE):

  1. Home zeigt Mono-Datum (kein Greeting), Doto-Streak-Hero, weiße Trainings-Pill und Divider-Übungsliste mit `[PR]`-Tags
  2. Übungen/Builder/Verlauf rendern als Divider-Listen mit technischen Segmented Controls; PR/Set-Rows als Tabellen ohne Zebra
  3. Empty/Loading/Error folgen den Nothing-Patterns (`[LADE …]`, 1-Satz-Empty, rote Border + `[FEHLER: …]`)
  4. Kein Card-Stack-Screen bleibt übrig (Audit per Screenshot aller Tabs)

**Plans**: TBD
**UI hint**: yes

### Phase 20: Shell (Settings, Dock, Notification)

**Goal**: Settings, Dock und Notification sprechen Nothing — verdichtete Mechanik-Rows, angepasste Glas-Nav-Schicht, Weiß/Rot-Notification
**Mode**: mvp-style execution
**Depends on**: Phase 17 (Dark-Contract); berührt Notification-Posting (eigener Plan mit Foreground-Detection + UAT)
**Requirements**: ND-SHELL-01, ND-SHELL-02, ND-SHELL-03, ND-SHELL-04, ND-GLASS-01, ND-GLASS-02, ND-GLASS-03
**Success Criteria** (what must be TRUE):

  1. Settings zeigen Segmented Controls, `< NS >`-Stepper, physische Switches und Inline-Status; Diagnose ist ent-technisiert
  2. Dock ist eine Divider-Row mit Puls-Punkt + Mono-Countdown; Notification ist Weiß/Rot mit erhaltenen ProgressStyle-Segmenten
  3. Das 280-Preset ist geklärt (240 oder begründet) und alle Presets sind ein Segmented Control
  4. Glas lebt nur auf der Nav-Schicht mit angepassten Tokens; Content trennt per Border (Audit aller `GlassSurface`-Stellen)

**Plans**: TBD
**UI hint**: yes

### Phase 21: Light-Mode + Motion-Finish

**Goal**: Light-Mode ist gleichwertig, das Motion-System ist Nothing-konform, die App ist release-geprüft
**Mode**: mvp-style execution
**Depends on**: Phases 17-20 (alle Dark-Screens stehen)
**Requirements**: ND-LIGHT-01, ND-LIGHT-02, ND-LIGHT-03, ND-MOTION-01, ND-MOTION-02, ND-MOTION-03
**Success Criteria** (what must be TRUE):

  1. Light-Mode zeigt technisches Manual (`#F5F5F5`, schwarze Tinte, weiße Cards) — gleiche Fonts/Spacing/Formen/Rot-Regel wie Dark
  2. Alle Animationen folgen dem Motion-Vertrag (150–250/300–400ms, ease-out, Opacity, numerische Zahlen, Puls/Tick-Momente); kein Spring/Bounce, kein Fade-up
  3. Reduced Motion ersetzt jede Bewegung durch Crossfade bei erhaltener Haptik und Information
  4. End-QA grün: Build + Unit-Tests + Lint ohne Errors, Kontrast-Checks der Hero-Elemente, Zero-Tap-UAT-Re-Run

**Plans**: TBD
**UI hint**: yes

### Phase 22: Fundament (Welle 1)

**Goal**: Ein Song lässt sich auswählen, in die App kopieren und in einer Bibliothek wiederfinden — das Datenfundament für Analyse und Wiedergabe steht, ohne dass schon etwas abgespielt wird
**Mode**: mvp-style execution
**Depends on**: nichts aus v3.0. Room v9 (Quick-Task `261026-2A`) ist gelandet und trägt die Migration auf v10.
**Requirements**: RM-FND-01, RM-LIB-01, RM-LIB-02, RM-LIB-03, RM-SET-01
**Success Criteria** (what must be TRUE):

  1. `:audio-core` ist als `kotlin.jvm`-Modul eingebunden, kompiliert ohne Android-Abhängigkeit und hat einen grünen JVM-Test
  2. Room steht auf v10 mit `rest_tracks` (inkl. Index auf `lastPlayedAt`); die Migration `9→10` läuft, und die Kette ab v3 validiert das Ergebnis gegen die Entities
  3. Ein Song aus dem SAF-Picker landet als Datei unter `filesDir/resttracks/` und als Zeile in `rest_tracks` mit korrekter Dauer — nach einem App-Neustart steht er weiterhin in der Liste
  4. Löschen entfernt Zeile **und** Datei
  5. Die vier DataStore-Keys existieren mit den dokumentierten Defaults; `rest_music_latency_ms` ist auf −200…+200 geklemmt

**Plans**: 1 plan (Welle 1 des Bauplans)
**Wave 1**

- [x] 22-01-PLAN.md — `:audio-core`-Skelett, Room v10 + Migration + Host-Test, DataStore-Keys, `TrackImporter`, Bibliotheks-Screen — completed 2026-10-30

**UI hint**: yes (schlichte Liste; Nothing-Redesign der Rest-Karte und die volle Settings-Sektion sind Phase 25)

### Phase 23: Analyse (Welle 2)

**Goal**: Aus einem importierten Song werden Waveform, Drop-Kandidaten und Lautheits-Gain berechnet; der Nutzer sieht das Ergebnis und kann die Marker im Editor bestaetigen oder korrigieren
**Mode**: mvp-style execution
**Depends on**: Phase 22 (`rest_tracks`, `TrackImporter`, `:audio-core`)
**Requirements**: RM-ANL-01, RM-ANL-02, RM-ANL-03, RM-ANL-04, RM-EDIT-01, RM-EDIT-02
**Success Criteria** (what must be TRUE):

  1. Synthetisches Fixture (Stille 0–8 s, Build 8–16 s, Drop ab 16 s) ergibt genau einen Drop bei 16 s mit Abweichung ≤ 100 ms; konstanter Pegel und ein Drop ohne Bass ergeben keinen Treffer
  2. Waveform hat 1600 Spalten, normiert auf das 99,5-Perzentil; der Bass-Split ist zero-phase (80 Hz bleibt, 5 kHz > 40 dB gedaempft)
  3. Import erscheint sofort in der Liste und wird im Hintergrund analysiert; Erfolg schreibt Waveform, Drops, Gain und `analysisVersion = 1`
  4. Zu kurze Titel (< 25 s) und nicht dekodierbare Dateien werden sichtbar abgelehnt, ohne die Bibliothek zu blockieren, und lassen sich wiederholen
  5. Der Editor zeigt Waveform, alle Drops und den primaeren Marker; Nudge verschiebt in 10-ms-Schritten, Speichern schreibt Drops und Haupt-Drop zurueck

**Plans**: 2 plans (Welle 2 des Bauplans)
**Wave 1**

- [x] 23-01-PLAN.md — Lautheit, Dezimierer, Bass-Split, Frame-Energie, Wellenform, Drop-Erkennung + Verfeinerung, Pipeline, synthetische Fixtures — completed 2026-10-30

**Wave 2**

- [x] 23-02-PLAN.md — MediaCodec-Dekoder, Hintergrund-Analyse mit Zustand, Bibliothek mit Analyse-Status und Mehrfachauswahl, Editor mit Waveform und Markern — completed 2026-10-30 (MediaCodec unausgefuehrt)

**UI hint**: yes (Editor ohne Vorhoeren; Zoom-Fenster und Vorhoeren sind Phase 24/25)

### Phase 24: Wiedergabe (Welle 3)

**Goal**: Waehrend der Pause laeuft ein Song, dessen markierter Drop exakt mit dem Countdown-Ende zusammenfaellt; jeder Nudge richtet neu aus, nach 0:00 laeuft der Song weiter, und erst das Session-Ende stoppt ihn
**Mode**: mvp-style execution
**Depends on**: Phase 23 (`rest_tracks` mit Waveform, Drops, `primaryDropMs`, `gain`; Editor mit Markern), Phase 22 (`RestMusicSettings` mit Modus, Song, Latenz-Offset, `lastTrackId`)
**Requirements**: RM-PLAY-01, RM-PLAY-02, RM-PLAY-03, RM-PLAY-04, RM-PLAY-05, RM-PLAY-06, RM-PLAY-07, RM-EDIT-03
**Success Criteria** (what must be TRUE):

  1. Bei Restbeginn laedt der Orchestrator den gewaehlten Song, seekt auf `drop − remaining − latencyOffset` und startet die Wiedergabe; Fake-Player-Tests belegen Start, Nudge in beide Richtungen und Nudge unter null
  2. Passt kein Drop (`remaining > maxDrop − offset`), startet kein Song, der Zustand nennt die laengste noch passende Pause, und der Chime bleibt
  3. Nach 0:00 laeuft der Song weiter; `advanceToNext()` (setzt `restTargetSeconds` auf 0) stoppt ihn nicht, `endSession()` schon — und waehrend des Satzes wird der naechste Song vorgeladen, ohne den laufenden anzufassen
  4. Der Zufallsmodus waehlt ueber mehrere Pausen nie denselben Song zweimal hintereinander
  5. Audio-Fokus wird transient angefordert und beim Stoppen abgegeben; Fokusverlust pausiert, transienter Verlust setzt nach Rueckgabe neu aus, Kopfhoerer-ab pausiert ohne Auto-Resume
  6. Die Lautheits-Normung wirkt auch fuer `gain > 1` (ExoPlayer klemmt `setVolume` bei 1.0)
  7. Vorhoeren im Editor spielt ab 3 s vor dem gewaehlten Marker und beendet sich nach dem Drop; waehrenddessen ignorieren Orchestrator und Player Timer-Ereignisse

**Plans**: 2 plans (Welle 3 des Bauplans)
**Wave 1**

- [x] 24-01-PLAN.md — Media3-Abhaengigkeit, `RestMusicPlayer`-Schnittstelle, `GainAudioProcessor` + RenderersFactory, `ExoRestMusicPlayer` mit Fokus, Wake-Mode und Noisy-Receiver

**Wave 2**

- [x] 24-02-PLAN.md — `RestMusicOrchestrator` (Auswahl, `align`, `pickDrop`, NoFit, Vorladen, Vorhoeren), Verdrahtung in `FlowtimerApp`, Vorhoeren-Knopf im Editor

**UI hint**: ja (nur ein Vorhoeren-Knopf im bestehenden Editor; Rest-Karte, Settings-Sektion und Moduswechsel sind Phase 25)

### Phase 25: UI-Feinschliff (Welle 4)

**Goal**: Der Nutzer sieht waehrend der Pause, welcher Song laeuft und wo sein Drop liegt, kann Modus und Song wechseln und den Latenz-Offset justieren — ohne die Pause zu verlassen und ohne Einstellungen zu oeffnen
**Mode**: mvp-style execution
**Depends on**: Phase 24 (`RestMusicUiState` mit `Playing`/`NoFit`, Orchestrator-Verdrahtung in `FlowtimerApp`), Phase 22 (`RestMusicSettings` mit Modus, Song, Offset), Phase 23 (Bibliothek mit Zeilen, Editor)
**Requirements**: RM-UI-01, RM-UI-02, RM-UI-03, RM-UI-04, RM-UI-05
**Success Criteria** (what must be TRUE):

  1. Zwischen Countdown-Ring und Preset-Zeile steht eine Rest-Karte, die alle vier Zustaende (`Off`, `NoTracks`, `Playing`, `NoFit`) in derselben Hoehe zeigt — kein Layoutsprung beim Zustandswechsel
  2. Langes Druecken oeffnet den Modus-Dialog (Aus / Fester Song / Zufaellig); die Wahl wirkt auf die naechste Pause, ohne Neustart, und „Fester Song" ist ohne gewaehlten Song nicht waehlbar
  3. Die Einstellungen zeigen eine Rest-Musik-Sektion mit Modus-Segmenten, dem Namen des festen Songs (bzw. „Kein Song") und dem Latenz-Offset in 10-ms-Schritten innerhalb ±200 ms
  4. Tippen auf die Karte oeffnet die Bibliothek; dort laesst sich ein analysierter Song als fester Song setzen, der aktive Song ist markiert, und Zurueck schliesst die Bibliothek vor der Stage
  5. Alle neuen Texte existieren in Englisch und Deutsch, die Sektion ist im Light-Mode gleichwertig, und keine der neuen Flaechen hat eine dekorative Animation (Reduced-Motion-Fallback ist der Ruhezustand)

**Plans**: 2 plans (Welle 4 des Bauplans)
**Wave 1**

- [x] 25-01-PLAN.md — `RestMusicCard` mit Modus-Dialog, `RestMusicSettingsContent` mit Latenz-Stepper, Bibliotheks-Aktion „Als festen Song setzen" + AKTIV-Markierung, Strings DE/EN, Robolectric-Tests — completed 2026-10-31

**Wave 2**

- [x] 25-02-PLAN.md — Karte in `RestView` verdrahtet, `SessionScreen`/`AppTab` mit Bibliotheks-Navigation und korrigierter Back-Reihenfolge, `SettingsScreen`/`SettingsOverlay` mit der Sektion, Gesamt-Gate und SUMMARY — completed 2026-10-31, Geräte-Smoke-Test bestanden (v4.0-Geräte-UAT offen)

**UI hint**: yes (Rest-Karte, Settings-Sektion, Modus-Dialog; die Welle ist selbst die UI-Phase)

### Phase 26: Härtung (Welle 5)

**Goal**: Die Rest-Musik über den glücklichen Pfad hinaus absichern — reale Abweichung messen, Medien-Foreground-Typ deklarieren, Prozess-Tod und Fokusverlust überstehen, defekte Dateien abfangen und sehr lange Songs vor dem Kopieren ablehnen
**Mode**: mvp-style execution
**Depends on**: Phase 24 (Player/Orchestrator), Phase 23 (Analyse/Importer), Phase 25 (Karte/Settings für den sichtbaren Fehlerzustand)
**Requirements**: keine eigenen IDs (Härtung von RM-UI-01 bis RM-UI-05)
**Success Criteria** (what must be TRUE):

  1. Der Debug-Build schreibt pro beendeter Pause genau eine `RESTMUSIC`-Zeile mit `drop`, `deadline`, `seek`, `positionAtDeadline`, `deltaMs`, `offset` und `audibleDelta`; nach Feinabgleich liegt `|audibleDelta|` auf dem Xiaomi bei höchstens 50 ms, ein zweites Gerät wird belegt oder als offener UAT-Punkt dokumentiert
  2. `TimerService` deklariert `mediaPlayback` samt `FOREGROUND_SERVICE_MEDIA_PLAYBACK`; eine Pause mit Musik überlebt den Wechsel in den Hintergrund ohne Absturz
  3. Ein defekter Song endet in `PlaybackFailed` mit sichtbarem Hinweis und ohne Retry-Schleife; ein permanenter Fokusverlust pausiert dauerhaft, die nächste Pause startet wieder
  4. Ein Prozess-Tod während der Pause hinterlässt keine laufende Wiedergabe und keinen Absturz; die offene Session wird als RECOVERED erkannt
  5. Quellen unter 25 s oder über 12 min werden vor dem Kopieren mit konkretem Grund abgelehnt; kaputte Dateien hinterlassen weder Zeile noch Kopie
  6. Keine Regression in `testDebugUnitTest`, `lintDebug`, `assembleRelease`

**Plans**: 2 plans (Welle 5 des Bauplans)
**Wave 1**

- [~] 26-01-PLAN.md — Mess-Seam und Debug-Log, `mediaPlayback`-FGS-Typ, `PlaybackFailed`, permanenter Fokusverlust, Geräte-Checkpoint — executed 2026-10-31: Messung -9 ms, Prozess-Tod RECOVERED, fehlende Datei -> PlaybackFailed; Fokusverlust, Kopfhörer und zweites Gerät offen

**Wave 2**

- [x] 26-02-PLAN.md — Dauer-Vorabprüfung im Importer, grundspezifische Importfehler, Tests, Gesamt-Gate — completed 2026-10-31

**UI hint**: no (nur der neue Fehlerzustand auf der bestehenden Rest-Karte)

## Progress

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 1. App-Grundgerüst & manueller Timer | v1.0 | 2/2 | Complete | 2026-08-15 |
| 2. Foreground Service & Lock-Screen-Notification | v1.0 | 2/2 | Complete | 2026-08-15 |
| 3. Motion-Erkennung & Session-Polish | v1.0 | 3/3 | Complete | 2026-08-15 |
| 4. Design-System & App-Skeleton | v1.1 | 7/7 | Complete    | 2026-08-16 |
| 5. Daten-Schicht & Session-Recording | v1.1 | 3/3 | Complete    | 2026-08-16 |
| 6. Timer-Redesign & Workout-Summary | v1.1 | 3/3 | Complete    | 2026-08-16 |
| 7. Dashboard & Verlauf | v1.1 | 2/2 | Complete    | 2026-08-16 |
| 8. Onboarding & Permissions | v1.1 | 1/1 | Complete    | 2026-08-16 |
| 9. Release-Polish | v1.1 | 2/1 | Complete    | 2026-08-16 |
| 11. Daten + Domain | v2.0 | 0/0 | Complete | 2026-08-19 |
| 12. Übungsliste + Detail | v2.0 | 0/0 | Complete | 2026-08-19 |
| 13. Session | v2.0 | 0/0 | Complete | 2026-08-19 |
| 14. Verlauf/Progress | v2.0 | 0/0 | Complete | 2026-08-19 |
| 15. Builder + Settings | v2.0 | 0/0 | Complete* | 2026-08-24 |
| 16. Polish + QA | v2.0 | 0/0 | Complete* | 2026-08-24 |
| 17. Nothing Dark Contract + Fonts | v3.0 | 5/6 | In Arbeit (UAT-Checkpoint offen) | - |
| 18. Instrumenten-Stage | v3.0 | 0/0 | Not started | - |
| 19. Listen-Screens | v3.0 | 0/0 | Not started | - |
| 20. Shell (Settings, Dock, Notification) | v3.0 | 0/0 | Not started | - |
| 21. Light-Mode + Motion-Finish | v3.0 | 0/0 | Not started | - |
| 22. Fundament (Welle 1) | v4.0 | 1/1 | Complete (Geräte-UAT offen) | 2026-10-30 |
| 23. Analyse (Welle 2) | v4.0 | 2/2 | Complete (Geräte-UAT offen) | 2026-10-30 |
| 24. Wiedergabe (Welle 3) | v4.0 | 2/2 | Complete (Geräte-UAT offen) | 2026-10-30 |
| 25. UI-Feinschliff (Welle 4) | v4.0 | 2/2 | Complete | 2026-10-31 |
| 26. Härtung (Welle 5) | v4.0 | 2/2 | Executed (Geräte-Checkpoint offen) | - |

\* Code komplett (Build + Unit-Tests grün); Geräte-UAT ausstehend — kein Gerät verbunden, wird nachgeholt, sobald ein Handy angeschlossen ist.
