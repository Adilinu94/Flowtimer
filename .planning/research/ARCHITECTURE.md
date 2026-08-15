# Architecture Research — v1.1 Integration (Room, Dashboard, Historie, Onboarding, Redesign)

**Domain:** Android Workout-Rest-Timer (Kotlin + Compose, Single-Module, kein DI-Framework)
**Researched:** 2026-08-15
**Confidence:** HIGH (Codebase direkt analysiert; Library-Versionen gegen offizielle Releases verifiziert)

---

## Ausgangslage: Ist-Architektur (v1.0, verifiziert aus Code)

```
┌─────────────────────────── UI ───────────────────────────┐
│  MainActivity → FlowtimerTheme → TimerScreen             │
│  (Settings = Overlay-State in TimerScreen, Gear-Icon)    │
│  TimerViewModel ← Factory ← FlowtimerApp.timerEngine     │
└──────────────┬───────────────────────────────────────────┘
               │ StateFlow<TimerState>
┌──────────────▼───────────────────────────────────────────┐
│  TimerEngine (Singleton, Application-Scope)              │
│  - state: StateFlow<TimerState> (phase, currentSet,      │
│    overtimeSeconds, sessionActive, setInProgress)        │
│  - MotionDetector.Listener: onPutDown→onSetStarted,      │
│    onPickUp→onSetFinished (auto nextSet()+start())       │
│  - startSession()/endSession() steuern Sensoren + FGS    │
├──────────────┬───────────────────────────────────────────┤
│  MotionDetector (Sensor-Pipeline) │ TimerService (FGS)   │
│  Trigger-Sensoren + Acc-Fallback │ collectt engine.state │
└──────────────────────────────────────────────────────────┘
               │ DataStore (timer_prefs)
        TimerPreferences (Preset, Sound, Sensitivität, Min-Set-Dauer)
```

Wesentliche Fakten aus dem Code (Grundlage aller Integration-Entscheidungen):

- **Nichts wird pro Session persistiert.** `endSession()` (`TimerEngine.kt`) resettet `currentSet=1`, `overtimeSeconds=0`, `phase=Idle` — Session-Daten müssen **vor** diesem Reset entnommen werden.
- **`nextSet()` resettet `overtimeSeconds` auf 0.** Die Overtime eines Satzes ist nur bis zum nächsten `nextSet()`/`skip()` sichtbar → Overtime muss **kumuliert** werden, sonst geht sie pro Satz verloren.
- `currentSet` startet bei 1 und zeigt den *anstehenden* Satz → **abgeschlossene Sätze = `currentSet - 1`** beim Session-Ende.
- `selectPreset()` kann mitten in der Session geändert werden → Ziel-Restzeit darf nicht nachträglich aus dem Preset abgeleitet werden, sondern muss effektiv getrackt werden.
- `TimerEngine` erzeugt sich seine **eigene** `TimerPreferences`-Instanz (Duplikat zu `FlowtimerApp.timerPreferences`) — beim Repository-Wiring mit aufräumen.
- `endSession()` wird nur aus dem UI gerufen (Kommentar im Code); der Service läuft weiter und collectt `engine.state`.
- Engine-Scope läuft auf `Dispatchers.Main` — für Room-Writes unkritisch, da `suspend`-DAO-Funktionen intern auf den Room-Executor wechseln.

---

## Ziel-Architektur v1.1

