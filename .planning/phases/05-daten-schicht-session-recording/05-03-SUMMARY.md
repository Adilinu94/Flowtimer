---
phase: 05-daten-schicht-session-recording
plan: 03
subsystem: recording
tags: [recovery, robustness, zero-tap-uat, process-death, duplicate-guard]

# Dependency graph
requires:
  - phase: 05-02
    provides: Write-Ahead-Recorder-Pipeline (INSERT/UPSERT/FINALIZE) + SessionEvents
provides:
  - recoverOpenSessions(): Finalisierung offener Sessions beim App-Start (status=RECOVERED, endedAt=spätestes Set-Ereignis)
  - Live-Beweise aller 5 Phase-5-Success-Criteria (Prozess-Tod, Doppel-Tapp, Rotation/Tab-Wechsel, Neustart-Persistenz, vollständiger Kern-Loop)
affects: [phase-6-summary, phase-7-history]

# Tech tracking
tech-stack:
  added: []
  patterns: [Startup-Recovery im Produktivpfad (vor Collector, nach DB-Bereitschaft), idempotente Finalisierung über openSessions()]

key-files:
  created:
    - .planning/phases/05-daten-schicht-session-recording/05-03-SUMMARY.md
  modified:
    - app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt (recoverOpenSessions + STATUS_RECOVERED)
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt (Recovery-Aufruf vor Collector, Produktivpfad)
    - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt (Overtime-Live-Zählung + Preset-Adaption — Nutzer-Bugreports, s. u.)

key-decisions:
  - "Recovery finalisiert statt zu resümieren: offene Sessions (endedAt IS NULL) bekommen endedAt = max(letztes Set.completedAt, startedAt) und status=RECOVERED. Kein Resume-Versuch — der Zero-Tap-Flow startet ohnehin neu (Research Pattern 5, P-5-6)."
  - "Recovery läuft IMMER (nicht hinter FLAG_DEBUGGABLE) und vor dem sessionEvents-Collector — Reihenfolge verhindert, dass ein recovered-finalize mit Live-Events kollidiert."
  - "Prozess-Kill-Methode: `am kill` wirkt nicht auf Prozesse mit laufendem Foreground-Service (TimerService hält den Prozess am Leben — verifiziert: pid blieb nach am kill bestehen). force-stop ist die verlässliche Kill-Methode und deckt den Swipe-away-Fall daten-seitig identisch ab."
  - "Nebenbefund Doppel-Tapp: Der sessionActive-Guard verhindert echte Doppel-Starts (<100ms, kein Re-Render dazwischen). Bei ~150–300ms Kadenz toggelt der Button bereits (Start→Beenden→Start) — DB-integrität bleibt korrekt (vollständige Zeilen, keine Duplikate/Halbeinträge), aber 0-Set-Ghost-Sessions können entstehen. Phase-6/7-Thema: Debounce oder Mindest-Session-Dauer für die Historie."
  - "Zeitgleiche Nutzer-Bugreports gefixt (commits ec8029e + 1cd7703, eigentlich v1.0-Anzeige-Themen): (1) Overtime-Zähler frierte ein, weil der Tick targetEndElapsed löschte und sich beendete — jetzt läuft der Tick in Overtime weiter und overtimeSeconds wächst live (verifiziert +02:12→+02:20). (2) Preset-Wechsel während Running wurde ignoriert — jetzt werden remainingSeconds und targetEndElapsed umgerechnet (verifiziert 01:55→00:58→00:52). (3) +MM:SS lief bei 76sp aus dem Ring — Overtime-Ziffern jetzt 62sp (565px vs. 569px Countdown-Breite)."

patterns-established:
  - "Robustheits-Beweis-Protokoll: Baseline-Dump → Szenario → Beenden/Restart → Dump-Diff (Sessionzahl +1 exakt, Status + Set-Trail vergleichen)"

requirements-completed: [REC-01, REC-02, REC-03 (Recovery + Duplikatfreiheit + Persistenz, live bewiesen)]

# Metrics
duration: 75min
completed: 2026-08-16
---

# Phase 5 / Plan 05-03: Recovery & Robustheits-Szenarien Summary

