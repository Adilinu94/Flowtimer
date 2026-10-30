---
phase: quick-261026-sensor-integration
plan: 261026
groups: [2A-codec]
status: 2A-complete
subsystem: sensor-calibration-codec
tags: [kotlin, codec, compatibility-adapter, fail-closed-parsing, fusion-parity]
requires:
  - phase: 2A-persistence-at-73faa3b
    provides: Room v9 profile table, shared internal strict parsers, validateProfile as the single shared check
provides:
  - CalibrationProfileCodec as a local compatibility adapter for the Fusion semicolon layouts v4/v5/v6
  - strict reader that rejects rather than partially repairs a malformed blob
  - exporter that refuses to write a profile that fails the shared validation
affects: [2B, 3B, import-export-ui]
tech-stack:
  added: []
  patterns: [versioned-wire-format, fail-closed-parsing, caller-bound-identity]
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileCodec.kt
    - app/src/test/java/com/flowtimer/app/sensor/data/CalibrationProfileCodecTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepository.kt
key-decisions:
  - Write only v6; read v6, v5 and v4. The writer has no downgrade mode.
  - Missing v5/v4 fields get the exact Fusion defaults (0.7 / 0.55 / 8, and 0.0 for accelThreshold) so an old profile counts the way it always did.
  - The blob carries no exercise or device id; the caller binds both. No invented Fusion id mapping.
  - A malformed token rejects the whole blob. There is no mapNotNull filtering and no enum fallback.
  - The schema number must match the layout that the field count implies, not the other way round.
  - The codec does not replace the entity mapper; database rows and blobs are read by two separate readers because only one of them has ids to bind.
requirements-completed: []
duration: not tracked (executed across sessions before and after context compaction)
completed: 2026-10-30
---

# Group 2A (codec half): Scoped Execution Checkpoint

**A Fusion calibration blob can now be read into this app without being silently reconstituted from fragments — one bad token rejects the file instead of yielding a profile that would drive the rep counter with wrong thresholds.**

With this, group 2A is complete: the persistence half was committed and documented in `2A-persistence-SUMMARY.md`, the codec half here. No STATE.md, ROADMAP.md, REQUIREMENTS.md, parent PLAN.md or canonical document was marked complete or rewritten.

## Commits

On `feat/sensor-ble-umbau`, descending from `73faa3b`:

| Commit | Scope |
| --- | --- |
| `83330ec` | `feat(261026-2A): read Fusion v4/v5/v6 blobs without repairing them` — codec, 20 tests, helper dedup |
| `1a8754e` | `fix(261026-2A): trim every token instead of only the vector components` — uniform whitespace contract, 1 test |

No branch or worktree was created. No dependency, install or build-config change. No schema file touched.

## Implemented Contracts And Behavior

- **One wire format, three readable versions.** Writing always produces v6 with 19 semicolon-separated fields, in Fusion's field order. Reading accepts v6 (19), v5 (16) and v4 (15). The layout is documented in the object KDoc and pinned token by token by a test, so a reordering cannot pass unnoticed.
- **Version and layout must agree.** The schema number in field 0 is compared against the version that the *field count* implies. A 19-field blob claiming `schemaVersion 5` is rejected rather than read as v6 — otherwise a truncated writer and a stale header could combine into a plausible-looking profile.
- **Legacy defaults are the previous code defaults, not invented ones.** v5 lacks the three B3 thresholds, so it reads with `templateThreshold = 0.7`, `minQualityScore = 0.55`, `dtwBand = 8` — exactly the values the live pipeline used before those fields existed. v4 additionally lacks `accelThreshold` and reads `0.0`, which means "accel channel not calibrated" and leaves accel voting off. Nobody has to recalibrate, and no old profile starts counting differently.
- **Identity is bound by the caller.** The blob contains no exercise or device id. `decode(raw, exerciseId, deviceId)` attaches the ids the caller supplies; there is no attempt to guess a Fusion exercise id. This is why the codec takes ids as parameters instead of deriving them.
- **A read profile is normalised to the current schema.** A v4 or v5 blob yields a `CalibrationProfile` with `schemaVersion = PROFILE_SCHEMA_VERSION` (6) in memory. The old number survives only inside the raw string.
- **Fail-closed, uniformly.** No `mapNotNull { toDoubleOrNull() }`, no enum defaulting. A three-component axis with one bad token is rejected, not shrunk to two components — the exact defect the Fusion reader has. Numbers must be finite, ranges must hold, `parentRevision = -1` is the only encoding of "none", and a status/engine/signal outside the enum rejects the blob.
- **Reason-carrying rejection.** `decode` returns `CodecResult.Success(profile)` or `CodecResult.Rejected(reason)`. The reason names the offending field, so a future "recalibrate" screen can say *why* the import did not work instead of showing nothing.
- **The exporter refuses bad input.** `encode` calls `validateProfile` first. A profile that would fail its own reader is never written, so every blob this app emits is a blob this app can read back.
- **Whitespace is ignored, structure is not.** Every token is trimmed, including the components inside the CSV vectors. Kotlin's `toDoubleOrNull` accepts leading whitespace while `toIntOrNull` rejects it, so without the trim the behaviour would have depended on which field was being read.
- **One set of strict parsers, shared.** `toFiniteVector`, `toFiniteDoubleOrReject`, `toIntOrReject`, `toEnumOrReject` and `AXIS_COMPONENTS` live next to the codec as `internal`; the repository's private duplicates and its private `AXIS_COMPONENTS` were deleted. Both readers reject with the same `ProfileValidationException` and the same message shape.

