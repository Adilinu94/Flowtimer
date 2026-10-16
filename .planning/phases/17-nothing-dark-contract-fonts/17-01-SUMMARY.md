---
phase: 17-nothing-dark-contract-fonts
plan: 01
subsystem: ui
tags: [compose, material3, design-tokens, nothing-dark, oled]

# Dependency graph
requires:
  - phase: 17-ui-spec
    provides: Nothing-Dark-Token-Tabellen (Farben, M3-Mapping, Radien, Spacing)
provides:
  - Nothing-Dark-Token-Layer (FlowtimerColors, FlowtimerTheme, Radius/Spacing)
  - Flache AmbientBackground ohne Shader
  - Weisser Notification-Akzent (SIGNAL_WHITE_ARGB)
  - Token-Bestandsaufnahme als Remap-Grundlage fuer 17-03
affects: [17-02-fonts, 17-03-call-site-remap, phase-18, phase-20, phase-21-light]

# Tech tracking
tech-stack:
  added: []
  patterns: [CompositionLocal-Token-Layer mit Nothing-Vokabular, M3-darkColorScheme-Mapping aus Custom-Scheme]

key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/AmbientBackground.kt
    - app/src/main/res/values/colors.xml
    - app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt

key-decisions:
  - "Light-Scheme mit Interim-Werten kompilierfaehig halten (keine Politur, Phase 21 finalisiert)"
  - "MainActivity.kt read-only verifiziert, NICHT geaendert (Kaltstart-Mechanik bleibt)"
  - "Kein Build-Gate in diesem Plan (erwarteter Zwischenzustand bis 17-03)"

patterns-established:
  - "Surface-Trennung ueber Border statt Schatten/Gradients (Nothing-Flach-Regel)"
  - "Weiss-Signal als einziger Normalzustands-Akzent, Rot nur Overtime/Fehler/Destruktiv"

requirements-completed: [ND-DARK-01, ND-DARK-02, ND-DARK-03, ND-DARK-04]

# Metrics
duration: 12min
completed: 2026-10-10
---

# Phase 17 Plan 01: Nothing-Dark Token-Layer Summary

**FlowtimerColors-Rewrite auf Nothing-Dark-Vokabular, M3-Dark-Mapping mit neuen Radius-/Spacing-Tabellen, AmbientBackground-Shader-Entfernung und weisser Notification-Akzent**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-10-10T17:49:46Z
- **Completed:** 2026-10-10T18:02:00Z
- **Tasks:** 3
- **Files modified:** 5

## Accomplishments