```
┌──────────────────────────── UI (Compose + NavHost) ─────────────────────────────┐
│ MainActivity (Theme hell, Onboarding-Gate, Permission nach Onboarding)          │
│ ┌─────────────── Scaffold + Bottom-Navigation (M3 NavigationBar) ─────────────┐ │
│ │  Tab "Timer"                    Tab "Verlauf" (Dashboard + Historie)        │ │
│ │  TimerScreen (Kit-Layout)       DashboardScreen (Wochenring, Stat-Cards)    │ │
│ │   │ Summary-Route (sessionId)    └→ HistoryDetail(sessionId)                │ │
│ │  Settings (Route oder Overlay)                                               │ │
│ └─────────────────────────────────────────────────────────────────────────────┘ │
│  OnboardingScreen (nur Erststart, Page-Dots, "Get started")                     │
└───────┬────────────────────────────┬────────────────────────────────────────────┘
        │ StateFlow                  │ Flow (Room-Invalidation)
┌───────▼──────────────┐   ┌─────────▼──────────────────────────────────────────┐
│ TimerEngine (+Session │   │ DashboardViewModel / HistoryViewModel (Factories)  │
│  -Accumulators,       │   │  - kombiniert Session-Flow + Settings-Flow         │
│  -sessionEvents,      │   │  - Stats in Kotlin (Streaks) + DAO-SQL (Summen)    │
│  -Session-Recording)  │   └─────────┬──────────────────────────────────────────┘
└───────┬───────────────┘             │
        │ insert/finalize     ┌───────▼──────────────────────────────────────────┐
┌───────▼─────────────────────▼──────────────────────────────────────────────────┐
│ SessionRepository (dünn: DAO kapseln, Domain-Mapping, keine Logik-Anhäufung)    │
├────────────────────────────────────────────────────────────────────────────────┤
│ Room: FlowtimerDatabase → SessionDao → sessions-Tabelle (Flow<List<Session>>)   │
│ DataStore: TimerPreferences (+ onboarding_completed, weekly_goal_sessions)      │
└────────────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities (Neu ↔ Bestehend)

| Component | Verantwortung | Status | Kommunikation |
|-----------|---------------|--------|---------------|
| `FlowtimerApp` | Singleton-Wiring: + Database, SessionRepository; Engine-Konstruktor-Injection | **MODIFIZIERT** | lazy vals wie bisher |
| `TimerEngine` | + Session-Accumulator, Session-Recording-Hooks, `sessionEvents: SharedFlow` | **MODIFIZIERT** (kritisch) | ruft Repository auf |
| `TimerState` | + `sessionStartedAtEpochMs`, `restSecondsTotal`, `overtimeSecondsTotal` | **MODIFIZIERT** | — |
| `data/db/SessionEntity`, `SessionDao`, `FlowtimerDatabase` | Persistenz, Flow-Queries, SQL-Aggregate | **NEU** | Room |
| `data/SessionRepository` | Einzelne Anlaufstelle für Session-Daten (UI/VM nie direkt DAO) | **NEU** | DAO kapseln |
| `TimerPreferences` | + `onboardingCompleted`, `weeklyGoalSessions` Keys | **MODIFIZIERT** | DataStore |
| `ui/navigation/` | NavHost, Bottom-Bar-Scaffold, Routen, Onboarding-Gate | **NEU** | Navigation Compose |
| `ui/dashboard/` DashboardScreen + VM | Wochenring, Stat-Cards, Streaks, Historien-Liste | **NEU** | Repository-Flows |
| `ui/summary/SummaryScreen` | Session-Zusammenfassung; **wiederverwendet als History-Detail** (beides: Session per ID) | **NEU** | Repository |
| `ui/onboarding/OnboardingScreen` | Zero-Tap-Loop-Erklärung, Page-Dots, CTA | **NEU** | DataStore-Flag |
| `ui/timer/TimerScreen` | Kit-Redesign (schwarze Detail-Karte, Lime-CTA, hellblauer BG) | **MODIFIZIERT** (Rewrite des Layouts) | wie bisher + Navigation-Callbacks |
| `ui/theme/*` | Token-Werte nach Kit (hell), + M3 ColorScheme-Mapping | **MODIFIZIERT** (Werte, Namen bleiben) | — |
| `MainActivity` | Theme-BG, NavHost-Host, Onboarding-Gate, Permission-Timing | **MODIFIZIERT** | — |
| `TimerService` / `MotionDetector` | unverändert (Notification optional an Kit-Farben angleichen) | **UNVERÄNDERT** (optional kosmetisch) | — |

**Wichtig:** `SummaryScreen` und `HistoryDetailScreen` sind dieselbe Komponente mit `sessionId`-Parameter — das Kit-Layout deckt beide Fälle ab und spart einen Screen.

---

## Pattern 1: Session-Recording im TimerEngine (die zentrale Integrationsfrage)

**Was:** Der Engine zeichnet die Session selbst auf — nicht das UI, nicht der Service.

**Warum:**
- Der Engine ist der Prozess-Singleton und einzige Owner des Session-Lebenszyklus. `endSession()` ist die **einzige Stelle**, an der eine Session vollständig ist.
- Das UI kann sterben (Process Death, Tab-Wechsel), der Service collectt nur. Persistence im Engine garantiert, dass die Aufzeichnung unabhängig von sichtbarer UI passiert.

**Welche State-Transitions produzieren den Session-Record:**

| Transition | Hook | Recording-Aktion |
|------------|------|------------------|
| `startSession()` | `sessionActive: false→true` | **INSERT** Session-Row (Status `IN_PROGRESS`, `startedAt` gesetzt) |
| `nextSet()` / `skip()` (aus `onSetFinished` oder manuell) | vor dem State-Reset | `overtimeSecondsTotal += state.overtimeSeconds`; `restSecondsTotal += effektiv genommene Restzeit` (Restzeit = Zeit zwischen Timer-Start und pick-up-bzw.-skip; wenn `phase == Idle` ohne gelaufenen Timer: 0) |
| Tick `Running→Overtime` | bestehende Logik | `overtimeSeconds` wächst weiter (unverändert) |
| `endSession()` | **vor** dem `_state.update{}`-Reset | **FINALIZE**: `endedAt`, `setsCompleted = currentSet - 1`, avg-Rest ableiten; wenn `setsCompleted == 0` → Row löschen oder als verworfen markieren; `sessionEvents.emit(SessionCompleted(id))` |

**Insert-on-Start + Finalize-on-End (empfohlen)** statt Write-only-on-End:
- Überlebt Process Death / App-Kill mitten im Workout (realistischer Szenario: Nutzer wischt App weg).
- Beim App-Start: stale `IN_PROGRESS`-Rows ohne `endedAt` älter als X Stunden als abgebrochen finalisieren (Sets stehen ja schon drin — Falls Accumulators live im State mitgeführt werden, andernfalls verwerfen).
- Nur ~20 Zeilen Mehraufwand gegenüber der naiven Variante.

**Neue Engine-API für das Summary:**
```kotlin
private val _sessionEvents = MutableSharedFlow<SessionCompletedEvent>(extraBufferCapacity = 1)
val sessionEvents: SharedFlow<SessionCompletedEvent> = _sessionEvents.asSharedFlow()
// emit in endSession() VOR dem State-Reset; TimerScreen collectt und navigiert zur Summary-Route
```

**Anti-Falle (aus dem Code abgeleitet):** Wer `endSession()`-Recording als NACHTRÄGLICHEN Ablese-Schritt implementiert (`state.value.currentSet - 1` nach dem Reset), liest immer 1-1=0 Sätze. Erst lesen, dann resetten — oder Accumulators im State führen.

## Pattern 2: Repository/DAO-Layering ohne DI-Framework

**Was:** Manuelles Singleton-Wiring in `FlowtimerApp` exakt wie bisher fortführen — kein Hilt/Koin.

**Begründung:** 3 ViewModels, 1 Datenbank, 1 Repository. Ein DI-Framework kostet Build-Komplexität (KAPT/KSP-Priorisierung, Lernkurve) ohne Nutzen. Die bestehende lazy-val-Struktur ist bereits das etablierte Muster der Codebase (Key Decision in PROJECT.md: "Kein DI-Framework im MVP — ✓ Good").

**Wiring:**
```kotlin
class FlowtimerApp : Application() {
    val timerPreferences: TimerPreferences by lazy { TimerPreferences(this) }
    val database: FlowtimerDatabase by lazy {
        Room.databaseBuilder(this, FlowtimerDatabase::class.java, "flowtimer.db").build()
    }
    val sessionRepository: SessionRepository by lazy { SessionRepository(database.sessionDao()) }

    val timerEngine: TimerEngine by lazy {
        TimerEngine(this, timerPreferences, sessionRepository)  // Konstruktor-Injection
    }
    // motionDetector unverändert
}
```

**Refactor nebenbei:** `TimerEngine` erzeugt aktuell selbst `TimerPreferences(context)` — auf den injecten `timerPreferences`-Singleton umstellen (Datenduplikat-Beseitigung, kein Verhalten).

**Layering-Regeln:**
1. **ViewModels → Repository → DAO.** DAO nie direkt im VM (sonst wandert Query-Logik ins UI-Layer).
2. Repository bleibt dünn: DAO-Methoden, Entity↔Domain-Mapping, keine Business-Logik-Anhäufung. Stats-Logik gehört in den ViewModel/StatsCalculator, nicht ins Repository.
3. ViewModels weiterhin über `ViewModelProvider.Factory` (bestehendes Muster, `TimerViewModelFactory` als Vorlage). Konsistenz schlägt die neuere `viewModelFactory {}`-DSL.

## Pattern 3: Room + Flow → Dashboard-Statistiken

**Was:** Room-DAOs geben `Flow<...>` zurück; Room re-emittet bei Tabellen-Invalidierung automatisch. Dashboard/Verlauf werden so reaktiv, ohne manuelles Refresh.

**Verifizierte Setup-Fakten (offizielle AndroidX-Releases, 2026-08):**

| Library | Version | Hinweis |
|---------|---------|---------|
| `androidx.room:room-runtime/-compiler/-ktx` | **2.8.4** (stable, 2025-11-19) | Benötigt Kotlin 2.0+ (Projekt: 2.4.0 ✓), KSP2-Codegen default, minSdk 23 (< 26 ✓) |
| `com.google.devtools.ksp` (Gradle-Plugin) | **2.3.x aktuell** (2.3.11, Kotlin-2.4-Kompatibilität ab 2.3.10) | Exakte Paarung mit Kotlin 2.4.0 in STACK-Phase verifizieren |
| `androidx.navigation:navigation-compose` | **2.9.8** (stable, 2026-08-12) | Nav 3 ist stable aber neu — für 2 Tabs nicht nötig |
| Room Gradle Plugin `androidx.room` | 2.8.4 | `room { schemaDirectory("$projectDir/schemas") }` — Schema-Export für Migration-Tests |

**Warnung:** Room **3.0** ist Alpha (März 2026): neue Maven-Coordinates (`androidx.room3`), KSP-only, keine blocking DAOs. Für ein Release-Feature **nicht adoptieren**; 2.8.4 ist die richtige Basis.

**DAO vs. Kotlin — wo werden Stats berechnet? (Entscheidung)**

| Stat | Empfehlung | Begründung |
|------|-----------|------------|
| Sessions diese Woche, Σ/Ø Restzeit, Σ Overtime (zeitfensterig) | **DAO-SQL** (`WHERE endedAt >= :weekStartEpochMs`) | Trivial in SQL, indexed-by-design, reaktiv via Flow |
| **Streaks (aktuell/bester)** | **Kotlin** | Gaps-and-Islands in SQLite ist unlesbar und zeitzonen-fehleranfällig; Streak = Rückwärtslauf über `Set<LocalDate>` |
| Wochenziel-Fortschritt (24/30-Ring) | DAO (`COUNT` der Woche) + Ziel aus DataStore, kombiniert im VM | Ziel ist User-Setting → `combine(daoFlow, prefsFlow)` |
| Historien-Liste | DAO `Flow<List<Session>>` ORDER BY endedAt DESC | Direkt |

**Zeitzonen-Regel (kritisch):** Epoch-ms UTC speichern; Tages-/Wochen-Bucketing **in Kotlin** mit `LocalDate`/`ZoneId.systemDefault()` (bzw. explizit `Europe/Berlin` — Zielgruppe DE), dann als Epoch-Bounds an den DAO-Query übergeben. **Keine** SQLite-Datumfunktionen für Tagesgrenzen. Woche = ISO-Montag-Start.

```kotlin
class DashboardStatsCalculator {  // reine Funktion, unit-testbar
    fun streaks(sessions: List<Session>, today: LocalDate): Streaks {
        val days = sessions.map { it.startedAt.toLocalDate() }.toSortedSet()
        // von today (oder yesterday, wenn heute leer) rückwärts laufen
    }
}
```

**ViewModel-Pattern:** `daoFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)` — etablierter Standard, verhindert endless-Requery bei Tab-Wechsel.

## Pattern 4: Navigation — Timer / Verlauf / Onboarding

**Struktur (2 Top-Level-Tabs, Kit-Mapping):**
- Kit Screen 2 (Dashboard) + Historie verschmelzen zum Tab **"Verlauf"**: oben Wochenring + Stat-Cards, darunter Session-Liste ("See all" → expandiert/volle Liste). Das Kit hat 4 Tabs, Flowtimer braucht bewusst nur 2 (KIT-ANALYSE.md). Einstellungen bleiben Gear-Icon.
- Routen: `onboarding` (nur Erststart) · Hauptscaffold mit Bottom-Bar: `timer`, `verlauf` · Settings als Route (statt Overlay-State, für System-Back) · `summary/{sessionId}` (nach Session-Ende UND aus Historien-Liste — gleiche Komponente).

**Onboarding-Gate ohne Splash-Hack:** DataStore-Flag `onboarding_completed` im ViewModel laden; `NavHost` erst bauen, wenn Flag gelesen (`startDestination = if (done) "main" else "onboarding"`). Onboarding-CTA setzt Flag und navigiert ohne Backstack nach `main`.

**Permission-Timing mitverschieben:** `POST_NOTIFICATIONS`-Request aktuell in `MainActivity.onCreate` — nach dem Onboarding auslösen (bessere UX, Kontext ist dann erklärbar). 

## Pattern 5: Theming — Single Replacement, kein Parallel-Theme

**Empfehlung: vollständiger Austausch des bestehenden Theme-Pakets gegen Kit-Tokens** (kein `KitTheme` parallel zum alten `FlowtimerTheme`).

**Begründung:**
- v1.1 redesignet **jeden** Screen (Timer-Redesign, neue Dashboard/Verlauf/Onboarding/Summary-Screens, Settings-Restyle) — es bleibt kein Screen im alten Look. Ein Parallel-Theme erzeugt nur Übergangs-Inkonsistenz.
- Klassennamen (`FlowtimerTheme`, `FlowtimerColors`, `FlowtimerTypography`, `FlowtimerSpacing`) **beibehalten**, nur Werte/Semantik ersetzen → begrenzt Diff-Noise, keine Import-Welle.
- `FlowtimerColors` bekommt semantische Rollen für die neuen Flächen: `BackgroundDashboard` (#E3EBF5-Klasse), `BackgroundTimer` (#B7D0F9), `CardNearBlack` (#1B1B1B), `AccentLime` (#DFFE24 ≈ bisheriges Lime).

**Zusätzlich nötig (wird gern vergessen):**
1. **M3-ColorScheme mitliefern:** Die Bottom-Navigation nutzt Material3 `NavigationBar` — die liest aus `MaterialTheme.colorScheme`. Der neue `FlowtimerTheme` wrapt deshalb `MaterialTheme(colorScheme = kitLightScheme)` + die bestehende CompositionLocal. Sonst greifen M3-Komponenten auf Purple-Defaults.
2. **System-Bars:** `themes.xml` + `enableEdgeToEdge()`-Handling auf helles Theme umstellen (Light-Statusbar-Icons auf hellblauem Grund).
3. `MainActivity`-`Surface(color = FlowtimerColors.PrimaryBlack)` → Theme-Hintergrundrolle (pro Screen unterschiedlich: Dashboard vs. Timer).
4. **`design/BRAND-SYSTEM.md` NEU schreiben, bevor eine Zeile Compose angefasst wird** — Token-Source-of-Truth (Milestone-Anforderung; KIT-ANALYSE.md liefert die Messwerte).
5. Typografie: geometric Sans (Poppins/Inter-Klasse). **Bundled Font-Ressourcen** (`res/font`) beibehalten — App hat kein INTERNET-Permission, downloadable Google Fonts fügen eine Abhängigkeit hinzu.
6. Notification-Farben (`TimerNotificationBuilder`) optional an Kit angleichen (klein, unabhängig).

---

## Data Flow (Veränderungen)

### 1. Session-Recording (neu — Write-Pfad)
```
Sensor (PutDown/PickUp) → MotionDetector → TimerEngine.onSetFinished()
  → Accumulator-Update (restSecondsTotal, overtimeSecondsTotal)
TimerEngine.endSession() → [State VOR Reset lesen]
  → SessionRepository.finalize(...) → Room (UPDATE sessions)
  → _sessionEvents.emit(SessionCompleted(id)) → TimerScreen → nav → Summary/{id}
startSession() → SessionRepository.insert(...) → Room (INSERT, IN_PROGRESS)
```

### 2. Dashboard-/Historien-Observation (neu — Read-Pfad)
```
Room-Tabelle sessions ──(Flow, Invalidation)──→ SessionDao.observeSessions()
  → SessionRepository → DashboardViewModel
       combine(sessionsFlow, weeklyGoalPref) → StatsCalculator (Kotlin: Streaks)
       + DAO-Aggregate (SQL: Woche, Ø, Summen)
  → DashboardScreen (Ring, Stat-Cards) / HistoryList → Summary/{sessionId}
```

### 3. Timer-Laufzeit (unverändert)
`engine.state` → TimerScreen + TimerService (Notification) — durch neue TimerState-Felder nicht beeinträchtigt (Service liest nur phase/remaining/currentSet).

---

## Anti-Patterns (spezifisch für dieses Vorhaben)

### 1. Session-Daten nach `endSession()`-Reset ableiten
**Fehler:** Nach `_state.update { copy(currentSet = 1, ...) }` sind Sets/Overtime weg — `currentSet - 1 = 0` für immer.
**Stattdessen:** Recording-Hook als erstes Statement in `endSession()`, oder Accumulators im TimerState führen und nur die finalisieren.

### 2. Overtime nur aus End-State lesen
**Fehler:** `overtimeSeconds` wird von `nextSet()`/`skip()` pro Satz genullt — eine 8-Satz-Session mit je 20 s Overtime zeigt beim Ende 0 oder nur den letzten Wert.
**Stattdessen:** In `nextSet()`/`skip()` vor dem Reset `overtimeSecondsTotal += state.overtimeSeconds`.

### 3. Streaks/Taggrenzen in SQL rechnen
**Fehler:** SQLite-Datumsfunktionen laufen auf UTC — Trainings nach 23:00 MEZ landen im Vortag-Nachfolgetag, Streak bricht fälschlich.
**Stattdessen:** Epoch-ms speichern, `LocalDate`-Bucketing in Kotlin (systemDefault), SQL nur mit als Parameter übergebenen Epoch-Bounds.

### 4. Parallel-Theme "für schrittweise Migration"
**Fehler:** Zwei Themes koexistieren 2–3 Phasen, Screens divergieren visuell, doppelte Wartung.
**Stattdessen:** Ein Theme-Rewrite als Phase 1, alle Screens bauen danach nur noch auf Kit-Tokens.

### 5. DAO direkt im ViewModel / Repository als Gott-Objekt
**Fehler:** Query-SQL + Streak-Logik + Formatierung vermischen sich; untestbar.
**Stattdessen:** DAO (SQL) → Repository (Mapping) → StatsCalculator (pure Funktion, unit-testbar) → VM (combine/stateIn).

### 6. Room 3.0 adoptieren, "weil neu"
**Fehler:** Alpha, neue Coordinates, breaking. **Stattdessen:** 2.8.4 stable; Upgrade-Entscheidung separat, wenn 3.0 stable ist.

---

## Integration Points

### Externe "Dienste" (Library-Integrationen)

| Service/Lib | Pattern | Gotchas |
|-------------|---------|---------|
| Room 2.8.4 + KSP2 | Schema-Export via Room-Gradle-Plugin (`schemas/`), `suspend`-DAOs + `Flow`-Returns | KSP-Plugin-Version an Kotlin 2.4.0 paaren (verifizieren); `exportSchema=true` |
| Navigation Compose 2.9.8 | NavHost + M3 NavigationBar, 2 Top-Destinations + Subrouten | Onboarding-Gate erst nach DataStore-Read; Settings als Route gibt System-Back |
| DataStore (bestehend) | Neue Keys neben Preset/Sound | Onboarding-Flag ist blocking für startDestination → lazy laden, NavHost verzögert bauen |

### Interne Grenzen

| Grenze | Kommunikation | Notes |
|--------|---------------|-------|
| TimerEngine ↔ SessionRepository | Direkter Aufruf (Konstruktor-Injection) | Engine bleibt einziger Schreiber; UI schreibt nie Sessions |
| TimerEngine ↔ UI (Summary-Trigger) | `sessionEvents: SharedFlow` (One-Shot) | Kein Event über StateFlow-Trick (else/race) nachbauen |
| Room ↔ Dashboard/History | `Flow` über Repository | `WhileSubscribed(5_000)`; Requery passiert automatisch bei Invalidation |
| TimerService ↔ alles | unverändert `engine.state` collecten | Neue TimerState-Felder sind additive, Service unberührt |
| MotionDetector ↔ Engine | unverändert Listener | Keine Änderung an der Sensor-Pipeline nötig |

---

## Suggested Build Order (abhängigkeitsgetrieben)

```
Phase 1: Design-System & App-Skeleton
   BRAND-SYSTEM.md v2 → Theme-Paket-Rewrite → M3-Mapping, System-Bars hell,
   Navigation-Skeleton (NavHost, Bottom-Bar Timer↔Verlauf mit Platzhalter-Inhalt),
   Settings als Route, Gradle: Room+KSP+Navigation aufnehmen
   (Dependency: ALLE UI-Phasen konsumieren die Tokens — zuerst, genau einmal)
        │
Phase 2: Daten-Schicht & Session-Recording
   SessionEntity/DAO/DB (Schema-Export!) → SessionRepository → Engine-Accumulators
   + Recording-Hooks + sessionEvents → DataStore-Keys (Onboarding-Flag, Wochenziel)
   → Unit-Tests (StatsCalculator, Recording-Semantik: Sets = currentSet-1!)
   (Dependency: Dashboard, Historie, Summary brauchen Daten; 0 UI-Abhängigkeit, 
    mit Debug-Seed-Daten testbar)
        │
Phase 3: Timer-Screen-Redesign + Workout Summary
   Kit-Layout Screen 3 (Ring lime auf hellblau, schwarze Detail-Karte, Lime-CTA)
   → Summary/{sessionId}-Route ( konsumiert sessionEvents + Repository )
   (Dependency: Phase 1 Tokens + Phase 2 Recording; Summary = History-Detail-Basis)
        │
Phase 4: Dashboard & Verlauf
   Wochenring + Stat-Cards (DAO-Aggregate + Kotlin-Streaks) → Historien-Liste
   → Detail via wiederverwendeter SummaryScreen
   (Dependency: Phase 1 + 2 vollständig)
        │
Phase 5: Onboarding
   Pages + Page-Dots + "Get started", DataStore-Gate in MainActivity,
   Notification-Permission nach Onboarding verschieben
   (Dependency: nur Phase 1; bewusst spät — unabhängig, blockiert nichts,
    und das Gate berührt MainActivity, das nach Phase 1+3 stabil ist)
        │
Phase 6: Release-Polish
   allowBackup=false (VOR Release der DB wichtig — Sessions sonst in Auto-Backup),
   Sound-Datei-Cleanup (filesDir/sounds), App-Icon im Kit-Design,
   Notification-Restyle, End-QA
```

**Reihenfolge-Rationale:**
- Theme zuerst: Jede folgende UI-Arbeit konsumiert Tokens; einmaliger Rewrite statt Dauer-Mischzustand.
- Daten-Schicht vor allen datengetriebenen Screens: Dashboard/Summary/Historie haben einen harten Blocker (Daten), Timer-Redesign nicht — mit Phase 2 vor 3/4 ist parallelisierbares Entblocken möglich.
- Summary in Phase 3 (nicht 4): Der Session-Ende-Flow ist der emotionale Kern des Milestones und deckt Risiken im Event-Wiring früh auf; die Komponente wird in Phase 4 wiederverwendet.
- Onboarding bewusst spät: unabhängiges Pure-UI, kein Downstream-Dependency; früh gebaut würde es nur bei jedem MainActivity-Umbau mitbrechen.
- Polish zuletzt: allowBackup/sounds/icon sind release-gate-Aufgaben ohne funktionale Abhängigkeit.

**Risiko-Flags für die Planung:**
- Phase 2: Recording-Semantik (`currentSet - 1`, Overtime-Kumulierung) ist der fehleranfälligste Punkt → Unit-Tests vor UI.
- Phase 3: Screen-3-Texte des Kits noch nicht verbatim verifiziert (KIT-ANALYSE.md offener Punkt) → in Design-Task klären, bevor Summary/Karten-Texte final.
- KSP↔Kotlin-2.4-Paarung in STACK-Phase verifizieren.

---

## Sources

- Codebase-Analyse (HIGH): `app/src/main/java/com/flowtimer/app/` — FlowtimerApp.kt, service/TimerEngine.kt, service/TimerService.kt, service/TimerState.kt, service/MotionDetector.kt, data/TimerPreferences.kt, ui/timer/*, ui/theme/*, build.gradle.kts, gradle/libs.versions.toml
- Room Releases (offiziell, HIGH): https://developer.android.com/jetpack/androidx/releases/room — 2.8.4 stable (2025-11-19), KSP2/Kotlin-2.0+-Voraussetzungen, Room-Gradle-Plugin, minSdk 23
- Room 3.0 Alpha (offiziell, HIGH): https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html — Breaking Changes, Alpha-Status
- KSP Releases (HIGH für Existenz von 2.3.11, MEDIUM für Kotlin-2.4-Paarung): https://github.com/google/ksp/releases
- Navigation Releases (offiziell, HIGH): https://developer.android.com/jetpack/androidx/releases/navigation — 2.9.8 stable (2026-08-12)
- Projekt-Kontext (HIGH): `.planning/PROJECT.md`, `design/figma/KIT-ANALYSE.md`, `design/BRAND-SYSTEM.md`

---
*Architecture research for: Flowtimer v1.1 (Room, Dashboard, Historie, Onboarding, Redesign)*
*Researched: 2026-08-15*
