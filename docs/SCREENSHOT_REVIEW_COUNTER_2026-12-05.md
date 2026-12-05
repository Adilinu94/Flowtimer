# Screenshot review — counter surfaces (Wave 3 gate)

**Date:** 2026-12-05 · **Scope:** all new counter surfaces from the
Bluetooth rep-counter plan (§11 Welle 3 Abnahme): WORK panel, pending
card (REST/DONE), settings section, calibration wizard shell.
**Combinations:** Dark/Light × 100 %/200 % font scale.

## Method

1. **Robolectric captures** (`CounterScreenshotTest`,
   `CounterSettingsScreenshotTest`, `@GraphicsMode(NATIVE)`):
   16 PNGs in `app/build/test-results/screenshots/` —
   panel-counting, pending, settings-section, wizard-shell ×
   {dark,light} × {100,200}. Counting/pending states are faked via the
   session harness (no chip exists in the test world). Session surfaces
   are captured on the black stage ground because `AppTab` always
   renders the stage in the dark theme (plan §3.1) — a "light stage"
   is not a production state.
2. **Emulator runtime** (AVD `Medium_Phone_2`, Android 36,
   `screencap`): settings section in dark/light at 100 % and 200 %
   (`font_scale` 1.0/2.0) with the counter enabled, permission missing,
   Bluetooth on — the exact state a first-time user sees.

The PNGs are build artifacts and are not versioned; this file is the
durable review record. Re-running the two screenshot tests regenerates
them byte-for-byte agency.

## Findings per surface

| Surface | Dark 100 | Dark 200 | Light 100 | Light 200 | Verdict |
|---|---|---|---|---|---|
| WORK panel (counting) | clean | title ellipsizes after spacer fix | n/a (stage always dark) | n/a | pass after fix |
| Pending card | clean | diag line wraps ("…48.0 / Hz"), readable | selected row fixed (see F1) | n/a prod, readable after fix | pass after fix |
| Settings section | clean | text wraps well inside card | clean | clean after string fix (F2) | pass after fix |
| Wizard shell | clean | dots + text readable | clean | clean | pass |

## Deviations found and fixed

- **F1 (token pairing, pending card):** the selected option row used
  hard-coded `FlowtimerColors.Black` text on the `TextDisplay` surface.
  Under light tokens that is black-on-black — the selected row's label
  disappeared entirely in the light capture. Fixed to the same pairing
  the rest of the app uses (`isDark ? Black : OnPrimary`), matching
  `PrimaryButton`. Production impact was nil (stage is forced dark),
  but the pairing is now correct for any future light stage.
- **F2 (button text clipping at 200 %):** "MANAGE CALIBRATIONS"
  wrapped inside the fixed 56 dp `GhostButton` and its second line was
  clipped (visible in both emulator captures). Shortened to
  "Calibrations" (EN) / "Kalibrierungen" (DE). Same treatment for
  "Save with planned reps" → "Use planned reps" /
  "Geplante Reps nutzen", which would clip identically.
- **F3 (panel header at 200 %):** "REP COUNTER" wrapped onto two lines
  and crowded the quality label. Now `maxLines = 1` + ellipsis with an
  explicit spacer to the quality text; the counter value remains the
  hero element.

## Accepted as-is (documented, not deviations)

- `GhostButton` in the dark settings card renders close to the card
  surface (text-forward pill). This is the pre-existing shared
  `GhostButton` design used by the vibration test button etc.; all
  counter actions are equally readable and hit-testable at 48 dp+.
- The pending diagnostics line wraps its "Hz" unit at 200 %; both
  facts stay legible and nothing is clipped.
- Panel title ellipsizes at 200 % (see F3); quality text remains fully
  visible.

## Out-of-scope finding (pre-existing, not a counter surface)

On the **Home screen at 200 % font scale the settings gear disappears**
(the wrapped date line pushes it out of the header row; no
"Settings" node exists in the hierarchy). This predates the counter
work, is not a counter surface, and was **not** changed here — it is
recorded for a separate Home-header fix. Counter settings remain
reachable at 100 % via the gear, and at 200 % the screenshot review
used a font-scale switch while Settings was already open.

## Runtime (emulator) confirmations

- Counter section renders correctly enabled/disabled, dark/light,
  100 %/200 %; permission rationale, Bluetooth state, disabled
  "CONNECT COUNTER" without permission, and the one-time hint behave
  as specified (§4.1).
- No layout escapes its card at 200 %; all primary actions remain
  reachable by scrolling (settings) — pending/WORK surfaces fit
  without scrolling at both scales in their captures.
