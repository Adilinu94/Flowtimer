# Project Research Summary

**Project:** Flowtimer (Android) — Milestone v1.1 „Dashboard, Historie & Kit-Redesign"
**Domain:** Workout-Rest-Timer-App (Kotlin/Jetpack Compose, Single-Module, offline-only) — Nachrüsten von lokaler Persistenz, Dashboard/Stats, Historie, Navigation, Onboarding und UI-Redesign in eine produktive v1.0-App
**Researched:** 2026-08-15
**Confidence:** HIGH (Room-Versionskonflikt im Syntheseschritt erneut gegen offizielle Release-Pages verifiziert)

---

## Executive Summary

Flowtimer v1.1 ist kein Neubau, sondern ein **Integrations-Milestone in eine produktive, bewusst schlank gehaltene App** (kein DI-Framework, kein INTERNET-Permission, State in Application-Singletons). Die Research zeigt konsistent: Experten bauen so etwas **datenpfad-first** — Persistenz-Layer (Room) + Session-Recording im Engine-Singleton, reaktive Flows in die UI, Design-Tokens vor allen Screens. Der Zuwachs an Abhängigkeiten ist minimal: genau **eine** neue Laufzeit-Dep-Familie (Room 3.0.1, `androidx.room3`) plus zwei Gradle-Plugins (KSP 2.3.11, Room-Gradle-Plugin). Navigation bleibt state-basiert (2 Tabs, M3 `NavigationBar` — kein Navigation-Compose), Charts werden als Custom-Compose-Canvas gebaut (Präzedenz `CountdownRing.kt` — keine Chart-Library), das Onboarding-Flag liegt im bestehenden DataStore.

Der **kritische Pfad ist das Session-Recording im `TimerEngine`**: Die Code-Analyse (FEATURES + ARCHITECTURE, direkt verifiziert) zeigt, dass v1.0 nichts pro Session persistiert — `overtimeSeconds` wird pro Set resettet, es gibt keine Zeitstempel, kein Set-Log. Ohne Recording-Layer (Write-Ahead: INSERT bei `startSession()`, inkrementelle Updates pro Set, FINALIZE **vor** dem State-Reset in `endSession()`) sind Summary, Historie, Streaks und Dashboard **alle** nicht möglich. Er muss früh und mit Unit-Tests gebaut werden — die Recording-Semantik (`abgeschlossene Sätze = currentSet - 1`, Overtime-Kumulierung vor dem Reset) ist der fehleranfälligste Punkt des gesamten Milestones. Feature-seitig ist die Lücke im Markt klar identifiziert: **Rest-Disziplin-Metriken** (Ø-Rest, Overtime-Bilanz, Ziel-vs-Ist pro Set) — kein analysierter Wettbewerber (Strong, Hevy, Gym Timer) bietet sie, und die Daten fallen im Zero-Tap-Loop kostenlos an.

Die Haupt Risiken und Gegenmittel: (1) **Prozess-Tod mitten im Workout** — der FGS schützt nicht vor Swipe-away-Kill; Gegenmittel ist das Write-Ahead-Muster plus `reconcileOpenSessions()` beim App-Start. (2) **Zeitzonen-/Tagesgrenzen-Fehler** in Streaks/Wochenziel — Gegenmittel: epoch-ms UTC speichern, Bucketing in Kotlin mit `LocalDate`/`ZoneId.systemDefault()`, ISO-Woche ab Montag, nie SQL-Datumsfunktionen. (3) **Zero-Tap-Regression durch das Redesign** — der sensorbasierte Kern-Loop ist unsichtbar in der Engine gekapselt; Engine/MotionDetector/Service sind für Layout-Änderungen blacklistet, und der v1.0-UAT-Testfall „Zero-Tap" muss nach jedem Redesign-Schritt grün bleiben. (4) **Theme-Wechsel wirkt über Compose hinaus** — Notification-Channel (immutable), Notification-Farben, System-Bars/Edge-to-Edge und App-Icon (Monochrome-Layer) brauchen ein eigenes Token-Inventory. (5) **Room 3.0.1 ist erst ~6 Wochen stable** — Setup-Smoke-Test am Phasenanfang, bevor Design-Arbeit darauf baut.

---

