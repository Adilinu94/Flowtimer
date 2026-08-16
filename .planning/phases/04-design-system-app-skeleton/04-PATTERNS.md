# Phase 4: Design-System & App-Skeleton - Pattern Map

**Mapped:** 2026-08-16
**Files analyzed:** 27 (21 modifiziert/gelöscht, davon 1 Rewrite-Dokument; 6+ neue Positionen)
**Analogs found:** 25 / 27 (2 ohne Analog: M3-Container-Nutzung [Scaffold/NavigationBar], Outline-Stroke-Icons)

> **Vorrang-Hinweis für den Planner (Research 2026-08-16 > UI-SPEC 2026-08-15, zwei Punkte):**
> 1. **D-49 tnum ist GELÖST:** Lokale fontTools-Messung beweist `tnum` in allen 4 gebündelten Satoshi-Schnitten (uniforme 0,66 em). Der UI-SPEC (§ Typography, Zeile 82) nannte Slots als Default mit der Klausel „falls [tnum] greift, darf es die Slot-Lösung ersetzen" — tnum greift, also: `fontFeatureSettings = "tnum"`, keine Slots.
> 2. **forceDarkAllowed gehört NICHT ins Manifest** (kein dokumentiertes `<application>`-Attribut), sondern als Theme-Item nach `res/values-v29/themes.xml` — korrigiert UI-SPEC Zeile 37/217 und den Integration-Point in 04-CONTEXT.md.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` | config (Token-Objekt) | statisch | sich selbst (Werte-Tausch) | exact |
| `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt` | config (Token-Objekt) | statisch | sich selbst (Werte-Tausch, `val Raleway`→`val Satoshi`) | exact |
| `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` | provider (Theme-Bridge) | statisch | sich selbst + UI-SPEC § M3-Mapping | exact |
| `app/src/main/java/com/flowtimer/app/MainActivity.kt` | controller (Activity) | event-driven (Lifecycle) | sich selbst; Scaffold-Teil: `TimerScreen`-showSettings-Switch | exact / role-match |
| `app/src/main/java/com/flowtimer/app/ui/AppTab.kt` (NEU, od. in MainActivity) | hook (State-Holder) | event-driven | `TimerScreen.kt:65,117-137` (showSettings-State-Switch ohne Nav) | role-match |
| `app/src/main/java/com/flowtimer/app/ui/timer/TimerScreen.kt` | component (Screen) | streaming (StateFlow) + event-driven | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt` | component (Canvas) | transform (progress→Arc) | sich selbst (nur Defaults) | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt` | component | statisch (Props→Render) | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/GhostButton.kt` | component | statisch | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/PresetSelector.kt` | component | event-driven (Callbacks) | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/SensitivitySelector.kt` | component | event-driven | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt` | component (Screen) | event-driven | sich selbst | exact |
| `app/src/main/java/com/flowtimer/app/ui/components/HistoryPlaceholder.kt` (NEU) | component (Empty-State) | statisch | `GhostButton.kt` (Import-/Aufbau-Muster) + `TimerScreen.kt:173-180` (zentrierte Column) | role-match |
| `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt` | service (Builder) | event-driven (State→Notification) | sich selbst — **nur Zeile 20** (`LIME`-Konstante) | exact |
| `app/src/main/java/com/flowtimer/app/data/db/` Room-Smoke-Triple (NEU: Entity+DAO+@Database, Form = Planner) | model + service | CRUD (Flow) | `data/TimerPreferences.kt` (Flow-Reads, suspend-Writes, package data/) | role-match |
| `app/src/main/res/font/satoshi_{regular,medium,bold,black}.otf` (NEU) + `satoshi_family.xml` (NEU, optional) | config (Ressource) | statisch | `res/font/raleway_family.xml` | exact |
| `res/font/raleway_*.ttf` + `raleway_family.xml` (LÖSCHEN, D-50) | — | — | — | — |
| `app/src/main/res/drawable/ic_tab_timer.xml` (NEU) | config (Vektor) | statisch | `drawable/ic_back.xml` (nur fill-basiert — kein Stroke-Analog) | partial |
| `app/src/main/res/drawable/ic_tab_history.xml` (NEU) | config (Vektor) | statisch | dito | partial |
| `app/src/main/res/values/strings.xml` | config | statisch | sich selbst | exact |
| `app/src/main/res/values/themes.xml` | config | statisch | sich selbst | exact |
| `app/src/main/res/values-v29/themes.xml` (NEU) | config | statisch | `values/themes.xml` | exact (Struktur) |
| `app/src/main/res/values/colors.xml` | config | statisch | sich selbst | exact |
| `gradle/libs.versions.toml` | config (Build) | build | sich selbst + STACK.md-Block (04-RESEARCH § Installation) | exact |
| `build.gradle.kts` (Root) | config (Build) | build | sich selbst | exact |
| `app/build.gradle.kts` | config (Build) | build | sich selbst | exact |
| `design/BRAND-SYSTEM.md` | Dokumentation | statisch | alte Fassung (Struktur-Gerüst) + UI-SPEC § Deliverable (7 Abschnitte) | exact (Struktur) |

**Verifiziertes Nutzungs-Inventar (Basis für Diff-Vollständigkeit, grep am 2026-08-16):**
- 28 `FlowtimerColors.`-Verwendungen in 8 Dateien: SettingsScreen (9), PresetSelector (6), TimerScreen (4), SensitivitySelector (3), PrimaryButton (2), GhostButton (2), CountdownRing (1), MainActivity (1).
- `Raleway`-Import in 4 Komponenten (`PrimaryButton.kt:16`, `PresetSelector.kt:25`, `SensitivitySelector.kt:22`, `SettingsScreen.kt:35`) + Definition `FlowtimerTypography.kt:14` — **alle `R.font.raleway_*`-Refs liegen nur in `FlowtimerTypography.kt:15-18`** (Font-Tausch ist compile-time abgesichert).
- Genau EINE hardcodede Farbe außerhalb des Token-Objekts: `CountdownRing.kt:24` (`Color(0x1AFFFFFF)`).
- `@color/primary_black`/`@color/signature_lime` werden nur aus `themes.xml` referenziert; `@color/ic_launcher_background` NUR aus `mipmap-anydpi-v26/ic_launcher.xml` (Launcher-Icon — **unangetastet lassen**, App-Icon-Redesign ist POL-03/Phase 9, deferred).

## Pattern Assignments

### `ui/theme/FlowtimerColors.kt` (config, statisch) — REWRITE

**Analog:** sich selbst. Objekt-Form und Namen-Stabilität bleiben; Werte + Rollen-Block tauschen auf Kit-Tokens (UI-SPEC § Kit-Farbtoken, Zeilen 106-126 — 15 Tokens + abgeleitete Rollen, verbindlich).

**Bestehende Struktur, die erhalten bleibt** (FlowtimerColors.kt:9-25):
```kotlin
object FlowtimerColors {
    val PrimaryBlack = Color(0xFF0D0D0D)
    ...
    // Derived roles
    val Background = PrimaryBlack
    val OnBackground = PureWhite
    val Primary = SignatureLime
    val OnPrimary = PrimaryBlack
    val TextPrimary = PureWhite
    val TextSecondary = NeutralTextGray
}
```
Neu: `AccentLime #DFFE24`, `LimeSoft`, `LightBlue #B7D0F9`, `BlueWhite #E3EBF5`, `BlueGrey #A4B4CE`, `PureWhite #FDFDFD`, `Ink #0D0E10`, `InkMuted` u. a. + Rollen `Background = LightBlue`, `ScaffoldBackground = BlueWhite`, `Primary = AccentLime`, `OnPrimary = Ink`, `TextPrimary = Ink`, `TextSecondary = InkMuted`, `Track = BlueGrey`. Da der Compiler jede fehlende alte Token-Referenz anmeckert (28 Stellen, siehe Inventar), ist der Rewrite compile-time vollständig absicherbar.

