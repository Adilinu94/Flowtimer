# Flowtimer — Verbesserungsanalyse & Fahrplan

> Erstellt: 2026-09-13 · Grundlage: Vollständige Code-Audit (46 Kt-Dateien), Build + Unit-Tests + Lint selbst ausgeführt (grün, 51 Tests),
> Anysearch-Recherche gegen Android-/Compose-Primärquellen, `mobile-design`-Skill (10 Referenzen), vorhandene Planungsartefakte.
> Trennung: **Belegt** = im Code verifiziert · **Empfehlung** = Best Practice / Risiko-Prävention.
> **Status:** abgearbeitet — siehe §0.1 für die Zuordnung Befund → Umsetzung und
> `design/V4-UMBAU.md` §5.0/§8 für den verifizierten Stand. Offen ist nur noch die
> Geräte-UAT und die Screenshot-Matrix.

---

## 0. Ausgangslage (verifiziert)

| Bereich | Stand |
|---|---|
| Build / Lint / Unit-Tests | Grün (51 Tests, `lintDebug` ohne Errors, 2026-09-13) |
| Version / SDK | v2.0.0, minSdk 26, **targetSdk 36**, compileSdk 37, Compose BOM 2026.06 |
| Kern-Pipeline | FGS `specialUse` + WakeLock bis 4h + Trigger-Sensoren/Acc-Fallback + Write-Ahead-Recording |
| **Größte offene Risiken** | **Keine Geräte-UAT** (STATE.md:145) · Session-/UI-State überlebt Recreation nicht (Portrait-Lock per Android 16 unzuverlässig) |
| Design-Divergenz | V3-REDESIGN.md (3 Tabs, Dark-First) ≠ Code (4 Tabs) |

---

## 0.1 Umsetzungsstand (2026-09-13 nachgezogen)

Die Befunde unten sind Analyse-Stand. Umgesetzt wurde danach im Umbauplan
`design/V4-UMBAU.md` (dort §5.0 = Status, §8 = Verifikationsmatrix). Kurzfassung:

| Befund | Status |
|---|---|
| 1.1 Session-State übersteht Recreation nicht | ✅ `SessionViewModel` (ViewModel + `SavedStateHandle`-Restore) + `rememberSaveable` in `AppTab.kt` |
| 1.2 Timer-Ownership zweigeteilt | ✅ Set-Semantik/Recording im `SessionViewModel`; `SessionController` ist Adapter über `SessionPreferences` |
| 1.3 Event-Kanal kann verwerfen | ✅ `Channel.UNLIMITED` im `TimerEngine` |
| 1.4 Wipe hinterlässt stale Referenzen | ✅ `endSession()` → `TrainingDataWiped` strikt geordnet; Recorder räumt `currentSessionId` |
| 1.5 Wake-Lock permanent | ✅ `handleWakeLock(state, pipeline)` — Lock nur im Accel-Fallback |
| 1.6 Pick-Up über Raw-Type-ID 25 | ✅ Pipeline-Zeile in den Einstellungen + Sensor-Log mit `gyroAssist=…`; die Schwellen bleiben Geräte-A/B |
| 2.1 Statistiken im Composition-Thread | ✅ Ableitungen in den ViewModels (`deriveHomeUiState`, `flowOn(Default)`) |
| 2.2 Auto-Modus nur einmal gelesen | ✅ `preferences.autoMode` wird im Controller live kollektiert |
| 2.3 `rememberReducedMotion()` nicht reaktiv | ✅ `ContentObserver` + `onDispose`-Abmeldung |
| 2.4 `SessionDetailScreen` imperativ | ✅ reaktiv, wie das Übungs-Detail |
| 2.5 `persistNow()` je Stepper-Tap | ✅ Trailing-Edge-Debounce, gemeinsamer Flush-Pfad |
| 2.6 `ExerciseDetailScreen` ohne Flow | ✅ `observeAll`-basiert |
| 3-P0 Touch-Targets < 48 dp | ✅ `FlowtimerSize.touchTarget` = 48 dp an allen Pillen/Zielen |
| 3-P0 Font-Scale bricht den Ring | ✅ `RING_FONT_SCALE_CAP` + `DIGIT_RING_RATIO` statt fixer 296 dp/84 sp |
| 3-P1 harte deutsche Strings | ✅ englischer Default in `values/`, Deutsch in `values-de/` (250 Einträge), Parität testgesichert |
| 3-P1 Design-Divergenz V3 | ✅ entschieden (4 Tabs bleiben); die geplante Active-Session-Dock/Quick-Start-Struktur ist umgesetzt |
| Audit-Nachtrag: Free-Training-Shortcut ohne Historie tat nichts | ✅ leerer `else`-Zweig ergänzt — landet jetzt auf dem Exercise-Picker (AppTab.kt, V4 §3.6 Versprechen) |
| 4 Kein CI | ✅ `.github/workflows/ci.yml` (Tests + Lint + androidTest-Compile, Migrationstest auf Emulator) |
| 4 Geräte-UAT | ⏳ **offen** — der einzige verbleibende Block; nur auf Hardware abarbeitbar |
| 4 Preview/Emulator-Smoke hell/dunkel + 200 % Font | ◑ `ComponentGalleryUiTest` rendert hell/dunkel × 100 %/200 % und prüft die Touch-Ziele; Pixel-Baselines (Roborazzi/Paparazzi) fehlen noch |