## Konflikt-Auflösung: Room 2.8.4 (ARCHITECTURE.md) vs. Room 3.0.1 (STACK.md)

**Konflikt:** STACK.md empfahl Room 3.0.1 (stable seit 2026-07-29, HIGH confidence, gegen offizielle Release-Pages verifiziert). ARCHITECTURE.md schrieb „Room 2.8.4 stable, Room 3.0 ist Alpha, nicht adoptieren" (MEDIUM confidence, Versionsangaben an STACK delegiert).

**Verifikation (Syntheseschritt, 2026-08-15, offizielle AndroidX-Release-Pages):**

- `developer.android.com/jetpack/androidx/releases/room3`: **Room 3.0.1 = Stable, Release 29.07.2026**; 3.0.0 = Stable seit 01.07.2026; die Alpha-Phase lief nur von März bis Anfang Juni 2026 (alpha01: 11.03.2026, rc01: 17.06.2026).
- `developer.android.com/jetpack/androidx/releases/room`: Letzte 2.x-Version ist 2.8.4 (19.11.2025) — seit ~9 Monaten ohne Update; die Seite verlinkt selbst auf die Room-3-Releases.

**Entscheidung: Room 3.0.1 (`androidx.room3:room3-runtime` + `room3-compiler` via KSP 2.3.11 + Room-Gradle-Plugin 3.0.1).** STACK.md behält recht.

**Begründung:**

1. ARCHITECTURE.md beruhte ersichtlich auf dem Room-3.0-Alpha-Ankündigungs-Blog (März 2026) — die Alpha-Information war zum Research-Zeitpunkt ~4 Monate veraltet. Die hohe Konfidenz von STACK.md (direkte Release-Page-Verifikation) wurde durch die eigenständige Nachprüfung bestätigt.
2. Room 2.x ist die Auslauf-Linie (Maintenance-only). Da Flowtimer die DB **neu** einführt (kein Migrationsballast, kein Java/KAPT-Zwang), spräche nichts dafür, auf einer eingefrorenen Linie zu starten — jede Neu-Integration auf 2.x wäre später eine Upgrade-Migration mehr.
3. Room 3 passt exakt zur bestehenden Architektur: coroutines-first (DAO `suspend`/Flow — genau das StateFlow/TimerEngine-Muster), Kotlin-only-Codegen, KSP-only.

**Konsequenzen für die anderen Research-Dokumente:**