### `ui/theme/FlowtimerTypography.kt` (config, statisch) — REWRITE

**Analog:** sich selbst. Kernmuster Zeilen 14-19 (einzige FontFamily-Definition des Projekts — bleibt der einzige Ort mit `R.font.*`-Refs):
```kotlin
val Raleway = FontFamily(
    Font(R.font.raleway_regular, FontWeight.Normal),
    Font(R.font.raleway_semibold, FontWeight.SemiBold),
    Font(R.font.raleway_bold, FontWeight.Bold),
    Font(R.font.raleway_extrabold, FontWeight.ExtraBold),
)
```
Neu (Research Pattern 2): `val Satoshi = FontFamily(Font(R.font.satoshi_regular, FontWeight.Normal), Font(R.font.satoshi_medium, FontWeight.Medium), Font(R.font.satoshi_bold, FontWeight.Bold), Font(R.font.satoshi_black, FontWeight.Black))`. Style-Objekte behalten die bestehenden Namen (`hero`, `h1`, `h2`, `body`, `bodyLarge`, `caption`, `smallLabel`; `h3`/`h4` entfallen → Verwendungen auf `h2`/Headline mappen, UI-SPEC Zeile 80). Hero-Neubau (Research Pattern 3, D-49):
```kotlin
val hero = TextStyle(
    fontFamily = Satoshi, fontWeight = FontWeight.Black, fontSize = 72.sp, lineHeight = 72.sp,
    letterSpacing = (-0.72).sp, fontFeatureSettings = "tnum",
)
```

