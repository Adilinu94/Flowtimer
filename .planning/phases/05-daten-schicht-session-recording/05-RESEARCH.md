# Phase 5: Daten-Schicht & Session-Recording - Research

**Researched:** 2026-08-16
**Domain:** Android/Room 3 — lokale Persistenz für Workout-Sessions: Write-Ahead-Recording (INSERT bei Session-Start, Updates pro Set, FINALIZE vor State-Reset), Trigger-Attribution (Sensor vs. manuell), Crash-/Prozess-Tod-Recovery, Duplikat-Schutz
**Confidence:** HIGH (alle kerntragenden Fakten direkt am v1.0/Phase-4-Quellcode verifiziert: `TimerEngine.kt`, `TimerService.kt`, `MotionDetector.kt`, `TimerState.kt`, `FlowtimerApp.kt`, `app/build.gradle.kts`; Room-3-Verhalten in 04-05 live bewiesen)

> **Geltungsbereich dieser Research:** DATEN-SCHICHT. Es gibt keinen UI-Anteil — der Verlauf-Tab bleibt Empty-State bis Phase 7, das Summary ist Phase 6. Diese Research liefert dem Planner das Event-Modell des Engine, die Integrationspunkte, das Room-Schema, Recovery- und Idempotenz-Mechanik sowie die Verifikationswerkzeuge (Debug-Dump statt Test-Framework).

<user_constraints>

## User Constraints (aus ROADMAP.md / REQUIREMENTS.md / PROJECT.md)

### Locked Decisions (projektweit)

- **Offline-Versprechen:** KEINE INTERNET-Permission, alle Daten lokal (ASVS L1, `workflow.security_enforcement = true`, `security_block_on = high`). Permission-Set bleibt v1.0-identisch eingefroren.
- **Core Value unantastbar:** Der Zero-Tap-Loop (ablegen = Set, aufheben = Rest) darf durch das Recording nicht brechen — Phase 4 hat das per Blacklist garantiert; Phase 5 **muss** dafür den Kern erweitern, deshalb gilt: emit-only-Diffs am Engine + voller Zero-Tap-UAT-Re-Run als Phasen-Abschluss (wie 04-07 Task 2).
- **REC-01:** Jede gestartete Session wird lokal aufgezeichnet (Room DB) — auch bei Prozess-Tod mitten im Workout (Write-Ahead-Recording + Recovery beim App-Start).
- **REC-02:** Pro Set werden Ziel-Rest, Ist-Rest, Overtime und Trigger-Quelle (automatisch per Sensor vs. manuell) aufgezeichnet.
- **REC-03:** Keine Doppel-Einträge bei Rotation/Re-Subscribe; aufgezeichnete Sessions überstehen App-Neustarts vollständig.
- **Modus:** mvp-style execution (ROADMAP) — Pläne als vertikale Slices organisieren.
- **Daten-Export ist v2** (DATA-01): Das Schema muss nichts für Export vorbereiten, aber saubere epoch-basierte Timestamps führen.
- **allowBackup bleibt unangetastet** (POL-01, Phase 9).

### Claude's Discretion

- Entity-/DAO-Struktur, Trigger-Quell-Enum-Kodierung, Recovery-Semantik (Status-Werte), Verkabelungsort des Recorders, Debug-Dump-Werkzeug — solange REC-01..03 und die Success Criteria erfüllt werden.
- Ob der Engine explizite Emit-Hooks bekommt (Pattern 2) oder reines State-Derivation (Pattern 3) — Empfehlung siehe unten; Entscheidung dokumentieren.

### Deferred Ideas (OUT OF SCOPE)

- Session-Resume nach Prozess-Tod (der laufende Timer startet nicht neu — nur die **Daten** werden per Recovery vervollständigt; der Engine-State ist Memory-only, das ist v1.0-Verhalten und bleibt so).
- UI für Historie/Summary (Phase 6/7), Statistik-Ableitungen (Phase 7), Export (v2).
- Aufzeichnung von Timer-Läufen **ohne** aktive Session (`sessionActive == false`, v1.0-Modus ohne Sensoren) — eine „Session" im Flowtimer-Sinne ist per D-38 die motion-gesteuerte Workout-Session.