- ARCHITECTURE.md Anti-Pattern Nr. 6 („Room 3.0 adoptieren, weil neu") und die 2.8.4-Versionstabelle sind **überholt** — alle inhaltlichen Patterns (Recording-Hooks, Layering, Flow-Observation, Zeitzone-Regeln) bleiben unverändert gültig, nur mit `androidx.room3`-Koordinaten statt `androidx.room`.
- PITFALLS.md ist bereits auf Room 3 geschrieben (nennt `room3.schemaLocation`) — kein Konflikt.
- Restrisiko bleibt: 3.0.1 ist jung, Tutorial-Lage zu `androidx.room3`-Eigenheiten dünn → **Gradle-Setup-Smoke-Test (Entity + DAO + Flow-Query + Insert) direkt zu Beginn**, dokumentierter Fallback wäre 2.8.4 (Setup-Umbau ~1 h).

---

## Key Findings

### Recommended Stack

(vollständige Begründung und Gradle-Setup-Diff: `STACK.md`)

v1.1 braucht genau **eine** neue Laufzeit-Abhängigkeits-Familie (Room) plus zwei Gradle-Plugins. Alles andere wird mit vorhandenem Stack gelöst — das ist bewusst so und gehört zur Projektdoktrin (Minimal-Dep, No-DI, Offline).

**Core technologies:**

- **Room 3.0.1** (`androidx.room3:room3-runtime` + `room3-compiler`) — lokale Session-Historie; aktuelle Stable-Linie, coroutines-first, passt zur StateFlow-Architektur; 2.x ist Maintenance-only (s. Konflikt-Auflösung oben)
- **KSP 2.3.11** (Gradle-Plugin) — Annotation Processing für Room; ab 2.3.10 ist der R-Class/AGP-9-Built-in-Kotlin-Fix (#2857) drin — exakt die Konstellation dieses Projekts (AGP 9.3 + Kotlin 2.4.0)
- **Room-Gradle-Plugin 3.0.1** — Schema-Export nach `app/schemas` (Pflicht ab Tag 1, siehe Pitfall 1); Fallback ohne Plugin: KSP-Arg `room3.schemaLocation`
- **Navigation: state-basiert** — `enum AppTab { Timer, History }` + `rememberSaveable` + M3 `NavigationBar` (in BOM 2026.06.01 enthalten). **Kein** Navigation-Compose: 2 Tabs, keine Arguments/Deep Links; Timer-State lebt ohnehin in Singletons/ViewModels. Alternative dokumentiert (2.9.8, falls später 4–5 Destinationen)
- **Onboarding: DataStore-Boolean** in der bestehenden `TimerPreferences` — Muster (Key + Flow-Read + suspend-Write) existiert bereits; kein Room-Flag (zirkulär), keine Proto (Overkill)
- **Charts: Custom Compose Canvas** — Wochenring ist eine Variante des existierenden `CountdownRing.kt`; Vico verworfen (falsche Werkzeugklasse, Theming-Kämpfe)
- **App-Icon: Adaptive Icon als XML-Vector** — Basis existiert (`mipmap-anydpi-v26/ic_launcher.xml`, minSdk 26 → keine Legacy-PNGs); neu: Kit-Foreground + `<monochrome>`-Layer

**Bewusst NICHT aufnehmen:** Hilt/Koin (No-DI-Doktrin), Vico/MPAndroidChart, Navigation-Compose, Paging 3 (~Hunderte Sessions, `Flow<List<T>>` reicht), `ui-text-google-fonts` (Offline-Prinzip), INTERNET/Analytics/Crash-SDKs (Security-Audit-Versprechen).

### Expected Features

(vollständige Tabellen, Streak-Semantik und Onboarding-Best-Practices: `FEATURES.md`)

**Must have (table stakes):**

- Workout Summary direkt nach „Beenden" (Dauer, Sätze, Ø-Rest, Overtime-Bilanz) — der emotionalste Moment der Session
- Session-Historie als Liste (Datum, Dauer, Sätze, Ø-Rest) + Detailansicht mit per-Set Ziel-vs-Ist
- Onboarding beim Erststart (3 Seiten, skippable, Page-Dots, „Get started")
- Dashboard mit Wochenziel-Ring + Stat-Cards + Bottom-Navigation (Kit-Struktur)
- Empty States (leere Historie/Stats wirken sonst kaputt)
- Session löschen können (ganze Session; kein Einzel-Set-Edit)
- Bearbeitbares Wochenziel (Default 3/Woche, editierbar 1–7, Tap auf den Ring)

**Should have (differentiators):**

- **Overtime-Bilanz als Qualitäts-Metrik** — kein Wettbewerber bewirbt sie; `overtimeSeconds` existiert im Engine, muss nur kumuliert/gespeichert werden. Stärkster Kosten-Nutzen-Hebel in v1.1
- Ziel-vs-Ist-Rest pro Set (braucht per-Set-Log)
- Zero-Tap-Anteil (automatische vs. manuelle Sets) — **Wichtig:** Trigger-Quelle pro Set muss ab Tag 1 im Recording-Layer mitgeloggt werden (Display der Stat erst P2)
- Trainingsgerechte Streak-Regeln (Tages-Streak mit „gültige Session"-Schwelle ≥ 2 Sätze, entschärft durch Wochenring; keine Duolingo-Freezes)
- 100 % lokal, kein Account — als Positioning kommunizierbar halten

**Defer (v1.x/v2+):** Weekly-Ring-Historie-Chart (P3), Onboarding-Replay über Settings (P3), Zero-Tap-Anteil-Anzeige (P2, Datenbasis aber ab Tag 1), Daten-Export (v2), Grace-Days/Freezes (nur bei Realgerät-Session-Verlusten), Übungs-/Gewichts-Logging (Anti-Feature: anderes Produkt), Cloud-Sync/Accounts (Anti-Feature), Notification-Bell aus dem Kit (Anti-Feature), Volume-/PR-Metriken (Anti-Feature: keine Gewichtdaten — Fake-Metriken).

**Konkrete Semantik-Entscheidungen (direkt roadmap-fähig):** Kalendertag in lokaler Zeitzone (nicht rollierende 24 h); Bucket nach Session-**Beginn**; „gültige Session" = ≥ 2 abgeschlossene Sätze (Konstante, nicht konfigurierbar); Wochenziel = Sessions pro ISO-8601-Kalenderwoche ab Montag; keine Grace Days in v1.1.

### Architecture Approach

(Ziel-Architektur-Diagramme, Transition-Tabellen und Code-Skizzen: `ARCHITECTURE.md`)

Die Integration folgt dem bestehenden Muster: manuelle Singleton-Wiring in `FlowtimerApp` (kein DI), ViewModels über `ViewModelProvider.Factory`, Layering **ViewModel → Repository → DAO** (DAO nie direkt im VM). Das Herzstück ist das **Session-Recording im `TimerEngine`** (Application-Singleton, nicht UI/Service): INSERT bei `startSession()` (Status `IN_PROGRESS`), Akkumulation von Overtime/Restzeit bei jedem Set-Abschluss **vor** dem Reset, FINALIZE in `endSession()` **vor** dem `_state.update{}`-Reset, Event an die UI via `sessionEvents: SharedFlow` (ohne Replay). Summary und History-Detail sind **dieselbe Komponente** (`Summary/{sessionId}`-Route).

**Major components:**

1. `TimerEngine` (modifiziert, kritisch) — Session-Accumulator, Recording-Hooks, `sessionEvents`; einziger Schreiber der Sessions
2. `data/db/` (neu) — `SessionEntity`, `SessionDao` (suspend + Flow), `FlowtimerDatabase`; Schema-Export aktiv
3. `data/SessionRepository` (neu) — dünn: DAO kapseln, Entity↔Domain-Mapping, keine Logik-Anhäufung
4. `DashboardViewModel`/`HistoryViewModel` (neu) — `combine(daoFlow, prefsFlow)`, Stats via DAO-SQL (Zeitraum-Summen) + Kotlin-`StatsCalculator` (Streaks, pure Funktion, unit-testbar)
5. `ui/navigation/` + Bottom-Bar-Scaffold (neu) — 2 Tabs, Onboarding-Gate (dreiwertiger Start-State: Loading/Onboarding/Main)
6. `ui/theme/*` (modifiziert) — **vollständiger Austausch** gegen Kit-Tokens (kein Parallel-Theme), Klassennamen bleiben, + M3-ColorScheme-Mapping für `NavigationBar`
7. `ui/onboarding/`, `ui/summary/` (neu) — 3 Seiten/Page-Dots; Summary wiederverwendet als Historie-Detail

**Datenfluss-Regeln:** Epoch-ms UTC speichern; Tages-/Wochen-Bucketing in Kotlin (`LocalDate`, `ZoneId.systemDefault()`, Woche ab Montag), SQL nur mit Epoch-Bounds als Parameter; Dashboard abonniert **nie** den rohen 200-ms-`TimerState`, sondern abgeleitete `distinctUntilChanged`-Flows; `stateIn(WhileSubscribed(5_000))`.

### Critical Pitfalls

(alle 9 Pitfalls mit Warning Signs und Recovery-Strategien: `PITFALLS.md`)

1. **Room-Schema ohne Export + `fallbackToDestructiveMigration()`** — Historien-Verlust bei jedem Upgrade. Vermeiden: Room-Gradle-Plugin + `exportSchema = true` ab Tag 1, Schema-JSONs ins VCS (Repo existiert inzwischen), destructiveFallback ist tabu, MigrationTestHelper-Gerüst mitliefern.
2. **Session wird nur bei `endSession()` geschrieben** — Prozess-Tod (Swipe-away trotz FGS) = Session weg. Vermeiden: Write-Ahead (INSERT on start, Update pro Set), `reconcileOpenSessions()` beim App-Start vor jeder Stats-Query, Recording im Engine-Singleton; UAT-Testfall „Swipe-away mid-Session" verankern.
3. **Double-Recording** (Rotation/Re-Subscribe/Doppel-Tipp) — Vermeiden: Recording nur im Engine-Singleton, Primary Key = beim Start erzeugte UUID (Finalize = UPDATE, kein zweiter Insert), Events ohne Replay, Button-Debounce.
4. **Zeitzone/Tagesgrenzen** — Streak bricht um Mitternacht, Wochenstart falsch. Vermeiden: epoch UTC ms speichern (nie „day keys"), `LocalDate`-Bucketing in Kotlin, ISO-Woche ab Montag explizit festlegen, Mitternachts-Rollover-Flow, Test-Emulator auf `Europe/Berlin` stellen; Unit-Tests mit 23:55-Session und DST-Woche.
5. **Zero-Tap-Regression durch das Redesign** — der Kern-Loop ist unsichtbar in der Engine gekapselt und unprotected. Vermeiden: Engine/MotionDetector/TimerService blacklistet für Layout-Änderungen, Kit-Element→Engine-Call-Mapping-Tabelle vor dem Bau, Session-Status nur aus `engine.state`, UAT-Testfall „Zero-Tap" nach jedem Redesign-Schritt (Acc-Fallback im Emulator).

Ebenfalls kritisch beachtet (Pitfalls 5–9): keine blockierenden DB-Zugriffe aus Composables (DAO suspend/Flow-only, `runBlocking` in `ui/` verboten); Rekombinations-Fallen (200-ms-Tick retriggered nicht das Dashboard, `items(key)`); Theme-Migration inkl. Notification-Channel (neue Channel-ID nötig — Channel-Settings sind immutable!), Notification-Farben, `isAppearanceLightStatusBars`, Monochrome-Icon-Layer; Onboarding-Gate dreiwertig async (kein Flash-of-Wrong-Screen, Permission-Ask genau einmal nach Onboarding).

---

## Implications for Roadmap

Basierend auf der kombinierten Research (Build Order aus `ARCHITECTURE.md`, verifiziert gegen die Pitfall-to-Phase-Mappings in `PITFALLS.md` und die Dependency-Analyse in `FEATURES.md`):

### Phase 1: Design-System & App-Skeleton
**Rationale:** Alle UI-Arbeit konsumiert die Kit-Tokens — ein einmaliger Theme-Rewrite statt Dauer-Mischzustand; parallel das Gradle-Fundament, damit Room-Risiken früh entdämmt sind.
**Delivers:** `BRAND-SYSTEM.md` neu (Token-Source-of-Truth), Theme-Paket-Rewrite (Werte, Klassennamen bleiben) + M3-ColorScheme-Mapping, System-Bars/Edge-to-Edge auf hell, Navigation-Skeleton (Bottom-Bar Timer ↔ Verlauf mit Platzhalter), Settings als Route, Gradle-Setup Room 3.0.1 + KSP 2.3.11 + Room-Gradle-Plugin **inkl. Setup-Smoke-Test** (Entity + DAO + Flow-Query + Insert).
**Addresses:** Design-System-Austausch, Timer-Screen-Redesign (Fundament), Bottom-Navigation (Skeleton).
**Avoids:** Pitfall 7 (Zero-Tap — Mapping-Tabelle + Blacklist), Pitfall 8 (Theme/Notification-Bruch — Token-Inventory), Anti-Pattern Parallel-Theme.

### Phase 2: Daten-Schicht & Session-Recording
**Rationale:** Der kritische Pfad — ohne Recording-Layer sind alle Consumer-Screens (Summary, Historie, Streaks, Dashboard) unmöglich. 0 UI-Abhängigkeit, mit Debug-Seed-Daten testbar.
**Delivers:** `SessionEntity`/`SessionDao`/`FlowtimerDatabase` (Schema-Export!), `SessionRepository`, Engine-Accumulators + Recording-Hooks (Write-Ahead!) + `sessionEvents`, `reconcileOpenSessions()`, DataStore-Keys (Onboarding-Flag, Wochenziel), Unit-Tests (Recording-Semantik: `currentSet - 1`, Overtime-Kumulierung; StatsCalculator).
**Addresses:** TimerEngine-Recording, Room-DB + Persistierung (P1-Enabler aus FEATURES.md).
**Avoids:** Pitfalls 1–3 (Schema-Export, Prozess-Tod, Double-Recording), Pitfall 5 (DAO-Vertrag), DataStore-Duplikat-Gotcha, Restrisiko Room 3.0.1 (falls der Smoke-Test aus Phase 1 Probleme zeigte: hier fällt die endgültige Entscheidung mit Fallback 2.8.4).

### Phase 3: Timer-Screen-Redesign + Workout Summary
**Rationale:** Der Session-Ende-Flow ist der emotionale Kern des Milestones und deckt Risiken im Event-Wiring früh auf; die Summary-Komponente wird in Phase 4 wiederverwendet (Summary = History-Detail).
**Delivers:** Timer-Screen im Kit-Layout (Ring lime auf hellblau, schwarze Detail-Karte, Lime-CTA), `summary/{sessionId}`-Route (konsumiert `sessionEvents` + Repository), Zero-Tap-UAT-Re-Run.
**Addresses:** Timer-Screen-Redesign, Workout Summary.
**Avoids:** Pitfall 7 (Regression-Check nach Redesign), Nav-Arg-Gotcha (`sessionId` im SavedStateHandle, Prozess-Tod auf der Summary).

### Phase 4: Dashboard & Verlauf
**Rationale:** Benötigt Phase 1 (Tokens) + Phase 2 (Daten) vollständig; baut auf dem wiederverwendeten Summary-Screen auf.
**Delivers:** Wochenziel-Ring (editierbar, Default 3) + 2×2 Stat-Cards + Empty States, Historien-Liste (Tag-Gruppierung, `key`-stable) + Detail via SummaryScreen + Session-Löschen, Streaks (StatsCalculator, Zeitzone-Regeln).
**Addresses:** Dashboard, Historie Liste + Detail, Streaks, Wochenziel, Session-Löschen.
**Avoids:** Pitfall 4 (Zeitzone/Tagesgrenzen — Unit-Tests 23:55/DST/Montag), Pitfall 6 (Rekombinations-Fallen — abgeleitete Flows, Layout-Inspector-Check), UX-Pitfalls (Empty States, Tagesgruppen).

### Phase 5: Onboarding
**Rationale:** Unabhängiges Pure-UI ohne Downstream-Dependencies; bewusst spät, damit das Gate nicht bei jedem MainActivity-Umbau der früheren Phasen mitbricht. Nur Abhängigkeit: Phase 1 (Tokens) + DataStore-Keys aus Phase 2.
**Delivers:** 3 Seiten (Benefit-first, Zero-Tap-Loop animiert erklärt, „Get started"), Page-Dots, Skip, dreiwertiges Gate (Loading/Onboarding/Main), POST_NOTIFICATIONS-Ask verschoben nach Onboarding, Bestands-Nutzer-Politik entschieden & dokumentiert.
**Addresses:** Onboarding.
**Avoids:** Pitfall 9 (Onboarding-Loop, Flash-of-Wrong-Screen, doppelte Permission-Asks).

### Phase 6: Release-Polish
**Rationale:** Release-Gate-Aufgaben ohne funktionale Abhängigkeiten — zuletzt, damit sie nicht bei Folgeänderungen re-brochen werden.
**Delivers:** `allowBackup=false` (im selben Release wie die DB-Einführung — sonst landet die Trainings-Historie im Cloud-Backup und bricht das Privacy-Versprechen), Sound-Datei-Cleanup (`filesDir/sounds`), App-Icon im Kit-Design + Monochrome-Layer, Notification-Restyle (neue Channel-ID falls Channel-Settings ändern), End-QA (Permission-Diff: null neue Permissions).
**Addresses:** Release-Polish-Anforderungen aus PROJECT.md.
**Avoids:** Security-Mistakes (allowBackup, Permission-Creep), Pitfall 8-Reste (Icon/Launcher-Cache-Reset).

### Phase Ordering Rationale

- **Design-Tokens zuerst:** Jede folgende UI-Arbeit konsumiert die Tokens; einmaliger Rewrite statt 2–3 Phasen Mischzustand (Anti-Pattern 4 aus ARCHITECTURE.md). Das Gradle-Setup reitet in Phase 1 mit, damit das größte Restrisiko (Room 3.0.1 + AGP 9.3 + KSP-Konstellation) vor allen Design-Investments entdämmt ist.
- **Daten-Schicht vor allen datengetriebenen Screens:** Dashboard/Summary/Historie haben einen harten Blocker (Daten), der Timer-Redesign nicht — Phase 2 entblockt parallel.
- **Summary vor Dashboard:** deckt das Event-Wiring (`sessionEvents` → Navigation) früh auf und liefert die Komponente, die Phase 4 als History-Detail wiederverwendet.
- **Onboarding bewusst spät:** unabhängig, blockiert nichts, und `MainActivity` ist nach Phase 1+3 stabil.
- **Pitfall-Zuordnung ist konsistent:** PITFALLS.md mappt alle 9 Pitfalls genau auf diese Phasen (Recording-Pitfalls → Phase 2, Zeitzone → Phase 4 mit Speicherformat ab Phase 2, Zero-Tap/Theme → Phase 1 + Regression in jeder Folgephase, Onboarding-Loop → Phase 5, allowBackup → Phase 6).

### Research Flags

Phasen, die während der Planung vertiefte Research brauchen (`/gsd-plan-phase --research-phase`):

- **Phase 1 (Design-Verifikation, keine Library-Research):** Screen-3-Texte und Typografie des Kits sind nicht verbatim verifiziert (offene Punkte in `KIT-ANALYSE.md`) — muss im Design-Task geklärt werden, bevor Summary-/Karten-Texte final werden. Zudem fällt hier der Room-3.0.1-Smoke-Test an: Wenn der Build in der AGP-9.3-Konstellation Probleme macht, entscheidet sich Phase 2 gegen den dokumentierten Fallback (2.8.4).
- **Phase 4 (gering):** Streak-/Wochenlogik ist in FEATURES.md + ARCHITECTURE.md vollständig spezifiziert; kein Research-Aufwand, aber Unit-Test-Pflicht (23:55/DST/Montag).

Phasen mit etablierten Mustern (keine Research-Phase nötig):

- **Phase 2:** Recording-Muster, DAO-Vertrag und Wiring sind in ARCHITECTURE.md bis auf Transition-Ebene ausgearbeitet (Code-Skizzen vorhanden).
- **Phase 3, 5, 6:** reine UI-/Polish-Arbeit mit dokumentierten Patterns (Kit-Layout-Vorgabe, Onboarding-Best-Practices, Polish-Checkliste aus PITFALLS.md „Looks Done But Isn't").

---

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Alle Kern-Versionen gegen offizielle Release-Pages verifiziert; Room-3-Streit im Syntheseschritt erneut direkt geprüft (3.0.1 Stable seit 29.07.2026 bestätigt). Restrisiko: Jugend von 3.0.1 → Smoke-Test Phase 1. Ausnahmen: Navigation-Compose- und Vico-Versionszahlen nur MEDIUM (per WebSearch) — beide bewusst nicht aufgenommen, damit irrelevant. |
| Features | MEDIUM-HIGH | Wettbewerber-Analyse über Listings/Feature-Seiten (MEDIUM, keine produktnutzende Verifikation); UX-Muster über NN/g (HIGH); Code-Analyse des Recording-Gaps direkt verifiziert (HIGH). |
| Architecture | HIGH | Codebase direkt analysiert; einziges Manko (veraltete Room-3.0-Alpha-Behauptung) in der Synthese aufgeklärt und entschieden — alle Patterns bleiben gültig. |
| Pitfalls | HIGH | Code-Fakten direkt aus der Codebase verifiziert; Plattform-Verhalten gegen offizielle Android-Doku und Issue-Tracker belegt. |

**Overall confidence:** HIGH — die Research ist codebasiert, versionstechnisch verifiziert und in den Punkten, wo Quellen divergierten, nachverifiziert.

### Gaps to Address

- **Room 3.0.1 nur ~6 Wochen stable, dünne Tutorial-Lage** (`androidx.room3`-Eigenheiten wie keine blocking DAOs): Setup-Smoke-Test zu Beginn von Phase 1/2; Fallback 2.8.4 ist als Alternative dokumentiert (Setup-Umbau ~1 h).
- **Kit-Screen-3-Texte & Typografie nicht verbatim verifiziet** (Halluzinations-Warnung der Bildanalyse): in Phase 1 klären; Kit-Beispielwerte („24/30") nur als Platzhalter treatment, echte Werte aus der Room-Query.
- **compileSdk-Diskrepanz:** Build-Datei nutzt real 37, PROJECT.md sagt 36 — für Room 3 irrelevant (beide ≥ 36), aber im Planungs-Call bekannt geben und Dokumentation angleichen.
- **Bestands-Nutzer-Onboarding-Politik:** Sehen v1.0-Upgrader das Onboarding (Empfehlung: ja, einmalig — erklärt Zero-Tap-Loop + Dashboard) oder Flag bei Migration setzen? Produktentscheidung vor Phase 5 treffen und dokumentieren.
- **Streak-Gnadenregel konsolidieren:** FEATURES.md (Bucket nach Session-Beginn, ≥ 2 Sätze, keine Grace Days) und PITFALLS.md („endet heute oder gestern") sind kompatibel, aber die finale Regel-Semantik ist in Phase 4 exakt festzuschreiben — vor Implementierung, nicht nebenbei.
- **Zero-Tap-Datenbasis:** Trigger-Quelle pro Set muss ab Phase 2 im Recording-Layer mitgeschrieben werden (P2-Dashboard-Stat „Zero-Tap-Anteil" braucht historische Daten; nachträglich nicht rekonstruierbar).
- **Notification-Channel-Immutable:** Falls Phase 6 Channel-Settings ändern will, ist eine neue Channel-ID nötig — im Polish-Plan einplanen.

---

## Sources

### Primary (HIGH confidence)

- Offizielle AndroidX-Release-Pages (2026-08-15 abgerufen, im Syntheseschritt erneut verifiziert): `developer.android.com/jetpack/androidx/releases/room3` — Room 3.0.1 Stable (29.07.2026), 3.0.0 Stable (01.07.2026), Alpha-Historie; `.../releases/room` — 2.8.4 (19.11.2025) als letzte 2.x
- `android-developers.googleblog.com/2026/03/room-30-modernizing-room.html` — Room-3-Modernisierung (KSP-only, coroutines-first); Ursprung der (zwischenzeitlich veralteten) Alpha-Einschätzung in ARCHITECTURE.md
- `github.com/google/ksp/releases` + `kotlinlang.org/docs/ksp-quickstart.html` — KSP 2.3.11 (03.08.2026), AGP-9-Built-in-Kotlin-Fix ab 2.3.10 (#2857)
- Codebase v1.0 (direkt verifiziert): `FlowtimerApp.kt`, `service/TimerEngine.kt` (200-ms-Tick, Idempotenz-Guards, `endSession()`-Reset), `service/TimerState.kt`, `service/TimerService.kt`, `service/TimerNotificationBuilder.kt`, `MainActivity.kt`, `TimerScreen.kt`, `data/TimerPreferences.kt`, `AndroidManifest.xml`, `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Projekt-Kontext: `.planning/PROJECT.md`, `design/figma/KIT-ANALYSE.md`, `design/BRAND-SYSTEM.md`
- Offizielle Android-Doku (Pitfalls): Room-Migrationen, Processes/Lifecycle, FGS-Troubleshooting, Edge-to-Edge, Compose-State/Flow-Consumption, Google Issue Tracker #205590513
- UX: NN/g Mobile-App-Onboarding; Duolingo Help Center (Streak/Freeze); Apple Fitness Activity-Summary (Ring-Pattern)

### Secondary (MEDIUM confidence)

- Hevy/Strong/Gym-Timer-Feature-Seiten & App-Store-Listings (Wettbewerber-Metriken, Summary-Patterns)
- Habitify-Doku, Deconstructor of Fun (Streak-Mechanik), The Sweet Setup (Days-per-Week-Ziele)
- Pendo/Sendbird/VWO/Smashing Magazine (Onboarding-Best-Practices)
- Metric.coach (Dual-Rest-Timer-Pattern)
- Navigation Compose 2.9.8 (Release-Page via WebSearch) und Vico 1.12.x (GitHub via WebSearch) — beide verworfen, Versionszahlen daher nicht tiefer verifiziert

### Tertiary (LOW confidence)

- resttimerscience.com Rest-Timer-Vergleich — Marktlücken-These nur als Konsistenz-Check genutzt

---
*Research completed: 2026-08-15*
*Ready for roadmap: yes*
