---
phase: 04-design-system-app-skeleton
plan: 04
subsystem: ui
tags: [compose, navigation, scaffold, material3, compile-gate]

# Dependency graph
requires:
  - phase: 04-02
    provides: Kit components (buttons, pills, ring)
  - phase: 04-03
    provides: Restyled screens, edge-to-edge activity
provides:
  - State-based bottom navigation skeleton (Timer + Verlauf tabs, no nav framework)
  - Final Kit empty state for Verlauf (HistoryPlaceholder)
  - Green assembleDebug compile gate after the theme exchange
  - rememberSaveable tab state + BackHandler (Verlauf → Timer)
affects: [04-05, 04-07, phase-7-history]

# Tech tracking
tech-stack:
  added: []
  patterns: [State-based tab navigation via enum + rememberSaveable + BackHandler, Scaffold innerPadding passthrough]

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/components/HistoryPlaceholder.kt
    - app/src/main/res/drawable/ic_tab_timer.xml
    - app/src/main/res/drawable/ic_tab_history.xml
  modified:
    - app/src/main/java/com/flowtimer/app/MainActivity.kt
    - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt

key-decisions:
  - "AppTab.kt as its own file (planner decision) — keeps the MainActivity diff minimal"
  - "showSettings upgraded from remember to rememberSaveable (F-5/research OQ6 — process death in settings no longer resets to timer)"
  - "Navigation colors come entirely from KitLightColors scheme; no per-item overrides"

patterns-established:
  - "Tab skeleton: enum AppTab + rememberSaveable + BackHandler(enabled = tab == History)"
  - "innerPadding passthrough into content Box (Pitfall 4) — lowest button never hides behind the NavigationBar"

requirements-completed: [DESIGN-01]

# Metrics
duration: 18min
completed: 2026-08-16
---

# Phase 4: Bottom-Nav-Skeleton + Compile-Gate Summary

**State-based Timer/Verlauf bottom navigation with Kit empty state and the first green full build after the Kit-Light theme exchange**

## Performance

- **Duration:** 18 min
- **Completed:** 2026-08-16
- **Tasks:** 3
- **Files modified:** 8

## Accomplishments
- Bottom navigation with Timer and Verlauf tabs — tap switching, BackHandler (Verlauf → Timer), rememberSaveable tab state survives process death
- Verlauf empty state in final Kit design (BlueGrey icon 48dp, h2/Ink title, body/InkMuted) — Phase 7 builds the real list on exactly this surface
- assembleDebug BUILD SUCCESSFUL — the complete theme exchange from waves 1-2 compiles; one leftover fixed (unqualified Kit tokens in the M3 bridge)
- Launch smoke passed: app installs, starts crash-free (no FATAL EXCEPTION), Kit-Light render vision-verified (light blue bg, lime ring arc, German strings, white bottom nav), Verlauf tab shows "Noch keine Sessions" empty state

## Task Commits

1. **Task 1: Outline tab icons + history strings** - `c4f8b14` (feat)
2. **Task 2: AppTab scaffold + HistoryPlaceholder** - `7c143e8` (feat)
3. **Task 3: Compile gate** - `2ad86a0` (fix — qualified Kit tokens in KitLightColors M3 bridge)

## Files Created/Modified
- `app/src/main/java/com/flowtimer/app/ui/AppTab.kt` — enum AppTab, AppRoot with Scaffold/NavigationBar, BackHandler, innerPadding passthrough
- `app/src/main/java/com/flowtimer/app/ui/components/HistoryPlaceholder.kt` — final Kit empty state
- `app/src/main/res/drawable/ic_tab_timer.xml` — outline clock icon (2dp stroke)
- `app/src/main/res/drawable/ic_tab_history.xml` — outline history icon (2dp stroke)
- `app/src/main/java/com/flowtimer/app/MainActivity.kt` — setContent → FlowtimerTheme { AppRoot() }
- `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt` — showSettings remember → rememberSaveable
- `app/src/main/res/values/strings.xml` — tab_timer, tab_history, history_empty_title, history_empty_body
- `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` — compile fix: FlowtimerColors.-qualified token references in KitLightColors

## Decisions Made
- BackHandler only enabled on History tab (F-5): Back on Verlauf returns to Timer instead of app exit — protects a running session
- Timer tab draws its own LightBlue background (FlowtimerColors.Background); Scaffold/History run on colorScheme background (BlueWhite) — the 60/30/10 layering from the UI-SPEC

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- First assembleDebug failed: 04-01 had left the KitLightColors lightColorScheme() arguments with unqualified token names (Unresolved reference 'BlueGrey' etc.). Fixed by qualifying all 20 references with FlowtimerColors. — exactly the compile-gate scenario Task 3 anticipated.
- Emulator display was asleep during first screenshots (black frames); KEYCODE_WAKEUP produced valid captures.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Compile gate green — 04-05 (Room) and 04-06 (BRAND-SYSTEM) can build on a compiling project
- Screenshots retained locally at .planning/phases/04-design-system-app-skeleton/04-04-launch-smoke2.png and 04-04-history-tab.png as 04-07 visual reference (untracked)

---
*Phase: 04-design-system-app-skeleton*
*Completed: 2026-08-16*
