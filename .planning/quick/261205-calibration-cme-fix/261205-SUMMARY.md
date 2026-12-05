---
status: complete
---

# Quick Task 261205: Calibration CME crash fix — Summary

**Date:** 2026-12-05
**Found by:** real-device test (Redmi Note 11, Android 14, M5StickC Plus2
with FlowRep firmware v2). Tapping WEITER in calibration stage
SINGLE_REP crashed the process:

```
ConcurrentModificationException
  at CalibrationSweepKt.axisAnalysis
  at CalibrationController.finishSingleRep
  at CalibrationViewModel$next
```

## Fixes

1. **CME (crash):** BLE samples are appended to the calibration buffers
   from the collector thread while `finishStage()`/live getters iterate
   them on Main. All buffer access in `CalibrationController` now goes
   through synchronized helpers; analyses run on snapshots. Defensive
   copies also at the analysis entry points (`restStats`, `axisAnalysis`,
   `candidateSignals`, `CalibrationLiveEstimator`).
2. **t0 inflation (calibration impossible on hardware):** `axisAnalysis`
   derived t0 from first→last active sample over the whole buffer.
   Handling before/after the rep (picking up the stick, typing) inflated
   t0 to 30 s+, and the sweep (refractory candidates 0.35–0.75 × t0) could
   never count the known set. t0 now comes from the segment around the
   strongest peak (`repSegmentSeconds`).

## Verification

- New `CalibrationConcurrencyTest`: feeder thread appends while main
  repeatedly finishes stage A + reads live getters — no exception.
- New t0 test in `CalibrationAxisTest`: handling before/after the rep
  keeps t0 at rep-segment length.
- `:sensor-core:test` 184 green, `:app:testDebugUnitTest` green,
  `:app:assembleDebug` green.
- On device: wizard stage 2 → 3 transitions without crash (PID alive,
  no new crash-buffer entry). Full wizard completion + live counting
  still open (see `docs/REPO_ANALYSIS_2026-12-05.md` §6 P0-2).

## Follow-ups (recorded in docs/REPO_ANALYSIS_2026-12-05.md)

- Clean-wizard system-back exits the app (handler chain gap).
- Stage-2 live count counts activity bursts, not reps (label honesty).
- Settings scroll content runs under the status bar.
- Gyro bias jumps per stick boot — re-estimate per session.
- Battery char `fee3` unused by the app; stick died mid-calibration.