### `ui/theme/FlowtimerTheme.kt` (provider, statisch) — MOD

**Analog:** sich selbst. Bestehender Body (FlowtimerTheme.kt:29-36):
```kotlin
val LocalFlowtimerColors = staticCompositionLocalOf { FlowtimerColors }

@Composable
fun FlowtimerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFlowtimerColors provides FlowtimerColors) {
        content()
    }
}
```
Neu: `MaterialTheme(colorScheme = KitLightColors) { CompositionLocalProvider(...) { content() } }` — `KitLightColors = lightColorScheme(...)` exakt nach UI-SPEC Zeilen 130-154 (verbindlich; NavigationBar-Defaults `surfaceContainer`/`secondaryContainer` greifen dann ohne Per-Item-Overrides). Zusätzlich laut UI-SPEC: `FlowtimerSpacing` auf genutzte Werte trimmen (`huge`/`massive`/`ultra` entfallen), `FlowtimerRadius.floating` 40→32 dp (F-4: gegen `design_screen_2.png` messen, ±2 dp). Wichtig: `FlowtimerTypography`/`FlowtimerRadius`/`FlowtimerSpacing` sind plain objects (KEINE CompositionLocals) — Wertetausch genügt, Import-Pfade der Komponenten bleiben stabil.

### `MainActivity.kt` (controller, event-driven) — MOD

**Analog:** sich selbst. Bestehender setContent-Block (MainActivity.kt:25-38):
```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    requestNotificationPermission()
    setContent {
        FlowtimerTheme {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = FlowtimerColors.PrimaryBlack,   // → FlowtimerColors.Background (LightBlue)
            ) {
                TimerScreen()
            }
        }
    }
}
```
Neu (Research Pattern 4, vor `super.onCreate`): `enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(TRANSPARENT, TRANSPARENT), navigationBarStyle = SystemBarStyle.light(TRANSPARENT, TRANSPARENT))` — **nicht `auto`** (Pitfall 1: folgt System-Dark-Mode → weiße Icons auf Hellblau). Die Scaffold-/Tab-Struktur (Research Pattern 5) entsteht hier oder in einer neuen `ui/AppTab.kt` — Coordinator-Entscheidung offen; das Scaffold-Beispiel inkl. `innerPadding`-Durchreichen und `when (tab)` steht komplett in 04-RESEARCH Pattern 5.

### `ui/AppTab.kt` (NEU, hook/state, event-driven) — oder in MainActivity-Datei

**Analog (Verhalten):** `TimerScreen.kt:65,117-137` — das Projekt wechselt Screens bereits state-basiert ohne Nav-Framework:
```kotlin
var showSettings by remember { mutableStateOf(false) }
...
Box(modifier = Modifier.fillMaxSize()) {
    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false }, ...)
    } else {
        TimerContent(...)
    }
}
```
Neu analog: `enum class AppTab { Timer, History }` + `var tab by rememberSaveable { mutableStateOf(AppTab.Timer) }` + `BackHandler(enabled = tab == AppTab.History) { tab = AppTab.Timer }` (F-5). Settings bleibt Gear-Overlay über den Tabs (STATE-der-ART-Zeile: `showSettings`-Mechanik unverändert; optional `rememberSaveable`, Research Open Question 6).

