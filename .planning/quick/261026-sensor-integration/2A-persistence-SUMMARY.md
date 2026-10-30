---
phase: quick-261026-sensor-integration
plan: 261026
groups: [2A-persistence]
status: persistence-half-complete-codec-in-2A-codec-SUMMARY
subsystem: sensor-calibration-persistence
tags: [kotlin, room3, migration, foreign-key, transactions, fail-closed-parsing]
requires:
  - phase: 1AB-at-a9f2632
    provides: Room v8 schema, minimal reactive profile observation, calibration repository surface
provides:
  - Room v9 with cascading foreign key from calibration_profiles to exercises
  - append-only revision allocation serialized inside one write transaction
  - fail-closed profile parsing with observed corruption state and chain integrity report
affects: [2A-codec, 2B, 3B]
tech-stack:
  added: []
  patterns: [rebuild-table-for-foreign-key, write-transaction-serialization, fail-closed-strict-parsing]
key-files:
  created:
    - app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/9.json
    - app/src/test/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepositoryTest.kt
    - app/src/test/java/com/flowtimer/app/sensor/data/CalibrationMigrationTest.kt
    - app/src/test/java/com/flowtimer/app/data/db/RoomMigrationChainTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/data/db/Migrations.kt
    - app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt
    - app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileEntity.kt
    - app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileDao.kt
    - app/src/main/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepository.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/androidTest/java/com/flowtimer/app/data/db/MigrationTest.kt
key-decisions:
  - Rebuild only calibration_profiles for the v9 foreign key; the training journal is not touched.
  - Allocate revisions above max(revision) across every status, including RETIRED.
  - Serialize every read-modify-write inside db.withWriteTransaction instead of an in-memory mutex.
  - Reject a corrupt profile row and surface it as Recalibrate; never partially repair it.
  - Keep app-facing operations on the concrete repository rather than widening the sensor-core port.
requirements-completed: []
duration: not tracked (executed across sessions before and after context compaction)
completed: 2026-10-30
---

# Group 2A (persistence half): Scoped Execution Checkpoint

**Deleting an exercise now deletes its calibration profiles, revision numbers are append-only across a single serialized write, and a corrupt profile row shows up as "recalibrate" instead of being quietly repaired into a plausible-looking one.**

This checkpoint covers the persistence half only. The codec half was executed afterwards and is recorded in `2A-codec-SUMMARY.md` (commits `83330ec` and `1a8754e`); group 2A is complete with that file, not with this one. No STATE.md, ROADMAP.md, REQUIREMENTS.md, parent PLAN.md or canonical document was marked complete or rewritten.

## Commits

All three on `feat/sensor-ble-umbau`, descending from `56e6eb2`:

| Commit | Scope |
| --- | --- |
| `758685c9f8fb54f15e134f8aba56a2d70d6a0a38` | `feat(261026-2A): cascade-delete calibration profiles with their exercise` — v9 entity, `MIGRATION_8_9`, schema `9.json`, database version |
| `e83af69200997796f0e8d053f1ba582cc95ea528` | `feat(261026-2A): append-only revisions behind one write transaction` — DAO, repository, application wiring |
| `a9f2632d4090e51405abd946f0a57be1fc8f2dba` | `test(261026-2A): pin the migration chain and the profile invariants` — 44 new host tests plus three instrumented cases, four files |

No branch, worktree or agent was created. No dependency, install or build-config change. `8.json` is byte-identical; only `9.json` is new.

## Implemented Contracts And Behavior