---

## 1. Technik — P0 (vor Release)

### 1.1 Session-State übersteht Activity-Recreation nicht — und der Portrait-Lock verliert ab Android 16 seine Garantie
**Belegt:** `AppTab.kt:86` hält `sessionExerciseIds` per `remember`; `SessionController` wird in `SessionScreen.kt:143` via `remember(key)` erzeugt. Bei Recreation (Rotation, Fold, Font-/Theme-Wechsel, Prozess-Rebirth) wird der Controller neu erzeugt → `engine.startSession()` erneut → der alte Controller detached via `DisposableEffect` → `finish()` finalisiert die laufende Session still als COMPLETED.

**Belegt (extern):** [developer.android.com/about/versions/16/behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16): ab targetSdk 36 werden Orientation-/Resizability-Constraints auf großen Screens ignoriert. `screenOrientation="portrait"` (AndroidManifest.xml:21) ist auf Tablets/Foldables kein Schutz mehr.

**Fix (zusammen, eine Arbeitseinheit):**
1. `SessionController` in ein `viewModel`-gebundenes Objekt mit `SavedStateHandle` heben (Session-IDs + Name als restore-fähiger Key).
2. `remember` → `rememberSaveable` für `sessionExerciseIds`, `sessionName`, `detailExerciseId`, `settingsOpen` (AppTab.kt:83-90).
3. `TimerEngine` bricht beim UI-Verlust nicht ab (heute ok) — aber der Recording-/Finalize-Pfad darf bei UI-Recreation **nicht** erneut feuern: Guard „SessionAlreadyActive" statt erneutem `startSession`.

### 1.2 Timer-Ownership zweigeteilt (Engine singleton ↔ Controller composable-scoped)
**Belegt:** Countdown/Sensoren leben in der App-Scope-`TimerEngine`; Set-/PR-Semantik und Recording hängen am composable-`SessionController`. Genau dieser Split erzeugt 1.1.
**Fix:** Session-spezifischer Zustand (exerciseIdx, setNum, PRs, prefill) in ein `SessionViewModel` verlagern; `SessionController` wird zu einem reinen Event-Adapter. Der Engine bleibt Singleton.

### 1.3 Session-Event-Kanal kann Events verwerfen
**Belegt:** `TimerEngine.kt:116-120` — `MutableSharedFlow(extraBufferCapacity=16, onBufferOverflow=DROP_OLDEST)`. Der `SessionRecorder` ist der **einzige** Wahrheitspfad (SessionRecorder.kt:42 nutzt `Channel.UNLIMITED`). Ein verlorenes `SetCompleted` = verlorener Satz in der Historie, kein Fehler sichtbar.
**Fix:** Engine-Seite ebenfalls auf `Channel.UNLIMITED` (Events sind selten, Speicherkosten vernachlässigbar) — Konsistenz mit dem Recorder.

