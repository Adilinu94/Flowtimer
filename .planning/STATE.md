---
gsd_state_version: 1.0
milestone: v3.0
milestone_name: "Nothing-Redesign"
status: "executing"
stopped_at: Phase 17 Plan 06 — Geraete-Stresstest vom 2026-10-20 mit 11 behobenen Befunden, Gate-Kette gruen, menschliche UAT-Freigabe offen
last_updated: "2026-10-20T15:00:00.000Z"
last_activity: 2026-10-20
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 6
  completed_plans: 5
  percent: 83
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-10-10)

**Core value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.
**Current focus:** Phase 17 — Nothing Dark Contract + Fonts; Geraete-Stresstest abgeschlossen, es fehlt die menschliche UAT-Freigabe und eine Entscheidung zum Session-Loeschverhalten

## Current Position

Phase: 17 (Plan 06 — Abschluss in Arbeit, menschlicher Checkpoint offen)
Plan: 17-06
Status: Geraete-Stresstest auf dem echten Handy (Xiaomi 21081111RG) vom 2026-10-20 abgeschlossen: 11 Befunde behoben (Muskel-Chips, Rest-Preset 90 s, Dock-Text, RECOVERED-Hinweis, Workout-Plural, Builder-Name, Home-Header, Nav-Pill), 2 Befunde zur Entscheidung offen (Session-Loeschung laesst Saetze stehen; „Zum Loeschen lange druecken"-Hinweis). Signalton-Diagnose abgeschlossen: der Ton liegt jetzt auf dem Wecker-Stream und ist auf die Kopfhoerer-Senke gepinnt. Gate-Kette gruen: 134 + 46 Tests, Lint ohne Errors. **offen: menschliche UAT-Freigabe**
Last activity: 2026-10-20 — Stresstest, Design-Fixes, Signalton-Diagnose, Zeitansage (Ansage bei 60/30/10 s), Probe-Daten geloescht, Daten des Nutzers nach dem Test zurueckgesetzt und verifiziert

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

Last session: 2026-10-19T22:55:00.000Z
Stopped at: Phase 17 Plan 06 — Gates grün, Nav Icon-only umgesetzt, **menschliche UAT-Freigabe offen**
Resume file: `.planning/phases/17-nothing-dark-contract-fonts/17-06-SUMMARY.md` (Checkpoint-Protokoll)

## Operator Next Steps

### Sofort (nächste Sitzung)

1. **Phase-17-UAT am Handy** — der Debug-Build ist installiert
   (`55j7xkiffixsyhxg`, Xiaomi 21081111RG, Android 14). Der Stresstest vom
   2026-10-20 hat bereits geprüft: Kaltstart, alle Screens, Einstellungen,
   Übungen, Builder, Session-Countdown, Dock, Notification, Hintergrund,
   Rotation, Verlauf, Light/Dark. Offen bleibt die **menschliche**
   Bestätigung: Anmutung (Dark-Kaltstart, Doto-Hero, Rot-Regel, kein
   Jitter), der **Signalton bei stummem Gerät** (muss über die
   Bluetooth-Kopfhörer kommen, darf nicht aus dem Handylautsprecher) und der
   Zero-Tap-Loop (Ablegen/Aufheben) — beim Sensorpfad hat der Nutzer am
   2026-10-20 entschieden, ihn zunächst offenzulassen.
2. **Zwei Entscheidungen aus dem Stresstest:**
   - *Session löschen lässt die Sätze stehen.* `set_logs` haben keine
     Session-Beziehung, die Sätze bleiben in der Übungshistorie und im
     PR-Bestand, einzelne Sätze sind nicht löschbar. Fix = `sessionId` in
     `set_logs` (Schema v8) oder Löschen über das Session-Zeitfenster.
   - *„Zum Löschen lange drücken" unter jeder Verlauf-Karte.* Entfernen oder
     als Träger-Kontextmenü ersetzen.
3. Nach „approved" Phase 17 schließen und Phase 18 planen. Light-Finalisierung
   bleibt Phase 21, Glas-Umbau bleibt Phase 20.
4. Der Bottom-Nav ist **Icon-only** (Nutzerentscheid 2026-10-19). Wenn der
   Nutzer doch wieder Namen sehen will, ist das eine kleine Rückbau-Arbeit an
   `AppTab.kt`/`AdaptiveScaffold.kt` plus eine Entscheidung, wie „Fortschritt"
   in die Spalte passt (Label-Rolle = 83,7 dp, Spalte = 72 dp).
5. **Hinweis zum Testbetrieb:** Die Testartefakte des Stresstests wurden aus
   der Geräte-DB entfernt und verifiziert (1 Session „Freies Training",
   3 Sätze, PR 65 kg × 7, 8 Übungen). Ein Backup der DB liegt unter
   `C:\Users\adini\AppData\Local\Temp\opencode\db-backup-before-cleanup`.

### Geräte-UAT auf echter Hardware

- Der Emulator-Smoke-Test (API 36, x86_64) lief am 2026-10-19 in **drei
  ANRs** (FocusEvent-Timeout 5015–5018 ms). Die Traces zeigen keinen
  App-Deadlock, sondern VSync-/Compose-Layout-Pässe bei hoher Systemlast
  (`system_server` 62 %, `graphics.composer` 58 % kernel) auf einem Host mit
  ~3 GB freiem RAM und laufenden Gradle-Daemons. Auf dem echten Gerät:
  Kaltstart 0,5–1,7 s, kein ANR, kein Crash. Als Umgebungsproblem
  eingeordnet — **bei wiederholtem Auftreten auf dem Emulator erneut
  prüfen, nicht als grün werten**.
- Zu testen (Kernfunktion braucht echte Sensoren): Auto-Modus (Ablegen = Set,
  Aufheben = Rest), Notification bei gesperrtem Display, Vibration + Sound,
  Migration v3/v4 (destruktiv), Builder (Workout bauen/starten),
  „Alle Daten löschen", Verlauf/Targets.
- **Neu in der UAT mitzuprüfen** (aus dem V4-Umbau,
  `design/V4-UMBAU.md` §5.0/§8):
  - **Gyro-Unterstützung** (§3.11): Schwellen `SensitivityProfile.gyroTolerance`
    gegen Fehl- und Nichtauslösungen abgleichen; Logzeile
    `gyroAssist=…` in `logcat` mitlesen, Pipeline-Anzeige in den Einstellungen
    gegen die Realität prüfen (Trigger vs. Accel-Fallback).
  - **Wake-Lock** (§1.5): nur im Accel-Fallback aktiv — auf einem Gerät *mit*
    Trigger-Sensoren darf kein `Flowtimer::TimerService`-Lock in `dumpsys
    power` stehen.
  - **Recreation/Rotation** (§1.1): während einer laufenden Session drehen bzw.
    Split-Screen öffnen — die Session darf **nicht** als COMPLETED enden und der
    Dock muss den Zustand behalten.
  - **≥ 600 dp** (§3.9): Tablet/Foldable aufgeklappt — Nav-Rail statt Tab-Leiste,
    Zwei-Pane in Verlauf/Übungen. Die Rail ist auf Icon-only mitgezogen worden;
    ihr 72-dp-Item ist damit breiter als nötig (Ausholzen gehört Phase 20).
  - **Audio/Android 17** (§1.2): FGS startet im Vordergrund, Chime + Ducking
    hörbar, keine `AudioHardening`-Zeile im Log.
  - **Notiz + PR-Verlauf** (§3.4): Notiz schreiben, App killen, wieder öffnen —
    Notiz muss stehen; PR-Karte gegen die Trainingshistorie plausibilisieren.
- Die beiden neu gefundenen API-Gate-Bugs (Vibration API 33, Haptik API 34)
  betrafen Android 11–13. Falls ein Testgerät in dieser Spanne liegt: gezielt
  Vibration und Auswahl-Tick prüfen — genau dort war es vorher kaputt.
- Danach Milestone v2.0 formell abschließen (Milestone-Summary) — damit ist die E9-Vorbedingung aus dem Fusion-CONTEXT-Dokument erfüllt und die Kern-Extraktion (Fusion Schritte 3–5) kann starten
- Notizen: Quick-Log default = 3 Sätze; Restdauer pro Übung via DataStore; set_logs bleiben bei Session-Löschung bestehen; Builder-Draft persistiert in TimerPreferences