### `ui/timer/TimerScreen.kt` (component, streaming) — MOD

**Analog:** sich selbst. Drei Touchpoints:
1. **Token-Farben** (4 Stellen): `:109` `SignatureLime`→`AccentLime` (Overtime-Ziffern laut UI-SPEC aber `Ink`, F-2), `:200/:230/:269` `PureWhite`→`Ink`-basierte Tokens.
2. **String-Literale → Ressourcen**: `:198` `"Set ${...} · ${...} s"` (Template-Ressource mit Platzhaltern, Black-Pill), `:236` `"Pause"/"Start"` (Ressourcen existieren), `:244` `"Skip"`, `:249` `"Next Set"` (→ `action_next_set` „Nächster Satz"), `:257` `"Reset"` (→ NEU `action_reset` „Zurücksetzen"). Vorbild für stringResource-Nutzung: `SensitivitySelector.kt:49` (`stringResource(labelRes)`).
3. **Progress-Semantik NICHT anfassen** (`:98-102`, D-41/D-57-Vertrag): `setInProgress -> 1f`, `isOvertime -> 0f`, sonst `remaining/selected`. Callback-Wiring 1:1 erhalten (`onSkip = viewModel::skip` etc., Pitfall 8).

### `ui/components/CountdownRing.kt` (component, transform) — MOD

**Analog:** sich selbst — **nur die Defaults der Signatur** (CountdownRing.kt:20-26):
```kotlin
fun CountdownRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,                                  // → 20.dp (F-4 gegen design_screen_2.png messen)
    backgroundColor: Color = Color(0x1AFFFFFF),              // → FlowtimerColors.BlueGrey (D-58, opaker Track)
    foregroundColor: Color = FlowtimerColors.SignatureLime,  // → FlowtimerColors.AccentLime (D-57)
)
```
Call-Site ist parameterfrei (`TimerScreen.kt:216`: `CountdownRing(progress = progress, modifier = Modifier.fillMaxSize())`) — Default-Tausch genügt. Canvas-Geometrie (inset `stroke/2`, `-90f`, `StrokeCap.Round`, Spring `DampingRatioNoBouncy`/`StiffnessMediumLow`, Zeilen 27-66) bleibt unverändert.

### `ui/components/PrimaryButton.kt`, `GhostButton.kt`, `PresetSelector.kt`, `SensitivitySelector.kt`, `SettingsScreen.kt` (component, statisch/event-driven) — MOD

**Analog:** jeweils sich selbst. Einheitliches Bestandsmuster (PrimaryButton.kt:24-34):
```kotlin
Button(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().height(56.dp),
    shape = FlowtimerRadius.pill,
    colors = ButtonDefaults.buttonColors(
        containerColor = FlowtimerColors.SignatureLime,   // → AccentLime
        contentColor = FlowtimerColors.PrimaryBlack,      // → Ink
    ),
    ...
)
```
Diffs je Komponente (UI-SPEC § Komponenten-Vertrag, Zeilen 193-198):
- **PrimaryButton:** `SignatureLime`→`AccentLime`, `PrimaryBlack`→`Ink`; lokales `fontFamily = Raleway, fontWeight = Bold, fontSize = 16.sp` (:38-40) → `FlowtimerTypography`-Label-Style (Satoshi).
- **GhostButton:** `OutlinedButton` mit `BorderStroke(1.5.dp, PureWhite)` (:28) → weiße Pill `PureWhite`/`Ink` OHNE Border — Research Open Question 5 empfiehlt `Button(containerColor = PureWhite)`; `OutlinedButton(border = null)` wäre minimal-diff. Im Task festlegen.
- **PresetSelector / SensitivitySelector / AdjustButtons:** Pill-Muster `PresetPill` (PresetSelector.kt:81-101) und `SensitivityPill` (SensitivitySelector.kt:63-83) sind identisch aufgebaut — unselektiert `PureWhite`-Pill + `InkMuted`-Text, selektiert `AccentLime` + `Ink` ohne Border. **Pitfall 3:** explizite `FontWeight.SemiBold`-Angaben (SettingsScreen.kt:171) und per-Text `Raleway`+`Bold`-Blöcke (:96-100 PresetSelector, :77-81 SensitivitySelector) durch zentrale `FlowtimerTypography`-Styles ersetzen — kein 600er gebundelt (D-47: SemiBold-Rolle → Medium 500).
- **SettingsScreen:** finale Card-Optik (D-55): Sektionen als `PureWhite`-Cards (Radius `FlowtimerRadius.card` 24 dp, Padding lg/base, Elevation 0) auf `BlueWhite`; Titel `h4`→`h2` (Headline); `TextSecondary`-Token mappt automatisch auf `InkMuted`. Back-Icon `contentDescription` bleibt (Accessibility, verpflichtend).

