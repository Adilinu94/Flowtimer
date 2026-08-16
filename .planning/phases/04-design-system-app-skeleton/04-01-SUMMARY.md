---
phase: 04-design-system-app-skeleton
plan: 01
subsystem: ui
tags: [android, jetpack-compose, design-system, satoshi, font-bundling, material3, light-color-scheme, theming]

# Dependency graph
requires:
  - phase: v1.0 (Phasen 1–3)
    provides: Compose-App mit CompositionLocal-Theme (FlowtimerColors/FlowtimerTypography/FlowtimerTheme), Raleway-Fonts, XML-Window-Theme
provides:
  - 15 Kit-Farbtokens + abgeleitete Rollen in FlowtimerColors (DESIGN-03-Code-Basis)
  - Satoshi-FontFamily (400/500/700/900) mit Kit-Typo-Skala inkl. tnum-Hero-Style (D-46 bis D-49)
  - M3-Bridge KitLightColors (lightColorScheme, 21 Rollen) unter dem CompositionLocalProvider
  - Helles Window-Theme (kit_light_blue) inkl. Force-Dark-Schutz ab API 29 (D-51)
affects: [04-design-system-app-skeleton (04-02, 04-03, 04-04, 04-06, 04-07), 06-timer-redesign, 07-dashboard-historie, 08-onboarding]

# Tech tracking
tech-stack:
  added: [Satoshi-OTFs (lokal gebundelt, 4 Schnitte, ~196 KB) — keine neue Gradle-Dependency]
  patterns:
    - "Token-Bridge: MaterialTheme(colorScheme = KitLightColors) wrappt CompositionLocalProvider — M3-Komponenten lesen colorScheme, eigene Composables die Local*s"
    - "tnum-Tabularziffern per fontFeatureSettings statt Ziffern-Slots (D-49, fontTools-verifiziert)"
    - "forceDarkAllowed als Theme-Item in values-v29 (nicht Manifest)"

key-files:
  created:
    - app/src/main/res/font/satoshi_regular.otf
    - app/src/main/res/font/satoshi_medium.otf
    - app/src/main/res/font/satoshi_bold.otf
    - app/src/main/res/font/satoshi_black.otf
    - app/src/main/res/font/satoshi_family.xml
    - app/src/main/res/values-v29/themes.xml
  modified:
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt
    - app/src/main/res/values/themes.xml
    - app/src/main/res/values/colors.xml
  deleted:
    - app/src/main/res/font/raleway_regular.ttf
    - app/src/main/res/font/raleway_semibold.ttf
    - app/src/main/res/font/raleway_bold.ttf
    - app/src/main/res/font/raleway_extrabold.ttf
    - app/src/main/res/font/raleway_family.xml

key-decisions:
  - "Kein requirements.mark-complete für DESIGN-01/DESIGN-03: Beide Requirements werden von 04-02 bis 04-07 gemeinsam erfüllt (Feld ist Beiträge-Marker); abschließendes Abhaken erfolgt im letzten beitragenden Plan"
  - "Kein assembleDebug in diesem Plan — Compile-Beweis bewusst auf 04-04 Task 3 verschoben (Plan-Vorgabe: 04-02/04-03 migrieren die 28 Alt-Token-Referenzen)"

patterns-established:
  - "Pattern Token-Bridge: FlowtimerTheme = MaterialTheme(colorScheme) > CompositionLocalProvider > content"
  - "Pattern Quellen-Assertion statt Build als Verifikation in Migrationswellen (Token-Layer first)"

requirements-completed: []  # absichtlich leer — DESIGN-01/DESIGN-03 bleiben offen bis 04-07 (Beiträge-Marker, siehe Deviations)

# Metrics
duration: 4 min
completed: 2026-08-16
---

# Phase 4 Plan 1: Token-Layer-Austausch auf Kit-Light Summary

**Kompletter Austausch des Token-Layers von v1.0-Dark auf das Kit-Light-Design: 15 Kit-Farbtokens + Rollen in FlowtimerColors, Satoshi-FontFamily (400/500/700/900) mit 72sp/Black/tnum-Hero-Skala in FlowtimerTypography, M3-lightColorScheme-Bridge (21 Rollen) in FlowtimerTheme sowie hellblauer Window-Hintergrund mit Force-Dark-Schutz — Raleway-Assets vollständig entfernt.**

## Performance