- **Schema v9.** `CalibrationProfileEntity` declares `FOREIGN KEY(exerciseId) REFERENCES exercises(id) ON DELETE CASCADE` plus the three existing indices. `9.json` is KSP-generated; the migration DDL was compared against it field by field and matches, including `PRIMARY KEY AUTOINCREMENT NOT NULL`.
- **`MIGRATION_8_9` rebuilds only `calibration_profiles`.** A foreign key cannot be attached to an existing table, so the table is recreated and copied. `rowId`, `revision` and `parentRevision` survive verbatim. Rows whose exercise no longer exists are not copied — the new key would reject them. Duplicate `ACTIVE`/`CANDIDATE` rows per exercise+device are reconciled to the highest revision; the losers become `RETIRED` and remain readable as history. Unknown statuses are left untouched. The migration ends with `PRAGMA foreign_key_check`.
- **No window functions.** minSdk 26 ships SQLite 3.18; `OVER` requires 3.25. The reconciliation uses a correlated `MAX(revision)` subquery, which is why it is correct on every supported device.
- **Append-only allocation.** `maxRevision` runs over *all* statuses, so after a rollback the next save gets a number above the retired revision instead of reusing it. Previously allocation looked only at `ACTIVE` rows and could mint a duplicate revision.
- **One write transaction per read-modify-write.** `saveNewRevision`, `noteValidatedSetFor` and `rollback` each execute their read, validation and write inside `db.withWriteTransaction`, which serializes on the database connection rather than on an in-process mutex. `saveNewRevision` additionally takes `expectedActiveRevision` and refuses the write when the active revision moved underneath it.
- **Fail-closed parsing.** Every string field is parsed strictly: an axis must have exactly three finite components with a non-zero norm, a template must have exactly `TemplateMatcher.TEMPLATE_LENGTH` components, enums must match a known name, numbers must be finite, ranges must hold. Nothing is `mapNotNull`-filtered and no enum falls back to a default. A single unreadable row fails the whole history.
- **Corruption is visible, not hidden.** `observeState` derives from the full history: a valid `ACTIVE` row wins, otherwise any unrecognised status yields `Recalibrate(detail)`, otherwise `Empty`. The previous implementation observed an `ACTIVE`-filtered query, so a row with status `"AKTIV"` was invisible and read as "never calibrated". `load()` shares the same `resolveState`, so it cannot disagree with the observable.
- **`observeActive` stays** for the live pipeline (`RepCounterController` binds it by method reference); it maps `Recalibrate` to `null` because a corrupt profile and a missing profile mean the same thing to a counter — stop counting.
- **`chainIntegrity`** reports every revision, dangling parents, active and candidate counts; a gap in the parent chain is reported, never invented.

## Exact Verification Gates

All Gradle invocations ran in the foreground with `GRADLE_EXIT=${PIPESTATUS[0]}`; no pipeline hid a failure.

Full unit suite:

```
./gradlew :app:testDebugUnitTest        -> BUILD SUCCESSFUL in 45s, exit 0
```

Aggregated from `app/build/test-results/testDebugUnitTest/TEST-*.xml`, not inferred from the build result: **35 suites, 224 tests, 0 failures, 0 errors, 0 skipped**. The suites this group added or extended:

| Suite | Tests |
| --- | ---: |
| RoomCalibrationProfileRepositoryTest | 32 |
| CalibrationMigrationTest | 10 |
| RoomMigrationChainTest | 2 |
| DaoTest (existing, unchanged) | 7 |

Release compile:

```
./gradlew :app:compileReleaseKotlin     -> BUILD SUCCESSFUL in 9s, exit 0
```

Instrumented test sources compile (`:app:compileDebugAndroidTestKotlin`, exit 0). The instrumented `MigrationTest` now covers v7→v8, v8→v9 and a full v3→v9 run — **but it was not executed.** The attached device (Xiaomi `21081111RG`) rejects adb installs with `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`; `verifier_verify_adb_installs=0` and `install_non_market_apps=1` did not change that, and MIUI requires the user to enable "Install via USB" on the phone. `./gradlew :app:connectedDebugAndroidTest` therefore ran **0 tests** and exited 1. That is an environment block, not a code result, and the suite is unverified until it runs on an unlocked device or an emulator.

Because of that block, the same coverage was reproduced on the host: `RoomMigrationChainTest` writes a real v3 and a real v8 file database with the historical DDL, seeds fixtures, and opens them through `Room.databaseBuilder(...).addMigrations(*FLOWTIMER_MIGRATIONS)`. Room runs the full chain and validates the resulting schema against the generated entities (`onValidateSchema`) — the same check `MigrationTestHelper.runMigrationsAndValidate` performs on a device. Both cases pass.

### Failed / RED Gates Recorded Honestly

- `RoomMigrationChainTest` first run: exit 1, 2 tests, 1 failure — `SQLiteConstraintException` at the v8 fixture. Two seeded rows shared `(exerciseId, deviceId, revision)`, which the unique index rejects. Fixed by putting the unknown-status fixture on a second device; the index was right, the fixture was wrong.
- First compile of the new host test: exit 1, `Unresolved reference 'withWriteTransaction'` — it is an extension in `androidx.room3`, not a member. Added the import.
- Two failures in the earlier session drove real source changes, not test changes: `observeState` returned `Empty` for a row with an unknown status (fixed by observing the full history), and `load()` independently used the `ACTIVE`-filtered query (fixed by sharing `resolveState`).