### `ui/components/HistoryPlaceholder.kt` (NEU, component, statisch)

**Analog:** `GhostButton.kt` (kompakteste Komponente — Import-Block und Theme-Zugriff kopieren) + zentrierte Column aus `TimerScreen.kt:174-180`:
```kotlin
Column(
    modifier = Modifier.fillMaxSize().padding(FlowtimerSpacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
)
```
Vertrag (UI-SPEC Zeile 200): auf `BlueWhite` zentriert — `ic_tab_history` 48 dp `BlueGrey`, Heading „Noch keine Sessions" (`h2`, `Ink`), Body (`body`, `InkMuted`), Strings aus Ressourcen (`history_empty_title`/`history_empty_body`).

### `service/TimerNotificationBuilder.kt` (service, event-driven) — MINIMAL-MOD (blacklist-nah)

**Analog:** sich selbst. **EINZIGE Änderung** (TimerNotificationBuilder.kt:20):
```kotlin
private const val LIME = 0xFFDFFF2F.toInt()   // → 0xFFDFFE24 (Kit-Lime, D-52)
```
Alles andere bleibt: `setColor(LIME)` (:39), `setColorized(true)` nur im `Overtime`-Zweig (:56), Channel `timer_channel` inkl. Settings (:22-34) unangetastet (D-53). Titel-String `:40` bleibt Literale-Bestand des Builders (kein Bestandteil des Copywriting-Vertrags für Screens).

### Room-Smoke-Triple `data/db/` (NEU: Entity + DAO + @Database, CRUD)

**Analog:** `data/TimerPreferences.kt` — das etablierte Daten-Layer-Muster des Projekts: package `com.flowtimer.app.data`, Flow-Reads, suspend-Writes, Keys/Konstanten im companion (TimerPreferences.kt:13-30):
```kotlin
class TimerPreferences(private val context: Context) {
    companion object {
        val SELECTED_PRESET_KEY = intPreferencesKey("selected_preset")
        ...
    }
    val selectedPreset: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_PRESET_KEY] ?: 90
    }
    suspend fun saveSelectedPreset(seconds: Int) { ... }
}
```
Neu analog platziert in `data/` (z. B. `data/db/`): minimales `SmokeTestEntity` + `SmokeTestDao` (Insert + Flow-Query) + `@Database(version = 1, exportSchema = true)`; Debug-only-Roundtrip (Research Open Question 3, Option A empfohlen — Insert → Flow liefert Zeile → Log/Assert). Singleton-Wiring nach `FlowtimerApp.kt:9-18` (`by lazy`-Muster). Keine Analog für Room-Annotationen selbst — Setup exakt nach 04-RESEARCH § Installation / STACK.md.

### Ressourcen: `res/font/`, `strings.xml`, `themes.xml`, `values-v29/themes.xml`, `colors.xml`, Icons (config, statisch)

**Font:** `satoshi_family.xml` (optional) kopiert das Muster `res/font/raleway_family.xml:1-19` (font-family mit `android:font`/`android:fontStyle`/`android:fontWeight` 400/500/700/900). 4 OTFs aus `satoshi/` umbenennen (`Satoshi-Regular.otf`→`satoshi_regular.otf` usw.) — reine Dateioperation, keine Konvertierung (OTF ab API 26 nativ, minSdk passt). Raleway-TTFs + `raleway_family.xml` löschen (D-50).

