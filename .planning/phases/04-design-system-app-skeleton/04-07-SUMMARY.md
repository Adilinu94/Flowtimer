---
phase: 04-design-system-app-skeleton
plan: 07
subsystem: ui
tags: [audit, uat, security, permissions]

# Dependency graph
requires:
  - phase: 04-04
    provides: compile gate, app skeleton
  - phase: 04-05
    provides: room foundation
  - phase: 04-06
    provides: binding token source
provides:
  - AUDIT_CLEAN proof: no dark-theme remnants, v1.0-identical permissions, green build
  - UAT protocol with 4 user change requests (2 implemented, 3 delegated to phase 6)
  - Preset set 60/120/180/280 and countdown tap/long-press controls
affects: [phase-6, phase-8]

# Tech tracking
tech-stack:
  added: []
  patterns: [combinedClickable for tap/long-press on display text]

key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - .planning/ROADMAP.md

key-decisions:
  - "UAT outcome = 4 change requests instead of approval; the 2 UI-local ones (presets, countdown tap) implemented immediately as phase-4 follow-up, the 3 structural ones (notification behavior, settings tab, collapsible bar) documented for phase-6 planning"
  - "Notification-only-in-background touches the zero-tap blacklist (TimerService) — deliberately NOT patched in phase 4; needs its own plan with foreground detection and full notification UAT"

patterns-established:
  - "Countdown display doubles as control: tap = start/pause toggle, long-press = reset"

requirements-completed: [DESIGN-01, DESIGN-03]

# Metrics
duration: 15min
completed: 2026-08-16
---

# Phase 4: End-Audit + Zero-Tap-UAT Summary

**Quellen-Audit AUDIT_CLEAN (kein Dark-Rest, v1.0-Permissions, Build grün) — UAT-Checkpoint ergab zunächst 4 Change Requests (Presets + Countdown-Steuerung sofort umgesetzt, Notification-Verhalten/Settings-Tab/einklappbare Leiste an Phase 6 delegiert); erneute Verifikation vom Nutzer mit „approved" bestätigt am 2026-08-16 — Phase 4 abgeschlossen**

## Task 1: Quellen-Audit — AUDIT_CLEAN

| Prüfung | Ergebnis |
|---|---|
| Alt-Hex `DFFF2F`/`0x1AFFFFFF` | Nur in Launcher-Assets (`ic_launcher_foreground.xml`, `colors.xml` ic_launcher_background) — explizit erlaubt, App-Icon ist Phase 9/POL-03 |
| Alt-Hex `0D0D0D` | Nur `ic_launcher_background` (erlaubt); Ink-Token ist `0D0E10` und wurde nicht getroffen |
| Alt-Tokens `SignatureLime`/`PrimaryBlack`/`SoftGray`/`BorderGray`/`NeutralTextGray`/`FontWeight.SemiBold` | 0 Treffer in app/src/main/java |
| `Raleway` (case-insensitive inkl. Dateinamen) | 0 Treffer in app/src/main |
| `FlowtimerTypography.h3`/`h4` | 0 Treffer |
| Permission-Diff | Manifest seit v1.0 von 0 Commits angefasst → Set v1.0-identisch (FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, POST_NOTIFICATIONS, VIBRATE, BLUETOOTH_CONNECT, WAKE_LOCK); KEIN INTERNET |
| Final-Build | `./gradlew :app:assembleDebug` exit 0 (AUDIT_CLEAN) |
| Struktur | `res/font` nur satoshi_*; `values-v29/themes.xml` mit `forceDarkAllowed=false`; `app/schemas/…SmokeDatabase/1.json` vorhanden |

## Task 2: UAT-Checkpoint — 4 Change Requests, anschließend „approved"

Der Nutzer hat statt der 7-Punkte-Freigabe vier Änderungswünsche geäußert (2026-08-16). Keine Fehlerberichte zu den 7 Verifikationspunkten. Nach Umsetzung der beiden UI-lokalen CRs hat der Nutzer die erneute Verifikation mit **„approved" bestätigt (2026-08-16)** — Phase-Akzeptanz gemäß resume-signal erteilt.

### Sofort umgesetzt (Phase-4-Nachtrag, `06ab529`)

1. **Preset-Werte:** `FIXED_PRESETS = [60, 120, 180, 280]` (war 60/90/120) in `PresetSelector.kt` — Custom-Pill (10–300, Step 5) unverändert
2. **Countdown-Steuerung:** Tap auf die große Countdown-Zahl = Start/Pause-Toggle (bestehendes `onStartPauseClick`), Long-Press = Zurücksetzen (`onReset`) — `combinedClickable` auf dem hero-Text in `TimerScreen.kt`; progress-Logik und Callback-Wiring unverändert (Blacklist-frei)

Build grün, auf emulator-5554 installiert und gestartet.

### An Phase 6 delegiert (in ROADMAP.md Phase-6-Sektion dokumentiert)

1. **Notification nur im Hintergrund** — kein Posting bei Start/Preset-Wechsel im Vordergrund, erst bei App-Wechsel. Berührt TimerService/Notification-Posting (Phase-4-Blacklist) → eigener Plan mit Foreground-Detection (z. B. ProcessLifecycleOwner) und vollem Notification-UAT inkl. Overtime-Lime-Alarm
2. **Settings als dritter Tab** (Timer, Verlauf, Einstellungen)
3. **Einklappbare Bottom-Leiste** — standardmäßig versteckt, Einblenden per Swipe vom unteren Rand nach oben, Slide-In/Out-Animation

## Performance

- **Duration:** 15 min
- **Completed:** 2026-08-16
- **Tasks:** 2 (Task 1 abgeschlossen; Task 2 Checkpoint durchgeführt, erneute Nutzer-Verifikation nach CR-Umsetzung mit „approved" bestätigt)

## Task Commits

1. **UAT follow-up: presets + countdown controls** - `06ab529` (feat)

## Files Created/Modified
- `app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt` — FIXED_PRESETS 60/120/180/280
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt` — combinedClickable auf Countdown-Ziffern
- `.planning/ROADMAP.md` — Phase-4-Plan-Marker, Progress 7/7 UAT pending, Phase-6-Change-Request-Block

## Decisions Made
- CR-Triage: UI-lokale Wünsche sofort, strukturelle Wünsche (Blacklist/Phase-6-Scope) in die Planung — hält die Zero-Tap-Garantie der Phase intakt
- Countdown-Tap als Start/Pause-Toggle statt nur Start (konsistent mit dem Haupt-Button, deckt „gestartet werden" ab)

## Deviations from Plan
None - der Change-Request-Pfad entspricht der im Plan vorgesehenen Issue-Route (dokumentiert statt still repariert).

## Issues Encountered
None.

## User Setup Required
None.

## Next Phase Readiness
- Phase 4 abgeschlossen: UAT vom Nutzer mit „approved" bestätigt (2026-08-16)
- Phase 6 findet die drei strukturellen Change Requests in der ROADMAP-Sektion vorbereitet

---
*Phase: 04-design-system-app-skeleton*
*Completed: 2026-08-16 (UAT approved)*
