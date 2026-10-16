---
phase: 17-nothing-dark-contract-fonts
plan: 05
subsystem: ui
tags: [compose, nothing-dark, screens, token-remap]
requires:
  - phase: 17-03
    provides: Nothing-konforme Session und Kernkomponenten
  - phase: 17-04
    provides: Nothing-konforme CTA, Selektoren und Settings
provides:
  - Elf verbleibende Screens auf Nothing-Farb-, Typo-, Radius- und Spacing-Rollen
  - Invertierte Selected-Zustaende mit TextDisplay-Flaeche und Black-Text
  - Klassifizierte caption-Aufrufe und Arbeitsliste fuer Phase 19
affects: [17-06, phase-18, phase-19, phase-20, phase-21]
tech-stack:
  added: []
  patterns: [mechanischer Token-Remap, invertierte Selektion, caption-Klassifizierung]
key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/AdaptiveScaffold.kt
    - app/src/main/java/com/flowtimer/app/ui/ActiveSessionDock.kt
    - app/src/main/java/com/flowtimer/app/ui/onboarding/OnboardingScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/home/HomeScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/dashboard/DashboardSection.kt
    - app/src/main/java/com/flowtimer/app/ui/history/HistoryScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/history/SessionDetailScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/builder/BuilderScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/exercises/ExercisesScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/exercises/ExerciseDetailScreen.kt
key-decisions:
  - "Selected = TextDisplay-Flaeche + Black-Text; keine erfundenen Ersatz-Tokens"
  - "caption bleibt als neue Mono-Metadatenrolle erlaubt; lesbarer Zweittext nutzt bodySm"
  - "Glas-Aufrufe, Navigation, Picker-, Stepper- und Datenlogik bleiben erhalten"
patterns-established:
  - "TODO-NOTHING-19 markiert Zuordnungen fuer den spaeteren Listen-Umbau, keine vergessenen Phase-17-Aufgaben"
requirements-completed: [ND-DARK-01, ND-DARK-02, ND-DARK-03, ND-DARK-04, ND-TYPE-02, ND-TYPE-03, ND-TYPE-04]
duration: multi-session
completed: 2026-10-16
---

# Phase 17 Plan 05: Rest-Screens Summary

**Shell, Home, Dashboard, Historie, Builder und Uebungen nutzen die Nothing-Rollen ohne Legacy-Call-Sites; bestehende Strukturen und Glas-Aufrufe bleiben erhalten.**

## Accomplishments

- Shell: aktiver Nav-Zustand weiss, inaktive Texte TextSecondary; Dock-Countdown Mono; Onboarding auf neue Typo-, Radius- und Spacing-Rollen.
- Home/Dashboard: weisse Fortschrittswerte, neue Hero-/Body-/Meta-Rollen, Doto-Grotesk-Mono-Kommentare; keine Datenberechnungen geaendert.
- Historie/Session-Detail: invertierte Perioden und Badges, neue Feldfarben, Dialoge auf SurfaceRaised, Listenwerte und Labels remappt.
- Builder/Uebungen: invertierte CTA/Selected-Chips, neutrale Surfaces/Borders, lesbare Namen/Werte, neue Field-/Dialogfarben; Reihenfolge, Stepper und Picker unveraendert.
- AppTab-Reste von `Spacing.base`, Dashboard-Farbreste und KDoc-Reste in FlowtimerCard/SessionScreen im letzten Remap-Commit bereinigt.

## Task Commits

1. **Task 1: Shell und Navigation** — `724f8a1`; finale AppTab-Spacing-Reste in `02fa8f3`.
2. **Task 2: Home und Dashboard** — `f6aabf3`, `277ee7c`, `04e2c95`; Historie/Session-Detail und Dashboard-Rest in `02fa8f3`.
3. **Task 3: Builder und Uebungen** — `02fa8f3`.
4. **Gate-Folgefix aus 17-06** — `626ced5`: fehlenden KeyboardCapitalization-Import wiederhergestellt, FlowtimerCard-Default explizit auf Surface, Test-Galerie auf Spacing.md.

Die Produktion war beim Wiedereinstieg bereits committet. Diese Summary rekonstruiert den Abschluss aus Git und dem aktuellen Source-Stand; sie behauptet keinen erneuten kompletten Build der Screens.

## Verifikation