**strings.xml — Zuwachs** (Copywriting-Vertrag UI-SPEC Zeilen 164-173):
```xml
<string name="tab_timer">Timer</string>
<string name="tab_history">Verlauf</string>
<string name="action_reset">Zurücksetzen</string>
<string name="history_empty_title">Noch keine Sessions</string>
<string name="history_empty_body">Starte auf dem Timer-Tab deine erste Session — nach dem Beenden erscheint sie hier in deiner Übersicht.</string>
```
Anlage-Muster: alphabetisch/thematisch lose Liste wie bestehende `action_*`-Einträge (strings.xml:5-7).

**themes.xml:** Werte-Tausch bei erhaltenem Parent (Anti-Pattern: KEIN `Theme.Material3`-Parent — würde `com.google.android.material`-Dep erfordern). Bestand (themes.xml:2-7):
```xml
<style name="Theme.Flowtimer" parent="android:Theme.Material.NoActionBar">
    <item name="android:windowBackground">@color/primary_black</item>   <!-- → @color/kit_light_blue (#B7D0F9) -->
    <item name="android:statusBarColor">@color/primary_black</item>     <!-- Start-Fallback API 26-34 -->
    <item name="android:navigationBarColor">@color/primary_black</item>
    <item name="android:windowLightStatusBar">false</item>              <!-- → true -->
</style>
```
**values-v29/themes.xml (NEU):** gleiche Style-Struktur, zusätzlich `<item name="android:forceDarkAllowed">false</item>` (D-51; dokumentierter Ort, keine Lint-Warnung).

**colors.xml:** `primary_black`/`signature_lime` werden nach themes.xml-Umbau unreferenziert → durch Kit-Resourcen ersetzen (`kit_light_blue #B7D0F9` etc. für XML-seitige Flächen). **`ic_launcher_background` unangetastet** (einzig referenziert von `mipmap-anydpi-v26/ic_launcher.xml:3`; App-Icon = Phase 9, deferred).

**Icons `ic_tab_timer`/`ic_tab_history` (NEU):** Struktur-Analog `drawable/ic_back.xml` (24dp-Viewport, vector-XML), aber Bestand ist fill-basiert — Outline-Icons (2 dp Stroke, geometrisch, Material-Symbols-Äquivalente) sind handzuschreiben nach UI-SPEC Design-System-Zeile 34; kein Copy-Analog im Repo.

### Gradle: `libs.versions.toml`, Root-`build.gradle.kts`, `app/build.gradle.kts` (config, build) — MOD

**Analog:** sich selbst. Plugin-Anlagemuster Root (build.gradle.kts:1-5):
```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    // + alias(libs.plugins.ksp) apply false / alias(libs.plugins.room3) apply false
}
```
App-Modul wendet Plugins an (`app/build.gradle.kts:1-4`) + `room3 { schemaDirectory("$projectDir/schemas") }` + `implementation(libs.androidx.room3.runtime)` / `ksp(libs.androidx.room3.compiler)`. TOML-Zuwachs + Begründung (kein settings.gradle-Konflikt) exakt aus 04-RESEARCH § Standard Stack/Installation übernehmen (Room 3.0.1, KSP 2.3.11, dokumentierter Fallback 2.8.4 aus STACK.md).

### `design/BRAND-SYSTEM.md` (Dokumentation) — REWRITE

