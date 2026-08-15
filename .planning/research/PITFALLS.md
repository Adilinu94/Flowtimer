# Pitfalls Research

**Domain:** Nachrüsten von Room-Persistenz, Dashboard/Stats, Historie, Navigation, Onboarding und UI-Redesign in eine produktive Compose-App mit Foreground Service (Flowtimer v1.0 → v1.1)
**Researched:** 2026-08-15
**Confidence:** HIGH (Code-Fakten direkt aus `app/src/main/...` verifiziert; Library-/Plattform-Verhalten gegen offizielle Android-Dokumentation und Issue-Tracker geprüft)

> **Lesart:** „v1.0-Code" bezieht sich immer auf die bestehende Codebase (Stand: shipped v1.0). Alle Warnungen sind Integrations-Fallen beim *Hinzufügen* der Features — nicht generische Android-Tipps. Parallel-Recherchen: `STACK.md` (Room 3.0.1 + KSP + Room-Gradle-Plugin), `ARCHITECTURE.md` (Ziel-Architektur, Session-Recording-Hooks).

---

## Critical Pitfalls

### Pitfall 1: Room-Schema ohne Export und mit destructive Fallback — User-Historie ist weg

**What goes wrong:**
Nach dem ersten Release mit Room wird das `Session`-Entity geändert (neue Spalte, Typänderung, Index), ohne `version` zu erhöhen und/oder ohne Migration. Folge bei Bestandsinstalls: `IllegalStateException: A migration from 1 to 2 was required but not found` — Crash beim App-Start. Die „übliche" Quick-Fix-Empfehlung `fallbackToDestructiveMigration()` dreht den Crash in stillen Datenverlust um: Room droppt **alle** Tabellen — der Nutzer verliert seine komplette Trainings-Historie. Für eine App, deren v1.1-Kernwert genau diese Historie ist, ist das ein Feature-Kill, kein Bugfix ([offizielle Migrations-Doku](https://developer.android.com/training/data-storage/room/migrating-db-versions)).

**Why it happens:**
- Schema-Export ist opt-in: Ohne `room3.schemaLocation` (Gradle-Plugin bzw. KSP-Arg) und `exportSchema = true` entstehen keine Schema-JSONs — und **ohne archivierte Schema-JSONs kann man später keine Migration schreiben und keine Migrationstests fahren** (MigrationTestHelper braucht die Historie).
- Während der Entwicklung „löst" `fallbackToDestructiveMigration()` jedes Schema-Problem sofort — der reflexhafte Builder-Aufruf wandert mit in den Release.
- Typänderungen (z. B. `Int` → `Long` für Sekunden) oder neu NOT-NULL-Spalten ohne Default brauchen in SQLite einen Tabellen-Neubau (CREATE→COPY→DROP→RENAME); „einfach Feld ändern" fällt erst beim Upgrade-Test auf.
- Das Projekt ist **aktuell kein Git-Repo** — Schema-JSONs, die nur lokal erzeugt werden, können nicht „versehentlich nicht committet" werden, sondern existieren für niemanden sonst.

**How to avoid:**
1. Ab Tag 1: Room-Gradle-Plugin mit `schemaDirectory` + `exportSchema = true` (Setup siehe `STACK.md`); Schema-JSONs gehören ins VCS — parallel dazu das Repo initialisieren, falls noch nicht geschehen.
2. `fallbackToDestructiveMigration()` ist für Flowtimer **tabu** (History ist das Feature). Stattdessen: jede Entity-Änderung = `version` + 1 + explizites `Migration`-Objekt, alle Migrationen verkettet registrieren.
3. Änderungen am Schema nur in aufsteigender Version; nie published Versionsnummern wiederverwenden.
4. `MigrationTestHelper`-Test pro Migration (Room-Testing-Artefakt) — am billigsten direkt in der Phase, die Room einführt.

**Warning signs:**
- `@Database` ohne `version`-Bump trotz Entity-Diff; `app/schemas/`-Ordner existiert nicht oder ist leer; Builder-Code enthält `fallbackToDestructiveMigration`; Upgrade-Test (alte APK installieren → neue drüber) wurde nie gefahren.

**Phase to address:**
Phase „Room-Foundation & Session-Recording" — beim ersten Anlegen der DB, nicht nach dem ersten Schema-Change.

---

### Pitfall 2: Session wird nur bei `endSession()` geschrieben — Prozess-Tod mitten im Workout = Datenverlust

