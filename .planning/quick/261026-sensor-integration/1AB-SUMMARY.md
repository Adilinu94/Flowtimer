---
phase: quick-261026-sensor-integration
plan: 261026
groups: [1A, 1B]
status: checkpoint-intermediate-not-feature-complete
subsystem: sensor-session-recording
tags: [kotlin, coroutines, room3, ble, confirmation, provenance]
requires:
  - phase: ported-sensor-core-at-644cca8
    provides: existing provider, ActiveSetController, recount and Room v8
provides:
  - fakeable keyed counter ownership and bounded stopped snapshots
  - phone-owned pending confirmation and prompt rest without automatic machine recording
  - atomic dual-table recorder and independent post-commit learning eligibility seam
affects: [1C, 2A, 2B, 3A, 3B, 3C]
tech-stack:
  added: []
  patterns: [owned-child-jobs, serialized-generation-guards, explicit-confirmation-origin, atomic-dual-write]
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/sensor/RepCounterContract.kt
    - app/src/main/java/com/flowtimer/app/sensor/ConfirmedSetLearning.kt
    - app/src/main/java/com/flowtimer/app/sensor/RepSourceTracker.kt
    - app/src/main/java/com/flowtimer/app/ui/session/PendingRepProposal.kt
  modified:
    - app/src/main/java/com/flowtimer/app/sensor/RepCounterController.kt
    - app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt
    - app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt
key-decisions:
  - Keep one reusable counting core, cancel and join its workers before reuse.
  - Preserve phone/manual boundary timing while awaiting explicit proposal confirmation.
  - Accepting live or recount is machine provenance, never independent human truth.
  - Keep the real learner disabled until group 2B; invoke its seam only after commit and eligibility checks.
requirements-completed: []
duration: approximately 42min
completed: 2026-10-26
---

# Groups 1A / 1B: Intermediate Execution Checkpoint

**Serialized app-scope counting now produces keyed proposals; phone rest starts immediately, explicit confirmation records once atomically, and only independent matched traces can reach the disabled-by-default learner seam.**

This is NOT whole-plan or feature completion. Only groups 1A and 1B were executed. No STATE.md, ROADMAP.md, REQUIREMENTS.md, parent PLAN.md, canonical document, or other quick artifacts were marked complete or rewritten. The current UI does not yet render pending confirmation. A real engaged counter therefore requires the controller API/test harness until group 3C adds its editor and close dialog; do not treat this intermediate commit as a finished usable Bluetooth feature. No chip sessions retain their existing immediate logging path.

## Commits

| Commit | Scope |
| --- | --- |
| `d3254ec61d46d1433d2382376723ff94c86079b4` | `feat(261026-1AB): serialize counting and confirm phone-owned set proposals` — coherent source/test change across both serial groups, one task in the parent plan |
| `953a111bc6c947a2270c8412d9da22de3f43976e` | `fix(261026-1AB): serialize counter publications with teardown` — synchronized bridge publication and early waveform phase closure |

Both commits are on the original `feat/sensor-ble-umbau` branch, descending from original HEAD `644cca8e5f5d6bfefcf909de26f82f1a39163de1`. No branches/worktrees/agents were created. No installs or dependency changes.

## Implemented Contracts And Behavior

