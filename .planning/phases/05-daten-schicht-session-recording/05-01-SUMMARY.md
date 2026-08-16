---
phase: 05-daten-schicht-session-recording
plan: 01
subsystem: database
tags: [room, schema, room3, debug-dump, smoke-removal]

# Dependency graph
requires:
  - phase: 04-05
    provides: Room 3 Gradle foundation (room3/KSP/schemaDirectory)
provides:
  - FlowtimerDatabase v1 (sessions + sets) mit UNIQUE(sessionId, setIndex) und FK CASCADE — DB-Ebene erzwingt REC-03-Duplikatfreiheit
  - DebugDump-Werkzeug (FLAG_DEBUGGABLE-gegate Logcat-Tabellen) für alle Folge-Verifikationen
  - Sauberer Smoke-Verschnitt (SmokeDb.kt, Smoke-Schema-Ordner, App-Block entfernt)
affects: [phase-5-recorder, phase-6-summary, phase-7-history]

# Tech tracking
tech-stack:
  added: []
  patterns: [Unique-Index als Duplikat-Schutz auf DB-Ebene, suspend-only DAO (kein Main-Thread-Zugriff)]

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt
    - app/src/main/java/com/flowtimer/app/data/db/DebugDump.kt
    - app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/1.json
  deleted:
    - app/src/main/java/com/flowtimer/app/data/db/SmokeDb.kt
    - app/schemas/com.flowtimer.app.data.db.SmokeDatabase/1.json
  modified:
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt

key-decisions:
  - "DAO lastCompletedAt als SQL-Ausdruck MAX(startedAt + restActualSeconds * 1000) — approximiert die letzte Set-Aktivität ohne zusätzliche completedAt-Spalte (Schema schlank halten)"
  - "DebugDump als object mit suspend dump(dao) — Guard bleibt beim Aufrufer (FLAG_DEBUGGABLE), identisch zum 04-05-Muster"

patterns-established:
  - "SessionEntity/SetEntity mit status (ACTIVE|COMPLETED|RECOVERED) und trigger (SENSOR|MANUAL) als String-Kodierung"

requirements-completed: [REC-01 (Datenbasis)]

# Metrics
duration: 12min
completed: 2026-08-16
---

# Phase 5 / Plan 05-01: Room-Schema & Debug-Dump Summary

**FlowtimerDatabase v1 (sessions+sets, Unique-Schutz, Schema-Export) live auf dem Emulator bewiesen; Smoke-Test-Datenbank komplett entsorgt**

## Task 1: SessionDb.kt — Entities, DAO, FlowtimerDatabase

- `SessionEntity` (id, startedAt epoch-ms, endedAt nullable, presetSeconds, status) + `SetEntity` (sessionId FK CASCADE, setIndex, startedAt, restTarget/Actual/Overtime, trigger) exakt nach Research-Tabelle
- `UNIQUE(sessionId, setIndex)` + Index("sessionId") — REC-03-Duplikatfreiheit auf DB-Ebene verankert
- DAO komplett suspend: insertSession, finalizeSession(id, endedAt, status), upsertSet (@Upsert), openSessions, lastCompletedAt, allSessions/setsFor (Dump)
- Imports ausschließlich `androidx.room3.*` (grep `import androidx.room\.` ohne 3: 0 Treffer — Pitfall P-5-1 vermieden)

## Task 2: DebugDump + Smoke-Verschnitt

- `DebugDump.dump(dao)`: tabellarische Logcat-Ausgabe (Tag `SessionDb`) pro Session + Zeile je Set
- FlowtimerApp: Smoke-Block ersetzt durch debug-only Boot-Check (FLAG_DEBUGGABLE-Guard beibehalten) — baut FlowtimerDatabase und dumpty den Store
- `SmokeDb.kt` + `app/schemas/com.flowtimer.app.data.db.SmokeDatabase/` gelöscht; 0 SmokeDatabase-Referenzen im Quellbaum

## Verifikation

| Kriterium | Ergebnis |
|---|---|
| `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL |
| Schema-Export | `app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/1.json` vorhanden, enthält sessions+sets (8 Treffer) |
| room3-Imports | 0 alte `androidx.room.`-Imports |
| Smoke-Reste | 0 Referenzen; Schema-Ordner entfernt |
| Live-Boot-Check (emulator-5554) | Kaltstart → Logcat `SessionDb: sessions: 0` |

## Deviations from Plan
None.

## Issues Encountered
None.

## Next Phase Readiness
- 05-02 baut SessionEvent/SessionRecorder auf SessionDao auf; Verkabelung ersetzt den Boot-Check-Kontext nicht, sondern erweitert FlowtimerApp parallel

---
*Phase: 05-daten-schicht-session-recording · Plan 05-01 · Completed: 2026-08-16*