**What goes wrong:**
Die naheliegende Integration („bei Session-Ende eine Zeile inserten") verliert die Session bei jedem Tod des Prozesses. Der Foreground Service **schützt nicht vor Process Death**: Wischt der Nutzer die App aus den Recents, wird der Prozess auf vielen Geräten trotzdem gekillt (OEM-abhängig; [Processes and app lifecycle](https://developer.android.com/guide/components/activities/process-lifecycle), [FGS-Troubleshooting](https://developer.android.com/develop/background-work/services/fgs/troubleshooting)). Der v1.0-`TimerService` gibt `START_NOT_STICKY` zurück, `onTaskRemoved()` ist nicht überschrieben — es gibt **keinen** Hook, der beim Kill noch Daten flushen könnte. Alles, was nur im RAM des `TimerEngine` lebt (`currentSet`, Overtime-Akkumulator, Session-Startzeit), ist dann weg: kein DB-Eintrag, keine Historie, kein Streak für heute.

**Why it happens:**
- Die v1.0-Architektur ist bewusst Memory-first: `endSession()` (`TimerEngine.kt`) resettet `currentSet=1, overtimeSeconds=0, phase=Idle` — Session-Daten existieren danach **nicht mehr**. Ein nachgelagertes „nach dem Reset persistieren" ist strukturell zu spät.
- FGS erweckt das Gefühl „läuft eh immer"; Process Death (Swipe-away, Speicherdruck, System-Update, `adb shell am kill`) trifft aber auch FGS-Prozesse.
- Koroutinen im Engine-/Service-Scope sterben mit dem Prozess — „ich schreibe beim onDestroy" ist keine Transaktion, die noch fertig wird.

**How to avoid:**
1. **Write-Ahead-Pattern statt End-Write:** Bei `startSession()` sofort eine Session-Zeile inserten (Status `IN_PROGRESS`, Startzeitpunkt, ggf. UUID als Primary Key). Danach inkrementell updaten — mindestens bei jedem Set-Abschluss (`onSetFinished`/`nextSet`), das sind ohnehin diskrete, wenige Events.
2. **Recovery beim App-Start:** Repository-Methode `reconcileOpenSessions()` — läuft in `FlowtimerApp.onCreate()` oder beim ersten DB-Zugriff: Zeilen mit `endTime == NULL` werden finalisiert (Sets = zuletzt gespeicherter Stand, Ende = letzte bekannte Aktivität) oder nach Policy verworfen. Wichtig: Recovery muss **vor** jeder Stats-Query laufen, sonst fließt eine „offene" Session in Streaks ein.
3. Recording-Hooks in den **Application-Scope-Singleton** (`TimerEngine`/`SessionRepository`), nicht in Activity/ViewModel/Service-Lebenszyklus.
4. UAT-Testcase fest verankern: Session starten → Sets machen → App aus Recents wischen → neu starten → Historie enthält die Session mit korrektem Satz-Stand.

**Warning signs:**
- DAO hat nur `insertSession()` und kein `update`/`finalize`; keine Spalte wie `endTime == NULL`-Konvention; Historie nach Swipe-away leer; „Session läuft noch"-Anzeige nach App-Neustart, obwohl Prozess neu war.

**Phase to address:**
Phase „Room-Foundation & Session-Recording" — das Write-Ahead-Schema ist Entity-Design, kein Nachtrag.

---

### Pitfall 3: Double-Recording bei schnellem Start/Ende und bei Config Changes

**What goes wrong:**
Zwei Sessions-Zeilen für ein Workout, Streaks/„Sessions diese Woche" zählen doppelt. Typische Entstehenswege in genau dieser Codebase:
- Das Recording wird in einen **ViewModel-eigenen Scope** gehängt statt in den Engine-Singleton: Bei Rotation/Theme-Change wird das ViewModel neu gebaut, ein `sessionEvents`-Collector abonniert neu — ein `SharedFlow` mit `replay > 0` liefert alte Events **erneut** aus → doppelte Inserts. (StateFlow/SharedFlow re-emitting bei neuem Collector ist ein dokumentiertes Verhalten, [Google Issue Tracker #205590513](https://issuetracker.google.com/issues/205590513).)
- `endSession()` feuert doppelt (Doppel-Tipp auf „Beenden", UI-Rebuild während des Klicks), und der Finalize-Insert ist nicht idempotent → zwei Zeilen bzw. eine Zeile plus ein Zombie-Update.
- Insert (bei Start) und Finalize (bei Ende) laufen als unabhängige Fire-and-Forget-Koroutinen; bei sehr kurzer Session kann das Finalize **vor** dem Insert ankommen.

**Why it happens:**
Der v1.0-Engine hat Idempotenz-Guards (`startSession(): if (sessionActive) return`; `endSession()` dokumentiert idempotent) — aber nur für den **State**. Neue Recording-Logik außerhalb dieser Guards erbt die Idempotität nicht automatisch.

**How to avoid:**
1. Recording-Events ausschließlich im `TimerEngine`-Singleton emittieren/verarbeiten; ViewModel bleibt dumb (wie heute `TimerViewModel`).
2. Primary Key = **beim Start erzeugte Session-ID (UUID)**; Finalize ist ein `UPDATE ... WHERE id = ?` — kein zweiter Insert. Damit ist Reihenfolge egal und Wiederholung harmlos (atombares Upsert).
3. Events ohne `replay` oder mit `extraBufferCapacity` + `DropOldest` konfigurieren; Collector darf nie „Geschichte nachspielen".
4. Button-Debounce in der neuen UI: „Beenden" während `sessionActive == false` unsichtbar/deaktiviert rendern (Kit-Layout zeigt ohnehin nur einen der beiden Buttons).

**Warning signs:**
- Zwei Zeilen mit (nahezu) gleichem `startedAt` in der DB; Streak zählt „2 Sessions" nach einem Workout; Rotation im laufenden Workout erzeugt DB-Activität.

**Phase to address:**
Phase „Room-Foundation & Session-Recording"; Verifikation im zugehörigen UAT (Doppelklick-, Rotation-, Swipe-away-Kombitests).

---

### Pitfall 4: Zeitzone/Tagesgrenzen — Streaks und Wochenziel rechnen falsch

**What goes wrong:**
- Streak bricht um Mitternacht ab bzw. zählt falsch weiter: Session um 23:50 landet „morgen", weil Tages-Bucket mit UTC-Mitternacht (`epoch / 86400000`) statt lokalem Tag berechnet wurde.
- Wochenziel zeigt Sonntag als Wochenanfang (US-Konvention), obwohl deutsche Nutzer Montag erwarten — oder Wochenwechsel gemischte Konventionen (einmal `WeekFields.of(locale)`, einmal hard-coded `MONDAY`).
- Nach DST-Wechsel stimmt „letzte 7 Tage" nicht, weil `now - 7 * 86_400_000` gerechnet wurde (23-/25-Stunden-Tag).
- „Heute" wird beim Screen-Eintritt **einmal** berechnet und gecached — App über Mitternacht offen → Dashboard zeigt veralteten Tag/Streak bis zum nächsten Öffnen.
- Zeitzone wird implizit gemischt (Storage UTC, Anzeige `systemDefault`, Test-Emulator steht auf UTC) → Tagsversatz nur bei bestimmten Nutzern.

**Why it happens:**
- `System.currentTimeMillis()` (UTC) + Divisions-Arithmetik fühlt sich „effizienter" an als `Instant.atZone(ZoneId.systemDefault()).toLocalDate()`.
- minSdk 26 macht `java.time` ohne Desugaring nativ verfügbar ([Java-8-API-Tabelle](https://developer.android.com/studio/write/java8-support-table)) — aber die **Zeitzone-Daten kommen vom OS**, und die Versuchung, „Tage" als Millisekunden-Differenz zu definieren, bleibt.
- Wochenstart ist Locale-abhängig (`WeekFields.of(Locale).firstDayOfWeek`: DE = Montag, US = Sonntag) — nur wenn man das weiß, entscheidet man sich bewusst.

**How to avoid:**
1. **Speichern:** ausschließlich epoch UTC ms (`Long`) — keine vorberechneten „day keys" in der DB (Zone des Nutzers kann sich ändern, z. B. Reise).
2. **Ableiten:** Tages-/Wochen-Buckets immer zur Laufzeit mit `LocalDate`/`YearWeek` in `ZoneId.systemDefault()`; Wochenstart bewusst auf **Montag** festlegen (DE-Zielgruppe; Dokumentiere die Entscheidung) — `date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))`.
3. **Zeitraume:** nie ms-Arithmetik über Tage; `LocalDate.minusDays(7)` / `YearWeek.minusWeeks(1)` sind DST-sicher.
4. **Mitternachts-Rollover:** einen `Flow<LocalDate>` bauen, der per `delay` bis zum nächsten lokalen Mitternacht neu emittet, und den Streak daraus ableiten — nicht `remember { LocalDate.now() }`.
5. Streak-Regel definieren: „…endet heute oder gestern" (Gnadenfrist), damit ein Tag ohne App-Nutzung um 00:00 nicht sichtbar „abbricht".
6. Emulator im Test explizit auf `Europe/Berlin` stellen (Default ist oft UTC).

**Warning signs:**
- Auftauchen von `/ 86_400_000`, `SimpleDateFormat` ohne Zone, `Calendar.getInstance()`; Streak-Logik hat keinen `ZoneId`-Parameter; DB speichert „dayOfYear"-Spalten; kein Test mit Session um 23:55.

**Phase to address:**
Phase „Dashboard & Stats" (Stats-Logik) — Speicherformat bereits in der Room-Phase festlegen (epoch-ms-Spalten).

---

### Pitfall 5: Blockierende DB-Zugriffe aus Composables — ANRs und IllegalStateExceptions

**What goes wrong:**
- DAO-Funktion ohne `suspend`/`Flow`, aus der UI aufgerufen → `java.lang.IllegalStateException: Cannot access database on the main thread` (Room blockiert Main-Thread-Zugriffe standardmäßig).
- Das „Gegenmittel" `runBlocking { dao.x() }` in einem Composable/onClick: friert den Frame ein; bei größerer Historie/Aggregation → ANR. Besonders tückisch: funktioniert im Emulator mit 10 Sessions flott, ruckelt mit 500.
- Zugriffslogik direkt in der Komposition (`val sessions = runBlocking { repo.all() }` oder `context.getLogger`-artige Hacks) statt in einem ViewModel — auch `stateIn`-loses `flow.first()` in `LaunchedEffect`-Loops führt zu Query-Stürmen bei jeder Rekombination.

**Why it happens:**
Die bestehende UI hat kein Repository/MVVM-Data-Layer nötig — `TimerViewModel` ist ein dünner Engine-Adapter. Beim Hinzufügen von Room fehlt das Muster, und Composables sind die „bequeme" Stelle, an der Daten gebraucht werden.

**How to avoid:**
1. DAO-Vertrag: **suspend für One-Shots, `Flow<T>` für Beobachtbares** (Room 3 ist coroutines-first; siehe `STACK.md`).
2. Jeder DB-Kontakt läuft durch ViewModel + `viewModelScope` → `StateFlow<UiState>` → `collectAsStateWithLifecycle()` in der UI ([offizielle Empfehlung](https://medium.com/androiddevelopers/consuming-flows-safely-in-jetpack-compose-cde014d0d5a3)).
3. `runBlocking` ist im UI-Code des Projekts verboten (Code-Review-Check; Ausnahme maximal `runBlocking` in Instrumentation-Tests).
4. Aggregation (Summen, Ø, Streaks) im ViewModel/Repository vorberechnen — die Komposition bekommt fertige, unveränderliche Werte.

**Warning signs:**
- Import von `kotlinx.coroutines.runBlocking` in `ui/`-Dateien; DAO-Methoden mit Rückgabetyp `List<...>` ohne `suspend`/`Flow`; Frame-Timings im Dashboard schlecht; `Choreographer: Skipped frames` im Logcat beim Öffnen der Historie.

**Phase to address:**
Phase „Room-Foundation" (DAO-Vertrag) + „Dashboard & Stats" (ViewModel-Pattern).

---

### Pitfall 6: Rekombinations-Fallen in Stats-Screens — der 200-ms-Tick retriggered das ganze Dashboard

**What goes wrong:**
Der `TimerEngine` published `_state` mit einem Tick-Job, der alle **200 ms** `remainingSeconds` aktualisiert (`TimerEngine.startTick()`). Wird `engine.state` oben im Dashboard/Verlauf-Screen gesammelt, rekombiniert der gesamte Screen — inkl. Wochenring, Stat-Cards, LazyColumn — **5× pro Sekunde**, auch wenn sich für das Dashboard nichts Sichtbares ändert: Akkulaufzeit-Leck, flackernde Animationen, ruckelnde Listen. Dazu drei Verstärker:
- **Room-Flow-Granularität:** `Flow<List<Session>>` emittet bei *jeder* Tabellenänderung die komplette Liste neu → jede Session-Update-Runde (Write-Ahead aus Pitfall 2!) retriggered die gesamte Historie-UI.
- **Ganze Listen ohne `key`:** `LazyColumn` ohne `items(key = { it.id })` verliert Item-Identität und Scroll-Position/Animationen bei jedem Re-emit.
- **Berechnungen in der Komposition:** Streak-/Summenberechnung direkt im Composable-Body (statt `remember`/`derivedStateOf`/ViewModel) wird bei *jeder* Rekombination neu durchlaufen.

**Why it happens:**
`collectAsStateWithLifecycle(engine.state)` ist das etablierte Muster aus `TimerScreen` — dort korrekt, weil der Screen den Timer zeigt. Beim Dashboard wird dasselbe Rezept kopiert, obwohl das Dashboard nur Aggregate braucht.

**How to avoid:**
1. Dashboard abonnieren lassen **nicht** den rohen 200-ms-`TimerState`, sondern abgeleitete Flows: `engine.state.map { it.sessionActive }.distinctUntilChanged()` bzw. eine eigene `sessionSummary`-StateFlow, die nur bei diskreten Events (Set fertig, Session Start/Ende) emittiert.
2. Timer-Text, der wirklich Sekunden braucht, so tief wie möglich in der Hierarchie sammeln (nur der eine `Text`-Knoten rekombiniert).
3. `items(sessions, key = { it.id })` in jeder Session-Liste.
4. Stats ausschließlich im ViewModel berechnen und als fertiges `UiState`-Data Class ausliefern; Composable bleibt reine Darstellung.
5. Verifikation: Layout Inspector → Rekombinations-Counts im Dashboard über 10 s beobachten — bei laufendem Timer müssen sie ~0 sein.

**Warning signs:**
- `collectAsStateWithLifecycle(viewModel.uiState)` im Dashboard-Root; „Skipped frames" beim Scrollen der Historie während einer Session; Animations-Ghosting am Wochenring.

**Phase to address:**
Phase „Dashboard & Stats" — Architektur der abgeleiteten Flows gehört ins Design, nicht ins Bugfixing nach dem UAT.

---

### Pitfall 7: Redesign zerstört den Zero-Tap-Loop — das Kernversprechen der App

**What goes wrong:**
Der v1.1-Kit-Redesign baut `TimerScreen` praktisch neu (Layout laut `KIT-ANALYSE.md`: Close-Icon oben, schwarze Detail-Karte, CTA unten). Beim Umbau passieren klassische Regressionen:
- Der UI-Zustand `showSettings` (boolean-basiertes Overlay in `TimerScreen.kt`) wird durch NavHost/Bottom-Navigation ersetzt — dabei wandert Session-Status („Session läuft") versehentlich in einen `remember`-Wert statt aus `engine.state`, sodass Rotation/Prozess-Tod die Session-Anzeige „verliert" (Engine läuft weiter, UI zeigt Idle).
- Das Kit-CTA („Complete task"-artig) wird auf „Set abgeschlossen" gemappt — und der Zero-Tap-Flow (Ablegen = Set läuft, Aufheben = Rest startet) bekommt **zusätzliche Tap-Pflichten** (Bestätigungs-Dialog vor Session-Start, CTA muss erst den Satz schließen, Preset-Auswahl als Modal statt inline). Jeder neue Tap im Kern-Loop ist ein Rückschritt gegen das Core Value („ohne einen einzigen Fingertipp").
- Callables ändern die Semantik: Der neue „Beenden"-Pfad ruft `endSession()` doppelt/read-only falsch, oder der Redesign-Button ruft `reset()` wo `skip()` stand — Overtime/Akkumulations-Verhalten verschiebt sich unbemerkt.

**Why it happens:**
Der Zero-Tap-Flow ist **unsichtbar in der Engine gekapselt** (`MotionDetector.Listener` → `nextSet()` + `start()`). Er hat keine UI-Spuren — genau deshalb wird er beim UI-Neubau leicht beschädigt, ohne dass es jemand sieht. Es gibt derzeit keinen automatisierten Test, der ihn schützt.

**How to avoid:**
1. **Engine nicht anfassen, wo vermeidbar:** Redesign ersetzt UI-Bausteine; `TimerEngine`, `MotionDetector`, `TimerService` bleiben blacklistet für Layout-getriebene Änderungen (Recording-Hooks ausgenommen, separat getestet).
2. Mapping-Tabelle Kit-Element → Engine-Call vor dem Bau festlegen (`KIT-ANALYSE.md` erweitern) — jede Interaktion genau einem bestehenden Engine-Aufruf zuordnen; **neue Interaktionen, die Taps im Ablauf hinzufügen, explizit freigeben**.
3. Session-Status nur aus `viewModel.uiState` (`engine.state`) ableiten, nie aus lokalem UI-State.
4. Verifiziere den Zero-Tap-Loop als eigenen UAT-Punkt nach **jedem** Redesign-Schritt: App starten → Session starten → ablegen (Sensor-Sim) → aufheben → Timer muss ohne Tap laufen. Das war v1.0-UAT 10/10 — derselbe Test muss weiterhin grün bleiben.
5. Achtung Emulator: Hardware-Trigger-Sensoren sind nicht simulierbar; der Zero-Tap-Nachtest läuft über den Accelerometer-Fallback (wie in v1.0).

**Warning signs:**
- Diff zeigt Änderungen in `TimerEngine`/`MotionDetector` ohne Recording-Bezug; neue Dialoge/Bestätigungen im Timer-Screen; `sessionActive` wird aus `remember { mutableStateOf }` statt aus dem StateFlow gelesen; UAT-Testfall „Zero-Tap" fehlt im Phase-Plan.

**Phase to address:**
Phase „Design-System & Timer-Redesign" (+ Regression-Check in jeder Folgephase).

---

### Pitfall 8: Theme-Migration bricht Notification- und System-Bar-Styling

**What goes wrong:**
Der Wechsel Dark → Light (Kit) hat Nebenkosten weit außerhalb des Compose-Baums:
- **Notification-Channel ist unveränderlich:** `timer_channel` wurde in v1.0 mit `setSound(null, null)`, `enableVibration(false)`, `IMPORTANCE_HIGH` erzeugt. Channel-Einstellungen sind nach Erstellung **persistent** — Code-Änderungen an `createChannel()` wirken nur bei Neuinstallationen, nie bei Updates. Wer v1.1-Verhalten am Kanal ächtet (z. B. anderer Name/Importance), braucht eine **neue Channel-ID**, sonst „funktioniert" die Änderung einfach nicht.
- **Hartcodierte Farben im Notification-Builder:** `TimerNotificationBuilder` nutzt `LIME = 0xFFDFFF2F`, `setColorized(true)` in Overtime, `ic_launcher_foreground` als Small Icon. Wenn das Redesign die Lime-Nuance (#DFFE24) und das Icon ändert, bleibt die Notification alt — oder schlimmer: `setColorized` färbt den Hintergrund mit der Akzentfarbe, und mit hellem Kit-Theme entsteht ein Stilbruch (Notification bleibt „dunkel-optimiert", App ist hell).
- **Statusleisten-Icons:** `MainActivity` setzt `Surface(color = FlowtimerColors.PrimaryBlack)` — im Hell-Theme stehen weiße System-Bar-Icons vor hellem Hintergrund (unsichtbar). Bei targetSdk 35+ ist Edge-to-Edge erzwungen und `statusBarColor` ist ein No-Op ([offizielle Edge-to-Edge-Doku](https://developer.android.com/develop/ui/views/layout/edge-to-edge)); Korrektur nur noch über `WindowInsetsControllerCompat.isAppearanceLightStatusBars = true` + Insets-Handling — ein statischer `windowLightStatusBar`-Theme-Flag greift nicht dynamisch.
- **Small-Icon-Anti-Pattern:** das Launcher-Foreground als Small Icon rendert als Vollfarb-Blob; das neue adaptive Icon braucht zusätzlich ein **Monochrome-Layer** (themed icons, Android 13+), sonst zeigt der Launcher-Ersatz.

**Why it happens:**
Notification- und System-Bar-Styling leben außerhalb des Compose-Theme (`FlowtimerTheme`/`FlowtimerColors` steuern nur die Komposition) — ein Compose-Theme-Tausch „sieht komplett" aus, ist es aber nicht.

**How to avoid:**
1. Inventory-Liste aller Farbuellen **außerhalb** Compose führen und mitmigrieren: `TimerNotificationBuilder.LIME`, `values/colors.xml`, `themes.xml`, adaptive-icon-Farben, `MainActivity`-Surface.
2. Notification-Farbwerte aus **einer Quelle** speisen (zentrale Konstante/Token-Objekt), nicht doppelt pflegen.
3. Benötigt der Kanal neue Settings → neue Channel-ID (+ alte deprecated lassen, nicht löschen zwangsweise).
4. `enableEdgeToEdge()` + `isAppearanceLightStatusBars = true` für helle Screens (bzw. pro Screen via `DisposableEffect`); Insets (`WindowInsets.safeDrawing`/`Scaffold`) im neuen Layout einplanen.
5. Notification explizit nach Theme-Wechsel testen: Running/Overtime/Paused/Idle + Lock-Screen (VISIBILITY_PUBLIC) + Colorized-Overtime.
6. App-Icon-Redesign: monochrome Layer ergänzen; nach Icon-Wechsel Emulator/Device neu starten (Launcher-Caching zeigt sonst das alte Icon).

**Warning signs:**
- Diff ändert `FlowtimerColors`, aber nicht `TimerNotificationBuilder`/`themes.xml`; Statusbar-Icons auf hellem Dashboard kaum sichtbar; Notification-Chronometer nach wie vor altem Farbschema; `windowLightStatusBar` im XML als einzige „Lösung".

**Phase to address:**
Phase „Design-System & Redesign" — Token-Inventory in derselben Phase wie der Theme-Tausch.

---

### Pitfall 9: Onboarding wird wiederholt gezeigt (First-Launch-Erkennung ist async)

**What goes wrong:**
- Der `onboarding_completed`-Flag liegt in DataStore — der Read ist **asynchron**. Naive Umsetzung (`LaunchedEffect { if (!read()) showOnboarding = true }` in `MainActivity`) zeigt erst kurz den Timer/das Dashboard und springt dann ins Onboarding (Flash-of-Wrong-Screen).
- Der Flag wird erst **nach** dem Onboarding geschrieben — stirbt der Prozess auf Onboarding-Seite 2 (Process Death, Screen-Off + Speicherdruck), erscheint es beim nächsten Start wieder von vorn (akzeptabel für Seiten, aber die Decision „wann gilt Onboarding als done" muss fallen: letzte Seite erreicht? Button gedrückt?).
- **Bestands-Nutzer (v1.0-Update) sehen das Onboarding ebenfalls** — der Flag existiert vorher nicht. Ob das gewollt ist (Zero-Tap-Loop ist neu erklärtenswert) oder nervt (Stamm-Nutzer will direkt loslegen), ist eine Produkt-Entscheidung, die unbewusst defaultet statt entschieden wird.
- Notification-Permission: heute wird sie in `MainActivity.onCreate()` **vor** jeder UI angefragt. Verschiebt v1.1 den Request hinter das Onboarding (besserer Kontext), bei jedem Start zwischen „Onboarding done"-Load und Permission-Race doppelt anfragen.

**Why it happens:**
DataStore hat keinen synchronen „ersten Wert"; `runBlocking`-Read beim Start wäre der reflexhafte (aber main-thread-blockierende) Gegenzug. Das Race ist im Emulator mit warmem Cache oft nicht sichtbar.

**How to avoid:**
1. Start-State der App ist **dreiwertig** (`Loading / Onboarding / Main`), initial `Loading` mit leerer/Brand-Fläche — erst nach DataStore-First-Read wird entschieden. Ein leerer `Box` mit Hintergrundfarbe reicht; kein Splash-API nötig.
2. Flag-Write: beim Betreten der **letzten** Onboarding-Seite oder beim „Get started"-Klick — festlegen und als „done" definieren; Write mit `NonCancellable`-Kontext absichern ist für Preferences-Edit overkill, aber der Write muss vor Navigation completion finden (await, nicht fire-and-forget).
3. Bestands-Nutzer-Politik entscheiden und dokumentieren: Empfehlung — Onboarding **auch** v1.0-Nutzern einmal zeigen (erklärt den neuen Zero-Tap-Loop + Dashboard), ODER Flag bei Migration setzen, wenn `sessions`-Tabelle bereits Einträge hat.
4. Permission-Flow: Request genau einmal, **nach** Onboarding-Abschluss (oder auf Onboarding-Seite mit Kontext); niemals in `onCreate()` UND nach Onboarding-Load doppelt.
5. Onboarding-Back-Button: System-Back auf Seite 1 = App verlassen (okay) vs. Seiten zurück navigieren — mit `BackHandler` bewusst steuern, nicht dem NavHost-Default überlassen.

**Warning signs:**
- `runBlocking` beim DataStore-Read im Activity-Start; Main-UI ist Start-Ziel und Onboarding „poppt drüber"; keine Entscheidung dokumentiert, ob v1.0-Upgrader das Onboarding sehen; Permission-Dialog erscheint vor dem Onboarding.

**Phase to address:**
Phase „Onboarding & Release-Polish".

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| `fallbackToDestructiveMigration()` im Builder | Schema-Änderungen „funktionieren" ohne Migration | Kompletter Historien-Verlust bei jedem Upgrade | **Never** (Historie ist Kernfeature) |
| Recording im ViewModel statt Engine-Singleton | Weniger Wiring, schneller startklar | Doppel-Inserts bei Re-creation; Prozess-Tod-Verlust | **Never** für v1.1 |
| Session nur bei `endSession()` inserten | Ein DAO-Aufruf, kein Status-Feld | Swipe-away/Prozess-Tod = Session weg | Nie, seit Pitfall 2 write-ahead machbar ist |
| Stats in der Komposition berechnen (`remember`-los) | Kein ViewModel nötig | 5 Hz-Rekombination (Pitfall 6), Untestbarkeit | Prototyp in Previews |
| Tages-„day keys" in der DB speichern | Query ohne Zone-Konvertierung | Zeitzone-/Reise-/DST-Bugs, unreparierbare Daten | **Never** — epoch UTC ms + Laufzeit-Ableitung |
| `runBlocking` für One-shot-DB-Reads in UI | Schnell implementiert | Frame-Freezes, ANR bei wachsender Historie | Nur in Tests |
| Engine-eigene `TimerPreferences`-Instanz dulden (v1.0-Status) | Kein Refactoring nötig | Zwei DataStore-Zugriffspfade; Verwirrung beim Repository-Wiring | Aufräumen, sobald Repository eingezogen wird |
| Settings als boolean-Overlay statt Route | War v1.0-Pragmatik | Back-Stack/Deep-Link-Fragen vermischen sich mit neuem NavHost | Beim Navigation-Umbau ersetzen |
| `showSettings`-Ersatz als `remember { mutableStateOf }` Navigation | Wenig Code | Prozess-Tod/Rotation verliert Ziel-Screen (Summary!) | **Never** — NavHost mit `rememberSaveable`-Semantik |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| Room + bestehende DataStore | Neue Preferences-Datei mit eigenem `preferencesDataStore`-Delegate **mit gleichem Namen** in neuer Datei anlegen → `IllegalStateException: multiple DataStores active for the same file` | Keys (`onboarding_completed`, `weekly_goal_sessions`) in die **bestehende** `TimerPreferences`/Datei aufnehmen; der Delegate bleibt genau einmal als top-level val |
| Room + `TimerEngine` | DAO-Write im Engine-Tick (200 ms) oder in jedem `onPutDown`-Event synchron | Writes nur bei diskreten Events (Session Start/Ende, Set fertig); Engine-Scope `suspend`-Aufrufe sind okay (Room wechselt intern den Executor) |
| Room + `TimerService` | Finalize im `onDestroy()` des Services starten | onDestroy-Koroutinen werden gecancelt; Finalize beim **Event** (endSession) + Recovery beim App-Start (Pitfall 2) |
| Summary-Screen + Navigation | `sessionId` nur als in-memory Nav-Arg; Prozess-Tod auf der Summary → leerer Screen | Nav-Route mit `sessionId`-Argument (im SavedStateHandle des NavHost überlebt Prozess-Tod) |
| Redesign + `endSession()`-Pfad | Auto-End (z. B. Idle-Timeout) ruft `endSession()` → `context.startService(...)` aus dem Hintergrund → `IllegalStateException`/`ForegroundServiceStartNotAllowedException` (API 31+) | Der v1.0-Kommentar gilt weiter: `endSession()` nur aus dem UI; Auto-End-Pfade müssen den Self-Stop im Service-Kontext (dort gleiche Prozess-Ebene) triggern, nicht `startService` von außen |
| Notification + Theme-Wechsel | Nur Compose-Tokens ändern (Pitfall 8) | Token-Inventory incl. `TimerNotificationBuilder`, `colors.xml`, `themes.xml`, Icon-Layer |
| Onboarding + Permission | Request doppelt (onCreate + nach Onboarding) | Genau ein Request-Point, nach Onboarding-Abschluss mit Begründungstext |
| Historie + `allowBackup`-Wechsel | `allowBackup=false` setzen, aber nicht bedenken: bereits hochgeladene Auto-Backups + D2D-Transfer verhalten sich nach Flag-Wechsel anders; Room-DB landet sonst im Cloud-Backup (Privacy-Audit-Status!) | Flag in der Release-Polish-Phase setzen (geplant); Privacy-Annahme „lokal only" bleibt damit für Zukunft erhalten |
| KIT-Design + Emulator-Verifikation | Kit-Werte („24/30", „12 / 120m") aus der Bildanalyse als echte Logik-Werte übernehmen (Halluzinations-Risiko laut `KIT-ANALYSE.md`) | Bildwerte nur als Platzhalter-Beispiele; echte Werte aus der Room-Query |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Dashboard sammelt 200-ms-`engine.state` (Pitfall 6) | Akku-Drain während laufender Session; Flackern; „Skipped frames" | Abgeleitete `distinctUntilChanged`-Flows; Tick tief in der Hierarchie sammeln | Sofort bei laufender Session sichtbar (Profiler) |
| `Flow<List<Session>>` treibt ganze Historie-UI | Listen-Ruckler bei jedem Set-Update (write-ahead) | `key` in LazyColumn; Diffs sind bei Compose-LazyColumn ab Key-Stabilität billig | Ab ~100 Sessions & laufender Session |
| Aggregat-Queries je Rekombination | DB-Query-Sturm, jank beim Scrollen | Stats einmal pro Datenänderung im ViewModel (`combine`/`stateIn`) | Ab ersten 3-Daten-Änderungen pro Screen-Visit |
| Streak-Berechnung über alle Sessions in Kotlin bei jedem Opening | Langsamer erster Dashboard-Frame | DAO-Group-by-Day-Query (epoch→local date im SQL oder voraggregierte Projection) oder gecachtes Aggregat | Ab ~1.000 Session-Zeilen (Skala realistisch nach Monaten) |
| Charts/Ring-Animation mit `animateFloatAsState` auf DB-Werten, die springen | Ring „springt" bei jeder Invalidierung | Animate nur auf Nutzer-sichtbaren Zielwerten; `derivedStateOf` für Progress | Beim ersten Live-Update des Wochenrings |

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| `allowBackup="true"` behalten, jetzt mit Room-Historie | Trainings-Metadaten (Zeiten, Frequenz) landen in Auto-Backups/D2D-Transfer — Privacy-Audit-Annahme („lokal only") bricht | `allowBackup=false` wie geplant in Release-Polish; DB bleibt Device-only |
| Neue `<uses-permission>` für Stats/Onboarding „weil Beispielcode sie enthält" (z. B. INTERNET via Ad/Analytics-Snippet) | Kernversprechen „offline, kein INTERNET" fällt; Security-Audit-Ergebnis invalidiert | Permission-Diff als Review-Check: v1.1 braucht **null** neue Permissions |
| Historie/Summary auf Lock-Screen sichtbar machen (Notification `VISIBILITY_PUBLIC` beibehalten für Timer ok) | Trainingsdaten in Details auf Sperrbildschirm | Neue Notifications (falls welche dazukommen) `VISIBILITY_PRIVATE`; bestehende Timer-Notification unverändert lassen |
| SQL-Raw-Queries für Stats mit string-Konkatenation (Tagesfilter) | Injection theoretisch (nur interne Werte — gering, aber unnötig) | Room-`@Query` mit Parametern; keine String-Interpolation in SQL |
| Onboarding erklärt Sensoren, Permission-Rationale fehlt | Nutzer-Misstrauen („warum Bewegungssensor?") | Im Onboarding klar benennen: Sensoren laufen nur während aktiver Session (v1.0-Verhalten) |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Dashboard ohne Daten (Frischinstall) | Leere 0er-Cards und toter Wochenring wirken kaputt | Empty-State-Design („Starte deine erste Session") + Dashboard erst nach erster Session „beleben" oder Null-Werte freundlich darstellen |
| Wochenziel ohne Konfigurierbarkeit | Ziel „5 Sessions" passt nicht für alle Split-Pläne; Frust statt Motivation | Ziel editierbar (Tap auf Ring/Card), Default konservativ (3–4) |
| Streak-Bruch um Mitternacht sichtbar | 23:59 → 0:00 „Streak weg"-Gefühl (Pitfall 4) | Gnadenregel „heute oder gestern" + Streak-Definition im UI kommunizieren |
| Summary erzwingt Interaktion nach „Beenden" | Extra-Tap-Kosten nach anstrengendem Satz-Ende | Summary als Ansicht mit Auto-CTA „Fertig", kein Pflicht-Dialog; „Beenden" bleibt ein Tap |
| Onboarding zu lang / ohne Skip | Abbruch vor Kernfeature-Erlebnis | Max. 3 Seiten, „Skip" dezent, Kernbotsatz = Zero-Tap-Loop |
| Historie ohne Tagesgruppen | Suche nach „letztes Beintraining" frustig | Day-Header-Gruppierung (LocalDate, DE-Format) von Anfang an |
| CTA-Semantik „Set abgeschlossen" vs. automatischer Loop | Nutzer tippt manuell, obwohl Automatik existiert → Zero-Tap verkümmert | CTA als sekundärer Override designen; Automation visuell kommunizieren („Rest startet automatisch beim Aufheben") |

## "Looks Done But Isn't" Checklist

- [ ] **Room-Schema:** Often missing `app/schemas/`-Export im VCS — verify Schema-JSON existiert nach erstem Build und versioniert ist
- [ ] **Migrationstest:** Often missing `MigrationTestHelper`-Test — verify mindestens ein Testpfad 1→2 existiert (auch wenn v1.1 nur Version 1 shippt: Test-Gerüst steht)
- [ ] **Prozess-Tod-Recovery:** Often missing `reconcileOpenSessions()`-Aufruf — verify App-Kill (adb shell am kill / Swipe-away) mitten in Session → Historie enthält die Session
- [ ] **Rapid Start/End:** Often missing Doppelklick-/Rotation-Test — verify DB hat exakt eine Zeile pro Workout
- [ ] **Mitternachts-Streak:** Often missing Test mit Session 23:55 + Roll-over — verify Streak zählt den richtigen lokalen Tag (Emulator auf Europe/Berlin)
- [ ] **DST/Wochenstart:** Often missing Verify, dass „diese Woche" Montag-beginnend ist und nach DST-Wechsel stimmt
- [ ] **Zero-Tap nach Redesign:** Often missing Re-Run des v1.0-UAT-Testfalls — verify Ablagen/Aufheben (Acc-Fallback im Emulator) startet den Timer weiterhin ohne Tap
- [ ] **Notification nach Theme-Wechsel:** Often missing Sichtprüfung aller 4 Phasen + Lock-Screen + Colorized-Overtime — verify Farben/Icons der neuen Palette entsprechen
- [ ] **Statusbar auf hell:** Often missing Prüfung `isAppearanceLightStatusBars` — verify Icons vor Light-Blue-/White-Flächen lesbar (targetSdk 35, Edge-to-Edge)
- [ ] **Onboarding-Once:** Often missing Re-Launch- und Prozess-Tod-Test — verify zweiter Start landet direkt im Timer; Bestands-Nutzer-Politik dokumentiert
- [ ] **Rekombination:** Often missing Messung — verify Layout-Inspector zeigt ~0 Rekombinationen im Dashboard bei laufendem Timer
- [ ] **App-Icon:** Often missing Monochrome-Layer + Launcher-Cache-Reset — verify themed icon & Neustart nach Icon-Tausch
- [ ] **allowBackup:** Often missing Flag-Wechsel im selben Release wie DB-Einführung — verify Manifest sagt `false` vor v1.1-Release

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Destructive Migration shipped (Historie weg) | HIGH | Aus Rollout nehmen; DB-Version hoch + Migration aus gerettetem Schema; verlorene Daten sind **nicht** rekonstruierbar (kein Cloud-Backup, allowBackup ggf. noch true → lokales Backup prüfen); kommunizieren |
| Schema geändert ohne Version-Bump (Crash on update) | MEDIUM | Version + 1, Migration nachschreiben; ohne exportiertes Altschema: Schema vom Gerät (adb pull databases/) ableiten oder einmaliger stratégischer Reset als letztes Mittel |
| Doppel-Sessions in der DB | LOW | Dedupe-Query: gleiches `startedAt` (±2 s Toleranz) → ältere Zeile löschen; Root cause (Pitfall 3) fixen, sonst wächst es nach |
| Offene Zombie-Sessions (`endTime NULL`) | LOW | Einmalige `reconcile`-Migration/logic beim Start: abschließen oder als abgebrochen markieren; UiState filtert abgeschlossene |
| Zeitzone falsch gebucketed (nur epoch gespeichert) | LOW | Solange nur epoch-ms in der DB steht: reine Anzeige/Query-Sache — Berechnung korrigieren, keine Datenmigration nötig (genau deshalb epoch speichern!) |
| Theme-Bruch Notification/Systembar | LOW | Token-Inventory nachziehen (Pitfall-8-Liste); Channel-Änderung erfordert neue Channel-ID |
| Onboarding loopt (Flag nie geschrieben) | LOW | Flag-Write-Fix; Nutzer betroffen? einmalig setzen via Update-Check (App-Version vs. letzter gesehener Version) |
| Zero-Tap gebrochen nach Redesign | MEDIUM | UI-Diff gegen Engine-Call-Mapping zurückrollen; UAT-Testfall 10/10 wiederherstellen; künftig als Pflicht-Regressionstest verankern |

## Pitfall-to-Phase Mapping

Empfohlene v1.1-Phasen (Bezug: PROJECT.md v1.1-Ziele; Reihenfolge siehe `ARCHITECTURE.md`/`SUMMARY.md`):

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| 1 — Schema/Migration | Phase 2: Room-Foundation & Session-Recording | `app/schemas/` existiert + Migrationstest-Gerüst; kein `fallbackToDestructiveMigration` im Builder |
| 2 — Prozess-Tod-Verlust | Phase 2: Room-Foundation & Session-Recording | UAT: Swipe-away mid-Session → Historie vollständig |
| 3 — Double-Recording | Phase 2: Room-Foundation & Session-Recording | UAT: Doppelklick/Rotation → exakt 1 Zeile |
| 4 — Zeitzone/Tagesgrenzen | Phase 3: Dashboard & Stats (Speicherformat: Phase 2) | Unit-Tests: 23:55-Session, DST-Woche, Wochenstart Montag |
| 5 — Blockierende DB-Zugriffe | Phase 2 (DAO-Vertrag) + Phase 3 (ViewModels) | Code-Review: kein `runBlocking` in `ui/`; DAO suspend/Flow-only |
| 6 — Rekombinations-Fallen | Phase 3: Dashboard & Stats | Layout-Inspector: ~0 Rekombinationen bei laufendem Timer |
| 7 — Zero-Tap-Regression | Phase 1: Design-System & Timer-Redesign (+ jede Folgephase) | UAT-Testfall „Zero-Tap" (v1.0 10/10-Suite) bleibt grün |
| 8 — Theme/Notification-Bruch | Phase 1: Design-System & Timer-Redesign | Screenshot-Diff Notification aller Phasen; Statusbar-Lesbarkeit hell |
| 9 — Onboarding-Loop | Phase 4: Onboarding & Release-Polish | Zweitstart-Test + Prozess-Tod auf Onboarding-Seite + Bestands-Nutzer-Decision dokumentiert |
| DataStore-Duplikat (Integration Gotcha) | Phase 2 | Nur ein `preferencesDataStore`-Delegate im Codebase (grep) |
| allowBackup/Privacy | Phase 4: Release-Polish | Manifest-Diff + Security-Audit-Re-Check (keine neue Permission, allowBackup=false) |

## Sources

- [Migrate your Room database — Android Developers (offiziell)](https://developer.android.com/training/data-storage/room/migrating-db-versions) — Migrations-Pflicht, `fallbackToDestructiveMigration`-Datenverlust (HIGH)
- [Why Room Crashes When You Change Your Database — ProAndroidDev](https://proandroiddev.com/why-room-crashes-when-you-change-your-database-and-how-to-fix-it-ca8e3538bf57) + [Migration-Praxis (Medium)](https://medium.com/softaai-blogs/how-to-handle-room-database-migrations-like-a-pro-avoiding-data-loss-59a43992098a) — Best Practices, MigrationTestHelper (MEDIUM, mit offizieller Doku konsistent)
- [Consuming flows safely in Jetpack Compose — Android Developers (Medium)](https://medium.com/androiddevelopers/consuming-flows-safely-in-jetpack-compose-cde014d0d5a3) + [Google Issue Tracker #205590513](https://issuetracker.google.com/issues/205590513) — Flow-Collection/Re-Emission in Compose (HIGH, offiziell)
- [State and Jetpack Compose — Android Developers](https://developer.android.com/develop/ui/compose/state) — Rekompilations-Auslöser (HIGH)
- [Display content edge-to-edge — Android Developers](https://developer.android.com/develop/ui/views/layout/edge-to-edge) — Edge-to-Edge-Enforcement ab targetSdk 35, `statusBarColor` No-Op, `isAppearanceLightStatusBars` (HIGH)
- [Processes and app lifecycle — Android Developers](https://developer.android.com/guide/components/activities/process-lifecycle) + [Troubleshooting foreground services](https://developer.android.com/develop/background-work/services/fgs/troubleshooting) — Prozess-Tod trotz FGS, Restart-Verhalten (HIGH)
- [Java 8+ API-Desugaring-Tabelle — Android Developers](https://developer.android.com/studio/write/java8-support-table) + [Tick Tock: Desugaring and Timezones — Z. Sweers](https://www.zacsweers.dev/ticktock-desugaring-timezones/) — `java.time` ab API 26 nativ, Zeitzone-Daten kommen vom OS (HIGH/MEDIUM)
- Codebase v1.0 (direkt verifiziert): `TimerEngine.kt` (200-ms-Tick, Idempotenz-Guards, `endSession()`-Reset + `startService`-Kommentar), `TimerService.kt` (`START_NOT_STICKY`, kein `onTaskRemoved`), `TimerNotificationBuilder.kt` (hartcodiertes LIME, Channel-Setup, Colorized), `MainActivity.kt` (Surface PrimaryBlack, Permission in onCreate), `TimerScreen.kt` (boolean-Settings-Navigation), `TimerPreferences.kt` (DataStore-Delegate), `AndroidManifest.xml` (allowBackup=true, keine INTERNET-Permission), `KIT-ANALYSE.md` (Halluzinations-Warnung Bildwerte) (HIGH)

---
*Pitfalls research for: Flowtimer v1.1 — Room, Dashboard/Stats, Historie, Navigation, Onboarding, Redesign*
*Researched: 2026-08-15*