**Analog:** alte Fassung (Struktur-Gerüst: Brand Personality → Color System → Typography → Spacing → Radius → Buttons → Iconography → …) — neue Struktur verbindlich nach UI-SPEC § Deliverable (7 Abschnitte: Lizenz & Herkunft / Farbtokens / Typografie / Spacing-Radien-Elevation / Komponenten-Tokens / System-Bars & Notification / KIT-ANALYSE-Offenpunkte #1-#4 geschlossen). Enthält F-3-Verifikation der Screen-3-Texte (manuell gegen `design_screen_3.png`, kein Bildanalyse-Tool als Quelle).

## Shared Patterns

### Token-Zugriff (für ALLE Restyle-Dateien)
**Source:** `ui/components/GhostButton.kt:12-14`, alle Komponenten
**Apply to:** jede UI-Datei der Phase — direkte Imports der plain objects, KEINE neuen CompositionLocals:
```kotlin
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.theme.FlowtimerSpacing
```
Nur `LocalFlowtimerColors` ist ein CompositionLocal (static, `FlowtimerTheme.kt:29`). Wertetausch in den Objekten propagiert automatisch; Signatur-/Import-Stabilität ist das Kernmuster dieser Phase.

### M3-Button-mit-explicit-Colors (Pill-Ästhetik)
**Source:** `PrimaryButton.kt:24-34` / `PresetSelector.kt:81-93`
**Apply to:** GhostButton-Umbau, Settings-Action-Pills, Adjust-Pills: immer `shape = FlowtimerRadius.pill` + `ButtonDefaults.*Colors(containerColor = …, contentColor = …)` statt Per-Text-Färbung; Texte künftig über `FlowtimerTypography`-Styles statt lokaler `fontFamily`/`fontSize`-Paare.

### String-Ressourcen statt Literale
**Source:** `SensitivitySelector.kt:37-52` (`R.string.sensitivity_*` + `stringResource`)
**Apply to:** TimerScreen-Literale (Zeilen 198, 236, 244, 249, 257), Set-Counter-Template, HistoryPlaceholder-Texte. Notification-Builder-Strings bleiben unverändert (blacklist-nah).

### Blacklist-Diff-Disziplin (Zero-Tap-Schutz, Kriterium 3)
**Source:** 04-CONTEXT § Integration Points / 04-RESEARCH Pitfall 8
**Apply to:** alle Pläne der Phase: `TimerEngine.kt`, `TimerService.kt`, `MotionDetector.kt` werden NICHT angefasst (nicht mal gelesen-und-neu-geschrieben); `TimerNotificationBuilder.kt` nur Zeile 20; Callback-Wiring in TimerScreen 1:1. Verifikation: `git diff --stat` zeigt keine der drei Dateien.

### Alt- Hex-Grep als Abschlusscheck (Pitfall 6: „kein Dunkel-Rest")
**Apply to:** letzter Task der Phase — grep über `app/src/main` auf `DFFF2F`, `0x1AFFFFFF`, `0D0D0D`(außer `ic_launcher_background`/`ic_launcher_foreground`), `raleway`; muss leer sein (Ausnahme: Launcher-Assets, Phase 9).

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| M3 `Scaffold` + `NavigationBar`-Nutzung (in `MainActivity`/`AppTab`) | component (Container) | event-driven | Codebase nutzt M3 nur als Leaf-Komponenten (Button/Text/Icon/IconButton) — kein Container/Scaffold existiert. Verbindliches Komplett-Beispiel inkl. `innerPadding`-Durchreichen: 04-RESEARCH Pattern 5; Farbwirkung über `KitLightColors` (UI-SPEC Zeilen 130-154). |
| `ic_tab_timer.xml` / `ic_tab_history.xml` | config (Vektor) | statisch | Bestehende Icons sind fill-basiert (`ic_back.xml:7-8` `android:fillColor="#FFFFFF"`); Outline-Stroke-Icons (2 dp) sind Neuentwürfe nach UI-SPEC Design-System-Zeile 34 (Material-Symbols-Outline-Äquivalente). |

## Metadata

**Analog search scope:** `app/src/main/java/com/flowtimer/app/**` (UI-Layer, service, data), `app/src/main/res/**` (values, font, drawable, mipmap), Root + App-`build.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `design/BRAND-SYSTEM.md`, `.planning/phases/04-design-system-app-skeleton/04-UI-SPEC.md`
**Files scanned:** 20 Quelldateien vollständig gelesen (alle Restyle-Targets + Analogs); Inventar per grep verifiziert (28 Token-Stellen, 5 Raleway-Dateien, 1 Hardcode-Hex, 4 R.font-Refs)
**Pattern extraction date:** 2026-08-16
**Besonderheit dieser Phase:** Restyle-/Migrations-Phase — die meisten „neuen" Dateien sind ihre eigenen besten Analogs (Werte-Tausch bei eingefrorener Struktur); echte Neubauten sind klein und vollständig in 04-RESEARCH Patterns 2-5 + UI-SPEC spezifiziert.