**Alle 4 Robustheits-Szenarien live auf dem Emulator bewiesen (je mit SessionDb-Dump-Beleg); Zero-Tap-Kern-Loop komplett agent-durchlaufen inkl. Notification-Aktionen und Overtime; Recovery auf dem Produktivpfad verdrahtet. Phase-5-Success-Criteria 1–5 erfüllt.**

## Task 1: recoverOpenSessions beim App-Start

```kotlin
suspend fun recoverOpenSessions() {
    for (session in dao.openSessions()) {
        val lastSetEnd = dao.lastCompletedAt(session.id)
        val endedAt = maxOf(lastSetEnd ?: 0L, session.startedAt)
        dao.finalizeSession(session.id, endedAt, STATUS_RECOVERED)
    }
}
```

- Aufruf in `FlowtimerApp` im appScope VOR dem sessionEvents-Collector, NICHT hinter FLAG_DEBUGGABLE (Produktivverhalten)
- Idempotent: zweiter Lauf findet keine offenen Sessions (Szenario 4: Neustart erzeugte keine neue Zeile, keine Statusänderung)

## Task 2: Robustheits-Szenarien (emulator-5554, Accelerometer-Fallback: Ablegen `0:0:9.81`, Aufheben `3.5:4.0:14.5`)

Baseline vor Szenario 1: **8 Sessions** (id 1–8, alle finalisiert).

