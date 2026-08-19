# Notices & Attribution

## Exercise data & media

- **Dataset**: `hasaneyldrm/exercises-dataset` (1,324 records, ExerciseDB-style
  taxonomy, MIT-licensed code). Flowtimer uses a filtered subset — 991
  weighted strength exercises (no bodyweight equipment, no cardio category)
  with English instructions only. The filter/mapping pipeline lives in
  `scripts/build_exercise_assets.py`.
- **Media**: exercise GIFs are "© Gym visual" media distributed via the
  ExerciseDB v1 dataset (`media_id` codes). Flowtimer bundles them locally
  (thumbnails for every exercise, animated demos for the top 30) fetched
  once from the community jsdelivr mirror of `andresmonc/LogWell`
  (pinned commit `0ba87a3`). No rehosting: the files ship inside the app
  bundle only, and the app holds no INTERNET permission.
- **Reference implementation**: GetFitPro (MIT) — domain logic (PR/e1RM,
  streak, weekly aggregation, target math, session engine) adapted for
  Flowtimer with attribution in the source headers.

## Third-party libraries

AndroidX (Compose, Room 3, DataStore, Lifecycle), Kyant0 `backdrop`
(Liquid Glass), Coil (image + GIF decoding, Phase 12). Full list in
`gradle/libs.versions.toml`.
