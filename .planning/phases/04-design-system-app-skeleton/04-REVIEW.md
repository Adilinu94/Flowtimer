---
phase: 04-design-system-app-skeleton
reviewed: 2026-08-16T14:05:00Z
depth: standard
files_reviewed: 26
files_reviewed_list:
  - app/build.gradle.kts
  - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
  - app/src/main/java/com/flowtimer/app/MainActivity.kt
  - app/src/main/java/com/flowtimer/app/data/db/SmokeDb.kt
  - app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt
  - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
  - app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt
  - app/src/main/java/com/flowtimer/app/ui/components/GhostButton.kt
  - app/src/main/java/com/flowtimer/app/ui/components/HistoryPlaceholder.kt
  - app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt
  - app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt
  - app/src/main/java/com/flowtimer/app/ui/components/SensitivitySelector.kt
  - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
  - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt
  - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt
  - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt
  - app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt
  - app/src/main/res/drawable/ic_tab_history.xml
  - app/src/main/res/drawable/ic_tab_timer.xml
  - app/src/main/res/font/satoshi_family.xml
  - app/src/main/res/values-v29/themes.xml
  - app/src/main/res/values/colors.xml
  - app/src/main/res/values/strings.xml
  - app/src/main/res/values/themes.xml
  - build.gradle.kts
  - gradle/libs.versions.toml
findings:
  critical: 0
  warning: 1
  info: 5
  total: 6
status: issues_found
---

# Phase 4: Code Review Report

**Reviewed:** 2026-08-16T14:05:00Z
**Depth:** standard
**Files Reviewed:** 26 (+ Font-Binaries und Room-Schema-JSON nur sanity-geprüft)
**Status:** issues_found (0 Critical, 1 Warning, 5 Info — **APPROVED WITH WARNINGS**)

## Summary

Review-Scope: alle in Phase 4 geänderten Quelldateien (git diff v1.0..HEAD). Der komplette Kit-Light-Theme-Austausch (Tokens, Typografie, Screens, Bottom-Nav, Room-Fundament, Edge-to-Edge) ist strukturell sauber: Token-Werte sind konsistent (Notification-LIME `0xFFDFFE24` identisch zu `FlowtimerColors.AccentLime`), die Room-3-/KSP-Konfiguration ist korrekt verdrahtet (androidx.room3-Namespace ist beabsichtigt), und die.state-basierte Tab-Navigation ist robust (enum + rememberSaveable + BackHandler).

**Sicherheitsrelevante Projekt-Constraints verifiziert:**
- Zero-Tap-Blacklist: `TimerEngine.kt`, `TimerService.kt`, `MotionDetector.kt` sind NICHT im Phase-Diff (git diff v1.0..HEAD --name-only = 0 Treffer für diese Dateien) ✅
- Permission-Set: `AndroidManifest.xml` seit v1.0 von 0 Commits angefasst; kein INTERNET ✅
- Kein Netzwerk-Code, keine Secrets, keine TODO/FIXME-Reste, keine leeren Catches, keine printlns (grep-Sweeps alle 0) ✅
- `enableEdgeToEdge(...)` vor `super.onCreate` entspricht der androidx-Dokumentation; `SystemBarStyle.light` mit transparenten Scrims ist der dokumentierte D-51-Light-only-Weg ✅
- Robustheit: Min-Dauer wird im TimerEngine geklemmt (0..600) — die UI-Pills ohne Floor können nichts kaputt machen; Preset-Progress ist mit `maxOf(selectedPreset, 1)` div-by-zero-sicher ✅

Kein Blocker. Die eine Warning ist ein Carry-over aus v1.0 (nicht phase-4-introduziert) und gehört in den Phase-6-Navigationsumbau.

## Warnings

### WR-01: System-Back schließt die App statt der geöffneten Einstellungen