### 1.4 „Alle Daten löschen" hinterlässt inkonsistente Laufzeit-Referenzen
**Belegt:** `FlowtimerApp.kt:75-81` — `clearAllTables()` löscht die offene Session-Row, aber `SessionRecorder.currentSessionId` und ein laufender `TimerEngine.sessionActive` bleiben. Nachfolgende `SetCompleted` schlagen still am FK fehl (`SessionRecorder` fängt sie im try/catch) — die Historie verliert Sets ohne Hinweis.
**Fix:** Vor dem Wipe: falls Session aktiv → `engine.endSession()` + `recorder` reset (z. B. `SessionRecorder.abortCurrent()`). Danach `clearAllTables()`.

### 1.5 Wake-Lock permanent, obwohl Trigger-Sensoren ohne CPU-Wake feuern können
**Belegt:** `TimerService.kt:106-122` hält `PARTIAL_WAKE_LOCK`, sobald `sessionActive` — auch wenn **beide** Hardware-Trigger (`TYPE_STATIONARY_DETECT`, Pick-Up) aktiv sind. Die Battery-Vorgabe („stromsparend") trifft damit nur den Accel-Fallback.
**Fix:** Wake-Lock nur akquirieren, wenn der Accelerometer-Fallback tatsächlich registriert ist (`useTriggerPutDown && useTriggerPickUp` im MotionDetector bekannt — Flag an den Service exponieren).

### 1.6 Hardware-Pick-Up über Raw-Type-ID 25
**Belegt:** `MotionDetector.kt:77` nutzt die versteckte `@SystemApi`-Konstante als Raw-Int. Fällt auf Geräten ohne Sensor graceful zurück (korrekt), aber das Core-Value hängt an OEM-Sensor-Verhalten.
**Fix (aus der Geräte-UAT heraus):** Telemetrie/Debug-Log, welche Pipeline (Trigger vs. Accel-Fallback) pro Gerät aktiv ist, damit das Realgerät-Tuning (PROJECT.md:50, ausstehend) datenbasiert wird.

---

## 2. Technik — P1

| # | Befund | Ort | Fix |
|---|---|---|---|
| 1 | Statistik/Dashboard läuft im Composition-Thread | DashboardSection.kt:81-85, HomeScreen.kt:96-119 gruppieren/gesamte Historie | Ableitungen in ViewModels mit `flowOn(Dispatchers.Default)` ziehen (ViewModel macht es bereits korrekt, Screens nicht) |
| 2 | Auto-Modus nur einmal beim Session-Start gelesen | SessionController.kt:104-106 | `preferences.autoMode` als Flow im laufenden Controller lesen |
| 3 | `rememberReducedMotion()` einmalig, nicht reaktiv | FlowtimerMotion.kt:64-74 | In `produceState`/`LaunchedEffect` mit Resume-Trigger lesen |
| 4 | `SessionDetailScreen` imperativ (`remember`+`LaunchedEffect`) statt `produceState` | SessionDetailScreen.kt:63-67 | Wie `ExerciseDetailScreen` |
| 5 | `BuilderViewModel.persistNow()` schreibt bei jedem Stepper-Tap in DataStore | BuilderViewModel.kt:126-140 | Debounced wie `setName` (400ms) |
| 6 | `ExerciseDetailScreen` liest DB einmalig (kein Flow) | ExerciseDetailScreen.kt:76-81 | `observeAll`-basiert reaktiv machen |

## 3. UI/UX — P0/P1 (belegt)

### P0
- **Touch-Targets <48dp:** REST-Preset-Pills 40dp hoch / 6dp Abstand (`SessionScreen.kt:792-834`), `GoalPill` 40dp (`DashboardSection.kt:316`) — Android-Minimum 48dp verletzt.
- **Font-Scaling bricht den Ring:** 84sp Countdown in fixer 296dp Box (`SessionScreen.kt:676`); bei 200% Font-Scale kollidiert das Layout. Lösung: Ring-Größe relativ zum Text skalieren oder Ring + Digits in `BoxWithConstraints`.

### P1
- **Home hart verdrahtete deutsche Strings** ohne strings.xml: „Guten Morgen", „HEUTE · BEREIT", „Freies Training", „Workouts/Zeit/Volumen kg", `contentDescription="Einstellungen"` — HomeScreen.kt:84-91/169-171/196/275-281/307/364/155. Rest der App ist i18n-sauber → Konsistenzbruch.
- **Design-Divergenz V3:** `design/V3-REDESIGN.md` beschreibt 3 Tabs (Trainieren/Verlauf/Übungen); Code hat 4 Tabs (AppTab.kt:73: Home/Exercises/Build/Progress) und Home ist noch „HEUTE · BEREIT". **Entscheiden:** V3 fahren oder verwerfen — heute unklar, welche Quelle die Wahrheit ist.
- **Settings-Feld/Dialog-Farben:** wiederholt Lime-auf-Weiß-Probleme latent (siehe ui-audit-2026-08-19.md).

### P1 — Research-verankert (Material 3 / Compose)
- **M3 Expressive:** Google führt seit Mai 2025 M3 Expressive (Motion/Adaptive) ein — die eigene `FlowtimerMotion`-Vokabular (Spring-Spec) ist pflichtbewusst, aber prüfen, ob `theatrical()`/`expressive()` auf OLED + 60Hz-Geräten 60fps hält.
- **Compose Strong Skipping:** [developer.android.com/.../strongskipping](https://developer.android.com/develop/ui/compose/performance/stability/strongskipping) — BOM 2026.06 enthält es voraussichtlich standardmäßig; verifizieren, dass Large-Screen-Layouts davon profitieren.
- **Health Connect:** [developers.google.com/fit/rest](https://developers.google.com/fit/rest) bzw. Health Connect — Workout-/Rest-Daten könnten später exportierbar gemacht werden (Out-of-Scope, aber als North Star dokumentieren).

---

## 4. Test- & Release-Strategie (Prüfpflicht)

| Maßnahme | Warum |
|---|---|
| **Geräte-UAT (STATE.md:145)** — Pflicht vor v2.0-Abschluss | Trigger-Sensoren, Notification bei gesperrtem Display, WakeLock, Vibration-API-Gates (4h-Gate-Bug war ABSCHNITT 1 von Lint-Gefundenen) lassen sich nicht im Emulator prüfen |
| MigrationTest bleibt grün (besteht) | schützt Historie über Room-Updates |
| Preview/Emulator-Smoke für Light+Dark + 200% Font | aktuelle Font-Clip-Risiken |
| Emulator Low-End (API 26, 2GB) | Ambient-Shader + Lazy-Komposition prüfen |

---

## 5. Reihenfolge (empfohlen) — abgearbeitet

> Diese Reihenfolge wurde eingehalten; die Schritte 2–6 sind umgesetzt (§0.1).
> Schritt 1 (Geräte-UAT) bleibt der offene Rest.

1. **Geräte-UAT** (extern blocker, alle P0/P1 danach testbar)
2. **P0 1.1 + 1.2 + 1.3** (Session-State in ViewModel — ein zusammenhängender Refactor)
3. **P0 1.4–1.6** (Lifecycle/Battery/Delete-Reset) + **P1.1/P1.2** (Main-Thread-Statistiken, Auto-Modus live)
4. **UI-P0** (Touch-Targets, Countdown-Ring-Font) 
5. **UI-P1** (Strings konsolidieren, N3/V3-Entscheid treffen, M3-Expressive-/Health-Prüfung)
6. **P2** (Debounces, produceState-Konsistenz, Detail-Screens)

---

## Abhängigkeiten / offene Entscheidungen
- **V3-REDESIGN fahren oder nicht** (Tabs-Anzahl, Session-Screen-Struktur) — blockt UI-Roadmap
- **Health-Connect-Export** als späteres Feature — kein aktueller Bedarf, aber Architektur-Note
- Geräte-UAT: Zeitpunkt/Termin extern

*Erstellt aus Voll-Audit + Anysearch-Recherche. Alle „Belegt"-Befunde verlinkt auf Datei:Zeile; alle Research-URLs angegeben.*