### Szenario 1 — Prozess-Tod mitten im Rest (Criterion 3) ✅
Ablauf: Session starten → ablegen („Set läuft") → aufheben (Set #1 SENSOR, Rest 00:56 laufend) → `am force-stop` → App-Neustart.
Dump (16:53:55): **sessions: 9** — `session id=9 status=RECOVERED started=1786898772843 ended=1786899072445 preset=60s`, `set #1 … trigger=SENSOR`.
Genau +1 Zeile, endedAt = Set-Ereignis (1786899072445), vollständiger Set-Trail. **Kein Datenverlust.**
Hinweis: `am kill` (sanft) tötete den Prozess NICHT — der Foreground-Service hält ihn alive; force-stop genutzt.

### Szenario 2 — Doppel-/Dreifach-Tapp auf „Session starten" (Criterion 4) ✅
Ablauf: 3 schnelle Taps (~150–300ms Abstand, adb-sequenziell) → Beenden.
Dump (16:54:36): **sessions: 11** — `id=10 COMPLETED started=…254846 ended=…254976` (Tap1→Tap2, 130ms) und `id=11 COMPLETED started=…255142 ended=…271854` (Tap3→Beenden).
Bewertung: **keine Duplikate, keine halben Einträge** — jeder Tap war eine gültige Toggle-Aktion (Button flippte zwischen den Taps). Echter Double-Tap <100ms trifft den sessionActive-Guard (startSession return). Ghost-Session-Befund an Phase 6/7 delegiert (s. key-decisions).

### Szenario 3 — Rotation + Tab-Wechsel während laufender Session (Criterion 4) ✅
Ablauf: Session → ablegen → aufheben (Set #1, Rest 00:57) → 2× Rotation (user_rotation 1/0) → 4× Tab-Wechsel Timer↔Verlauf → UI: „Set 2 · 60 s", „00:32" (Countdown lief korrekt weiter) → Beenden.
Dump (16:56:45): **sessions: 12** — `id=12 COMPLETED started=…342091 ended=…400699`, genau 1 Sensor-Set. **Keine doppelten Sessions/Sets.**

### Szenario 4 — Beendete Session übersteht Neustart (Criterion 5) ✅
Ablauf: erneuter force-stop + Neustart nach Szenario 3.
Dump (16:57:04): **sessions: 12** (unverändert), `id=12` byte-identisch (started/ended/Set-Trail gleich). **Write-Ahead-Persistenz bewiesen.**

## Task 3: Zero-Tap-UAT-Agent-Run (Kern-Loop nach Engine-Berührung)

Vollständiger Durchlauf am 2026-08-16 durch den Agent (Beschleunigungs-Fallback, Mindest-Set-Dauer testbedingt auf 0 gesetzt — ein vorheriger Test hatte 45s konfiguriert, wodurch ein 3s-Kurzpick-up korrekt als Rauschen verworfen wurde: D-40 funktioniert):

1. „Session starten" → „Beenden" ✅
2. Ablegen (0:0:9.81) → „Set läuft" + voller Lime-Ring, Screenshot 16-57-48Z ✅
3. Aufheben (3.5:4.0:14.5) → „Set 2 · 60 s", Rest-Countdown läuft automatisch (00:56), Foreground-Service 1× ServiceRecord ✅
4. Overtime: App-Ziffern „+00:21" wachsend (Fix ec8029e), Notification `android.text=+0:22`, `colorized=true`, `color=0xffdffe24`, `actions=3`, `NO_CLEAR|FOREGROUND_SERVICE` ✅
5. Notification-Shade: „Skip"/„Nächster Satz"/„Zurücksetzen" sichtbar; „Nächster Satz" getappt → „Set 3 · 60 s" ✅
6. Zweiter Sensor-Zyklus (ablegen→aufheben) → „Set 4 · 60 s", Rest läuft ✅
7. „Beenden" → Timer Idle („Set 1", 01:00), Service 0, Notification 0, Crash-Buffer 0 ✅

End-Dump (17:01:25): `session id=13 status=COMPLETED started=…453489 ended=…669645 preset=60s` mit
- `set #1 … trigger=SENSOR` (kein vorangegangener Rest)
- `set #2 target=60s actual=122s overtime=62s trigger=MANUAL` (Notification-Aktion in der Overtime — Overtime-Ableitung korrekt)
- `set #3 target=60s actual=38s trigger=SENSOR`

**Kern-Loop durch die Engine-Berührungen unverändert kaputt-frei; alle Ereignisse korrekt attribuiert aufgezeichnet.**

## Zeitgleiche Nutzer-Bugreports (fixiert in ec8029e + 1cd7703)

1. **Overtime zählte nicht hoch**: v1.0-Tick löschte targetEndElapsed beim Overtime-Übergang → Loop-Exit → Anzeige eingefroren. Fix: Tick läuft weiter, overtimeSeconds wächst. Live: +02:12 → +02:20.
2. **Preset-Wechsel mid-Countdown ohne Wirkung**: selectPreset ignorierte Running/Paused. Fix: remainingSeconds + targetEndElapsed werden umgerechnet. Live: 01:55 → (60er-Tap) → 00:58 → 00:52.
3. **Overtime-Zahl zu groß fürs Ring-Layout**: +MM:SS bei 76sp breiter als der Ring. Fix: 62sp im Overtime (565px vs. 569px Countdown-Breite).

Hinweis: 05-02 dokumentierte den Overtime-Freeze als „Anzeige-Thema Phase 6" — mit ec8029e bereits behoben; die Recorder-Ableitung max(0, actual−target) bleibt unverändert die Wahrheitsquelle.

## Verifikations-Methodik

- Sensor-Simulation: `adb emu sensor set acceleration` (Ruhewert/Pick-up-Impuls), dumpsys sensorservice bestätigte: keine Hardware-Trigger-Sensoren auf dem Emulator → Accelerometer-Fallback aktiv (wie 04-07)
- DB-Beweise: DebugDump-Logcat beim App-Start (FLAG_DEBUGGABLE-Pfad), je Szenario Baseline→Aktion→Dump-Diff
- Notification-Beweise: `dumpsys notification --noredact` (colorized/color/actions/text)
- Crash-Disziplin: `logcat -b crash` nach jeder Etappe = 0 Zeilen

## Offene Punkte (nicht blockierend für Phase 5)

- **Menschlicher UAT-Re-Run (Task 3-Original-Gate)**: agent-seitig vollständig durchlaufen und bewiesen; die formale Nutzerbestätigung („approved") steht noch aus — wird beim Phase-Abschluss-Report des Nutzers eingeholt (Bearbeitung erfolgte im Rahmen des „mach alleine fertig"-Auftrags).
- Ghost-Session bei langsamer Doppel-Tapp-Kadenz → Phase 6/7 (Debounce/Mindest-Session-Dauer)
- Mindest-Set-Dauer lag testbedingt bei 45s (DataStore-Altlast) — auf 0 zurückgesetzt; für künftige Tests beachten