**File:** `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt:122` (mit `app/src/main/java/com/flowtimer/app/ui/AppTab.kt:41`)
**Issue:** Der einzige `BackHandler` behandelt nur den History-Tab. Ist auf dem Timer-Tab die Settings-Ansicht geöffnet (`showSettings == true`), beendet System-Back die Activity direkt, statt zur Timer-Ansicht zurückzukehren. Ein laufender Workout-Flow wird so unnötig verlassen (der Timer selbst läuft im Service weiter, aber die UX bricht ab). **Prä-existing aus v1.0** — nicht in Phase 4 eingeführt, aber Phase 4 hat die Back-Semantik im AppRoot etabliert und diese Lücke nicht geschlossen.
**Fix:**
```kotlin
// In TimerScreen (oder AppRoot), ergänzend zum Tab-BackHandler:
BackHandler(enabled = showSettings) { showSettings = false }
```
Empfehlung: zusammen mit Phase-6-CR2 („Einstellungen als dritter Tab") lösen — dort wird die Navigation ohnehin umgebaut.

## Info

### IN-01: Unbenutzte Konstante MIN_DURATION_MAX_SEC

**File:** `app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt:37`
**Issue:** `MIN_DURATION_MAX_SEC = 600` wird nicht verwendet — das Clamping (0..600) passiert allein im TimerEngine. Dokumentiert zwar das Limit, kann aber bei künftiger Divergenz still verwaisen.
**Fix:** Entweder in den Adjust-Pills als `coerceAtMost(MIN_DURATION_MAX_SEC)` aktiv nutzen oder löschen (Engine ist die einzige Wahrheit).

### IN-02: Smoke-Test-Scope und DB-Instanz werden nie geschlossen

**File:** `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt:38-49`
**Issue:** Der debug-only CoroutineScope (SupervisorJob + IO) wird nie gecancelt und die SmokeDatabase-Instanz nie geschlossen; zusätzlich wächst `smoke_test.db` pro Kaltstart um eine Zeile. Für einen Wegwerf-Smoke-Test korrekt gekapselt (FLAG_DEBUGGABLE-Guard, try/catch, Release unberührt) — Phase 5 ersetzt das Triple ohnehin durch das echte Session-Schema.
**Fix:** Keine Aktion in Phase 4; beim Phase-5-Umbau entfernen und die echte DB als Singleton mit App-Lifetime führen.

### IN-03: Error-Farb-Placeholder außerhalb der Token-Quelle

**File:** `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt:58`
**Issue:** `error = Color(0xFFB3261E)` ist ein Magic-Number-Hex direkt im Theme-Bridge (kommentierter Placeholder bis Phase 7) statt in `FlowtimerColors` — bricht die Eigenschaft „BRAND-SYSTEM.md/FlowtimerColors sind die einzige Farbquelle".
**Fix:** In Phase 7 (destructive color decision) als Token in FlowtimerColors aufnehmen; bis dahin ist der Inline-Kommentar akzeptabel.

### IN-04: Importierte Custom-Sounds akkumulieren in filesDir

**File:** `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt:86-91`
**Issue:** Jeder Import legt `sounds/custom_chime_<timestamp>` an; alte Dateien werden nie aufgeräumt (**prä-existing v1.0**, D-28-Best-Effort). Kein Korrektheitsproblem, aber schleichender Speicherverbrauch bei häufigem Sound-Wechsel.
**Fix:** Beim erfolgreichen Import vorherige `custom_chime_*`-Dateien löschen (nur die zuletzt gewählte behalten).

### IN-05: Notification-Titel dupliziert set_counter-String hart

**File:** `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt:40`
**Issue:** `"Set ${state.currentSet} · ${state.selectedPreset} s"` dupliziert das Format der Ressource `R.string.set_counter` hartkodiert (**prä-existing v1.0**; die Datei war in Phase 4 bis auf die LIME-Konstante blacklisted).
**Fix:** In Phase 6/9 im Zuge des Notification-Umbaus (CR1) auf `context.getString(R.string.set_counter, …)` umstellen.

---

_Reviewed: 2026-08-16T14:05:00Z_
_Reviewer: Claude (gsd-code-reviewer), inline execution nach Agent-Quota-Ausfall_
_Depth: standard_
