---
gsd_state_version: 1.0
milestone: v2.0
milestone_name: "Trainings-Tracking"
status: "v2.0 Code KOMPLETT (Phasen 11–16, off-book) + Konsolidierungsrunde; Build/Tests/Lint grün; Emulator-Smoke-Test grün; Geräte-UAT auf echter Hardware ausstehend"
stopped_at: Konsolidierung + Lint-Bugfixes committed (23dad8c, 71add19)
last_updated: "2026-08-29T17:00:00.000Z"
last_activity: 2026-08-29
progress:
  total_phases: 6
  completed_phases: 3
  total_plans: 0
  completed_plans: 0
  percent: 50
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-15)

**Core value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.
**Current focus:** Phase 5 — Daten-Schicht & Session-Recording (geplant, bereit für /gsd-execute-phase 5)

## Current Position

Phase: 16
Plan: off-book (keine GSD-PLAN-Artifakte für 11–16; Code direkt implementiert)
Status: v2.0 Code KOMPLETT — Phase 15 (Builder: Reihenfolge/Set-Stepper/Name/Picker + PlanStore-Draft; Settings: Auto-Toggle + „Alle Daten löschen") und Phase 16 (Alt-Code geräumt, statische QA) abgeschlossen; Build grün; Unit-Tests grün (51); Lint ohne Errors; Emulator-Smoke-Test grün; Geräte-UAT auf echter Hardware ausstehend
Last activity: 2026-08-29

## Konsolidierungsrunde (2026-08-29)

Zwei Commits nach Phase 16. Motiv: Home („Heute") und Fortschritt zeigten
systematisch verschiedene Zahlen, weil dieselbe Frage an mehreren Stellen
unterschiedlich beantwortet wurde.

**23dad8c — doppelte Logik zusammengeführt**

- Streak: `domain/Streak.kt` ist die einzige Definition. Das Dashboard hatte eine
  zweite mit eigenen Regeln (nur Sessions mit ≥ 2 Sätzen, heute verpflichtend).
  Neu `bestStreakCount()`.
- Volumen: neues `domain/Volume.kt` über `training-core` (Milli-kg-Integer,
  gram-exakt) ersetzt drei separate `weight * reps`-Double-Rechnungen.
- Datenquelle: Home las `observeAll()` und zählte die laufende Session mit,
  Fortschritt nicht. Neu `observeCompleted()`; `observeAll()` entfernt.
- Week-Strip: `WeekStrip` ist die einzige Wochendarstellung, Home nutzt sie via
  `StreakWeekCard`. Der handgebaute Montag-Offset aus `Calendar.DAY_OF_WEEK` ist
  weg, ebenso Homes zweite Uhr für die Begrüßung.
- `bestForLogs()` statt 6× identischem LoggedSet-Mapping; MUSCLE_GROUPS /
  WEEKDAY_LABELS zentral; `targetDao.deleteForExercise()` (Ziele blieben als
  Waisen zurück); `finalize()` in einer Write-Transaction.

**71add19 — API-Gates + Lint**

`:app:lintDebug` lief vorher überhaupt nicht durch. Nach dem Entsperren:

- Vibration crashte auf Android 12/12L: `vibrate(VibrationEffect,
  VibrationAttributes)` existiert erst ab API 33, war aber auf S (31) gegated →
  `NoSuchMethodError` (ein Error, lief am `catch (Exception)` vorbei).
- Haptik fehlte stumm auf Android 11–13: `SEGMENT_FREQUENT_TICK` ab API 34, auf
  R (30) gegated; als inline-Konstante kompiliert das, tut aber nichts.
- `SetRunningCard` schrieb State während der Composition.
- 15 tote Resources entfernt; `mipmap-anydpi-v26` → `mipmap-anydpi`.

**Hinweis:** `local.properties` braucht `sdk.dir=C\:/...` (escaped), sonst
bricht Lint mit `PropertyEscape` ab. Datei ist gitignored, gilt also pro
Arbeitsplatz.

**Hinweis:** Phasen 11–16 wurden ohne die üblichen .planning/phases/<n>-PLAN.md-Artifakte
implementiert (off-book). Der Bauplan `milestones/v2.0-BAUPLAN.md` ist die Planquelle.

**Richtungswechsel (2026-08-19, Nutzer):** Bauplan-Entscheidung #5 (gefilterter Dataset-Seed
~970 Übungen) ist REVERSED. Kein Seed, keine Medien (GIFs/Thumbnails), kein Coil — der Nutzer
legt eigene Übungen an (Name + Muskelgruppe in Deutsch, Anlegen + Löschen). Bauplan
nachgezogen am 2026-08-19.

## Performance Metrics

**Velocity:**

- Total plans completed: 22
- Average duration: -
- Total execution time: 0 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 1 | 2 | - | - |
| 2 | 2 | - | - |
| 4 | 7 | - | - |
| 5 | 3 | - | - |
| 6 | 3 | - | - |
| 7 | 2 | - | - |
| 8 | 1 | - | - |
| 9 | 2 | - | - |

**Recent Trend:**

- Last 5 plans: -
- Trend: -

*Updated after each plan completion*
| Phase 4 P04-02 | 3 min | 2 tasks | 5 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- Roadmap v1.0: Vertical MVP in 3 Phasen (manueller Timer → Foreground Service/Notification → Motion-Erkennung)
- Roadmap v1.1: 6 Phasen fortlaufend nummeriert (4–9) nach Research-Build-Order: Tokens zuerst → Recording vor datengetriebenen Screens → Summary vor Dashboard → Onboarding spät → Polish zuletzt
- [Phase 4]: 04-01: Token-Layer auf Kit-Light getauscht (15 Kit-Tokens, Satoshi 400/500/700/900, M3-KitLightColors-Bridge, helles Window-Theme mit Force-Dark-Schutz)
- [Phase 4]: 04-01: DESIGN-01/DESIGN-03 bewusst NICHT abgehakt (requirements-Feld = Beitraege-Marker ueber 04-01 bis 04-07); Abschluss im letzten beitragenden Plan

### Pending Todos

- Phase 5 ausführen (/gsd-execute-phase 5 — Starts bei 05-01: Room-Schema; Room 3 als androidx.room3 importieren, 04-05-SUMMARY beachten)
- Phase 6 Planung muss die 3 UAT-Change-Requests aufnehmen: Notification nur im Hintergrund (TimerService! eigener Plan), Settings als 3. Tab, einklappbare Bottom-Leiste mit Swipe + Slide-Animation (in ROADMAP.md Phase-6-Sektion dokumentiert)

### Blockers/Concerns

None yet.

## Deferred Items

Items acknowledged and carried forward from previous milestone close:

| Category | Item | Status | Deferred At |
|----------|------|--------|-------------|
| v2 | Workout Summary / Historie (SUM-01..03, Room DB) | Reactiviert als v1.1-Requirements (SUM, HIST, REC) | Initialization |

## Session Continuity

Last session: 2026-08-16T07:01:33.589Z
Stopped at: Completed 04-02-PLAN.md
Resume file: None

## Operator Next Steps

- **Geräte-UAT auf echter Hardware** — der Emulator-Smoke-Test (API 36, x86_64)
  zeigt beide Tabs korrekt und crashfrei, kann aber die Kernfunktion nicht
  prüfen: Ablegen/Aufheben braucht echte Beschleunigungssensoren. Zu testen:
  Auto-Modus (Ablegen = Set, Aufheben = Rest), Notification bei gesperrtem
  Display, Vibration + Sound, Migration v3/v4 (destruktiv), Builder
  (Workout bauen/starten), „Alle Daten löschen", Verlauf/Targets.
- Die beiden neu gefundenen API-Gate-Bugs (Vibration API 33, Haptik API 34)
  betrafen Android 11–13. Falls ein Testgerät in dieser Spanne liegt: gezielt
  Vibration und Auswahl-Tick prüfen — genau dort war es vorher kaputt.
- Danach Milestone v2.0 formell abschließen (Milestone-Summary) — damit ist die E9-Vorbedingung aus dem Fusion-CONTEXT-Dokument erfüllt und die Kern-Extraktion (Fusion Schritte 3–5) kann starten
- Notizen: Quick-Log default = 3 Sätze; Restdauer pro Übung via DataStore; set_logs bleiben bei Session-Löschung bestehen; Builder-Draft persistiert in TimerPreferences