- Vollscan ueber `app/src` auf geloeschte Farb-/Typo-/Radius-/Spacing-Call-Sites: verbleibende Gallery- und Card-Stellen in `626ced5` bereinigt.
- Satoshi-Code-/Kommentar-Gate ueber `app/src/main`: **0**.
- Lime-Gate: **1** Treffer ausschliesslich `res/drawable/ic_launcher_foreground.xml:15` (dokumentierte Phase-21-Ausnahme); UI: **0**.
- GlassSurface-Bestand gegen `cb43fe7`: **13 Textvorkommen in 10 Dateien auf beiden Staenden** = 12 Aufrufe + 1 Definition. Keine neue/verlorene Verwendung.
- Keine Aenderung an String-Ressourcen, Manifest, Gradle-Dependencies, Datenlayer, TimerEngine, MotionDetector, TimerService oder training-core. Einzige Service-Aenderung seit Phasenbeginn ist der geplante Notification-Weiss-Rename in 17-01.
- `caption` ist keine geloeschte Rolle. Die Plan-Grep-Vorgabe, auch jede neue `caption` als Fehler zu zaehlen, widerspricht der genehmigten Typo-Migration; Metadaten bleiben daher bewusst Mono-caption.
- Build/Test/Lint und vertiefte Review-Nachweise: siehe `17-06-SUMMARY.md` beziehungsweise Abschlussartefakte von 17-06.

### Shell-Spacing.md einzeln eingeordnet

| Datei/Stelle (Stand Abschluss) | Einordnung |
|---|---|
| AppTab:289 | horizontales Content-Padding, 16 dp |
| AppTab:310 | Start-Padding an Zusammenfassung, 16 dp |
| AppTab:340-341 | zweiachsiges Content-Padding, 16 dp |
| AppTab:485 | horizontales Nav-Innenpadding, 16 dp |
| AdaptiveScaffold:84 | vertikales Nav-Padding, 16 dp |
| ActiveSessionDock:105 | horizontales Dock-Padding, 16 dp; vertikal sm |
| OnboardingScreen:94 | Seiten-Padding, 16 dp |
| OnboardingScreen:117 | Abstand zwischen Gruppen, 16 dp |

### TODO-NOTHING-19-Uebergabe

**18 Flags in den elf Plan-05-Dateien**, plus 4 bereits aus SessionScreen (17-03):

- Home: Stat-Wert (1).
- Dashboard: Wochenring und Streak (2).
- Historie: Uebungsname, PR-Wert, Target-Name, Session-Datum (4).
- Session-Detail: PR-Name/-Wert, Set-Name/-Wert, Stat-Wert (5).
- Builder: Draft-Name, Stepper-Wert, Picker-Zeile (3).
- Uebungen: Name (1).
- Uebungsdetail: Name und Best-Wert (2).

Diese Stellen sind remappt; Divider-/Tabellen-Layout und finale Rollenbudgets gehoeren den Folgephasen. Die Requirements-Liste im Frontmatter dokumentiert Planbeitraege, keine vorweggenommene menschliche Phase-17-Freigabe.

## Deviations / Issues

- Mehrere Tasks wurden in gemeinsamen Produktionscommits abgeschlossen; bestehende Commit-Historie wurde nicht umgeschrieben.
- KeyboardCapitalization ging beim Import-Cleanup verloren. 17-06 stellt den Import wieder her; danach kompiliert der Build.
- Test-Source-Set war im ersten Remap nicht enthalten. Der geloeschte Spacing-Aufruf wurde vor dem Test-Gate nachgezogen.
- Kein neuer Screen, keine neue Dependency, kein neues Verhalten. Content-Glas wird erst Phase 20 umgebaut.

## Threat-Modell-Abdeckung

- T-17-09: Nav- und Touch-Logik unveraendert; aktiver Zustand weiss.
- T-17-10: Bestaetigungs-/Loeschlogik unveraendert; destruktive Farbpolitur bleibt Phase 20.
- T-17-SC: keine neue Dependency oder Permission.

## Next Phase Readiness

- 17-05-Remap abgeschlossen; 17-06 fuehrt die End-Gates und den blockierenden UAT-Checkpoint aus.
- Phase 18 startet erst nach Phase-17-Freigabe. Light und Glas-Politur werden nicht in diesen Remap vorgezogen.

## Self-Check: PASSED

- Aufgefuehrte Produktionscommits in Git vorhanden.
- Elf Ziel-Dateien vorhanden und remappt.
- Kein geloeschter Spacing-/Typo-Aufruf bleibt im Source-Set.
