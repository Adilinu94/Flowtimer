---
phase: 17-nothing-dark-contract-fonts
plan: 02
subsystem: ui
tags: [compose, fonts, typography, doto, nothing-dark]

# Dependency graph
requires:
  - phase: 17-01
    provides: Nothing-Dark-Token-Layer (Farben, auf die Typo verweist)
provides:
  - Doto-/Grotesk-/Mono-FontFamilies plus 11 Typo-Rollen ohne Altlasten
  - CountdownRing-Weiss-Defaults, WeekBars-Mono-Typeface
affects: [17-03-call-site-remap, phase-18, phase-21-light]

# Tech tracking
tech-stack:
  added: []
  patterns: [Lokales OFL-Font-Bundling (Build-Zeit-Download, Laufzeit offline), 11-Rollen-Typo-Skala]

key-files:
  created:
    - app/src/main/res/font/doto_variable.ttf
    - app/src/main/res/font/grotesk_regular.ttf
    - app/src/main/res/font/grotesk_medium.ttf
    - app/src/main/res/font/mono_regular.ttf
    - app/src/main/res/font/mono_bold.ttf
    - app/src/main/res/font/doto_family.xml
    - app/src/main/res/font/grotesk_family.xml
    - app/src/main/res/font/mono_family.xml
  modified:
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt
    - app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt
    - app/src/main/java/com/flowtimer/app/ui/components/WeekBars.kt

key-decisions:
  - "Doto Variable als EINE Datei — Messkorrektur 17-06: wght 100-900, Default 900, explizite Compose-Achsen 500/600"
  - "Keine Italics, keine weiteren Schnitte — exakt 5 TTFs"
  - "tnum ersatzlos entfernt (Mono/Doto bauartbedingt festbreitend)"

patterns-established:
  - "Font-Rollenverteilung D-V3-02: Doto nur Hero ab 36sp, Grotesk UI-Body, Mono Zahlen-Labels ALL CAPS"

requirements-completed: [ND-TYPE-01, ND-TYPE-02, ND-TYPE-03, ND-TYPE-04]

# Metrics
duration: 20min
completed: 2026-10-10
---

# Phase 17 Plan 02: Font-Stack Summary

**Doto-/Grotesk-/Mono-Fonts lokal gebundelt, Satoshi gelöscht, Typo auf 11 Nothing-Rollen umgeschrieben, Ring-Defaults weiß auf Border, WeekBars auf Mono**

## Performance

- **Duration:** ~20 min
- **Tasks:** 3 (Task 1 Vorarbeit `fcc6de7`, Tasks 2+3 `1b80fdd`)
- **Files:** 8 created, 3 modified

## Accomplishments

- 5 OFL-TTFs (Doto Variable, Grotesk 400/500, Mono 400/700) + 3 Family-XMLs in `res/font`; 4 Satoshi-OTFs + Family gelöscht
- `FlowtimerTypography` spricht 11 Rollen (displayXl/Lg/Md, heading, subheading, body, bodyStrong, bodySm, caption, label, action); alte Rollen + Satoshi-Objekt entfernt
- CountdownRing-Defaults: Track Border, Arc TextDisplay; Geometrie/Animation unberührt
- WeekBars-Canvas nutzt Space Mono statt Satoshi
- Manifest ohne INTERNET verifiziert; keine neue Gradle-Dependency

## Task Commits

1. **Task 1: Fonts lokal bundeln und Satoshi löschen** - `fcc6de7`
2. **Task 2: FlowtimerTypography-Rewrite** - `1b80fdd` (zusammen mit Task 3)
3. **Task 3: CountdownRing-Swap + WeekBars-Mono** - `1b80fdd` (zusammen mit Task 2)

## Font-Quellen + Lizenz

- Google Fonts (fonts.google.com): Doto (OFL), Space Grotesk (OFL), Space Mono (OFL) — Build-Zeit-Download, Binaries committet, Laufzeit offline
- Dateigrößen plausibel (Doto 457KB variabel, Grotesk je 32KB, Mono je 41KB) — keine Platzhalter

## Zwischenzustand (erwartet, kein Fehler)

Call Sites referenzieren noch alte Rollen-/Feldnamen (hero, stat, h1, h2, bodyLarge, smallLabel, AccentLime etc.) — der Build bricht bis Plan 17-03. Satoshi-Kommentare in `BuilderScreen.kt:251` und `HomeScreen.kt:58` fallen in 17-03 mit.

## Deviations from Plan

None - plan executed exactly as written (Task 2+3 in einem Commit, da 1-Zeiler-Charakter und gemeinsame Verifikation).

## Issues Encountered

- `tnum`-Gate schlug erst an (Treffer im eigenen KDoc-Kommentar) — Kommentar umformuliert, Gate grün.

## Threat Flags

None - Font-Tampering-Mitigation erfüllt (offizielle Quelle, Größen plausibel, Manifest-Check leer).

## Threat-Modell-Abdeckung

- T-17-03 (Font-Tampering): OFL-Quellen + Größen + Offline-Laufzeit belegt
- T-17-04 (Doto-FLOOR): displayMd 36sp-Dokumentation in KDoc
- T-17-SC: keine neue Dependency, Build-Dateien unangetastet

## User Setup Required

None.

## Next Phase Readiness

- Bereit für 17-03 (Call-Site-Remap): Typo-Rollen + Ring-Defaults sind die Ziele, auf die remappt wird.

---
*Phase: 17-nothing-dark-contract-fonts, Plan: 02*
*Completed: 2026-10-10*

## Self-Check: PASSED

- res/font: 5 TTFs + 3 Family-XMLs, 0 Satoshi-Dateien — FOUND
- FlowtimerTypography: 11 Rollen, 0 Satoshi/TNUM-Treffer — FOUND
- Commits fcc6de7 / 1b80fdd in git log — FOUND
- Zero-Tap-Dateien: unberührt — FOUND

## Messkorrektur aus 17-06 (2026-10-16)

Die ursprüngliche Prosa zählte 10 statt 11 Rollen und beschrieb den Doto-Dateibereich falsch. Die Binärdatei bleibt unverändert: wght 100–900 (Default 900), ROND 0–100. Compose setzte schon vorher Gewichtsachsen; ein Rendering mit 900 ist nicht belegt. 17-06 pinnt 500/600 explizit und testet beide Deklarationen. Family-XMLs dienen nur als ungenutzte Ressourcen für Font-Matching; die App verwendet die TTFs direkt.