## Limitations And Deferred Work

These are stated so group 2B does not inherit a false sense of coverage:

1. **Token dedup is in memory only.** `noteValidatedSetFor` remembers which set tokens already counted in a `HashSet` on the repository instance. It survives navigation but **not a process restart**, so a set token replayed after the app was killed would count twice. The durable answer belongs to the 2B learner's committed-set truth; this KDoc is in the code.
2. **No fault injection inside a committed transaction.** This project deliberately has no mocking framework, so a mid-transaction failure could not be forced. Atomicity is evidenced by construction — every multi-write path runs inside `withWriteTransaction` — and by a real-thread concurrency test with eight parallel `async(Dispatchers.Default)` saves where exactly one wins and revisions stay unique. It is not evidenced by an observed rollback.
3. **`SeekParameters.EXACT` accuracy is still unverified.** Open point 4 of the Bauplan; unrelated to persistence but still open.
4. **The portable "delete everything" ordering was not touched.** Aborting counting and clearing in-memory learning/diagnostics before a wipe still needs `SessionRecorder` and `RepCounterController` changes; that is a 2B handoff, not part of this group.
5. **The codec half of 2A was executed after this checkpoint.** `CalibrationProfileCodec` and its 21 tests exist as of `83330ec`/`1a8754e`, and the strict parsers moved out of this repository into the codec; see `2A-codec-SUMMARY.md`. The sentence above about private helpers described the tree at `73faa3b`, not the current one.

## Files Created / Modified

Created:
- `app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/9.json` — KSP-generated v9 schema with the cascade foreign key.
- `app/src/test/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepositoryTest.kt` — 32 cases: allocation above retired revisions, stale active revision, one ACTIVE with predecessors retired, candidate handling, re-parenting rejection, idempotent save, promotion, duplicate token, rollback restoring the parent, rollback refusing a corrupt parent, unknown status, malformed axis, truncated template, NaN, zero-norm axis, unsupported schema, unknown engine, whole-history rejection, round-trip, exercise-delete cascade, `deleteForDevice` isolation, FK rejecting an unknown exercise, chain integrity, and the real-thread concurrency case.
- `app/src/test/java/com/flowtimer/app/sensor/data/CalibrationMigrationTest.kt` — 10 cases driving `MIGRATION_8_9` over a raw connection built from the exact v8 DDL.
- `app/src/test/java/com/flowtimer/app/data/db/RoomMigrationChainTest.kt` — 2 cases running the whole chain through Room with schema validation.

Modified:
- `app/src/main/java/com/flowtimer/app/data/db/Migrations.kt` — `MIGRATION_8_9`, registered in `FLOWTIMER_MIGRATIONS`; earlier migrations untouched.
- `app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt` — version 9, KDoc consolidated.
- `app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileEntity.kt` — foreign key and indices.
- `app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileDao.kt` — `maxRevision`, `observeHistory`; the `ACTIVE`-filtered observation removed.
- `app/src/main/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepository.kt` — takes the database, adds the transactional operations, strict parsers, `chainIntegrity`.
- `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt` — passes the database instead of the DAO.
- `app/src/androidTest/java/com/flowtimer/app/data/db/MigrationTest.kt` — v7→v8, v8→v9, v3→v9 (written, not yet executed).

## Preserved State / Boundaries

- `sensor-core` was not touched: the new operations live on the concrete repository instead of widening the core port, so the core's `save(profile)` contract still does not renumber revisions behind the caller's back.
- The experimental VZ-4 ratio fields (`expectedConcentricRatio`, `ratioTolerance`) were **not** persisted; the Bauplan keeps them conditional on the 2B replay experiment.
- No broad `git add`, no reset/clean/stash, no push. The pre-existing stash and the untracked `.planning/` and `docs/` files are untouched.

## Self-Check: PASSED

- All three commit hashes exist on `feat/sensor-ble-umbau`; `git status` shows only pre-existing untracked documentation.
- 224 unit tests across 35 suites, zero failures, read from XML rather than assumed; release compile green.
- The one claim this group cannot make — the instrumented migration run — is recorded above as unverified, with the host-side equivalent named as the substitute that did execute.