- `RepCounterView` and `RepCounterCommands` are interfaces, fakeable without Android BLE. App-owned phase/availability distinguish no chip, not streaming, missing profile, active, stopped and aborted. The no-counter view is explicitly immutable/read-only. No repetition fields were added to TimerState.
- Key identity binds session token, set token, exercise UUID, device, profile revision and generation. Commands serialize through a mutex; synchronous invalidation cancels delayed profile work and prevents old results or keyed teardown from touching a newer set. Start's Boolean result is used. Same-set retries work after unavailable chip/profile recovery.
- One ActiveSetController is reused, preserving its existing completed-set quality-period seed. Core jobs and wrapper bridge jobs are owned, cancelled/joined on replacement, and application scope is never cancelled by close. Phone-started WORK counts immediately with zero preparation countdown.
- Stop snapshots quality/plausibility/recount/diagnostics BEFORE finishAndTakeTrace clears core state. Retained results are keyed and duplicate finishes do not rerun stop; device/profile are rechecked, including a counter-only stop followed by a later physical boundary. Internal aborts publish an unusable, trace-free result, not a partial success.
- Raw active collection is bounded at 30,000 samples, 2,000 buffered rep events and 10 minutes. Stopped trace retention is 15 minutes; pending session copies release raw trace on the same retention interval. Abort discards raw data. Expiry removes eligibility rather than retaining unbounded movement traces.
- Waveform contract is real acceleration magnitude in g, a 200-float ring with immutable snapshots no faster than approximately 33 ms. It shares the core sample subscription, clears at stop/abort and does not fabricate data. Rendering remains group 3C.
- Deduplicated COUNT_PRIMARY can toggle only counting within a bound phone-owned WORK set. Counter-only `stopCounting` preserves that binding; physical `finish` closes the button binding. Neither operation changes rest, session phase or recorder events. Explicit `startCounter`/`stopCounter` follow the same ownership rule.
- The SAME app counter is passed through AppTab -> SessionViewModel -> SessionController. RestControl exposes only its read view; TimerEngine's timer behavior was not changed.
- Physical completion freezes original exercise/set/weight/planned reps, TriggerSource, timestamp and RestTiming. Non-final rest begins synchronously before slow stop/recount; final completion adds no rest. No doneSet/PR/volume/event occurs until explicit confirmation when a counter was engaged. Auto mode off still stops counting while suppressing phone auto-log/rest.
- Pending phase is app/controller state displayed over REST or final DONE review, not a training-core change. Duplicate completions are ignored. Rest end and repeated skip coalesce into one deferred advancement; no next counted set begins until confirmation. Confirmation before rest expiry leaves countdown unchanged; confirmation after expiry/skip advances once and never starts a second rest.
- User edits made before or during recount are preserved. Live/recount are choices, never silent replacement; HIGH-confidence positive recount is required. Zero/unreliable/aborted engaged count defaults to original planned reps with SENSOR_UNUSABLE, never zero.
- RepSource is separate from TriggerSource. Accepted live/recount are SENSOR and not independent truth. Actual manual entry/correction is SENSOR_CORRECTED with independent flag; equal numeric values alone confer nothing. Calling MANUAL_ENTRY without an edit does not upgrade a fallback to independent truth.
- SessionController alone emits guided SetCompleted. SessionRecorder checks stable session/set identity, deduplicates token delivery and session-global setIndex, and writes session_sets plus set_logs in ONE Room3 withWriteTransaction. Confirmed reps drive both tables; raw sensorReps is only on session_sets. Canonical PR/volume routines are unchanged.
- ConfirmedSetLearningSink is no-op by default. The recorder invokes it only after successful commit and independently confirmed source/origin, nonempty trace, non-unreliable quality and matching set/exercise/device/revision. Missing/stale/aborted/empty/machine-derived traces cannot reach it. Sink failure cannot retry/undo/duplicate the training record. CancellationException is rethrown. No second engine sessionEvents collector was added. Error logs no longer stringify an event containing raw trace/device data.
- Normal finish/end with pending data returns a confirmation-required state instead of finalizing it. `SessionViewModel.discardPendingAndEnd` supports the later explicit discard dialog. onCleared/dispose cannot ask interactively, so discards unconfirmed data and finalizes prior committed sets; process death recovery remains existing RECOVERED handling.

## Executable Handoff API For Group 3C

Read `SessionController.pendingProposal`, `closeNeedsConfirmation`, `repCounterView`, `sessionState`. Pending proposal includes frozen boundary, edited value, ready flag, result and deferred advance.

- Start/stop only counter: `startCounter()`, `stopCounter()`.
- Edit: `editPendingReps(reps, setToken)` or existing setReps/adjustReps forwarding; pass the captured token in UI callbacks.
- Select: `choosePending(origin, setToken)`, where origin is LIVE_ACCEPTED, RECOUNT_ACCEPTED, PLANNED_FALLBACK, or MANUAL_ENTRY only following an actual edit.
- Save once: `confirmPending(setToken)` returns false for stale/not-ready/already-consumed proposals.
- Close: `finish()` returns false and sets closeNeedsConfirmation while pending. ViewModel.end keeps its controller in that case. Resolve by confirm then end, or explicit `discardPendingAndEnd()`. The pending-confirmation UI/close dialog is NOT implemented here.
- Lifecycle: `RepCounterCommands.finish` means physical WORK ended; `stopCounting` does not end WORK. Never wire a BLE button to SessionController.logSet/skipRest or TimerEngine controls.