</user_constraints>

## Phase Requirements

- **REC-01** → Success Criterion 1, 3, 5 (Write-Ahead + Recovery)
- **REC-02** → Success Criterion 2 (per-Set-Felder + Trigger-Quelle)
- **REC-03** → Success Criterion 4, 5 (Idempotenz)

## Summary

Der v1.0-Kern-Loop ist ein Memory-only-State (`TimerEngine._state: MutableStateFlow<TimerState>`) ohne Persistenz — Prozess-Tod verliert heute alles. Phase 5 fügt eine Recorder-Schicht hinzu, die Engine-Übergänge in eine Room-DB schreibt: `SessionEntity` (1 Zeile pro `startSession()`,Write-Ahead-INSERT) + `SetEntity` (1 Zeile pro abgeschlossenem Set mit Ziel-/Ist-Rest, Overtime, Trigger-Quelle). Die Trigger-Attribution ist aus reinem State-Derivation **nicht zuverlässig** möglich (Sensor-Pickup und manuelles „Nächster Satz" erzeugen nahezu identische Übergänge) — deshalb Empfehlung: emit-only Listener-Hooks im Engine (vorbestehendes Wiring-Muster `detector.listener = timerEngine` in `FlowtimerApp`), null Logik-Änderung, Verhalten per UAT-Re-Run bewiesen. Duplikat-Schutz über Single-Writer (application-scoped, genau einmal verkabelt) + UNIQUE(sessionId, setIndex) + Upser-Semantik. Recovery beim App-Start finalisiert offene Sessions aus dem Set-Trial (endedAt = letztes Set-Ereignis, Status RECOVERED). Verifikation ohne Test-Framework über FLAG_DEBUGGABLE-gated DB-Dump in Logcat (bewährtes 04-05-Muster).

## Architectural Responsibility Map

| Baustein | Verantwortung | Datei |
|---|---|---|
| Room-Schema (Entities/DAO/DB) | Persistenz sessions+sets, UNIQUE-Constraints, Schema-Export | `app/src/main/java/com/flowtimer/app/data/db/` (neu: SessionDb.kt) |
| SessionRecorder | Engine-Events → DAO-Writes; lebt applikationsweit, Single-Writer | `app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt` (neu) |
| Engine-Emit-Hooks | feuert Recording-Events an einem Listener (emit-only, keine Logik) | `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` (minimal erweitert) |
| Recovery | App-Start: offene Session finalisieren | `FlowtimerApp.onCreate` (ersetzt den 04-05-Smoke-Block) |
| Debug-Dump | Logcat-Ausgabe der DB nach Finalize/Recovery (nur FLAG_DEBUGGABLE) | `data/db/DebugDump.kt` (neu, throwaway-frei, bleibt für Phase 6/7-Verifikation nützlich) |

## Project Constraints (aus PROJECT.md)

- ASVS L1 enforced; DB liegt im App-Sandbox (`/data/data/com.flowtimer.app/databases/`) — keine Verschlüsselungs-Anforderung über Standard-Sandbox hinaus (keine sensitiven Daten: Trainingszeiten).
- Keine neuen Permissions, kein INTERNET, allowBackup unverändert.
- Keine Test-Infrastruktur (`app/src` nur `main/`) — Verifikation via Debug-Build + Logcat + Schema-JSON-Artefakt.
- Sprache: UI-Strings Deutsch, Code-Identifikatoren Englisch (wie Phase 4).

## Standard Stack

### Core (bereits in Phase 4 verankert, 04-05)

- `androidx.room3:room3-runtime:3.0.1` + `androidx.room3:room3-compiler:3.0.1` (KSP)
- KSP `2.3.11`, Room-Gradle-Plugin `room3 { schemaDirectory("$projectDir/schemas") }` — **steht bereits in `app/build.gradle.kts`, kein Gradle-Zuwachs nötig**
- **Pitfall (04-05 bewiesen):** Imports sind `androidx.room3.*`, NICHT `androidx.room.*`

### Supporting

- kotlinx-coroutines (bereits da): Recorder-Scope `SupervisorJob + Dispatchers.IO`
- Room-JournalMode: Default (AUTOMATIC → WAL auf normalen Geräten) — Write-Ahead auf Storage-Ebene gratis; das „Write-Ahead-Recording" im Requirement meint aber das **Anwendungs-Muster** (früh INSERT, inkrementell UPDATE), nicht nur den DB-Journal-Modus

## Package Legitimacy Audit

Keine neuen Packages. Alles läuft auf bestehenden Abhängigkeiten (room3, coroutines, lifecycle). Kein Export, kein Backup-Path, kein Netzwerk.

## Architecture Patterns

### System Architecture Diagram

```
MotionDetector (Sensor)          UI / Notification-Actions (manuell)
        │ onPutDown/onPickUp              │ start/pause/nextSet/skip/reset
        ▼                                 ▼
   ┌─────────────── TimerEngine (State-Maschine, v1.0-Kern) ──────────────┐
   │  _state: MutableStateFlow<TimerState>  ( unverändert )               │
   │  + sessionEvents: SharedFlow<SessionEvent>  ( NEU, emit-only )        │
   └──────┬───────────────────────────────────────────────────────────────┘
          │ collect (genau 1 Subscriber, applikationsweit)
          ▼
   SessionRecorder ── Dao-Writer, IO-Dispatcher, Idempotenz-Guard
          │ INSERT / UPDATE / FINALIZE
          ▼
   FlowtimerDatabase (Room) ── sessions ▼ 1:N ▼ sets [UNIQUE(sessionId,setIndex)]
          ▲
          └── Recovery: FlowtimerApp.onCreate → offene Session → RECOVERED
```

### Pattern 1: Write-Ahead-Recording-Contract (Success Criterion 5)

| Engine-Übergang | DB-Aktion | Timing |
|---|---|---|
| `startSession()` (Guard `if (sessionActive) return`) | `INSERT sessions(startedAt=now, presetSeconds, status=ACTIVE)` — **bevor** Motion-Detection startet | Session-Start |
| Set abgeschlossen (Pickup mit `sessionActive` ODER manuelles nextSet während Session) | `UPSERT sets(sessionId, setIndex, startedAt, restTarget, restActual, overtime, trigger)` | pro Set |
| `endSession()` | `UPDATE sessions SET endedAt=now, status=COMPLETED` — Emit **vor** dem State-Reset im Engine | Session-Ende |
| App-Start mit `endedAt IS NULL` | `UPDATE … status=RECOVERED, endedAt=<letztes Set-Ereignis oder now>` | Recovery |

### Pattern 2: Trigger-Attribution via emit-only Engine-Hooks (EMPFOHLEN)

**Problem:** `onSetFinished()` (Sensor) ruft intern `nextSet(); start()` — ein manuelles „Nächster Satz" + Start erzeugt dieselbe State-Sequenz (`currentSet+1`, später `Running`). State-Derivation müsste auf Timing-Heuristiken (gleiche-Frame-Übergänge) raten → REC-02 nicht robust erfüllbar.

**Lösung:** TimerEngine bekommt ein `interface SessionEventListener { fun onEvent(e: SessionEvent) }` (oder ein `MutableSharedFlow<SessionEvent>`), das an den exakten Verzweigungspunkten feuert — analog zum bestehenden, bewährten Wiring `detector.listener = timerEngine; timerEngine.motionDetector = detector` in `FlowtimerApp`:

- `startSession()`: `SessionStarted(startedAt, presetSeconds)` — nach dem Guard, vor `motionDetector?.start()`
- `onSetFinished()` Sensor-Pfad: `SetCompleted(setIndex, trigger=SENSOR, startedAt, restTarget, restActual, overtime)` — vor `nextSet()`
- `nextSet()` während Session (manuell): `SetCompleted(..., trigger=MANUAL)` 
- `endSession()`: `SessionEnded(endedAt)` — **erste Zeile**, vor jedem State-Reset („FINALIZE vor dem State-Reset")

**Disziplin:** emit-only — keine Conditions ändern, keine bestehenden Zeilen umbauen, nur Event-Feuerungen einfügen. Der Zero-Tap-Loop bleibt verhaltensidentisch; bewiesen durch den UAT-Re-Run in 05-03. Ein null-listener/leerer Collector ist der Normalfall ohne Recorder (z. B. in Unit-Kontexten) → Hooks müssen null-safe sein.

### Pattern 3: Alternative — reines State-Derivation (VERWORFEN, dokumentiert)

Recorder collectet `engine.state` und leitet Übergänge ab (idle→running, currentSet-Increment, setInProgress-Flanken). Vorteile: Engine-Datei unberührt. Nachteile: Trigger-Attribution nur heuristisch (REC-02 verletzt), Set-Boundary-Derivation wird durch Pause/Resume/Skip fragil, mehr Zustands-Duplikat im Recorder = zweite State-Maschine = klassische Drift-Bugquelle. Verworfen wegen REC-02-Verbindlichkeit.

### Pattern 4: Single-Writer + Constraint-Idempotenz (REC-03)

- **Genau ein** `SessionRecorder` applikationsweit, erzeugt und verkabelt in `FlowtimerApp` (lazy, wie `timerEngine`) — ViewModel/Activity/Service erstellen **nie** eigene Instanzen und subscribieren nie selbst.
- Doppel-Tapp auf „Session starten": `startSession()`-Guard (`if (sessionActive) return`) verhindert das zweite Event → kein zweiter INSERT.
- Re-Subscribe/Rotation: betrifft nur UI-Collectors des StateFlow — der Recorder hängt nicht in der Composition.
- Letzte Verteidigungslinie: `UNIQUE(sessionId, setIndex)` + `ON CONFLICT … DO UPDATE` (Upsert) — selbst ein doppelt gefeuertes Set-Event kann keine Doppelzeile erzeugen.
- Recorder-interner In-Memory-Guard (lastInsertedSessionId, letzte setIndex) fängt Doppel-Events vor der DB ab.

### Pattern 5: Recovery ohne Session-Resume

`FlowtimerApp.onCreate` (ersetzt den 04-05-Smoke-Block): Query `SELECT * FROM sessions WHERE endedAt IS NULL` → für jede offene Session `endedAt = COALESCE(MAX(sets.completedAt), startedAt)`, `status = RECOVERED`. Da der Engine-State Memory-only ist, startet die App im Idle — das ist akzeptiertes v1.0-Verhalten; REC-01 verlangt Datenvollständigkeit, keine Fortsetzung. Der Recovery-Lauf loggt im Debug-Build via Debug-Dump.

### Pattern 6: Debug-Verifikation ohne Test-Framework (Success Criterion 1: „Debug-Seed/DB-Inspektion")

- `DebugDump.kt`: `fun dump(context, tag)` — nur ausgeführt unter `(applicationInfo.flags and FLAG_DEBUGGABLE) != 0` (04-05-Muster). Listet sessions+sets als Tabelle in Logcat.
- Aufgerufen: nach Recovery im App-Start + nach `SessionEnded` (Recorder-Hook).
- DB-Datei-Pfad für manuelle Vertiefung: `adb shell run-as com.flowtimer.app ls databases/` — aber Logcat-Dump ist das Primärwerkzeug (Windows-Host ohne sqlite3-CLI-Garantie).
- Szenario-Verifikation auf emulator-5554 mit Accelerometer-Fallback (`adb emu sensor set acceleration …`, 04-07-UAT-Methode): Set machen → Rest → Overtime → Beenden → Logcat zeigt 1 Session, N Sets, Trigger SENSOR; manuelles nextSet → Trigger MANUAL; App-Kill im Rest → Neustart → RECOVERED.

### Anti-Patterns to Avoid

- **Zweite State-Maschine im Recorder** (abgeleiteter Vollzustand statt Event-Konsum) — Drift zwischen Engine und Recorder.
- **Timestamps aus `SystemClock.elapsedRealtime()` persistieren** — reboot-instabil; persistente Zeitpunkte IMMER `System.currentTimeMillis()` (epoch UTC). elapsedRealtime bleibt ausschließlich Engine-intern (targetEndElapsed).
- **Recorder-Logs/Seeds in Release-Builds** — Debug-Pfade konsequent hinter FLAG_DEBUGGABLE.
- **Set-Events selbst nach Min-Dauer filtern** — MotionDetector filtert bereits (`heldMs >= minSetDurationSec*1000`, MotionDetector.kt:210); doppelt gefiltert würde Pickup-Events verschlucken.
- **DAO-Zugriff vom Main-Thread** — alle Writes über `Dispatchers.IO`-Scope des Recorders.
- **Recording von Timer-Läufen ohne Session** (`sessionActive == false`) — kein Workout, kein Datensatz.

## Event & Schema Design (Verifikationsgrundlage für den Planner)

```kotlin
// Event-Typen (sealed interface SessionEvent)
SessionStarted(startedAtEpochMs: Long, presetSeconds: Int)
SetCompleted(setIndex: Int, startedAtEpochMs: Long, restTargetSeconds: Int,
             restActualSeconds: Int, overtimeSeconds: Int, trigger: TriggerSource)
SessionEnded(endedAtEpochMs: Long)
enum class TriggerSource { SENSOR, MANUAL }

// Rest-Begriffe (Kodierungs-Konvention, am Engine-Fluss abgelesen)
// restTarget  = selectedPreset beim Start des Rests
// restActual  = Sekunden von Rest-Start bis Set-Ende (Pickup/manueller Abschluss/Skip) — KEIN Overtime-Anteil
// overtime    = Sekunden über target hinaus (aus state.overtimeSeconds beim Set-Abschluss)
```

```kotlin
@Entity(
    tableName = "sessions",
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,            // epoch ms
    val endedAt: Long?,             // null = offen (ACTIVE)
    val presetSeconds: Int,         // Preset zum Session-Start
    val status: String,             // ACTIVE | COMPLETED | RECOVERED
)

@Entity(
    tableName = "sets",
    foreignKeys = [ForeignKey(entity = SessionEntity::class,
        parentColumns = ["id"], childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index(value = ["sessionId", "setIndex"], unique = true)],
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val setIndex: Int,              // 1-basiert, folgt state.currentSet
    val startedAt: Long,            // epoch ms — Set-Beginn (ablegen)
    val restTargetSeconds: Int,
    val restActualSeconds: Int,
    val overtimeSeconds: Int,
    val trigger: String,            // SENSOR | MANUAL (CHECK nicht nötig — Enum-mapped)
)
```

DAO-Mindestumfang: `insertSession`, `finalizeSession(id, endedAt, status)`, `upsertSet`, `openSessions(): List<SessionEntity>`, `lastSetTime(sessionId): Long?`, `observeAll…` (für den Debug-Dump; Phase 6/7 erweitern hier).

**SmokeDb-Verschnitt:** `SmokeDb.kt` + Smoke-Block in `FlowtimerApp` + `app/schemas/com.flowtimer.app.data.db.SmokeDatabase/` werden GELÖSCHT und durch `FlowtimerDatabase` (v1) ersetzt — Schema-Version startet bei 1, sauberer Cut wie in 04-05 dokumentiert.

## Rest-Flow-Zeitpunkte (für restActual-Berechnung im Planner)

1. Rest startet: `onSetFinished()` → `nextSet(); start()` — Rest-Start = dieser Zeitpunkt (epoch merken beim Event `SetStarted`-Äquivalent: pickup). Achtung: der Engine feuert kein explizites „RestStarted" — der Recorder leitet den Rest-Start aus dem vorherigen `SetCompleted`-Zeitpunkt ab (Pickup-Zeitpunkt = Rest-Beginn). Für manuelles nextSet gilt dasselbe (Button-Zeitpunkt).
2. Rest endet: nächster `SetCompleted` (= nächstes Ablegen + gültiger Pickup ODER nächstes manuelles nextSet/Skip) oder `SessionEnded`.
3. `restActual = SetCompleted.startedAt − vorheriger Rest-Start` (gestützt auf die Event-Zeitpunkte, NICHT auf remainingSeconds — pausierte Anteile zählen als Ist-Rest, das ist die real erlebte Ruhezeit).
4. Overtime: `overtimeSeconds` aus dem State beim Set-Abschluss-Event mitschicken (Engine-Event trägt sie).

> Punkt 1-4 sind eine Konvention mit Gestaltungsraum: Der Planner darf restActual auch als „Rest-Ende minus Rest-Start auf Basis der Event-Timestamps" einfrieren, solange Ziel (REC-02: Ziel vs. Ist vs. Overtime trennen) erfüllt und dokumentiert ist.

## Pitfall Register

| # | Pitfall | Gegenmaßnahme |
|---|---|---|
| P-5-1 | `androidx.room` statt `androidx.room3` importiert (04-04-Fehler wiederholt) | Erste Compile-Iteration greift die Imports direkt ab; acceptance grep |
| P-5-2 | Engine-Hooks verändern Verhalten (Zero-Tap-Bruch) | emit-only-Disziplin + diff-Review (nur Zusatzzeilen) + UAT-Re-Run 05-03 |
| P-5-3 | FINALIZE nach State-Reset → endSession-Reset vernichtet Event-Daten | `SessionEnded`-Emit als erste Anweisung in `endSession()` |
| P-5-4 | Doppel-Recorder durch ViewModel-Erzeugung | Recorder nur in `FlowtimerApp` lazy; UI bekommt ihn nie zu sehen |
| P-5-5 | elapsedRealtime persistiert | Nur System.currentTimeMillis in Events/Entities |
| P-5-6 | Recovery läuft synchron im onCreate auf Main | Recovery im bestehenden IO-Scope (wie 04-05-Smoke) |
| P-5-7 | Schema-Export landet neben Smoke-Altlast | Smoke-Schema-Verzeichnis mitlöschen; `app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/1.json` muss existieren |
| P-5-8 | WAL + Process-Kill schreibt nicht sofort | Room-WAL flushed bei Commit der Transaktion; jede DAO-Op ist eine eigene Transaktion → Verlustfenster ≈ 0 nach Rückkehr der suspend-Funktion. FINALIZE-Write mit `withContext(IO)` im Recorder; Recovery deckt den Restfall |
| P-5-9 | `startSession()` ohne folgenden Set → leere Session-Zeile | Status COMPLETED mit 0 Sets ist korrekte Historie (Session wurde gestartet & beendet); Debug-Dump zeigt es; keine Sonderbehandlung |

## Open Questions (vom Planner zu entscheiden — keine Nutzerrunde nötig)

1. Genauer Event-Mechanismus am Engine: `SharedFlow<SessionEvent>` vs. Listener-Interface (beide emit-only; Empfehlung SharedFlow, weil null-safe ohne Listener-Guard und mit dem StateFlow-Idiom konsistent).
2. Ob `SetCompleted` beim **Skip** (Rest vorzeitig abgebrochen, `skip()→reset()`) ebenfalls als MANUAL-SetCompleted gezählt wird oder als eigener Trigger `SKIPPED` — Empfehlung: MANUAL genügt (REC-02 unterscheidet nur Sensor vs. manuell), aber restActual < restTarget dann korrekt abbilden.

## Verification Architecture

- **Build-Gate:** `./gradlew :app:assembleDebug` exit 0 + Schema-JSON existiert
- **Statische Gates:** keine Engine-Logik-Zeilen entfernt (diff nur Zusatz), `System.currentTimeMillis` in Entities, keine neuen Permissions
- **Funktionale Verifikation (Emulator, Accelerometer-Fallback):** Zero-Tap-Loop mit gleichzeitiger Logcat-DB-Dump-Beobachtung; Kill-/Rotation-/Doppel-Tapp-Szenarien
- **Human Checkpoint:** finaler Zero-Tap-UAT-Re-Run (wie 04-07 Task 2) — Kern-Loop-Beweis nach Engine-Berührung

## Estimation

3 Pläne (Slices): 05-01 Schema/DAO/DB + Smoke-Verschnitt · 05-02 Engine-Hooks + Recorder + Wiring · 05-03 Recovery + Robustheits-Szenarien + UAT-Re-Run. Phase-4-Erfahrung: inline-Ausführung je Plan 15-45 min.