- FlowtimerColors spricht Nothing-Dark (Black #000000, Surface #111111, SurfaceRaised #1A1A1A, Border #222222, BorderVisible #333333, TextDisabled #666666, TextSecondary #999999, TextPrimary #E8E8E8, TextDisplay #FFFFFF, InterruptRed #D71921, Success/Warning/Interactive); alle Lime-Felder und ACCENT_LIME_ARGB ersatzlos entfernt
- SIGNAL_WHITE_ARGB (0xFFFFFFFF) als einzige Non-Compose-Konstante; Notification-setColor auf Weiss
- FlowtimerTheme mappt M3-Dark exakt nach UI-SPEC (inkl. surfaceContainerHigh, outlineVariant); Radien technical 4/compact 8/card 16/pill 999; Spacing ohne md-12-dp, plus xxs/xxxxl
- AmbientBackground flach ohne AGSL-Shader (168 Zeilen Shader-Code geloescht, -157 netto)
- Kaltstart-Dark-Pfad lesend verifiziert: setTheme vor super.onCreate aus LaunchTheme-Spiegel, Stage #000000, helle Bar-Icons im Dark-Pfad

## Task Commits

Each task was committed atomically:

1. **Task 1: FlowtimerColors-Rewrite plus Notification-Weiss-Rename** - `616ae48` (feat)
2. **Task 2: FlowtimerTheme-Rewrite plus Splash-/System-Bar-Verifikation** - `27c2a69` (feat)
3. **Task 3: AmbientBackground flatten plus Token-Grep-Bestandsaufnahme** - `48e7172` (feat)

**Plan metadata:** folgt als separater docs-Commit nach Self-Check

## Files Created/Modified

- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` - Nothing-Dark-Feldliste + SIGNAL_WHITE_ARGB, KDoc neu gefasst
- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` - M3-Dark-Mapping, Radius-/Spacing-Tabellen, Light interim
- `app/src/main/java/com/flowtimer/app/ui/theme/AmbientBackground.kt` - Flache Box-Fuellung, Signatur stabil
- `app/src/main/res/values/colors.xml` - flowtimer_stage #000000, Kommentar auf FlowtimerColors.Black synchronisiert
- `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt` - Import + setColor auf SIGNAL_WHITE_ARGB, KDoc Weiss-Paragraf

## Decisions Made

- Light-Scheme bewusst nur interim (naechstliegende alte Light-Werte, kein Design) — Phase 21 finalisiert Light; spart Review-Runden an Werten, die ohnehin ersetzt werden
- MainActivity.kt NICHT geaendert — der Kaltstart-Mechanismus (setTheme/LaunchTheme/Edge-to-Edge) ist korrekt und bleibt Mechanismus-Eigentum, kein Token-Eigentum
- Kein Build-Gate in diesem Plan — Call Sites zeigen noch auf alte Feldnamen (AccentLime, BlueGrey, InkMuted, LimeSoft, BentoInk, xs/sm-Radien, spacing-md), der Bruch ist erwarteter Zwischenzustand bis 17-03

## Zwischenzustand (erwartet, kein Fehler)

Der Gesamt-Build bricht bis Plan 17-03: ~21 Dateien referenzieren noch alte Feldnamen (siehe Bestandsaufnahme unten). Das ist der dokumentierte Plan — Quelle zuerst tauschen, Verbraucher folgen.

## Token-Bestandsaufnahme (Grep ueber app/src/main, Stand nach Task 3)

- **Satoshi (4 Dateien, faellt in 17-02/17-03):** FlowtimerTypography.kt (Objekt + tnum), BuilderScreen.kt, HomeScreen.kt (Kommentare), WeekBars.kt (Canvas-Typeface R.font.satoshi_medium). res/font: 4 Satoshi-OTFs noch vorhanden.
- **Lime (21 Dateien, faellt in 17-03):** AdaptiveScaffold, ActiveSessionDock, AppTab, CountdownRing, GlassIconButton, SessionScreen, PrimaryButton, MinSetDurationSelector, OnboardingScreen, SettingsScreen, SetDots, WeekBars, SensitivitySelector, DashboardSection, ExerciseDetailScreen, ExercisesScreen, SessionDetailScreen, HomeScreen, HistoryScreen, BuilderScreen, WeekStrip. Ausnahme-Dokumentation: res/drawable/ic_launcher_foreground.xml bleibt bis Phase 21 (deferred Launcher-Icon).
- **Gradient/RuntimeShader (0 Treffer):** AMBIENT_GRADIENT_SHADER, GradientLime, GradientBlue, RuntimeShader — vollstaendig eliminiert. Verbleibender Brush-Gradient: 1 Datei (SessionScreen.kt — Call-Site-Remap in 17-03).
- **tnum (1 Datei, faellt in 17-02):** FlowtimerTypography.kt (4 hero/stat/h1/h2-Rollen).
- **AmbientBackground-Call-Sites (unveraendert, nur Signatur genutzt):** AppTab.kt, OnboardingScreen.kt (+ Definition selbst).
- **Zero-Tap-Dateien (MotionDetector/TimerEngine/TimerService/SessionRecorder):** unberuehrt verifiziert via git status.

## Kaltstart-Verifikation (lesend, MainActivity.kt unveraendert)

- `setTheme(if (dark) Theme_Flowtimer else Theme_Flowtimer_Light)` vor `super.onCreate()`, Wert aus synchronem `LaunchTheme.isDark()` — kein heller Frame im Dark-Pfad (Dark -> flowtimer_stage #000000)
- `enableEdgeToEdge` mit passendem SystemBarStyle (dark/light nach LaunchTheme)
- `isAppearanceLightStatusBars/NavigationBars = !darkMode` — Dark-Pfad false = helle Icons auf OLED
- SessionScreen-Force-Dark-Block bleibt bis Phase 21 (nicht angefasst)

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None - alle Grep-Gates bestanden beim ersten Durchlauf (Task-1-Gate 23 neue-Namen-Treffer / 0 alte-Namen-Treffer; Task-2-Gate M3-Mapping vorhanden / alte Radien-Spacing-Namen leer; Task-3-Gate 0 Shader-Treffer).

## Threat Flags

None - keine neue Security-Oberflaeche (keine Endpunkte, keine Permissions, keine Dependencies; Notification-setColor aendert nur den Akzent).

## Threat-Modell-Abdeckung

- T-17-01 (M3-Mapping): Mapping 1:1 aus UI-SPEC uebernommen; Kontrast-Tabelle im KDoc festgehalten; Rot-Text-Regel wird in 17-03 an den Call Sites angewendet
- T-17-02 (Notification setColor): nur Akzent Weiss statt Lime; keine Channel-/Prioritaets-/Permission-Aenderung
- T-17-SC (Dependencies): keine neue Dependency; Build-Dateien unangetastet

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Bereit fuer 17-02 (Fonts/Typo): Satoshi-Bestandsaufnahme oben zeigt exakt, was faellt
- Bereit fuer 17-03 (Call-Site-Remap): Lime-Bestandsaufnahme (21 Dateien) + Overtime-Sonderregel-Zeilen aus UI-SPEC (SessionScreen Z. 904/923, sensorFlashColor Z. 201) sind die Arbeitsliste
- Blocker: keine; Build bricht erwartet bis 17-03

---
*Phase: 17-nothing-dark-contract-fonts, Plan: 01*
*Completed: 2026-10-10*

## Self-Check: PASSED

- FlowtimerColors.kt (SIGNAL_WHITE_ARGB): FOUND
- FlowtimerTheme.kt (darkColorScheme): FOUND
- Commits 616ae48 / 27c2a69 / 48e7172: alle in git log vorhanden (verifiziert via git log --oneline)
- Zero-Tap-Dateien: unberuehrt