## Files Created / Modified

Created:
- `app/src/main/java/com/flowtimer/app/sensor/RepCounterContract.kt` — fakeable lifecycle/view/identity/result/origin.
- `app/src/main/java/com/flowtimer/app/sensor/ConfirmedSetLearning.kt` — immutable payload, eligibility, sink and explicit disabled policy.
- `app/src/main/java/com/flowtimer/app/sensor/RepSourceTracker.kt` — per-set human-edit intent and provenance.
- `app/src/main/java/com/flowtimer/app/ui/session/PendingRepProposal.kt` — frozen original boundary and pending choices.
- `app/src/test/java/com/flowtimer/app/sensor/RepCounterControllerTest.kt` — 17 lifecycle/resource/snapshot cases.
- `app/src/test/java/com/flowtimer/app/sensor/SensorArchitectureTest.kt` — 2 production-boundary checks, comments/strings excluded.
- `app/src/test/java/com/flowtimer/app/ui/session/SessionSensorIntegrationTest.kt` — 8 fake-counter/fake-rest cases.
- `app/src/test/java/com/flowtimer/app/data/recording/SessionRecorderSensorTest.kt` — 6 real Room/SQLite recorder cases.

Modified:
- `app/src/main/java/com/flowtimer/app/sensor/RepCounterController.kt` — serialized owned lifecycle and read surface.
- `sensor-core/src/main/kotlin/com/flowtimer/sensor/domain/ActiveSetController.kt` — zero-countdown start, resource bounds, stale publication guard and abort reason ordering ONLY; analytical policies unchanged.
- `app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileDao.kt` and `RoomCalibrationProfileRepository.kt` — minimal reactive active-profile observation for group 1A invalidation; repository transitions/codec/migrations NOT repaired here.
- `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt` — application scope/clock/worker/profile injection and shared read view.
- `app/src/main/java/com/flowtimer/app/service/RestControl.kt` and `TimerEngine.kt` — read view only, no timer state/control changes.
- `app/src/main/java/com/flowtimer/app/ui/AppTab.kt` — ONLY required counter dependency passing.
- `app/src/main/java/com/flowtimer/app/ui/session/SessionViewModel.kt` — same counter ownership and pending-close guard.
- `app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt` — physical boundary/proposal/confirmation/source and final pending semantics.
- `app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt` — stable in-process keys and learning payload; no schema change.
- `app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt` — atomic dual write, deduplication, post-commit eligibility and cancellation.

## Exact Verification Gates

All Gradle foreground calls used `timeout: 600000`; `$LASTEXITCODE` was captured immediately and returned/checked. No pipeline hid Gradle failure. Counts below are aggregated from actual TEST-*.xml, not inferred from a successful build.

