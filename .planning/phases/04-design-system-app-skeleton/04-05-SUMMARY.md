---
phase: 04-design-system-app-skeleton
plan: 05
subsystem: database
tags: [room, ksp, gradle, codegen, android]

# Dependency graph
requires:
  - phase: 04-04
    provides: Green compile gate, app skeleton
provides:
  - Room 3.0.1 + KSP 2.3.11 + Room-Gradle-Plugin Gradle foundation
  - Proven Room codegen under AGP 9.3.0 + Kotlin 2.4.0 (schema export + live roundtrip)
  - Debug-only smoke roundtrip pattern (FLAG_DEBUGGABLE gate)
affects: [phase-5-data-layer]

# Tech tracking
tech-stack:
  added: [androidx.room3:room3-runtime:3.0.1 (KSP compiler), com.google.devtools.ksp:2.3.11, androidx.room3 plugin]
  patterns: [FLAG_DEBUGGABLE-gated debug-only init code (no BuildConfig needed)]

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/data/db/SmokeDb.kt
    - app/schemas/com.flowtimer.app.data.db.SmokeDatabase/1.json
  modified:
    - gradle/libs.versions.toml
    - build.gradle.kts
    - app/build.gradle.kts
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt

key-decisions:
  - "Room 3 packages renamed: imports are androidx.room3.* (not androidx.room.*) — corrected during compile gate; versions/artifacts exactly as pinned in STACK.md"
  - "Smoke roundtrip behind FLAG_DEBUGGABLE instead of BuildConfig.DEBUG — no buildFeatures change needed"

patterns-established:
  - "Debug-only init: (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0"

requirements-completed: [DESIGN-01]

# Metrics
duration: 12min
completed: 2026-08-16
---

# Phase 4: Room-Fundament + Smoke-Test Summary

**Room 3.0.1/KSP 2.3.11 Gradle foundation with proven codegen: schema export plus live insert→Flow-read roundtrip on the emulator**

## Performance

- **Duration:** 12 min
- **Completed:** 2026-08-16
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments
- Room family integrated exactly per STACK.md pinning (Room 3.0.1, KSP 2.3.11, Room-Gradle-Plugin) — TOML, root apply-false, app plugin application, schemaDirectory, deps
- Codegen triple-proof: assembleDebug green with running KSP task, app/schemas/com.flowtimer.app.data.db.SmokeDatabase/1.json exported (contains smoke_test), and emulator logcat shows "Room smoke test OK: 1 row(s)"
- Debug-only roundtrip: insert → observeAll().first() → Log.d, strictly behind FLAG_DEBUGGABLE; release instances skip entirely
- settings.gradle.kts and AndroidManifest.xml untouched (no new permissions)

## Task Commits

1. **Task 1+2: Room foundation + smoke DB** - `f44d452` (feat)

## Files Created/Modified
- `gradle/libs.versions.toml` — ksp/room versions, room3 libraries + plugins
- `build.gradle.kts` — root apply-false aliases
- `app/build.gradle.kts` — ksp/room3 plugins, room3 { schemaDirectory }, runtime + compiler deps
- `app/src/main/java/com/flowtimer/app/data/db/SmokeDb.kt` — SmokeTestEntity + SmokeTestDao + SmokeDatabase (v1, exportSchema true)
- `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt` — FLAG_DEBUGGABLE-gated roundtrip in onCreate
- `app/schemas/com.flowtimer.app.data.db.SmokeDatabase/1.json` — schema export

## Decisions Made
- **Room 3 package rename (deviation from research template)**: the research's literal import statements (`androidx.room.*`) no longer match Room 3.0.1 — all API classes moved to `androidx.room3.*` (verified against the resolved jars: androidx/room3/Room.class etc.). Versions and artifact coordinates were exactly as pinned. Fixed during the compile gate; Phase 5 must use androidx.room3 imports.
- Wildcard imports avoided in the final file; explicit androidx.room3 imports for clarity.

## Deviations from Plan

### Auto-fixed Issues

**1. [Compile Gate] Room 3 package namespace**
- **Found during:** Task 2 build
- **Issue:** `Unresolved reference 'Query'/'Database'/'RoomDatabase'/'Room'` — Room 3.0.1 renamed the package from androidx.room to androidx.room3
- **Fix:** Switched all imports in SmokeDb.kt to androidx.room3.*
- **Files modified:** app/src/main/java/com/flowtimer/app/data/db/SmokeDb.kt
- **Verification:** assembleDebug exit 0, schema export, live roundtrip log
- **Committed in:** f44d452

---

**Total deviations:** 1 auto-fixed (package namespace correction)
**Impact on plan:** None on scope or security — artifact versions exactly per STACK.md audit.

## Issues Encountered
None beyond the documented package-namespace fix.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 5 can build the real session schema directly on this foundation (codegen proven, schemaDirectory wired)
- Smoke triple is documented throwaway code — Phase 5 replaces it and restarts schema v1 with the real entity

---
*Phase: 04-design-system-app-skeleton*
*Completed: 2026-08-16*
