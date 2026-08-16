---
phase: 05-daten-schicht-session-recording
reviewed: 2026-08-16T17:10:00Z
depth: standard
files_reviewed: 12
files_reviewed_list:
  - app/build.gradle.kts
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
  - app/src/main/java/com/flowtimer/app/data/db/DebugDump.kt
  - app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt
  - app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt
  - app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt
  - app/src/main/java/com/flowtimer/app/service/TimerEngine.kt
  - app/src/main/java/com/flowtimer/app/service/TimerService.kt
  - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
  - app/src/main/java/com/flowtimer/app/ui/components/GlassSurface.kt
  - app/src/main/java/com/flowtimer/app/ui/theme/AmbientBackground.kt
findings:
  critical: 0
  warning: 1
  info: 5
  total: 6
status: issues_found
---

# Phase 5: Code Review Report

**Reviewed:** 2026-08-16T17:10:00Z
**Depth:** standard
**Files Reviewed:** 12 (Daten-Layer vollständig; UI-Redesign-Dateien aus den User-Pivot-Commits stichprobenartig auf Crash-Sicherheit)
**Status:** issues_found (0 Critical, 1 Warning, 5 Info — **APPROVED WITH WARNINGS**)

## Summary

Review-Scope: alle seit Phasen-4-Abschluss (8f411f6) geänderten Quelldateien. Der Daten-Layer (Room-Schema, Write-Ahead-Recorder, Recovery) ist strukturell sauber und live bewiesen:

- **Schema** (SessionDb.kt): FK CASCADE sessions→sets, `UNIQUE(sessionId, setIndex)` als DB-level Duplikatschutz (REC-03), `endedAt IS NULL` als offene-Session-Markierung für Recovery. Room-3-Namespace (androidx.room3) konsistent zu 04-05.
- **Single-Writer** (SessionRecorder.kt): UNLIMITED-Channel + genau ein Consumer im eigenen IO-Scope; `handle()` komplett try/catch-umschlossen (Log.w, nie Crash); `currentSessionId` ohne Synchronisation sicher, weil serialisiert. Recovery läuft vor dem Event-Collector — ein frisch gestartetes Workout kann nicht als Waise finalisiert werden.
- **Engine-Trennung**: Die 05-02-Hooks waren strikt emit-only (damaliger Diff nur-addierend). Die Verhaltens-Änderungen im Tick/selectPreset (ec8029e) erfolgten NACH 05-02-Abschluss auf Nutzer-Bugreports — sauber getrennt dokumentiert.
- **Security**: Permission-Diff leer (6 unveränderte Permissions, kein INTERNET); DebugDump nur hinter FLAG_DEBUGGABLE; Recovery im Produktivpfad ohne Debug-Abhängigkeit.
- **UI-Pivot-Dateien** (Glass/AmbientBackground/AppTab): Layer-Rekursions-Pitfall gelöst — `layerBackdrop` erfasst NUR den AmbientBackground, Glas-Flächen stehen außerhalb des erfassten Subtrees. Live über Dutzende Restarts ohne native Crash (libhwui-StackOverflow der ersten Iteration behoben).

## Findings

### W-05-1 — Tick-Loop läuft im Overtime unbegrenzt (warning, akzeptiert)
`startTick()` pollt seit ec8029e alle 200 ms weiter, solange phase==Overtime (bis nextSet/reset/endSession). Ohne WakeLock (TimerService released bei phase != Running — verifiziert, Zeile 85–92) korrekt und im Vordergrund billig; bei sehr langen Overtimes im Hintergrund kostet das regelmäßige CPU-Wecken aber Akku.
**Disposition:** bewusst akzeptiert — der Nutzer-Bugreport verlangte die Live-Zählung, und Notification/App zeigen sie synchron. Phase-9-Optimierung: Poll-Intervall im Overtime auf 1000 ms dehnen (Anzeige-Sekunden bleiben korrekt).

### I-05-1 — lastCompletedAt ist eine Approximation (info)
`MAX(startedAt + restActualSeconds * 1000)` schätzt das Set-Ende statt ein explizites completedAt-Feld zu führen (DAO-Kommentar dokumentiert es). Für Recovery-Zwecke ausreichend; wenn Phase 7 exakte Zeiten braucht, Feld ergänzen.

### I-05-2 — Ghost-Session bei langsamer Doppel-Tapp-Kadenz (info, delegiert)
Echter Double-Tap (<100 ms) trifft den sessionActive-Guard; bei ~150–300 ms toggelt der Button schon (Start→Beenden→Start) und erzeugt vollständige 0-Set-Sessions. DB-Integrität unberührt (keine Duplikate/Halbeinträge). Debounce oder Mindest-Session-Dauer → Phase 6/7.

### I-05-3 — UI-Redesign-Commits im Phase-5-Zeitfenster (info)
71cc7d6/f1b7f64/dcf0d06 sind inhaltlich Phase-6-Scope (User-Pivot „keine Tests mehr, UI"). Keine Daten-Layer-Berührung; Phase-6-Planung muss den bereits gebauten Stand (Glass-UI, atmender Gradient, Minimal-Flow) als IST aufnehmen statt das Kit-Layout neu zu bauen.

### I-05-4 — formatTime dupliziert mit abweichendem Format (info)
Screen `%02d:%02d` vs. Notification `%d:%02d` — unterschiedliche Konventionen (Screen 00:00-Format ist Nutzerwunsch, Notification m:ss v1.0). Kosmetisch; bei Phase 6 Zusammenführen oder bewusst lassen.

### I-05-5 — Pause im Overtime bleibt No-Op (info)
`pause()` reagiert nur auf Running (v1.0-Verhalten); Tap auf die Ziffern im Overtime startet/pausiert nichts. Konsistent mit dem Minimal-Flow (Overtime endet durch nächsten Satz/Beenden).

## Entscheidung

**APPROVED WITH WARNINGS** — 0 Critical; die eine Warning ist ein dokumentierter, nutzergewollter Trade-off mit Phase-9-Optimierungspfad. Alle 5 Phase-5-Success-Criteria sind live bewiesen (05-03-SUMMARY), Permission-Diff leer, Crash-Buffer über alle Szenarien 0.