Final app command:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests 'com.flowtimer.app.sensor.RepCounterControllerTest' --tests 'com.flowtimer.app.sensor.SensorArchitectureTest' --tests 'com.flowtimer.app.ui.session.SessionSensorIntegrationTest' --tests 'com.flowtimer.app.data.recording.SessionRecorderSensorTest' --tests 'com.flowtimer.app.ui.session.SessionControllerTest' --tests 'com.flowtimer.app.data.db.DaoTest'
```

Final result: **exit 0, 33.834308 s** after publication-race hardening. Six XML suites, **48 tests / 0 failures / 0 errors / 0 skipped**:

| Suite | Tests |
| --- | ---: |
| RepCounterControllerTest | 17 |
| SensorArchitectureTest | 2 |
| SessionSensorIntegrationTest | 8 |
| SessionRecorderSensorTest | 6 |
| Existing SessionControllerTest, unchanged | 8 |
| Existing DaoTest, unchanged | 7 |

Reports: `app/build/test-results/testDebugUnitTest/TEST-*.xml`, `app/build/reports/tests/testDebugUnitTest/`.

Final core/compile command:

```powershell
.\gradlew.bat :sensor-core:test :app:compileDebugKotlin :app:compileReleaseKotlin
```

Final result: **exit 0, 16.7841892 s**, debug and release compile green. Sensor core XML: **23 suites / 173 tests / 0 failures / 0 errors / 0 skipped**. The core suite actually executed successfully in the earlier combined run (exit 0, 78.2573669 s); the final run reports core tests UP-TO-DATE against unchanged core source. Reports: `sensor-core/build/test-results/test/TEST-*.xml`. These existing analytical tests do not claim group 1C policies are implemented.

Other checks: `git diff --check` and staged whitespace checks passed; no committed file deletions; original SessionControllerTest/DaoTest, schemas, app domain, MotionDetector, TimerService and training-core unchanged. Original training-core HEAD remains `76ad24520e8de4d9bb0fd6dcaa9138666c13a9c9` with a clean submodule.

Recorder evidence includes an actual SQLite trigger failing the SECOND insert, proving first insert rollback and zero learner calls; duplicate replay; source/trigger roundtrip; aggregate volume/PR; stale tokens; learner exception AFTER visible commit; CancellationException stopping the writer; and missing/stale/empty/aborted/machine traces excluded from learning.

### Failed / RED Gates Recorded Honestly

- First lifecycle compile run: exit 1 in 88.2962705 s (cold daemon/build overhead); SessionViewModel had been changed to interface while SessionController still required concrete type. Fixed by completing planned interface injection. This is a compile failure, NOT behavioral RED evidence.
- First complete new-test filter: exit 1 in 26.5278479 s due to Kotlin regex string escapes in NEW architecture test; corrected raw strings. Existing tests were not weakened.
- Deliberate behavioral RED: controller-only command exited 1 in 21.9609641 s, **11 tests, 2 failures** — `primary button toggles counting only until physical set is finished`, `waveform is bounded actual g values and ends with count lifecycle`. Implemented missing paths; subsequent full filters green.
- Warm focused successful app runs include 35.5071194, 55.7109974, 46.3199384, 43.9628391, 49.3114649, 50.4302532, 38.0994759 and final 33.834308 s (coverage expanded during execution). Initial successful compile-heavy run was 81.7237081 s. No sub-60 s claim for cold builds/full phase gates.
- Strict all-tests-first RED/GREEN commit sequencing was not followed for the initial lifecycle/confirmation scaffolding: source contracts were established promptly before all regressions existed. Behavioral RED above is real but does not retroactively prove every new test failed before implementation. No fictitious RED commit is claimed.

## Defects Found And Corrected

1. Existing wrapper lost all collector handles and recreated cores per start; no safe concurrent/late lookup guard. Replaced with interfaces, one reusable core, child jobs, generation cancellation, profile/device observation and stop revalidation.
2. Existing session never stopped counter or consumed a result, and stored MANUAL/null. Added real pending proposal, explicit source selection and confirmed event path.
3. Existing recorder performed two nontransactional inserts and swallowed CancellationException. Added Room3 atomic write, deduplication, independent post-commit sink and cancellation propagation.
4. Lifecycle edge cases identified during implementation: physical completion during profile lookup, abort during slow stop profile validation, stale keyed dispose, internal abort reason publication order, last bridge publication versus synchronous abort, waveform publication after stop began. Addressed in source/tests and final hardening commit.

## Deviations / Tooling

- `gsd-sdk query state.load` actually failed with **exit 1 / MODULE_NOT_FOUND** for `C:\Users\adini\AppData\Local\npm-cache\_npx\6bdcb3e009b8f3f6\node_modules\@opengsd\get-shit-done-redux\bin\gsd-sdk.js`. No install/CLI repair. Explicit local plan/state reads, git assertions and XML checks substitute only for this checkpoint; SDK validation/state updates are NOT claimed. Parent owns full completion tracking.
- Minimal active-profile observation was necessarily added in DAO/repository now for 1A invalidation, without pulling 2A transaction/codec/schema work forward.
- The required V-3 waveform read contract was implemented with real bounded data in 1A rather than leaving an inert flow until 3C; no waveform UI was added.
- 1A/1B are one coherent implementation commit because they are serial sections of Task 1 and changing its public counter seam alone would break existing session wiring. Publication hardening is a separate fix commit.

## NotificationNumberTest Recovery: UNRESOLVED

Before first source edit, inspected the local repository, git history/deletion history and available VS Code/Cursor User/History entries read-only. No exact file found there. Read-only OpenCode shell history did reveal:

- `.../232d8e87e098fd618478335536db753dd0647420/sh_16e7f7338001oz6HA2w3VH5t7N.out`: prior compile errors referencing the original path and lines through 45.
- `.../232d8e87e098fd618478335536db753dd0647420/sh_16e804687001FW4OnR0XtHHH3k.out`: only a truncated prefix (package/imports and three tests through surrounding-spaces); it does NOT contain the whole original file.

The original was longer than this prefix. Exact full content cannot be reconstructed from that evidence. `app/src/test/java/com/flowtimer/app/service/NotificationNumberTest.kt` remains absent; no fabricated replacement or notification-number changes were made. Parent must obtain an exact backup/user copy if recovery is required. This unresolved preexisting deletion is NOT fixed by passing current test filters.

## Preserved User State / Boundaries

- Original stash object is still `stash@{0} = 9dae94eea99d0689fbd2ecd3620a4d1813db1362`; only read its object ID. Never popped/applied/dropped/stashed.
- Original untracked `.planning/quick/` artifacts and canonical `docs/UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md` remain untracked and unchanged; only this new summary is intentional documentation output. Narrow explicit source/test staging only.
- Fusion, training-core, app domain/training math, notification-number code/tests, MotionDetector, TimerService, manifests, dependencies/resources and exported schemas were not modified.
- No agents spawned, no reset/clean/stash/branch operations, no broad git add. No package install.

## Known Intermediate Surfaces / Remaining Groups

No new TODO/FIXME/placeholder production stubs found in the implementation. Empty no-counter waveform/default result values represent real absence; NoConfirmedSetLearning is an intentional disabled policy, not a claimed learner.

Still absent by requested boundary:
- **1C:** no-template scoring safeguards, axis-independent complete-cycle recount, closed accel/orientation rollout policies. Existing analytical behavior, including its known risks, remains unchanged and must be handled next.
- **2A:** transactional revision repository, strict decode/codec, v9 migration/FK/cascade and revision correctness. Current observer reuses existing decoder; strict data validation is NOT claimed.
- **2B:** real serialized learner, replay/refinement, trace diagnostics/debug writer/release separation and real-corpus tooling. No actual learning currently happens.
- **3A:** reachable permission/connect/settings, transport/timebase, runtime foreground-service ownership.
- **3B:** complete reachable calibration/profile wizard and management.
- **3C:** pending editor over REST/final review and confirm/discard close dialog; waveform/Fusion island/history provenance/localization/a11y/navigation coverage. The backend API above is ready but NOT rendered.

Full app suite, lint, assembleDebug/assembleRelease, instrumentation/device checks and full phase gate are NOT RUN here. HW-1 through HW-5 and DATA-1 remain OPEN; no firmware, OEM screen-off, battery, real exercise accuracy or human usability claim.

## Threat Surface Check

Changes stay inside planned boundaries T-BT-01/02/03/05. No new endpoint, permission, external filesystem export, raw writer, network dependency or schema boundary introduced. Recorder logs avoid raw payload interpolation. Group 2B privacy/debug capture and group 3A OS permission/FGS surfaces are not implemented.

## Self-Check: PASSED

- All 20 source/test paths in implementation commit exist. Both source commit hashes exist on the original branch. No unexpected committed deletions.
- Six app XML suites total 48 tests and 23 core XML suites total 173; all zero failures/errors/skips. Actual exit codes checked; debug/release compile green.
- Original branch, stash object, training-core pointer/cleanliness, protected source/schema paths and user untracked artifacts verified.
- This is a scoped continuation checkpoint; no whole-plan/state completion claimed.