- **Duration:** 4 min
- **Started:** 2026-08-16T06:48:23Z
- **Completed:** 2026-08-16T06:52:27Z
- **Tasks:** 3/3
- **Files modified:** 15 (6 neu, 5 geändert, 5 gelöscht — davon 1 Git-Rename-Paar raleway_family.xml → satoshi_family.xml)

## Accomplishments
- Satoshi als einzige gebundelte Schrift: 4 OTFs aus `satoshi/` nach `res/font/` kopiert (reine Dateioperation, Byte-Größen identisch zur Quelle), `satoshi_family.xml` mit Gewichten 400/500/700/900; alle 5 Raleway-Dateien gelöscht (D-46/D-47/D-50)
- FlowtimerColors komplett auf 15 Kit-Tokens + 9 Rollen neu geschrieben (AccentLime #DFFE24 … GradientBlue #E6F0FF); alle v1.0-Dark-Tokens (PrimaryBlack, SignatureLime, SoftGray, BorderGray, NeutralTextGray, OnBackground) entfallen
- FlowtimerTypography neu: `val Satoshi` ersetzt `val Raleway`, Skala hero 72sp/Black/tnum, h1 40/Bold, h2 24/Bold, body/bodyLarge 16, caption 14/500, smallLabel 12/500 (+0.24sp Tracking); h3/h4 entfernt (D-48/D-49)
- FlowtimerTheme: `KitLightColors = lightColorScheme(...)` (exakt das 21-Rollen-Mapping aus 04-UI-SPEC) wrappt `MaterialTheme(colorScheme = KitLightColors)` um den bestehenden CompositionLocalProvider; Spacing ohne huge/massive/ultra, floating-Radius 40→32 dp
- Window-Theme hell: themes.xml auf @color/kit_light_blue + windowLightStatusBar true (Parent unverändert android:Theme.Material.NoActionBar); neue values-v29/themes.xml mit forceDarkAllowed false (D-51); colors.xml: kit_light_blue/kit_blue_white/kit_pure_white statt primary_black/signature_lime, ic_launcher_background #0D0D0D unangetastet

## Task Commits

Each task was committed atomically:

1. **Task 1: Satoshi-Fonts bündeln und Raleway entfernen** - `aa8241f` (feat)
2. **Task 2: FlowtimerColors und FlowtimerTypography auf Kit-Tokens neu schreiben** - `123b113` (feat)
3. **Task 3: Theme-Bridge, Spacing-/Radius-Trim und helles Window-Theme** - `7f7a89f` (feat)

## Files Created/Modified
- `app/src/main/res/font/satoshi_{regular,medium,bold,black}.otf` - Gebündelte Satoshi-Schnitte (400/500/700/900)
- `app/src/main/res/font/satoshi_family.xml` - XML-Font-Family (Ressourcen-Parität zu raleway_family.xml)
- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` - 15 Kit-Tokens + abgeleitete Rollen (REWRITE)
- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt` - Satoshi-FontFamily + Kit-Skala mit tnum (REWRITE)
- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` - KitLightColors-M3-Bridge, Spacing-Trim, floating 32 dp
- `app/src/main/res/values/themes.xml` - Helles Window-Theme (kit_light_blue, helle Statusbar-Icons)
- `app/src/main/res/values-v29/themes.xml` - NEU: Force-Dark-Schutz (forceDarkAllowed false)
- `app/src/main/res/values/colors.xml` - Kit-Ressourcen-Farben; ic_launcher_background bewusst unverändert

## Decisions Made
- **Kein `requirements.mark-complete` für DESIGN-01/DESIGN-03:** Das `requirements`-Feld des Plans ist ein Beiträge-Marker — 04-02 bis 04-07 listen dieselben Requirements ebenfalls. Nach Plan 1 von 7 wären beide sachlich falsch abgehakt (App kompiliert bewusst noch nicht, BRAND-SYSTEM-Neubau folgt in 04-06). Abschließendes Abhaken im letzten beitragenden Plan; hier als bewusste Abweichung dokumentiert.
- **Kein Gradle-Build in diesem Plan:** Der Plan verifiziert per Quellen-Assertion (grep/ls), der Compile-Beweis (assembleDebug) ist als Gate auf 04-04 Task 3 gelegt, weil 04-02/04-03 parallel die 28 Alt-Token-Referenzen der Komponenten migrieren. Kein Versuch unternommen, den erwarteterweise rohen Build anzufassen.

## Deviations from Plan

### Bewusste prozessuale Abweichung (keine Code-Abweichung)

**1. [Prozess] `requirements.mark-complete DESIGN-01 DESIGN-03` übersprungen**
- **Found during:** Abschluss (State-Updates)
- **Issue:** Executor-Protokoll markiert die frontmatter-Requirements als complete; hier listen aber 04-02…04-07 dieselben IDs als Beiträge — DESIGN-01 („alle Screens im Kit-Design") und DESIGN-03 (BRAND-SYSTEM als verbindliche Quelle) sind nach Plan 1 offensichtlich noch nicht erfüllt.
- **Fix:** Schritt übersprungen; `requirements-completed: []` im Frontmatter; REQUIREMENTS.md bleibt unverändert offen bis zum letzten beitragenden Plan.
- **Verification:** `.planning/REQUIREMENTS.md` weiterhin `[ ]` für DESIGN-01/DESIGN-03 (gewollt).
- **Committed in:** — (kein Code-Change; im Metadaten-Commit dokumentiert)

---

**Total deviations:** 1 (prozessual, 0 Code-Abweichungen)
**Impact on plan:** Kein Einfluss auf den Plan-Inhalt — alle 3 Tasks exakt nach Vorgabe ausgeführt; alle Quellen-Assertions grün.

## Known Stubs

| Datei | Stelle | Grund | Auflösung |
|---|---|---|---|
| `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` | `error = Color(0xFFB3261E)` | Geplanter Platzhalter im M3-Scheme (UI-SPEC F-7: Kit liefert keine Rot-Referenz; keine destruktiven Aktionen in Phase 4) | Phase 7 (Session löschen) legt die finale Destructive-Farbe fest |

## Issues Encountered
None - alle Acceptance-Kriterien der 3 Tasks liefen beim ersten Durchlauf grün (Verifikation ausschließlich per Quellen-Assertion, wie im Plan vorgesehen).

## Verification Results (plan-level `<verification>`)

- Task 1: `ls app/src/main/res/font/` = exakt 5 Dateien (4× satoshi_*.otf + satoshi_family.xml); `grep -ri raleway res/font/` leer; Gewichte 400/500/700/900 in satoshi_family.xml — PASS
- Task 2: `val Satoshi = FontFamily(`, Satoshi-Regular/Black-Font-Refs, hero `fontFeatureSettings = "tnum"` + 72.sp + Black; keine Raleway/h3/h4-Referenz; 15 Color-Tokens (Spot-Checks InkMuted 0xFF5C6B87, BlueGrey 0xFFA4B4CE); Alt-Tokens im theme-Verzeichnis leer — PASS
- Task 3: KitLightColors mit exakt 21 Rollen-Zuweisungen, Body-Form `MaterialTheme(colorScheme = KitLightColors) { CompositionLocalProvider(...) { content() } }`; keine huge/massive/ultra; floating 32.dp; themes.xml-Parent unverändert + 3× kit_light_blue + windowLightStatusBar true; values-v29 forceDarkAllowed false; colors.xml ohne primary_black/signature_lime, mit ic_launcher_background #0D0D0D — PASS
- Vollständiger Compile-Beweis folgt planübergreifend in 04-04 Task 3 (assembleDebug), da 04-02/04-03 die Komponenten-Referenzen migrieren — wie im Plan vorgesehen
- Blacklist-Diff: keine Änderung an TimerEngine.kt / TimerService.kt / MotionDetector.kt — PASS

## User Setup Required
None - keine externe Dienst-Konfiguration nötig (Offline-App; Fonts lokal gebündelt).

## Next Phase Readiness
- Token-Layer (DESIGN-03-Code-Basis) steht für 04-02/04-03 bereit: Komponenten-Migration muss die 28 `FlowtimerColors.`-Alt-Referenzen (SignatureLime/PrimaryBlack/…), 5 `Raleway`-Imports (PrimaryButton, PresetSelector, SensitivitySelector, SettingsScreen + Definition war FlowtimerTypography) und h3/h4-Verwendungen auf die neuen Namen mappen
- Bewusster Zwischenstand: Projekt kompiliert bis 04-02/04-03 NICHT (alte Token-Namen existieren nicht mehr) — Compile-Gate ist 04-04 Task 3
- satoshi/-Quellordner bleibt unversioniert im Repo-Root (User-Asset; Lizenz-Doku folgt in 04-06 im BRAND-SYSTEM)

## Self-Check: PASSED

- 11 geprüfte Dateien (6 created + 5 modified) existieren auf Disk: FOUND
- Commits aa8241f, 123b113, 7f7a89f im git log: FOUND

---
*Phase: 04-design-system-app-skeleton*
*Completed: 2026-08-16*
