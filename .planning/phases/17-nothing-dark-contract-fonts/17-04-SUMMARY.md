---
phase: 17-nothing-dark-contract-fonts
plan: 04
subsystem: ui
tags: [compose, cta, selectors, settings, charts, nothing-dark]

# Dependency graph
requires:
  - phase: 17-02
    provides: 11 Typo-Rollen + Font-Families
provides:
  - CTA/Selektoren/Settings/WeekBars auf Nothing-Tokens
affects: [17-05, 17-06-gates, phase-20]

# Tech tracking
tech-stack:
  added: []
  patterns: [Inverted-Selection (weiss/schwarz), mechanischer Switch (weisser Track)]

key-files:
  modified:
    - app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SensitivitySelector.kt
    - app/src/main/java/com/flowtimer/app/ui/components/MinSetDurationSelector.kt
    - app/src/main/java/com/flowtimer/app/ui/components/GlassIconButton.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/components/WeekBars.kt

key-decisions:
  - "PrimaryButton: weisse Pill + Black-Text + action-Rolle (21:1)"
  - "Selektoren: invertiert (TextDisplay/Black), Unselected SurfaceRaised"
  - "Switch: mechanisch (weisser Track, Black-Thumb, Border-Track aus)"
  - "Settings-caption: 11 Hints/Meta bleiben caption (klassifiziert); Volume/Vibration/Pipeline = bodySm"
  - "WeekBars: current weiss, past Border, Label Mono Typeface + TextSecondary"

patterns-established:
  - "caption-Klassifizierung: Meta/Hint = caption (Mono 12), lesbarer Zweit-Text = bodySm (Grotesk 14)"

requirements-completed: [ND-DARK-01, ND-DARK-02, ND-DARK-04, ND-TYPE-02, ND-TYPE-03]

# Metrics
duration: 50min
completed: 2026-10-10
---

# Phase 17 Plan 04: Shell-Komponenten Summary

**PrimaryButton, Selektoren, GlassIconButton, SettingsScreen, WeekBars auf Nothing-Tokens**

## Accomplishments

- PrimaryButton: weiße Pill, schwarzer Text, action-Rolle; KDoc ent-limed
- Sensitivity/MinDuration: Selected invertiert, Unselected SurfaceRaised, action-Texte, md-Padding
- GlassIconButton: Primary weiß/schwarz, Secondary-Icon TextDisplay; Glas-Signatur unberührt
- SettingsScreen: h2→heading, bodyLarge→bodyStrong, caption klassifiziert (11 bleiben, 3→bodySm), Slider weiß/SurfaceRaised, Switch mechanisch, Delete-Cancel weiß + action, Cards md-Padding
- WeekBars: current-Bar weiß, past Border, KDoc ent-limed (Typeface war 17-02)
- Kosmetik-Fix: zerlegte caption-Zeilen aus Zwischenzustand repariert + eingerückt

## Task Commits

1. **Task 1+2: alle sechs Komponenten** - `0dfde7d`

## Grep-Gates (grün)

- Alle Alt-Farb-/Typo-/Radius-Namen: 0 Treffer in allen 6 Dateien (verbleibende `caption` = neue Rolle, klassifiziert)

## Deviations from Plan

None. (Noop-Skript-Zwischenfall: ein Format-Befehl zerlegte 10 caption-Zeilen — sofort repariert, kein Verhaltens-Effekt.)

## Threat Flags

None.

## Threat-Modell-Abdeckung

- T-17-07 (CTA-Spoofing): 21:1-Kontrast, Form/Hit-Area unverändert
- T-17-08 (Chart-Farben): kein Success/Warning nötig (reine Counts), Weiß/Border neutral
- T-17-SC: keine neue Dependency

## Next Phase Readiness

- Bereit für 17-05 (Rest-Screens).

---
*Phase: 17-nothing-dark-contract-fonts, Plan: 04*
*Completed: 2026-10-10*

## Self-Check: PASSED

- Commit 0dfde7d in git log — FOUND
- Zero-Tap-Dateien: unberührt — FOUND

## Abschlusskorrekturen aus 17-06 (2026-10-16)

Die historische Hint-Klassifizierung war zu weit: lesbare Settings-Hints nutzen nun bodySm; nur echte Metadaten bleiben caption. Die finale Review ergänzt caller-seitige CAPS, explizite M3-Typografie und die rote Border an der Löschbestätigung. Selected/Primary bleibt im Dark TextDisplay/Black; der bestehende Light-Pfad verwendet zur Lesbarkeit OnPrimary statt dunkel-auf-dunkel. Light-Politur und Glas-Implementierungsumbau bleiben Phase 21 beziehungsweise 20.