## Exact Verification Gates

All Gradle invocations ran in the foreground with `GRADLE_EXIT=${PIPESTATUS[0]}`; no pipeline hid a failure.

```
./gradlew :app:testDebugUnitTest :app:compileReleaseKotlin
    -> BUILD SUCCESSFUL in 43s, exit 0
```

Aggregated from `app/build/test-results/testDebugUnitTest/TEST-*.xml`, not inferred from the build result: **36 suites, 245 tests, 0 failures, 0 errors, 0 skipped**.

| Suite | Tests |
| --- | ---: |
| CalibrationProfileCodecTest (new) | 21 |
| RoomCalibrationProfileRepositoryTest | 32 |
| CalibrationMigrationTest | 10 |
| RoomMigrationChainTest | 2 |

The 21 codec cases: documented v6 field order; encode/decode round trip; a hand-built v6 fixture decodes; a v5 blob keeps its accel threshold and gains the B3 defaults; a v4 blob has no accel threshold and reports `accelVotingAvailable == false`; decode binds the supplied ids; and rejections for empty blob, schema/field-count mismatch, field count outside v4–v6, malformed axis token, truncated template, non-finite number, unknown enum, blank exercise, revision below one, parent equal to revision, quality score outside 0..1, dtw band outside 1..64, and negative accel threshold; plus `encode` refusing a flat template, and the whitespace contract.

### Failed / RED Gates Recorded Honestly

- The whitespace inconsistency was found by self-review *after* the first commit, not by a failing test. The fix (`1a8754e`) added the test that would have caught it.
- No gate is recorded as red for the codec itself: the 20 tests passed on first execution and the 21st on first execution after the fix.

## Limitations And Deferred Work

1. **v3 blobs are rejected, not upgraded.** Fusion's 11-field legacy layout is migrated inside Fusion's own DataStore; this codec only needs v4 and newer. A v3 blob handed to `decode` fails the field-count check and reports the expected counts. That is intentional — but it means the codec is not a universal reader of every blob Fusion has ever written.
2. **The fixtures are documented layouts, not captured blobs.** Every test blob was built from Fusion's field order in `DataStoreCalibrationProfileRepository`, not read off a real device. A real-world export is still the proof that matters, and it has not been performed.
3. **Nothing writes or reads a file yet.** The codec is library-level. File picking, export and the import UI belong to a later group; until then `import-export-ui` is an unresolved consumer.
4. **No downgrade writer.** Profiles cannot be emitted as v5 or v4, so a Future Flowtimer profile cannot be handed to an older Fusion build.
5. **The entity mapper still exists alongside the codec.** Database rows go through `toDomainStrict` in the repository, blobs through `parse` in the codec. Both call the shared `validateProfile` and share the token helpers, but the field coercions are separate because a row has ids and a blob does not. Merging the two would require inventing an id source for blobs, which is the thing this group refused to do.
6. **The instrumented migration gate from the persistence half remains unexecuted.** Still blocked by `INSTALL_FAILED_USER_RESTRICTED` on the attached device; unchanged by this group.

## Files Created / Modified

Created:
- `app/src/main/java/com/flowtimer/app/sensor/data/CalibrationProfileCodec.kt` — `CalibrationProfileCodec` (encode, decode), `CodecResult`, the four strict parsers and `AXIS_COMPONENTS`.
- `app/src/test/java/com/flowtimer/app/sensor/data/CalibrationProfileCodecTest.kt` — 21 cases.

Modified:
- `app/src/main/java/com/flowtimer/app/sensor/data/RoomCalibrationProfileRepository.kt` — private `toFiniteVector`, `toEnumOrReject` and `AXIS_COMPONENTS` removed; the shared `internal` equivalents are used instead. 24 lines deleted, no behaviour change.

## Preserved State / Boundaries

- `sensor-core` was not touched; the codec is an app-layer adapter over the existing domain model.
- `validateProfile` stayed in the repository where the persistence half put it; the codec calls it rather than re-implementing the rules.
- No schema, migration or dictionary change.
- No broad `git add`, no reset/clean/stash, no push. The pre-existing stash and the untracked `.planning/` and `docs/` files are untouched.

## Self-Check: PASSED

- Both commit hashes exist on `feat/sensor-ble-umbau`; `git status` shows only pre-existing untracked documentation.
- 245 unit tests across 36 suites, zero failures, read from XML rather than assumed; release compile green.
- The claim this group cannot make — that a real Fusion export decodes — is recorded above as unverified rather than implied by the fixtures.
