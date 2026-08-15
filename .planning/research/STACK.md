# Stack Research

**Domain:** Android Workout-Rest-Timer-App (Jetpack Compose, offline-only) — v1.1-Zuwachs: Room-DB, Dashboard/Stats, Navigation, Onboarding, UI-Redesign
**Researched:** 2026-08-15
**Confidence:** HIGH (alle Kern-Versionen gegen offizielle Release-Pages verifiziert; einzige bewusste Rest-Riskante: Room 3.0.1 ist erst seit ~6 Wochen stable)

## Ausgangslage (verifiziert aus Build-Files)

Bestand `C:\Users\adini\Desktop\Flowtimer\gradle\libs.versions.toml` + `app\build.gradle.kts`:

- AGP **9.3.0**, Kotlin **2.4.0** (AGP Built-in Kotlin — es wird **kein** `org.jetbrains.kotlin.android`-Plugin angewendet, nur `org.jetbrains.kotlin.plugin.compose`), Gradle **9.5.0**
- Compose BOM **2026.06.01**, Material3, `lifecycle-runtime-compose` / `lifecycle-viewmodel-compose` **2.9.0**, Activity Compose 1.10.0, DataStore Preferences **1.2.1**, core-ktx 1.19.0
- minSdk 26, **compileSdk 37**, targetSdk 36 (Hinweis: PROJECT.md sagt „compileSdk 36" — die Build-Datei nutzt real 37. Für Room 3 irrelevant, beide ≥ 36, aber Doc-Diskrepanz beim Planungsteam bekannt geben)
- Kein DI-Framework, kein INTERNET-Permission, Navigation heute rein state-based (`showSettings: Boolean` + `if (showSettings) SettingsScreen(...)` in `TimerScreen.kt`)
- Adaptive Icon existiert bereits minimal: `mipmap-anydpi-v26/ic_launcher.xml` mit Color-Background + Vector-Foreground, **ohne** Monochrome-Layer, ohne Legacy-PNGs (minSdk 26 → anydpi-v26 genügt)

**Fazit vorab:** v1.1 braucht genau **eine** neue Laufzeit-Abhängigkeits-Familie (Room) plus **zwei** Gradle-Plugins (KSP, Room-Gradle-Plugin). Alles andere (Navigation, Onboarding, Charts, Icon) wird mit vorhandenem Stack gelöst.

## Recommended Stack (Neuzugänge für v1.1)

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| `androidx.room3:room3-runtime` + `androidx.room3:room3-compiler` | **3.0.1** (stable seit 2026-07-29) | Lokale Session-Historie (Offline-First, keine Berechtigungen nötig) | Aktuelle Stable-Linie. Room 2.x ist laut offiziellem Blog in den **Maintenance Mode** überführt („no major features, nur Patches bis Room 3 stable ist" — Room 3 ist seit 07/2026 stable). Da Flowtimer die DB **neu** einführt (kein Migrationsballast), spricht nichts gegen 3.x: Kotlin-only-Codegen, KSP-only, coroutines-first (DAO-Funktionen müssen `suspend` oder reactive sein) — passt exakt zur bestehenden StateFlow/TimerEngine-Architektur. Kern-Annotationen (`@Entity`, `@Dao`, `@Database`) sind unverändert. |
| `com.google.devtools.ksp` (Gradle-Plugin) | **2.3.11** (2026-08-03) | Annotation Processing für Room-Compiler | Seit KSP 2.3.x ist die Version nicht mehr an die Kotlin-Version gekoppelt; **2.3.10 fixt explizit R-Class-Resolution mit AGP 9 Built-in Kotlin** (#2857) — exakt die Konstellation dieses Projekts (AGP 9.3 + Built-in Kotlin + Kotlin 2.4.0). KSP1 ist deprecated, KSP2 ist Standard. |
| `androidx.room3` (Room-Gradle-Plugin) | **3.0.1** | Schema-Export (`schemaDirectory`) für reproduzierbare Builds + Auto-Migrations-Fähigkeit | Offiziell empfohlener Weg; Schema-JSONs gehören ins VCS (Projekt ist aktuell kein Git-Repo — trotzdem anlegen, späterer Gewinn). Alternative ohne Plugin: KSP-Arg `room3.schemaLocation`. |

### Setup exakt für dieses Projekt

`gradle/libs.versions.toml` ergänzen:

```toml
[versions]
ksp = "2.3.11"
room = "3.0.1"

[libraries]
androidx-room3-runtime = { group = "androidx.room3", name = "room3-runtime", version.ref = "room" }
androidx-room3-compiler = { group = "androidx.room3", name = "room3-compiler", version.ref = "room" }
# Hinweis: es gibt KEIN room3-ktx — Coroutines/Flow-Support ist in Room 3 enthalten

[plugins]
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
room3 = { id = "androidx.room3", version.ref = "room" }
```

Root `build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room3) apply false
}
```

`app/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // ... bestehende ...
    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)
}
```

Plugin-Auflösung: `androidx.room3` matcht die `includeGroupByRegex("androidx.*")`-Regel in `settings.gradle.kts` → keine Settings-Änderung nötig. KSP kommt aus gradlePluginPortal/Maven-Central → auch abgedeckt.

Room-3-spezifische Codesettings (abseits des Setups): kein `room.generateKotlin`-Flag mehr nötig (Kotlin-only), kein `SupportSQLite`/`openHelper` (falls nötig: `room3-sqlite-wrapper` — hier nicht nötig). DB-Bau per `Room.databaseBuilder<AppDatabase>(context, "flowtimer.db").setDriver(BundledSQLiteDriver()).build()`; Instanz als weiteres manuelles Singleton in `FlowtimerApp` (passend zum bestehenden No-DI-Muster).

### Flow-basierte DAO-Observation für Compose (kein neuer Dep)

- DAO-Methoden geben `Flow<...>` zurück (in Room 3 ausdrücklich erlaubt und der empfohlene reactive Typ; LiveData-Converter ist in `room3-livedata` ausgelagert — **nicht** needed): z. B. `fun observeAll(): Flow<List<SessionEntity>>`, `fun observeSessionsBetween(from: Long, to: Long): Flow<List<SessionEntity>>`
- Collection in Compose/ViewModel via `collectAsStateWithLifecycle()` — **bereits im Stack** (`androidx.lifecycle:lifecycle-runtime-compose:2.9.0`, vorhanden). Kein Upgrade nötig.
- **Empfehlung Aggregation:** Wochenziel-Ring/Streaks/Ø-Rest nicht als SQL-GROUP-BY-Queries bauen, sondern die rohe Session-Liste als Flow observieren und Aggregate in Kotlin (`combine`/`map`) im ViewModel berechnen. Begründung: Datenmenge ist winzig (wenige Sessions/Tag), Streak-/Wochenlogik ist in Kotlin trivial testbar, und man bleibt flexibel für Design-Iterationen. Invalidate-Tracking re-triggert den Flow automatisch bei Writes.
- Writes (`insert`) als `suspend fun` aus Coroutine/ViewModelScope; Room 3 erzwingt suspend- oder reactive-Signaturen.

### Navigation: Bottom-Navigation ohne Navigation-Compose

**Empfehlung: State-basiertes Screen-Switching erweitern — KEIN `androidx.navigation:navigation-compose`.**

- Umfang: 2 Tabs (Timer ↔ Verlauf) + transiente Layer (Workout Summary = Sheet/Dialog auf dem Timer-Screen, Onboarding = einmaliger Gate vor dem Haupt-UI, Settings = existierender State-Switch). Keine Deep Links, keine Arguments, keine Nested Graphs.
- Das Muster existiert bereits in `TimerScreen.kt` (`showSettings`-Boolean). Ausbau: `enum class AppTab { Timer, History }` (oder sealed interface) + `rememberSaveable` für den aktiven Tab + Material3 `NavigationBar`/`NavigationBarItem` (in Compose BOM 2026.06.01 enthalten, kein neuer Dep).
- State-Verlust ist kein Argument für NavController: Der kritische Timer-State lebt ohnehin in Singletons (`TimerEngine`) bzw. ViewModels, nicht in Composables — Tab-Wechsel verliert nichts. `rememberSaveable` sichert nur den aktiven Tab.
- Back-Handling: `BackHandler` für Settings/Onboarding (bereits etabliertes Compose-Mittel). Predictive Back für einen 2-Tab-Bottom-Nav ist kein Nav-Framework-Anwendungsfall.

**Alternative dokumentiert:** `androidx.navigation:navigation-compose` **2.9.8** (stable, 2026-08-12). Sinnvoll erst ab ~4–5 Destinationen, Deep Links oder Nav-Arguments. Navigation 3 (Nav3) ist experimental und für ein Release-Milestone kein Kandidat. — Konfidenz MEDIUM für die Versionszahl (ein WebSearch-Treffer, offizielle Release-Page zitiert), HIGH für die Empfehlung selbst (projektinterne Begründung).

### Onboarding-Storage: DataStore (bestehend, kein neuer Dep)

- `TimerPreferences` (`data/TimerPreferences.kt`) hat exakt das Muster, das gebraucht wird: Key + `Flow<T>`-Read + `suspend`-Write. Ergänzen: `val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")`, `val onboardingCompleted: Flow<Boolean>` (Default `false`), `suspend fun saveOnboardingCompleted()`.
- Gate in `MainActivity`/Root-Composable: `onboardingCompleted.collectAsStateWithLifecycle()` → `null`-Loading → Onboarding-UI → nach „Get started" persistieren.
- Alternativen (DataStore Proto, Room-Flag, SharedPreferences) bewusst verworfen: Proto ist für 1 Boolean Overkill, Room-Flag erzeugt zirkuläre Abhängigkeit Onboarding↔DB-Init, SharedPreferences ist Legacy.

### App-Icon: Adaptive Icon als XML (keine Library, kein Generator-Dep)

- Basis steht schon: `mipmap-anydpi-v26/ic_launcher.xml`. minSdk 26 ⇒ adaptive Icons sind auf 100 % der Geräte aktiv, **keine Legacy-PNG-Mipmaps nötig**.
- v1.1-Arbeit: neuen `ic_launcher_foreground.xml` als hand-geschriebenen Vector (Kit-Motiv: Kreis-/Timer-Ring in Lime `#DFFE24`, Near-Black-Background bzw. Kit-Hell) + `<monochrome android:drawable="..."/>` ergänzen (Themed Icons ab Android 13). Farben in `values/colors.xml` mitpflegen.
- Vector statt Raster: Das Kit-Design ist flach/geometrisch → XML-Vector ist auflösungsunabhängig, diffbar und braucht kein Image-Asset-Studio. Image Asset Studio (Android Studio GUI) bleibt die Option, falls eine Raster-Vorlage (PNG/WebP aus dem Design) konvertiert werden muss — als Tool-Schritt, nicht als Build-Dependency. Keine Icon-Generator-Gradle-Plugins (siehe „What NOT to Use").

### Charts/Dashboard-Visuals: Custom Compose Canvas (keine Library)

- Benötigt: Wochenziel-Ring (Progress-Circle), Stat-Cards (reine Layout-Composables), eventuell 7 Balken Wochenverlauf. Alles ist Grundformen-Geometrie.
- Präzedenz im Codebase: `ui/components/CountdownRing.kt` zeichnet bereits einen Progress-Ring auf Canvas — der Wochenziel-Ring ist eine Variante davon (wiederverwenden/generalisieren).
- Balken: `Row` aus `Box`es mit Gewichts-Höhen oder ein einziger `Canvas`-Draw — ~30 Zeilen, volle Kit-Farben/Tokens-Kontrolle, keine Theming-Kämpfe mit einer Fremd-Library.
- Library-Alternative geprüft: **Vico** (patrykandpatrick) ist der De-facto-Standard für Compose-Charts; aktuelle Linie ist 1.12.x (aktuellste veröffentlichte Version ein rc: `1.12.0-rc01`; Versionsschema sprang von 2.x zurück auf 1.x). Vico löst kartesische Charts (Achsen, Achsen-Renderer) — Probleme, die Flowtimer **nicht hat**. Ein Ring kann Vico ohnehin nicht. Verworfen. — Konfidenz MEDIUM für die exakte Vico-Version (GitHub-README via WebSearch), HIGH für die Verwurfs-Begründung.

## Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `androidx.room3:room3-runtime` | 3.0.1 | Session-Historie, Wochen-/Streak-Aggregate | v1.1 — jetzt |
| `androidx.room3:room3-compiler` (via `ksp(...)`) | 3.0.1 | Codegen für Entity/DAO/Database | v1.1 — jetzt |
| `androidx.lifecycle:lifecycle-runtime-compose` | 2.9.0 (bestehend) | `collectAsStateWithLifecycle` für Room-Flows & Onboarding-Gate | bereits vorhanden, keine Aktion |
| `androidx.datastore:datastore-preferences` | 1.2.1 (bestehend) | Onboarding-Flag | bereits vorhanden, keine Aktion |
| Material3 `NavigationBar`/`NavigationBarItem` | via BOM 2026.06.01 (bestehend) | Bottom-Navigation Timer ↔ Verlauf | bereits vorhanden, keine Aktion |
| `androidx.compose.ui:ui-text-google-fonts` | via BOM | **NICHT aufnehmen** — Raleway liegt bereits als `res/font`-Bundle vor | nur falls mal Google-Fonts-Streaming gewünscht (verstößt gegen Offline-Prinzip) |

## Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| KSP Gradle Plugin 2.3.11 | Room-Annotation-Processing | Voraussetzung AGP-9-Built-in-Kotlin-Fix: ≥ 2.3.10; immer neueste 2.3.x nehmen |
| Room Gradle Plugin 3.0.1 | Schema-Export nach `app/schemas` | `schemaDirectory` ist Pflicht, solange das Plugin angewendet ist; JSONs später ins VCS |
| Android Studio Image Asset Studio | optional: Raster-Icon → Adaptive Icon | nur falls Design-Lieferung als PNG erfolgt; für flaches Kit-Motiv nicht nötig |
| Room-Testing (`room3-testing`) | optional: `MigrationTestHelper` für künftige Schema-Migrationen | erst ab v1.2+ relevant (erste Version braucht keine Migration) |

## Installation

Kein npm — Gradle-Version-Catalog. Diff siehe „Setup exakt für dieses Projekt" (libs.versions.toml, Root-`build.gradle.kts`, `app/build.gradle.kts`). Keine `settings.gradle.kts`-Änderung nötig (Repository-Filter deckt `androidx.*` und gradlePluginPortal ab).

## Alternatives Considered

| Category | Recommended | Alternative | Why Not |
|----------|-------------|-------------|---------|
| DB | Room 3.0.1 (`androidx.room3`) | Room 2.8.4 (`androidx.room`) | 2.x ist offiziell Maintenance-only; für NEU eingeführte DB wäre man sofort auf der Auslauf-Linie. Nur relevant bei erzwungener Java-/KAPT-Kompatibilität — trifft hier nicht zu. |
| DB | Room | SQLDelight | Zweites Ökosystem für dieselbe Aufgabe; Room ist Jetpack-Standard, Flow-first, weniger Konzepte. Kein Mehrwert offline-lokal bei diesem Schema-Umfang. |
| DB | Room | DataStore (persistente Listen in Proto) | Historie = relationale Queries (Zeiträume, Aggregation, Delete) — DataStore ist Key-Value, keine Queries. |
| Navigation | State-Switching (`enum` + `rememberSaveable` + `NavigationBar`) | Navigation Compose 2.9.8 | Erst ab ~4–5 Destinations/Deep Links/Arguments lohnt der NavController-Overhead (Boilerplate, eigene Back-Stack-Semantik). Hier: 2 Tabs, State in Singletons/VMs. Wechsel später jederzeit möglich, da Screens bereits parameterlos sind. |
| Charts | Custom Compose Canvas | Vico 1.12.x | Need ist Ring + Mikro-Balken; Vico löst kartesische Charts mit Achsen — falsche Werkzeugklasse, plus Theming-Anpassung ans Kit teurer als 30 Zeilen Canvas. |
| Onboarding | DataStore-Boolean in `TimerPreferences` | Eigenes „FirstRun"-Flag in Room | Onboarding-Entscheidung muss VOR DB-Zugriff verfügbar sein; zirkulär. |
| DI | Manuelle Singletons (bestehend) | Hilt/Koin | Projektdoktrin (Key Decision „Kein DI-Framework im MVP", ✓ Good). 2 neue Singletons (DB + Repository) ändern nichts daran. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| `androidx.room:room-*` 2.x (neu) | Maintenance Mode; KAPT/Java-Legacy mitgeschleppt; für Neu-Integration auf Auslaufversion | `androidx.room3:room3-*` 3.0.1 |
| KAPT / `kotlin-kapt` | Von Room 3 entfernt; langsamer; KSP2 ist Standard seit KSP 2.3 | KSP 2.3.11 |
| Hilt / Koin / jedes DI-Framework | Projektdoktrin No-DI, manuelle Singletons funktionieren; DI-Framework wäre die einzige „Internet-ähnliche" Build-Komplexität ohne Nutzen bei diesem App-Umfang | `FlowtimerApp`-Singletons (`db`/`repository` per `by lazy`) |
| Chart-Libraries (Vico, MPAndroidChart, YCharts) | Overkill für Ring + 7 Balken; MPAndroidChart ist View-basiert (Compose-Interop-Ballast); fremde Theming-Kämpfe mit dem Kit-Design | Compose `Canvas` (Präzedenz: `CountdownRing.kt`) |
| `navigation-compose` (für v1.1) | 2 Tabs, keine Arguments/Deep Links; widerspricht Minimal-Dep-Prinzip; bestehendes State-Muster ist konsistent | `enum AppTab` + `rememberSaveable` + `NavigationBar` |
| Icon-Generator-Gradle-Plugins / Raster-Icons-Import | Neuer Build-Plugin-Dep für ein flaches geometrisches Motiv; PNG-Sets sind unnötig seit Adaptive Icons | Hand-geschriebener Vector-Drawable + `<monochrome>`-Layer |
| INTERNET-Permission / Crash-Reporting-SDKs / Analytics | Offline-by-Design, Datenschutz-Versprechen aus Security-Audit (6/6) | nichts (bewusst) |
| Paging 3 (`room3-paging`) | Historie einiger Dutzend–Hunderte Sessions; `Flow<List<T>>` reicht vollständig | reiner Flow |
| WorkManager / Backup-Rules-Defaults | Keine Deferrable-Jobs; `allowBackup=false` ist v1.1-Polish-Ziel | — |
| `ui-text-google-fonts` (Google Fonts Download API) | Braucht Laufzeit-Zugriff; Fonts liegen bereits gebundelt in `res/font` | bestehende `Raleway`-Bundle (bzw. Kit-Typografie als bundled TTF) |

## Stack Patterns by Variant

**Wenn Dashboard eigener dritter Tab wird (statt Teil des Timer-Screens):**
- `enum AppTab { Dashboard, Timer, History }` — gleiche State-Switch-Struktur, weiter kein Nav-Framework
- Da sich Dashboard & Verlauf dieselben Room-Flows teilen, beide Tabs aus demselben `HistoryViewModel`-artigen Provider speisen (Singleton-Repos machen das trivial)

**Wenn Workout-Summary „Session-Ende" persistieren soll:**
- Insert einmalig beim `ACTION_STOP`/Session-Ende-Hook im `TimerEngine` (nicht im Composable) — Engine ist die alleinige Session-Truth-Quelle; so landet die Session auch in der DB, wenn die UI nie wieder sichtbar wird

**Wenn Room-3-Plugin (schemaDirectory) im AGP-9.3-Build Probleme macht:**
- Fallback: Plugin weglassen + `ksp { arg("room3.schemaLocation", "$projectDir/schemas") }` — gleiches Ergebnis, seltener gebraucht seit KSP 2.3.10 den AGP-9-Fix hat

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| KSP 2.3.11 | Kotlin 2.4.0, AGP 9.3 Built-in Kotlin | AGP-9-Fix ab 2.3.10 (#2857); Version seit 2.3.0 unabhängig von Kotlin-Version |
| Room 3.0.1 | Kotlin ≥ 2.x aktuell, KSP-only, compileSdk ≥ 36 | Projekt: compileSdk 37 ✓, 100 % Kotlin ✓; kein `room3-ktx`-Artefakt — Flow ist im runtime enthalten |
| Room 3.0.1 | Compose BOM 2026.06.01 | Kein Bezug zueinander; Kopplung nur über `lifecycle-runtime-compose` 2.9.0 (`collectAsStateWithLifecycle`) |
| Room Gradle Plugin 3.0.1 | AGP ≥ 8.4 (2.x-Plugin-Vorgabe), AGP 9.3 | aktuelle Linie; Fallback KSP-Arg siehe Patterns |
| Navigation Compose 2.9.8 (falls später) | Compose BOM 2026.06.x | bewusst nicht aufgenommen; nur Referenzwert |
| DataStore 1.2.1 | unverändert | Onboarding-Flag nur neuer Key |

## Restrisiken / Validierungshinweise

- **Room 3.0.1 ist jung** (stable seit 2026-07-29). Kern-API identisch zu 2.x, aber Tutorials/StackOverflow decken `androidx.room3`-Eigenheiten (z. B. `@ColumnTypeConverter` statt `@TypeConverter`, keine blocking DAOs) noch dünn. Erster Build-Smoke-Test: Entity + DAO + `Flow`-Query + Insert in Phase 1 des Milestones, bevor Design-Arbeit darauf baut.
- compileSdk-Diskrepanz (37 real vs. 36 in PROJECT.md) im Planungs-Call erwähnen — kein Blocker für Room 3.

## Sources

- https://developer.android.com/jetpack/androidx/releases/room3 — Room 3.0.1 (2026-07-29), Artefakte, Gradle-Plugin, Breaking Changes (HIGH)
- https://developer.android.com/jetpack/androidx/releases/room — Room 2.8.4 latest 2.x, Maintenance-Hinweis (HIGH)
- https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html — „Room 3.0 – Modernizing the Room": 2.x Maintenance Mode bis 3.0 stable, KSP-only, coroutines-first (HIGH)
- https://github.com/google/ksp/releases — KSP 2.3.11 (2026-08-03), 2.3.10 mit AGP-9-Built-in-Kotlin-Fix #2857 (HIGH)
- https://kotlinlang.org/docs/ksp-quickstart.html — aktuelle Plugin-Deklaration `com.google.devtools.ksp` (HIGH)
- https://developer.android.com/jetpack/androidx/releases/navigation — Navigation 2.9.8 stable (2026-08-12), Nav3 experimental (MEDIUM, via WebSearch)
- https://github.com/patrykandpatrick/vico — Vico aktuelle Linie 1.12.x, rc-Stand (MEDIUM, via WebSearch)
- Lokale Verifikation: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `settings.gradle.kts`, `app/src/main/AndroidManifest.xml`, `TimerPreferences.kt`, `TimerScreen.kt`, `mipmap-anydpi-v26/ic_launcher.xml` (HIGH)

---
*Stack research for: Flowtimer v1.1 — Dashboard/Historie/Onboarding/Redesign*
*Researched: 2026-08-15*
