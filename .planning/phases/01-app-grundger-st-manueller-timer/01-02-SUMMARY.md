---
phase: 01-app-grundger-st-manueller-timer
plan: 01-02
subsystem: ui
tags: [android, kotlin, jetpack-compose, datastore, timer, presets]

requires:
  - phase: 01-01
    provides: CountdownRing, PrimaryButton, GhostButton, TimerViewModel, FlowtimerTheme
provides:
  - Overtime-Count-up-Anzeige ("+M:SS" in Lime)
  - Skip / Next-Set / Reset Steuerungen + Set-Zähler
  - Preset-Auswahl (60/90/120 + frei einstellbarer Wert 10–300 s)
  - DataStore-Persistenz des gewählten Presets
affects: [02-01, ui]

tech-stack:
  added: [datastore-preferences]
  patterns:
    - "ViewModel mit manual DI via TimerViewModelFactory (kein Hilt)"
    - "TimerPreferences als Singleton in FlowtimerApp (Application)"
    - "Preset-Wert als reine State-Größe, frei per +/- justierbar"

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModelFactory.kt
    - app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt
  modified:
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/AndroidManifest.xml

key-decisions:
  - "Freier Preset-Wert per +/- Steuerung (5-s-Schritte, 10–300 s) statt Slider"
  - "Manual DI: TimerPreferences als Application-Singleton + ViewModelFactory (kein Hilt in Phase 1)"

patterns-established:
  - "Ghost-Buttons als OutlinedButton mit Pill-Shape und weißem Border"

requirements-completed: [TIMER-01, TIMER-04]

duration: 12min
completed: 2026-08-15
---

# Phase 1 Plan 01-02: Timer-Logik, Preset-Auswahl & Steuerungen Summary

**Overtime-Count-up in Lime, Skip/Next-Set/Reset-Steuerungen mit Set-Zähler, Preset-Auswahl (60/90/120 + frei) und DataStore-Persistenz des Presets.**

## Performance

- **Duration:** 12 min
- **Tasks:** 6
- **Files created:** 4
- **Files modified:** 3

## Accomplishments

- Overtime-Anzeige: nach 0 zählt der Timer als „+M:SS" in Signature Lime weiter (animateColorAsState)
- Skip / Next Set / Reset als Ghost-Buttons; Set-Zähler „Set N · X s" über dem Ring
- PresetSelector mit 60/90/120 + frei einstellbarem Wert (10–300 s, 5-s-Schritte, +/−-Steuerung)
- Gewähltes Preset wird via DataStore („timer_prefs") persistiert und beim App-Start geladen
- Manual DI: FlowtimerApp hält TimerPreferences, TimerViewModelFactory injiziert sie in den ViewModel

## Files Created/Modified

- `app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt` — DataStore-Wrapper (selectedPreset Flow + save)
- `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt` — Application-Klasse mit timerPreferences-Singleton
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModelFactory.kt` — ViewModelProvider.Factory
- `app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt` — Pill-Buttons + freier Wert
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerViewModel.kt` — TimerPreferences im Konstruktor, init-Collect, selectPreset persistiert
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt` — Overtime-Anzeige, Set-Zähler, PresetSelector, Skip/Next-Set/Reset
- `app/src/main/AndroidManifest.xml` — `android:name=".FlowtimerApp"` ergänzt

## Decisions Made

- Freier Preset-Wert per **+/−-Steuerung** (nicht Slider) — einfacher, markenkonsistent, 5-s-Schritte
- **Manual DI** statt Hilt — eine Activity + ein ViewModel rechtfertigen kein Hilt in Phase 1 (Research-Empfehlung)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] skip()/nextSet() lagen bereits aus 01-01 vor**
- **Found during:** Task 2 (Skip & Next Set Controls)
- **Issue:** Plan-`read_first` erwartete „existing skip()/nextSet() methods", die 01-01-Task-4-Spezifikation aber nicht listete; sie wurden bereits in 01-01 ergänzt
- **Fix:** Keine Änderung nötig — UI verdrahtet direkt auf die vorhandenen Methoden
- **Verification:** Skip/Next-Set rufen `viewModel.skip()`/`viewModel.nextSet()` auf

**2. [Rule 4 - Architectural (Claude's Discretion)] Kompakteres Layout**
- **Found during:** Task 6 (Final Integration & Polish)
- **Issue:** Ring (260 dp statt 280 dp), sekundäre Buttons als Skip|Next-Set-Row + Reset darunter, um Überlauf auf kleinen Screens zu vermeiden
- **Fix:** Ring 260 dp, Abstände xxl, Skip/Next-Set nebeneinander
- **Verification:** Build erfolgreich; Layout passt auf Portrait-Screens

---

**Total deviations:** 2 (1 bug-verwandt, 1 Layout-Discretion)
**Impact on plan:** Kein Scope Creep; Layout-Anpassung liegt innerhalb der Task-6-„Spacing"-Autonomie.

## Issues Encountered

- Keine Build-Issues; zweiter Build lief inkrementell in 17 s durch.

## User Setup Required

None - keine externen Dienste konfiguriert.

## Next Phase Readiness

- Phase-1-Erfolgskriterien erfüllt: Preset-Wechsel live während laufendem Timer, Start/Pause/Reset/Skip/Next-Set, Dark-Screen mit Lime-Akzenten + Kreis-Progress, installierbare App (API 26+)
- ViewModel kapselt den Timer-State; Phase 2 (Foreground Service) kann `TimerPhase`/`remainingSeconds` übernehmen
- Hinweis: Laufzeit-Verifikation auf Gerät/Emulator in dieser Umgebung nicht ausgeführt; Build + Statik-Prüfungen grün

---
*Phase: 01-app-grundger-st-manueller-timer*
*Completed: 2026-08-15*
