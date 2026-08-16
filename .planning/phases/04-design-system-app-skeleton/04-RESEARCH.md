# Phase 4: Design-System & App-Skeleton - Research

**Researched:** 2026-08-16
**Domain:** Android/Jetpack Compose — vollständiger Theme-Austausch Dark→Kit-Light (Satoshi-Typografie, M3-lightColorScheme-Bridge, System-Bars/Edge-to-Edge, Notification-Akzent), Bottom-Navigation-Skeleton ohne Nav-Framework, Room-Gradle-Fundament
**Confidence:** HIGH (alle kerntragenden Fakten lokal am Code/Font verifiziert oder gegen offizielle Android-Doku belegt; einzige MEDIUM-Punkte: Colorized-Plattform-Enforcement, Screen-3-Textverifikation bleibt manueller Schritt)

> **Geltungsbereich dieser Research:** TECHNISCHE INTEGRATION. Der UI Design Contract (`04-UI-SPEC.md`, approved) ist LOCKED — Spacing, Typografie, Farben, Copywriting und Komponenten-Verträge werden hier nicht neu eröffnet. Diese Research liefert dem Planner die Umsetzungsmechanik, Datei-Targets, Versionssicherheit und Pitfalls dazu. Zwei im UI-SPEC selbst als verifizierbar markierte Punkte (D-49 tnum, F-4 Radien) werden hier mit lokalen Messungen beantwortet.

<user_constraints>

## User Constraints (from CONTEXT.md)

### Locked Decisions

**Typografie**
- **D-46:** **Satoshi ersetzt Raleway** als einzige Schriftfamilie (User-Wahl). Quelle: lokale OTF-Dateien in `satoshi/` (Indian Type Foundry / Fontshare, kostenlos für kommerzielle Nutzung — Bundling erlaubt). OTF ist für Android `res/font/` direkt nutzbar, **keine Formatkonvertierung nötig** — nur Umbenennung auf Kleinbuchstaben + Unterstriche (`satoshi_bold.otf` usw.). Quellen-/Lizenz-Hinweis kommt ins neue BRAND-SYSTEM.
- **D-47:** Es werden **4 Schnitte gebundelt**: Regular 400, Medium 500, Bold 700, Black 900 (kein Italic, kein Light; ~190 KB). Satoshi hat kein SemiBold 600 — **Medium übernimmt die bisherige SemiBold-Rolle, Black die Hero-Rolle von ExtraBold 800**.
- **D-48:** Die **Typo-Skala wird aus den Kit-Screens neu abgeleitet** und in Satoshi definiert (große fette Zahlen, luftige Labels) — nicht die v1.0-Skala (Hero 80sp …) beibehalten. Teil des BRAND-SYSTEM-Neubaus (DESIGN-03).
- **D-49:** **Feste Ziffernbreite** für Countdown- und Statistik-Werte: prüfen, ob Satoshi tabellarische Ziffern (tnum) liefert; falls nicht, feste Breite anders umsetzen — keine wackelnde Anzeige beim Sekundentick.
- **D-50:** Die **Raleway-TTFs werden aus `res/font/` entfernt**, sobald Satoshi eingebaut ist (~450 KB weniger, kein totes Asset).

**Dark-Mode-Strategie**
- **D-51:** **Light-only für v1.1**: Die App ist immer im Kit-Light-Design, unabhängig von der Systemeinstellung. `android:forceDarkAllowed="false"` (bzw. äquivalenter Schutz) verhindert, dass Androids Force-Dark das Kit-Design verfälscht. Dark-Mode landet als v2-Idee im Backlog (siehe Deferred).

**Notification-Optik**
- **D-52:** Die **Overtime-Lime-Vollfläche bleibt** der eine laute Alarm-Moment: `setColorized(true)` mit Lime-Hintergrund in der Overtime-Phase, `setColor` = Kit-Lime `#DFFE24` konsistent zur App.
- **D-53:** **System-Rendering akzeptieren**: Der Notification-Hintergrund folgt dem Gerät-Theme (Standard-Android-Verhalten) — kein Custom-RemoteViews-Layout. **Kein Channel-ID-Wechsel nötig**, denn Farben hängen am Notification-Builder, nicht am Channel (`timer_channel` mit seinen Einstellungen bleibt unverändert). Phase-Kriterium 2 („Notification-Farben passen zum hellen Theme") bedeutet konkret: Lime-Akzent konsistent zur App, Overtime-Vollfläche erhalten, Hintergrund folgt System.

**Bestands-Screens & Verlauf-Platzhalter**
- **D-54:** **Timer-Screen Interim = Voll-Restyle bei erhaltenem Layout**: Alle Flächen, Ziffern und Buttons laufen auf Kit-Tokens — hellblauer Timer-Hintergrund (`#B7D0F9`), Satoshi, Lime-CTAs mit schwarzem Text, Near-Black-Kontrastkarten, neue Radien. Das v1.0-Layout (Kreis, Presets, Steuerungen) bleibt; Phase 6 baut dann nur noch das Layout um.
- **D-55:** **Settings-Screen bekommt in Phase 4 direkt seinen finalen Kit-Look** (helle Card-/Listen-Optik, Satoshi, Lime-Akzente) — keine spätere Phase der Roadmap baut Settings um; kein Doppelarbeit-/Inkonsistenz-Risiko.
- **D-56:** **Verlauf-Platzhalter = Kit-Empty-State**: Der zweite Tab zeigt sofort das finale Empty-State-Design (Icon + „Noch keine Sessions") in der Kit-Design-Sprache — Phase 7 baut die echte Liste darauf auf, kein Wegwerf-Interim.

**Fortschrittskreis**
- **D-57:** Der **Fortschrittskreis ist das Statement-Piece des Timer-Screens**: ein dicker Kreis rund um den Countdown, der den aktuellen Countdown-Stand anzeigt — **Design wie `design/figma/design_screen_2.png`** (User-Referenz: dicker Lime-Ring `#DFFE24`). Wirkt schon im Phase-4-Interim (Stroke-/Token-Anpassung des bestehenden `CountdownRing`) und final im Phase-6-Layout.
- **D-58:** Hinter dem Lime-Fortschrittsbogen läuft ein **dezenter heller Track-Kreis** (Blau-Grau-Tonalität der Kit-Flächen) — der Ring ist auch bei wenig Fortschritt als voller Kreis sichtbar, wie im Kit-Screenshot.

### Claude's Discretion
- Konkreter Satoshi-Einbau (Font-Family-XML vs. direkte `Font()`-Refs, exaktes Umbenennungsschema, Weight-Mapping im Code).
- Exakte Ring-Geometrie (Strichstärke relativ zum Kreis, Kappen-Stil) — Maß aus `design_screen_2.png` ableiten; aktueller `CountdownRing` nutzt 12 dp Stroke mit `StrokeCap.Round`.
- Bottom-Nav-Umsetzung im Detail: state-basiert ohne Navigation-Library, `enum AppTab { Timer, History }`, M3 `NavigationBar` (aus Research); Icon-/Label-Details; wo der Gear-Zugang zu Settings sitzt (bleibt auf dem Timer-Screen, über den Tabs).
- Room/KSP-Versions-Pinning (Research: Room 3.0.1 stable + KSP 2.3.11 + Room-Gradle-Plugin; dokumentierter Fallback 2.8.4) und die konkrete Form des Smoke-Tests (z. B. Debug-DB-Inspektion oder trivialer DAO-Roundtrip).
- System-Bars-/Edge-to-Edge-Umsetzung im hellen Theme (Statusbar-Farben, dunkle Icons).
- Ob neben den bestehenden CompositionLocals ein M3 `lightColorScheme` abgeleitet wird (empfohlen, siehe Integration Points — M3-Komponenten wie NavigationBar brauchen es).

### Deferred Ideas (OUT OF SCOPE)
- **Dark-Mode / System-Follow mit abgeleiteter dunkler Palette** — v2-Backlog (D-51); Kit liefert keine Dark-Referenz, Ableitung wäre frei erfunden.
- **Notification-Small-Icon-Redesign** — gehört zu POL-03 (Phase 9, App-Icon/Monochrome-Layer); aktuell nutzt die Notification `ic_launcher_foreground`.

</user_constraints>

<phase_requirements>

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| DESIGN-01 | Nutzer sieht alle Screens im neuen Kit-Design (Light-Theme, Lime-Akzent #DFFE24, Blau-Weiß-Flächen, Near-Black-Kontrastkarten) — kompletter Theme-Austausch inkl. System-Bars und Notification-Farben | Token-Usage-Inventar (28 `FlowtimerColors.`-Stellen in 10 Dateien, 1 hardcodedes Hex in `CountdownRing.kt`), Theme-Bridge-Muster (`MaterialTheme` + CompositionLocals), System-Bars-/Edge-to-Edge-Mechanik (Abschnitt 5), Notification-Konstanten-Diff (Abschnitt 7), String-/Icon-Neu-Anlagen (Abschnitt 6) |
| DESIGN-03 | `design/BRAND-SYSTEM.md` ist die verbindliche Token-Quelle für alle v1.1-Screens — inkl. verifizierter Kit-Typografie und Screen-3-Texte (offene Punkte aus `design/figma/KIT-ANALYSE.md`) | D-49 lokal GELÖST: Satoshi liefert tnum-Tabularziffern (fontTools-Messung, Abschnitt 4); BRAND-SYSTEM-Neubau-Struktur steht im UI-SPEC § Deliverable; F-3 (Screen-3-Texte) bleibt manueller Verifikationsschritt mit Halluzinations-Warnung (Abschnitt Open Questions) |

</phase_requirements>

## Summary

Phase 4 ist ein **Integrations- und Austausch-Projekt in eine produktive Compose-App**, kein Neubau. Die lokale Code-Analyse zeigt: Die Restyle-Oberfläche ist klein und vollständig inventorisierbar — das Theme-System besteht aus genau drei Dateien (`FlowtimerColors.kt`, `FlowtimerTypography.kt`, `FlowtimerTheme.kt`), 28 `FlowtimerColors.`-Verwendungen in 10 Dateien, fünf Dateien mit direkten `Raleway`-Imports und genau EINER hardcodeden Farbe außerhalb des Token-Objekts (`CountdownRing.kt:24`, Track `0x1AFFFFFF`). Es existiert **kein MaterialTheme/colorScheme heute** — `FlowtimerTheme` providet nur `LocalFlowtimerColors`; Typography/Radius/Spacing sind plain objects (keine CompositionLocals, auch wenn CONTEXT.md das so zusammenfasst — technisch relevant, weil ein Wertetausch in den Objekten ausreicht und der Compiler jede verbleibende `Raleway`-Referenz beim Font-Tausch anmeckert).

Die Abhängigkeitsfrage ist entkräftet: **Material3 1.4.0** ist via Compose BOM 2026.06.01 bereits im Build (lokal im Gradle-Cache verifiziert) — `Scaffold`, `NavigationBar`, `NavigationBarItem` und `lightColorScheme` brauchen **keine einzige neue UI-Abhängigkeit**. Neu ist ausschließlich die Room-Familie (Room 3.0.1 + KSP 2.3.11 + Room-Gradle-Plugin), deren exaktes Gradle-Setup in `.planning/research/STACK.md` bis auf TOML-Ebene vorgezeichnet ist — diese Research referenziert es statt es zu duplizieren und klärt nur die Smoke-Test-Form.

Der wertvollste Einzelbefund: **D-49 ist durch lokale fontTools-Analyse der OTFs GELÖST — Satoshi liefert ein echtes `tnum`-Feature** (one-to-one-Substitutionen `zero→zero.tf` … `nine→nine.tf`, uniforme 0,66 em-Breite in allen 4 gebundelten Schnitten). Der UI-SPEC sagt explizit: „falls [tnum] greift, darf es die Slot-Lösung ersetzen". Damit entfällt die aufwendige 0,62-em-Slot-Implementierung zugunsten von `TextStyle(fontFeatureSettings = "tnum")` — mit einem einzigen visuellen Emulator-Check als Absicherung. Zweitkorrektur: `android:forceDarkAllowed` ist **kein** dokumentiertes `<application>`-Manifest-Attribut, sondern ein Theme-Item (dokumentierter Ort: `values-v29/themes.xml`) — D-51s Ziel bleibt unverändert, nur der Ablageort korrigiert sich. Zudem folgt `SystemBarStyle.auto` (der `enableEdgeToEdge()`-Default) dem **System**-Dark-Mode — für Light-only zwingend `SystemBarStyle.light` verwenden, sonst kippen die Statusbar-Icons auf geräten mit System-Dark-Mode ins Unsichtbare.

**Primary recommendation:** Werte-Tausch in den bestehenden Theme-Objekten (Namen bleiben) + `FlowtimerTheme` wrappt künftig `MaterialTheme(colorScheme = KitLightColors)` vor dem CompositionLocalProvider; tnum statt Ziffern-Slots; `enableEdgeToEdge` mit `SystemBarStyle.light` + `values-v29/themes.xml`-Force-Dark-Item; Bottom-Nav als state-basierter Scaffold ohne Nav-Framework; Notification-Diff ist eine einzige Konstante; Room-Setup exakt nach STACK.md mit Debug-Roundtrip-Smoke-Test.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Kit-Tokens (Farben, Typo, Spacing, Radien) | Compose-Theme-Layer (`ui/theme/`) | Ressourcen (`values/colors.xml`) für XML-seitige Flächen | Tokens sind Kompositions-Gut; nur was XML vor Compose zeichnet (Window-Background) braucht eine Ressourcen-Kopie |
| M3 colorScheme (für NavigationBar & M3-Defaults) | `FlowtimerTheme` (Ableitung aus denselben Token-Werten) | — | Eine Quelle: KitLightColors wird aus denselben Konstanten gebaut wie FlowtimerColors — keine zweite Token-Wahrheit |
| System-Bars / Edge-to-Edge / Force-Dark | Activity-Layer (`MainActivity` + `themes.xml`/`values-v29`) | — | Fenster-Styling passiert vor/außerhalb der Komposition; Compose zeichnet nur den Content hinter die Bars |
| Bottom-Navigation & Tab-State | UI-Layer (`ui/`-Composables, `rememberSaveable`) | Timer-State bleibt in `TimerEngine`-Singleton/ViewModel | Tab ist reiner UI-Zustand; Timer läuft unabhängig vom Tab weiter (Singleton-Architektur) |
| Notification-Optik | `service/TimerNotificationBuilder` (Konstante) | — | Farben hängen am Builder, nicht am Channel (D-53); Blacklist-nah, minimaler Diff |
| Satoshi-Font-Bundling | `res/font/` + `FlowtimerTypography.kt` | BRAND-SYSTEM.md (Doku) | Font ist Build-Ressource; Code referenziert `R.font.satoshi_*` |
| Room-Gradle-Fundament | Build-Layer (`libs.versions.toml`, `build.gradle.kts`) | Debug-Smoke-Test | Build-Stack-Setup aus STACK.md; kein Laufzeit-Feature dieser Phase |
| BRAND-SYSTEM-Neubau (DESIGN-03) | `design/BRAND-SYSTEM.md` (Dokument) | KIT-ANALYSE.md (Offenpunkte schließen) | Verbindliche Token-Quelle für alle Folge-Phasen |
| Zero-Tap-Schutz | Prozess: Blacklist `TimerEngine`/`TimerService`/`MotionDetector` + manueller UAT | — | Kern-Loop ist unsichtbar in der Engine gekapselt; Regression nur prozessual abrufbar (keine automatisierten Tests vorhanden) |

## Project Constraints (from CLAUDE.md)

CLAUDE.md (Root) enthält GSD-verwaltete Sektionen; für Phase 4 maßgebliche Direktiven:

- **Tech stack:** Kotlin + Jetpack Compose (locked); Sensoren/FGS/Notification nativ.
- **Plattform:** Nur Android, minSdk ~26+ (real: 26), kein Cross-Platform.
- **Performance:** Sensordaten stromsparend verarbeiten (Batching/Significant-Motion statt Polling) — von Phase 4 unberührt, aber jeder Umbau darf das FGS-Verhalten nicht gefährden (Blacklist).
- **GSD Workflow Enforcement:** Dateiänderungen nur im GSD-Workflow (diese Research ist Teil von `/gsd-plan-phase 4`).
- Keine eigenen Conventions/Skills-Sektionen definiert („Conventions not yet established" / „No project skills found" in CLAUDE.md). Die Skills unter `.agents/skills/` sind persönliche Sammlung ohne Flowtimer-/Android-Projektregeln — keine für den Planner bindenden Muster daraus.

**Zusätzlich aus Orchestrator-Constraints (für Planner verbindlich):**
- **Keine INTERNET-Permission — niemals.** (Verifiziert: Manifest hat sie heute nicht; Room/KSP/Material3 fügen keine hinzu. Permission-Diff am Phasenende: **null** neue Permissions.)
- **Read-only-Blacklist:** `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt`, `TimerService.kt`, `MotionDetector.kt` (Zero-Tap-Kern). `TimerNotificationBuilder.kt` darf NUR die Lime-Konstante ändern.
- Keine `git commit`s durch Executor-Agents (Orchestrator committet).

## Standard Stack

### Core

| Library / Tool | Version | Purpose | Why Standard |
|---|---|---|---|
| `androidx.compose.material3:material3` | **1.4.0** (via BOM 2026.06.01, im Gradle-Cache verifiziert) | `Scaffold`, `NavigationBar`/`NavigationBarItem`, `lightColorScheme`, `Button`/`OutlinedButton`, `Surface` | Bereits im Build (`app/build.gradle.kts:34`) — **Null neue UI-Deps**; NavigationBar-Defaults (containerColor←`surfaceContainer`, Indicator←`secondaryContainer`) matchen exakt das KitLightColors-Mapping des UI-SPEC |
| `androidx.activity` (`activity-compose`) | 1.10.0 (bestehend) | `enableEdgeToEdge(statusBarStyle, navigationBarStyle)` + `BackHandler` | Offizieller Edge-to-Edge-Einstieg; SystemBarStyle.light erzwingt dunkle Icons unabhängig vom System-Dark-Mode |
| `androidx.core` (`core-ktx`) | 1.19.0 (bestehend) | `WindowCompat`/`WindowInsetsControllerCompat` (Alternative/Fallback zu enableEdgeToEdge) | Falls Feinsteuerung nötig |
| `androidx.room3:room3-runtime` + `room3-compiler` | **3.0.1** (aus `.planning/research/STACK.md`, gegen Release-Pages verifiziert) | Room-Gradle-Fundament + Smoke-Test dieser Phase | Stable-Linie; 2.x Maintenance-only; Setup-Diff bis TOML-Ebene in STACK.md vorgefertigt |
| `com.google.devtools.ksp` (Plugin) | **2.3.11** (STACK.md) | Annotation Processing für Room-Compiler | AGP-9-Built-in-Kotlin-Fix ab 2.3.10 (#2857) — exakt diese Konstellation (AGP 9.3.0 + Kotlin 2.4.0) |
| `androidx.room3` (Room-Gradle-Plugin) | **3.0.1** (STACK.md) | `schemaDirectory`-Export nach `app/schemas` | Offiziell empfohlen; Fallback KSP-Arg `room3.schemaLocation` dokumentiert |
| Satoshi OTF (gebundelt) | lokal aus `satoshi/`, 4 Schnitte = **204 KB** (gemessen) | Einzige App-Schrift | D-46/D-47; res/font-Bundling, kein Runtime-Dep, kein `ui-text-google-fonts` (Offline-Prinzip) |

### Supporting

| Library | Version | Purpose | When to Use |
|---|---|---|---|
| fontTools (Python, lokal) | 4.63.0 | OTF-Feature-Verifikation (tnum) — **bereits erledigt**, kein Build-Dep | Nur falls Font-Details erneut geprüft werden müssen |
| Android Emulator (lokal SDK) | platforms android-33…37, mind. 1 AVD vorhanden | Visueller Kit-Check, tnum-Rendering-Check, Zero-Tap-UAT (Accelerometer-Fallback) | Verifikationsschritte der Phase |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|---|---|---|
| tnum via `fontFeatureSettings` | Per-Digit-Slots (0,62 em/0,35 em) | Slots sind handgebaut (Custom Layout/Box-Row), tnum ist Font-Nativ und lokal verifiziert — Slots nur noch Fallback, falls der Emulator-Check tnum wider Erwarten nicht rendert |
| `enableEdgeToEdge()` (Activity-API) | `WindowCompat.setDecorFitsSystemWindows(false)` + `WindowInsetsControllerCompat` | Äquivalent machbar; enableEdgeToEdge ist der offizielle, kürzere Weg —Insets-Handling identisch |
| Theme-Item in `values-v29/themes.xml` | `values/themes.xml` (Basis) mit forceDarkAllowed-Item | Basis-Ordner funktioniert (Attribut wird < API 29 ignoriert), wirft aber Lint-Warnung; values-v29 ist der dokumentierte, saubere Ort |
| `OutlinedButton` ohne Border (GhostButton→weiße Pill) | `Button` mit `containerColor = PureWhite` | Beide legitim; OutlinedButton-behalten = minimaler Diff, Button = semantisch sauberer für gefüllte Flächen — Planner-Entscheidung im Task |

**Installation (Gradle, nur Room-Familie — exakt aus STACK.md übernehmen):**

```toml
# gradle/libs.versions.toml ZUWACHS
[versions]
ksp = "2.3.11"
room = "3.0.1"

[libraries]
androidx-room3-runtime = { group = "androidx.room3", name = "room3-runtime", version.ref = "room" }
androidx-room3-compiler = { group = "androidx.room3", name = "room3-compiler", version.ref = "room" }

[plugins]
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
room3 = { id = "androidx.room3", version.ref = "room" }
```

```kotlin
// Root build.gradle.kts: alias(libs.plugins.ksp) apply false / alias(libs.plugins.room3) apply false
// app/build.gradle.kts: beide Plugins anwenden + room3 { schemaDirectory("$projectDir/schemas") }
// dependencies: implementation(libs.androidx.room3.runtime); ksp(libs.androidx.room3.compiler)
```

Keine `settings.gradle.kts`-Änderung nötig (`includeGroupByRegex("androidx.*")` deckt `androidx.room3` ab; KSP via gradlePluginPortal/Maven-Central) — Begründung in STACK.md.

## Package Legitimacy Audit

> Diese Phase installiert **keine neuen Pakete außerhalb der bereits in STACK.md (Milestone-Research, 2026-08-15) verifizierten Room-Familie** — dort gegen offizielle AndroidX-Release-Pages und KSP-GitHub-Releases geprüft (HIGH). Keine npm/PyPI/crates-Pakete. Kein slopcheck-Lauf erforderlich, da kein einziger neuer Paketname aus Training/WebSearch in diese Phase einzieht; alle UI-Arbeit läuft auf bestehenden Artefakten des lokalen Caches.

| Package | Registry | Age | Source Repo | slopcheck | Disposition |
|---|---|---|---|---|---|
| androidx.room3:room3-runtime 3.0.1 | google/mavenCentral | stable seit 2026-07-29 | androidx (google) | — (STACK.md verifiziert) | Approved (übernommen) |
| androidx.room3:room3-compiler 3.0.1 | google/mavenCentral | dito | androidx | dito | Approved (übernommen) |
| com.google.devtools.ksp 2.3.11 | gradlePluginPortal | 2026-08-03 | github.com/google/ksp | dito | Approved (übernommen) |
| androidx.room3 Plugin 3.0.1 | google | dito | androidx | dito | Approved (übernommen) |

**Packages removed due to slopcheck [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
Cold Start:  Manifest/Theme (windowBackground #B7D0F9, windowLightStatusBar=true, v29: forceDarkAllowed=false)
     │                    └── API 26–34: statusBarColor/navigationBarColor als Start-Fallback; API 35+: ignoriert (e2e erzwungen)
     ▼
MainActivity.onCreate: enableEdgeToEdge(SystemBarStyle.light ×2)  → dunkle Systembar-Icons, egal was das System hält
     ▼
setContent { FlowtimerTheme {                                  ← HIER entsteht die Token-Brücke:
     │   MaterialTheme(colorScheme = KitLightColors)            M3-Komponenten (NavigationBar) lesen colorScheme
     │   └── CompositionLocalProvider(LocalFlowtimerColors provides KitColors)   eigene Composables lesen Local*
     ▼
Scaffold(bottomBar = NavigationBar{ 2× NavigationBarItem })     ← Icons ic_tab_timer/ic_tab_history, Labels tab_timer/tab_history
     ▼ (contentWindowInsets + innerPadding an Content durchreichen)
when (tab) {                                                    ← enum AppTab + rememberSaveable + BackHandler(History→Timer)
   Timer   → TimerContent (v1.0-Layout, Kit-Tokens)  ── Gear-Icon ──→ SettingsScreen (finale Kit-Card-Optik, D-55)
   History → HistoryPlaceholder (Kit-Empty-State, D-56)
}
     │
     ├── CountdownRing: Track BlueGrey #A4B4CE (360°) + Progress AccentLime #DFFE24, Stroke 20dp, StrokeCap.Round (D-57/D-58)
     ├── Countdown-Ziffern: hero (72sp/Black/LimeSoft) + fontFeatureSettings="tnum" → stabile Breite (D-49 gelöst)
     └── TimerEngine (Singleton, BLACKLIST) ── StateFlow ──→ UI; Notification: setColor(#DFFE24), Overtime colorized (D-52/D-53)
```

### Recommended Project Structure (nur Änderungen an bestehendem Baum)

```
app/src/main/
├── java/com/flowtimer/app/
│   ├── MainActivity.kt                     # MOD: enableEdgeToEdge + Surface-Farbe
│   ├── ui/theme/FlowtimerColors.kt         # REWRITE: 15 Kit-Tokens + Rollen (Namen nach UI-SPEC)
│   ├── ui/theme/FlowtimerTypography.kt     # REWRITE: Satoshi + neue Skala; `val Raleway` → `val Satoshi`
│   ├── ui/theme/FlowtimerTheme.kt          # MOD: MaterialTheme(colorScheme=KitLightColors)-Wrap; Spacing-Trim; Radius floating
│   ├── ui/timer/TimerScreen.kt             # MOD: Token-Farben, String-Ressourcen statt Literale, Set-Counter-Pill, Scaffold-Einbindung
│   ├── ui/components/CountdownRing.kt      # MOD: Defaults (20dp, BlueGrey-Track, Lime-Progress)
│   ├── ui/components/PrimaryButton.kt      # MOD: Kit-Lime #DFFE24, Satoshi
│   ├── ui/components/GhostButton.kt        # MOD: weiße Pill ohne Border
│   ├── ui/components/PresetSelector.kt     # MOD: Pill-Restyle
│   ├── ui/components/SensitivitySelector.kt# MOD: Pill-Restyle
│   ├── ui/components/SettingsScreen.kt     # MOD: finale Card-Optik (D-55)
│   ├── ui/components/HistoryPlaceholder.kt # NEU: Kit-Empty-State (D-56)
│   └── (AppTab — either ui/AppTab.kt oder in MainActivity-Datei; Planner-Entscheidung)
├── res/font/                               # Satoshi-Regular/Medium/Bold/Black.otf → satoshi_*.otf (NEU); raleway_* löschen (D-50)
│                                            # optional satoshi_family.xml (XML-Parität zu raleway_family.xml)
├── res/drawable/ic_tab_timer.xml           # NEU: Outline-Uhr (Material-Symbols „schedule"-Klasse), 2dp Stroke
├── res/drawable/ic_tab_history.xml         # NEU: Outline-Verlauf, 2dp Stroke
├── res/values/strings.xml                  # MOD: + tab_timer, tab_history, action_reset („Zurücksetzen"), Empty-State-Strings
├── res/values/themes.xml                   # MOD: helle Werte (windowBackground #B7D0F9, windowLightStatusBar true)
├── res/values-v29/themes.xml               # NEU: <item name="android:forceDarkAllowed">false</item> (D-51)
└── res/values/colors.xml                   # MOD: Kit-Light-Resource-Farben (kit_light_blue etc.; primary_black-Vzüg. entfallen)
```

### Pattern 1: Token-Bridge — MaterialTheme unter den CompositionLocals

**Was:** `FlowtimerTheme` wrappt künftig `MaterialTheme(colorScheme = KitLightColors)` UND providet weiterhin `LocalFlowtimerColors`. Eigene Composables bleiben bei `FlowtimerColors.*`/`FlowtimerTypography.*`; M3-Komponenten bekommen korrekte Kit-Farben automatisch.

**Wann immer:** die einzige M3-Quelle für diese Phase (NavigationBar braucht colorScheme) — im UI-SPEC als verpflichtend festgeschrieben (Constraint 7 dort).

**Beispiel:**

```kotlin
// Source: 04-UI-SPEC.md § M3 lightColorScheme-Mapping (LOCKED) + bestehende FlowtimerTheme.kt
@Composable
fun FlowtimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KitLightColors) {
        CompositionLocalProvider(LocalFlowtimerColors provides FlowtimerColors) {
            content()
        }
    }
}
```

Wichtig (lokal verifiziert): **Typography/Spacing/Radius sind KEINE CompositionLocals** — `FlowtimerTypography`, `FlowtimerRadius`, `FlowtimerSpacing` sind plain objects, die Komponenten importieren sie direkt. Wertetausch = Objekt-Inhalt tauschen, Signaturen/Import-Pfade bleiben. Nur `LocalFlowtimerColors` ist ein staticCompositionLocalOf. Das UI-SPEC-Mapping (bestehende Namen bleiben: hero/h1/h2/body/bodyLarge/caption/smallLabel; h3/h4 entfallen → Verwendungen auf Headline/h2 mappen) ist dadurch direkt umsetzbar.

### Pattern 2: Satoshi-Bundling mit Font()-Refs (ohne XML-Family als Pflicht)

**Was:** 4 OTFs nach `res/font/` kopieren mit lowercase_underscore-Namen; `FontFamily(Font(R.font.satoshi_regular, FontWeight.Normal), …)`. OTF ist in `res/font/` ab API 26 nativ unterstützt — minSdk 26 passt exakt, keine Konvertierung.

```kotlin
// Source: developer.android.com/develop/ui/views/text-and-emoji/fonts-in-xml (Compose-Pattern) + lokale Dateiliste satoshi/
val Satoshi = FontFamily(
    Font(R.font.satoshi_regular, FontWeight.Normal),   // Satoshi-Regular.otf (49,5 KB)
    Font(R.font.satoshi_medium,  FontWeight.Medium),   // Satoshi-Medium.otf  (50,3 KB)  — übernimmt SemiBold-Rolle (D-47)
    Font(R.font.satoshi_bold,    FontWeight.Bold),     // Satoshi-Bold.otf    (49,6 KB)
    Font(R.font.satoshi_black,   FontWeight.Black),    // Satoshi-Black.otf   (46,9 KB)  — Hero-Rolle (D-47)
)
```

**Weight-Mapping-Falle:** Da kein 600er gebundelt ist, liefert Compose bei explizitem `FontWeight.SemiBold`-Request einen Best-Match-Fallback (nicht deterministisch dokumentiert, ob 500 oder 700 gewinnt). Der UI-SPEC sagt: SemiBold-Rolle → Medium 500. **Konsequenz für den Planner:** alle heutigen `FontWeight.SemiBold`-Nutzungen in Komponenten (`SettingsScreen.kt`, `PresetSelector.kt` — SmallLabel/SettingsActionButton) explizit auf Medium/Label-Style umstellen, nicht dem Font-Resolver überlassen. Zusätzliches `satoshi_family.xml` (android:-Namespace, Vorbild `raleway_family.xml`) ist optional — die App ist Compose-only, XML-Fonts werden nirgends genutzt; Family-XML schadet nicht und hält Ressourcen-Parität (Claude's Discretion).

### Pattern 3: Tabularziffern via fontFeatureSettings (ersetzt Ziffern-Slots)

**Was:** `TextStyle(..., fontFeatureSettings = "tnum")` auf dem Countdown-/Statistik-Style. **Lokal mit fontTools 4.63.0 an allen 4 gebundelten Schnitten verifiziert:** GSUB enthält `tnum` mit 10 one-to-one-Substitutionen (`zero→zero.tf` … `nine→nine.tf`), ALLE mit uniformer **0,66 em**-Breite (Default-Ziffern sind proportional, 0,334–0,718 em — der Grund, warum ohne tnum die Anzeige wackelt). Doppelpunkt: 0,282 em (Regular) bzw. 0,328 em (Black), pro Schnitt konstant → Gesamtlayout stabil pro Formatlänge.

```kotlin
// Source: developer.android.com/reference/kotlin/androidx/compose/ui/text/TextStyle (fontFeatureSettings, CSS-Format)
val hero = TextStyle(
    fontFamily = Satoshi,
    fontWeight = FontWeight.Black,
    fontSize = 72.sp,
    lineHeight = 72.sp,
    letterSpacing = (-0.72).sp,          // −1 % Tracking (UI-SPEC)
    fontFeatureSettings = "tnum",        // D-49: lokal verifizierte Tabularziffern
)
```

Der UI-SPEC hat diesen Fall vorgesehen: „falls [tnum] greift, darf es die Slot-Lösung ersetzen; falls nein, Slots (verpflichtend)". **tnum greift** — die 0,62-em/0,35-em-Slot-Implementierung entfällt. Ein visueller Emulator-Check („2:05" vs. „1:11" — keine horizontalen Sprünge beim Sekundentick) bleibt als Absicherung im Plan. Minuten-Rollover (9:59→10:00) ändert die Stellenzahl — unvermeidlich und bei jedem Timer üblich.

### Pattern 4: Light-only Edge-to-Edge

```kotlin
// Source: developer.android.com/develop/ui/views/layout/edge-to-edge + /develop/ui/compose/system/setup-e2e
override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(   // androidx.activity, in activity-compose 1.10.0 enthalten
        statusBarStyle = SystemBarStyle.light(
            android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
        ),
        navigationBarStyle = SystemBarStyle.light(
            android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
        ),
    )
    super.onCreate(savedInstanceState)
    // ...
}
```

**Kernpunkt:** `enableEdgeToEdge()` defaultet auf `SystemBarStyle.auto(...)`, und **auto wählt nach SYSTEM-Dark-Mode** (nicht nach App-Theme!). Mit System-Dark-Mode-an würden die Statusbar-Icons weiß vor hellblauem Grund verschwinden — genau der Zustand, den D-51 verhindern will. `SystemBarStyle.light` erzwingt dunkle Icons (API 23+) unabhängig von der Systemeinstellung. Scrim-Parameter sind bei minSdk 26 + transparenter Ziel-Optik praktisch wirkungslos (nur relevant für die System-Navigation-Bar-Vor-29-Kontrast-Scrims — light-Style wendet hier den darkScrim-Parameter an; TRANSPARENT ist im Kit hell/flat gewollt).

Zusätzlich (Fallback/Froststart): `values/themes.xml` → `windowLightStatusBar=true`, `windowBackground=@color/kit_light_blue`; **API-35+-Hinweis:** bei targetSdk 36 ist Edge-to-Edge ohnehin erzwungen, `statusBarColor`/`navigationBarColor` sind deprecated+ignoriert — die XML-Werte wirken nur noch auf API 26–34 beim Start vor dem ersten Compose-Frame.

### Pattern 5: Bottom-Nav ohne Navigation-Library

```kotlin
// Source: STACK.md-Empfehlung (Milestone-Research) + UI-SPEC Komponenten-Vertrag Bottom-Navigation-Skeleton
enum class AppTab { Timer, History }

var tab by rememberSaveable { mutableStateOf(AppTab.Timer) }   // Enum ist Serializable → Bundle-fähig
BackHandler(enabled = tab == AppTab.History) { tab = AppTab.Timer }  // FLAG F-5: Verlauf→Timer statt App-Exit

Scaffold(
    bottomBar = {
        NavigationBar {   // Farben kommen automatisch: container=surfaceContainer(PureWhite), Indicator=secondaryContainer(Lime)
            NavigationBarItem(
                selected = tab == AppTab.Timer,
                onClick = { tab = AppTab.Timer },
                icon = { Icon(painterResource(R.drawable.ic_tab_timer), contentDescription = null) },
                label = { Text(stringResource(R.string.tab_timer), style = FlowtimerTypography.smallLabel) },
            )
            // … History analog
        }
    },
) { innerPadding ->
    Box(Modifier.padding(innerPadding)) {   // PFLICHT — sonst liegt Content hinter der NavigationBar
        when (tab) {
            AppTab.Timer -> TimerScreen()
            AppTab.History -> HistoryPlaceholder()
        }
    }
}
```

**Warum das hier sicher ist:** Timer-State lebt in `TimerEngine`-Singleton + `TimerViewModel` (verifiziert: `FlowtimerApp.kt` hält Singletons; `TimerScreen` liest `viewModel.uiState`) — ein Tab-Wechsel verliert nichts. `alwaysShowLabel` ist bei `NavigationBarItem` Default true (Labels damit permanent sichtbar, wie UI-SPEC verlangt). NavigationBar-Defaults sind lokal bestätigt: containerColor ← `colorScheme.surfaceContainer`, Indicator ← `secondaryContainer`, selektiert Icon/Text ← `onSecondaryContainer`/`onSurface` — das KitLightColors-Mapping aus dem UI-SPEC greift ohne ein einziges Per-Item-Color-Override. Layout-Anmerkung: `TimerContent` ist heute `Arrangement.Center` in Full-Size — durch die ~80 dp NavigationBar verschiebt sich das optische Zentrum leicht nach oben; das ist durch Kriterium 5 gedeckt (Bottom-Nav ist Success-Criterion), kein Layout-Umbau im Sinne von D-54.

### Pattern 6: Notification-Diff (minimal-invasiv)

```kotlin
// TimerNotificationBuilder.kt — EINZIGE Änderung (D-52/D-53):
private const val LIME = 0xFFDFFE24.toInt()   // war: 0xFFDFFF2F (v1.0-Lime)
```

Alles andere bleibt: `setColor(LIME)` builder-level, `setColorized(true)` nur im `Overtime`-Zweig, `CATEGORY_ALARM`, Channel `timer_channel` inkl. Settings unangetastet. Der Notification-Hintergrund folgt weiter dem Gerät-Theme (System-Rendering).

### Anti-Patterns to Avoid

- **Parallel-Theme (alt/neu nebeneinander):** Milestone-Research (ARCHITECTURE.md Anti-Pattern) und SUMMARY.md schließen das explizit aus — ein einmaliger Voll-Austausch, kein `KitTheme` neben `FlowtimerTheme`.
- **M3-XML-Theme einführen (`Theme.Material3.*` als Parent):** Die Material3-**Compose**-Bibliothek liefert KEINE XML-Styles; ein `Theme.Material3`-Parent würde `com.google.android.material:material` als neue Dependency erfordern — unnötig und gegen die Minimal-Dep-Doktrin. Parent `android:Theme.Material.NoActionBar` bleibt (nur Item-Werte tauschen).
- **`forceDarkAllowed` ins Manifest schreiben:** kein dokumentiertes `<application>`-Attribut (Reference-Seite geprüft) — korrekter Ort ist das Theme (values-v29). 
- **Statusbar-Icons dem `SystemBarStyle.auto`-Default überlassen:** folgt dem System-Dark-Mode → weiß-auf-hellblau. 
- **`statusBarColor`-Setzen als "Lösung":** bei targetSdk 35+ ignoriert (deprecated) — nur via enableEdgeToEdge/InsetsController.
- **Per-Use-Color-Overrides an NavigationBarItem:** unnötig — colorScheme-Mapping regelt das zentral.
- **Ziffern-Slots handbauen, obwohl tnum existiert:** lokale Messung beweist tnum; Slots nur als dokumentierter Fallback.
- **Channel anfassen:** Channel-Settings sind immutable; D-53 spart sich das komplett.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Feste Ziffernbreite | Custom Layout/Box-Row mit em-Slots | `fontFeatureSettings = "tnum"` (Font-Nativ) | tnum ist im Font enthalten und lokal verifiziert (0,66 em uniform); Slots sind fehleranfälliger Nachbau |
| Bottom-Navigation + Back-Stack | Eigenes Back-Stack-Management / NavController für 2 Tabs | `enum` + `rememberSaveable` + `BackHandler` + M3 `NavigationBar` | 2 Tabs, State in Singletons — Nav-Framework wäre der einzige Overhead ohne Nutzen (STACK.md) |
| System-Bar-Styling | Manuelle Window-Flags/Scrim-Arithmetik je API-Level | `enableEdgeToEdge(SystemBarStyle.light)` | API-Level-Verzweigung ist in androidx.activity gekapselt |
| M3-Farbversorgung der NavigationBar | Per-Composable Colors überschreiben | `lightColorScheme`-Ableitung in `FlowtimerTheme` | Eine Quelle; Defaults (surfaceContainer/secondaryContainer) matchen das Kit-Mapping exakt |
| Fortschrittsring | Neu zeichnen | Bestehenden `CountdownRing` reparametrisieren | Canvas+Spring-Animation existiert und funktioniert; nur Defaults (Stroke/Farben) tauschen — Semantik unverändert (Blacklist-Schutz) |
| Token-Dokumentation | Freitext-Brand-Doc | UI-SPEC § Deliverable-Struktur (7 Abschnitte) für BRAND-SYSTEM-Neubau | Locked Struktur; schließt die KIT-ANALYSE-Offenpunkte #1–#4 systematisch |

**Key insight:** Diese Phase ist fast vollständig „Werte tauschen an existierenden Strukturen". Die einzigen echten Neubauten sind klein und spezifiziert: `HistoryPlaceholder`, 2 Icon-XMLs, `values-v29/themes.xml`, 3–5 String-Ressourcen, AppTab-Scaffold.

## Runtime State Inventory

> Phase ist ein Theme-/Restyle-Migration-Typ; alle 5 Kategorien explizit beantwortet.

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| Stored data | DataStore-Keys in `data/TimerPreferences.kt` (Sound, Sensitivität, Min-Dauer) — **unverändert**; keine neuen Keys in Phase 4 (CONTEXT: „Phase 4 fügt keine neuen hinzu") | Keine Migration |
| Live service config | Keine externen Services (offline-only) | — |
| OS-registered state | **Notification-Channel `timer_channel`** auf allen v1.0-Installs persistiert (Settings immutable: Sound null, Vibration aus, IMPORTANCE_HIGH) | Bewusst NICHT ändern (D-53); Farben hängen am Builder → kein Effekt auf Bestandsgeräte außer neuer Lime-Ton |
| Secrets/env vars | Keine | — |
| Build artifacts | `R.font.raleway_*`-Konstanten entfallen mit D-50 → Compile-Zeit-Fehler fangen alle Referenzen (nur `FlowtimerTypography.kt` referenziert `R.font.raleway_*` heute — verifiziert); APK schrumpft um ~658 KB Raleway, wächst um 204 KB Satoshi | Clean Build; `build/`-Altlasten irrelevant |

**Nichts gefunden in Kategorie:** jeweils explizit — Stored data: „unverändert, verifiziert an `TimerPreferences.kt`"; Live config: „offline-only (Manifest verifiziert)"; Secrets: „keine im Projekt"; Build: „R-Referenzen compile-time abgesichert".

## Common Pitfalls

### Pitfall 1: SystemBarStyle.auto-Default kippt Icons bei System-Dark-Mode
**What goes wrong:** `enableEdgeToEdge()` ohne Parameter nutzt `SystemBarStyle.auto` — das wählt Icon-Farbe nach **System**-Dark-Mode. System dunkel + App hell = weiße Icons auf #B7D0F9.
**Why:** auto ist für DayNight-Apps gedacht; Light-only ist kein DayNight.
**How to avoid:** `SystemBarStyle.light(...)` für beide Bars explizit übergeben (Pattern 4).
**Warning signs:** Emulator/gerät mit System-Dark-Mode-an testen; Statusbar-Uhr kaum sichtbar.

### Pitfall 2: forceDarkAllowed an falscher Stelle / falsch verstanden
**What goes wrong:** (a) Als Manifest-Attribut geschrieben → kein dokumentiertes `<application>`-Attribut, wirkt nicht/Lint-Fehler. (b) Angenommen, es sei heute nötig — **Force Dark greift nur auf LIGHT-Theme-Familien** (`Theme.Material.Light` etc.); der aktuelle Parent `android:Theme.Material.NoActionBar` ist Dark-Familie und wird von Force Dark nicht angefasst. Erst wenn der Parent auf Light-Familie wechselt (oder OEM-„Override force-dark"-Dev-Optionen greifen), wird der Schutz relevant. Bei targetSdk 33+ ist Force Dark ohnehin weitgehend deaktiviert (`setForceDarkAllowed` deprecated — WebView-Kontext dokumentiert).
**How to avoid:** `values-v29/themes.xml` mit `<item name="android:forceDarkAllowed">false</item>` anlegen — unabhängig vom Parent-Entscheid der sichere, dokumentierte Weg (D-51 „bzw. äquivalenter Schutz").
**Warning signs:** Dev-Option „Override force-dark" am Testgerät; App plötzlich eingedunkelt.

### Pitfall 3: FontWeight.SemiBold-Reste nach Font-Tausch
**What goes wrong:** Komponenten mit explizitem `FontWeight.SemiBold` (heute: SettingsActionButton, PresetPill/AdjustButton via `Raleway`+Bold/SemiBold-Mix) treffen auf kein gebundeltes 600 — Compose wählt einen Best-Match-Fallback; Ergebnis kann pro Kontext unterschiedlich wirken (Medium vs. Bold-Anmutung).
**How to avoid:** Beim Restyle alle expliziten Weight-Angaben gegen die neue Skala mappen (SemiBold-Rolle → Medium 500, D-47) oder besser: explizite `fontFamily`+`fontWeight`-Parameter in Komponenten durch `FlowtimerTypography`-Styles ersetzen (UI-SPEC-Mapping), sodass nur die zentrale Datei Gewichte definiert.
**Warning signs:** Visueller Check Settings-Buttons vs. UI-SPEC (Label 14/500, Adjust 18 Bold).

### Pitfall 4: Scaffold-InnerPadding verschluckt → Content hinter NavigationBar
**What goes wrong:** `TimerContent` füllt heute `fillMaxSize()` ohne Insets; mit Scaffold ohne `padding(innerPadding)` läuft der unterste GhostButton („Reset") hinter die NavigationBar.
**How to avoid:** `Scaffold { innerPadding -> Box(Modifier.padding(innerPadding)) }` durchreichen (Pattern 5); zusätzlich visuell prüfen, dass das zentrierte Layout mit ~80 dp weniger Höhe noch komplett passt (Ring 260 dp + Buttons + Presets).
**Warning signs:** Reset-Button halb verdeckt; „Set läuft"-Slot clippt.

### Pitfall 5: tnum trifft auf Nicht-Rendering (Absicherungs-Fallback)
**What goes wrong:** `fontFeatureSettings` wird von Compose an die Plattform-Text-Engine durchgereicht (CSS-Format, dokumentiert) — sollte greifen. Falls ein OEM-Renderer/Format-Detail es doch nicht übernimmt, wackelt die Anzeige wieder — unbemerkt, weil funktional identisch.
**How to avoid:** Verifikationsschritt im Plan: Countdown bei 1:11 vs. 2:05 visuell vergleichen (keine horizontale Bewegung der Ziffern beim Tick); Fallback: UI-SPEC-Slot-Lösung (0,62 em) als dokumentierter Plan-B.
**Warning signs:** Layout-Inspector/Zoom-Screenshots zeigen x-Shift pro Sekunde.

### Pitfall 6: Rest-Altlasten des Dark-Themes (Kriterium 1: „kein Rest")
**What goes wrong:** Theme-Tausch „sieht komplett aus", ist es aber nicht (Milestone-PITFALLS Pitfall 8): `TimerNotificationBuilder.LIME` (0xFFDFFF2F ≠ Kit-Lime 0xFFDFFE24 — bewusst andere Nuance!), `values/colors.xml` (primary_black), `themes.xml` (Dark-Werte), CountdownRing-Default-Track (hardcoded 0x1AFFFFFF statt BlueGrey-Opak), Icons mit hardcodedem fillColor #FFFFFF.
**How to avoid:** Das hier inventarisierte Farb-Diff abarbeiten: `FlowtimerColors.kt` (Rewrite), `CountdownRing.kt:24` (Default backgroundColor → `FlowtimerColors.BlueGrey`), `themes.xml`/`colors.xml`, `TimerNotificationBuilder.kt:20` (LIME). Danach grep auf alte Hex-Werte (`0xFF0D0D0D`-Kontext, `DFFF2F`, `0x1AFFFFFF`, `FFFFFF` in drawables) als Verifikationsschritt.
**Warning signs:** Screenshot-Diff zeigt dunkle Ecken (Cold-Start-Flash, Notification, Ring-Track bei 0 % Fortschritt).

### Pitfall 7: Room-Setup-Smoke-Test ohne echten Codegen-Beweis
**What goes wrong:** „Gradle-Sync grün" beweist nicht, dass Room-Compiler unter AGP 9.3 + Built-in Kotlin wirklich Code generiert (das konkrete Restrisiko aus STACK.md: KSP-2.3.10-Fix-Konstellation; Room 3.0.1 erst ~6 Wochen stable zum Research-Zeitpunkt).
**How to avoid:** Smoke-Test mit minimalem Entity+DAO+@Database (Version 1, exportSchema=true) und einem Insert+Flow-Query-Roundtrip im Debug-Build (Form siehe Open Questions #3); `app/schemas/1.json` muss entstehen.
**Warning signs:** Kein `app/schemas/`-Ordner nach Build; ksp-Task läuft nicht.

### Pitfall 8: Zero-Tap-Regression durch UI-Restyle (Blacklist-Verletzung)
**What goes wrong:** Beim TimerScreen-Umbau (Scaffold, Strings, Pills) rutscht eine Verhaltensänderung in Engine-Aufrufe (falsches Callback-Mapping Reset↔Skip, zusätzlicher Bestätigungs-Dialog) — der Kern-Loop ist unsichtbar in der Engine gekapselt, es gäbe keinen automatischen Schutz (bestätigt: `app/src` hat nur `main/`, null Tests).
**How to avoid:** Diff-Disziplin: `TimerEngine.kt`/`TimerService.kt`/`MotionDetector.kt` bleiben unberührt; `TimerNotificationBuilder.kt` nur die Konstante; Callback-Wiring 1:1 erhalten (`onReset = viewModel::reset` etc.); danach manueller v1.0-UAT-Re-Run (Kriterium 3).
**Warning signs:** Git-Diff zeigt Engine-Dateien; neue Interaktionsschritte im Kern-Loop.

## Code Examples

### KitLightColors (aus UI-SPEC übernommen — LOCKED, unverändert verwenden)

Siehe `04-UI-SPEC.md` § „M3 lightColorScheme-Mapping" — der dortige Kotlin-Block (primary=AccentLime … error=0xFFB3261E-Platzhalter, surfaceContainer=PureWhite, secondaryContainer=AccentLime, onSurfaceVariant=InkMuted) ist verbindlich. Quelle der Rolle-Nutzung: `developer.android.com/reference/kotlin/androidx/compose/material3/NavigationBarItemDefaults` + m3.material.io Navigation-Bar-Spec (Indicator = secondaryContainer) [VERIFIZIERT gegen M3-Defaults].

### CountdownRing-Reparametrisierung (D-57/D-58, Layout eingefroren)

```kotlin
// Source: bestehende CountdownRing.kt — NUR Defaults tauschen, Geometrie-Code (inset=stroke/2, -90°, Round) bleibt
@Composable
fun CountdownRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 20.dp,                                    // war 12.dp (UI-SPEC: ~8 % von 260 dp; F-4: gegen design_screen_2.png messen)
    backgroundColor: Color = FlowtimerColors.BlueGrey,          // war Color(0x1AFFFFFF) — Track-Kreis D-58, jetzt opak
    foregroundColor: Color = FlowtimerColors.AccentLime,        // war SignatureLime
)
```

Call-Site heute parameterfrei (`TimerScreen.kt:216`) — Default-Tausch genügt; Semantik (progress 0..1, „Set läuft"=1f, Overtime=0f) bleibt in TimerScreen-Logik (nicht berühren).

### Neue String-Ressourcen (Copywriting-Vertrag)

```xml
<!-- res/values/strings.xml ZUWACHS (UI-SPEC Copywriting Contract) -->
<string name="tab_timer">Timer</string>
<string name="tab_history">Verlauf</string>
<string name="action_reset">Zurücksetzen</string>   <!-- ersetzt hardcoded "Reset" in TimerScreen.kt:257 -->
<string name="history_empty_title">Noch keine Sessions</string>
<string name="history_empty_body">Starte auf dem Timer-Tab deine erste Session — nach dem Beenden erscheint sie hier in deiner Übersicht.</string>
```

Gleichzeitig die weiteren Inline-Literale in `TimerScreen.kt` auf `stringResource` umstellen: „Pause"/„Start" (`action_pause`/`action_start` existieren bereits), „Skip" (`action_skip` existiert), „Next Set" → `action_next_set` („Nächster Satz" — Ressource existiert, Literale sind die englischen Entsprechungen). Der Set-Counter (`"Set ${…} · ${…} s"`, TimerScreen.kt:198) wird zur Black-Pill mit `Label`-Style — Template als String-Ressource mit Platzhaltern empfohlen.

## State of the Art

| Old Approach (v1.0) | Current Approach (Phase 4) | When Changed | Impact |
|---|---|---|---|
| Opaque statusBarColor via themes.xml | Edge-to-Edge + Insets (targetSdk 35+ erzwingt es) | Android 15 / targetSdk 35 (aktuell: 36) | themes.xml-Farben nur noch Start-Fallback API 26–34 |
| `setStatusBarColor`-Styling | `enableEdgeToEdge` + `isAppearanceLightStatusBars`/SystemBarStyle | androidx.activity 1.8+/Android 15 | Icon-Farbe steuerbar unabhängig von Bar-Farbe |
| Force Dark als Dark-Fallback | deprecated für targetSdk 33+; Light-only + forceDarkAllowed=false als Schutz | Android 10 (Force Dark) → 13 (Deprecation) | values-v29-Item genügt als Belt-and-Suspenders |
| Custom CompositionLocal-Theme ohne MaterialTheme | MaterialTheme(colorScheme) **plus** CompositionLocals | — (UI-SPEC-Entscheid) | M3-Komponenten ohne Theming-Bruch nutzbar |
| Raleway 400/600/700/800 | Satoshi 400/500/700/900 + tnum | D-46/D-47 | −658 KB / +204 KB; SemiBold→Medium, ExtraBold→Black |
| `showSettings`-Boolean-Overlay | bleibt (Settings bleibt Gear-Overlay über den Tabs) | — | Kein Nav-Refactoring in Phase 4 |

**Deprecated/outdated (nicht verwenden):** `setStatusBarColor`/`setNavigationBarColor` (API 35+ ignoriert), `setForceDarkAllowed` (API 33+ deprecated), Force-Dark-Theming allgemein, KAPT (Room 3 entfernt es), `ui-text-google-fonts` (Offline-Bruch).

## Assumptions Log

> Alle mit `[ASSUMED]` markierten Claims. Planner/Executor sollen sie beim jeweiligen Schritt gegenprüfen.

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Colorized-Enforcement: AOSP honoriert `setColorized` primär für FGS-/Call-/Media-Notifications; Flowtimers Notification IST die FGS-Notification des TimerService, und das Verhalten lief in v1.0 auf dem Gerät — kein neues Risiko durch Phase 4 | Notification (P6) | Gering — es wird nichts am Mechanismus geändert; falls OEMs colorized ignorieren, ist das prä-existierend und out of scope |
| A2 | `rememberSaveable` mit Enum (`mutableStateOf(AppTab.Timer)`) überlebt Prozess-Tod/Config-Change, da Enum Serializable → Bundle | Bottom-Nav (P5) | Gering — Standard-Pattern; Verifikationsschritt (Drehen/Prozess-Tod am Emulator) einplanen |
| A3 | Force-Dark-Deprecation für targetSdk 33+ (aus WebView-Doku-Kontext abgeleitet, nicht auf der Dark-Theme-Hauptseite dokumentiert) | Pitfall 2 | Keine — das values-v29-Item ist in jedem Fall der dokumentierte Schutz |
| A4 | Ring-Stroke 20 dp ≈ Kit-Referenz (~8 % von 260 dp gemessen in KIT-ANALYSE; UI-SPEC F-4 verlangt Nachmessung ±2 dp gegen design_screen_2.png) | Ring (P3/Code) | Kosmetisch — Toleranz im UI-SPEC vorgesehen |
| A5 | Empty-State-Body-Text (Copy) ist im UI-SPEC als verbindlich gesetzt; ob als String-Ressource oder Literal, ist Implementierungsdetail (Empfehlung: Ressource) | Strings | Keine funktionale |

**Nicht angenommen, sondern lokal VERIFIZIERT:** tnum-F feature + 0,66-em-Breiten (fontTools an 4 OTFs); material3 1.4.0 im Cache; Nutzungsinventar (28 Stellen, 10 Dateien); OTF-res/font-Fähigkeit ab API 26 (offizielle Doku); forceDarkAllowed kein Manifest-Attribut (offizielle Reference); NavigationBar-Defaults (offizielle API-Referenz + M3-Spec).

## Open Questions

1. **F-3 — Screen-3-Texte verbatim (DESIGN-03)**
   - What we know: KIT-ANALYSE Offenpunkt #1; Bildanalyse lieferte Kandidaten („Workout/Task/Scheduled/Duration"-artig, CTA „Mark as completed"-artig), explizit halluzinationsgefährdet.
   - What's unclear: Exakte Texte auf `design_screen_3.png`.
   - Recommendation: Im Plan als eigenen Task mit manueller Verifikation gegen das PNG (Öffnen im Viewer, kein erneutes Bildanalyse-Tool als Quelle); Kit-Texte dienen nur als Struktur-Referenz — deutsche Flowtimer-Texte sind nicht betroffen. Ergebnis verbatim ins BRAND-SYSTEM mit „verifiziert am <Datum>".
2. **F-4 — Radien 24/32 dp + Stroke 20 dp nachmessen**
   - Screens sind 1070×2190 @~3x; Toleranz ±2 dp. Einmalige Messung gegen design_screen_2/3.png bei der Implementation; `FlowtimerRadius.floating` wechselt dabei von 40 dp (v1.0) auf 32 dp (Kit-Schätzung).
3. **Form des Room-Smoke-Tests (Claude's Discretion)**
   - What we know: STACK.md fordert „Entity + DAO + Flow-Query + Insert" als ersten Build-Beweis; Phase 5 baut das echte Schema.
   - Recommendation (Option A, empfohlen): minimales Smoke-Setup in `main` (kleines `SmokeTestEntity` + `SmokeTestDao` + `@Database(version=1, exportSchema=true)`) + Debug-only-Roundtrip (z. B. `FlowtimerApp`-Debug-Zweig oder temporärer Button/Log): Insert → Flow-Query liefert Zeile → Log/Assert. Vorteil: beweist Codegen+Laufzeit ohne Emulator-Test-Infrastruktur; wird in Phase 5 durch das echte Schema ersetzt (Schema v1 darf dann sauber mit dem echten Entity starten — Throwaway hier unkritisch, da noch nichts gecancelt wird; `app/schemas`-Export muss entstehen).
   - Alternativen: (B) Database Inspector manuell nach Debug-Insert (etwas weniger automatisiert), (C) Instrumented Test (neue Test-Infrastruktur — für mvp-style überdimensioniert, nyquist_validation ist off).
4. **`values-v29` vs. Basis-themes.xml für forceDarkAllowed**
   - Recommendation: `values-v29/themes.xml` (dokumentierter Ort, keine Lint-Warnung). Falls der Planner lieber eine einzige Datei will: Basis-themes.xml funktioniert ebenfalls (Attribut wird <29 ignoriert) — aber unsauberer.
5. **GhostButton-Mechanik (OutlinedButton border=null vs. Button)**
   - Recommendation: `Button` mit `containerColor = PureWhite`, `contentColor = Ink`, Pill-Shape — semantisch eine gefüllte Fläche; OutlinedButton mit `border = null` wäre der minimal-diff-Weg. Beide korrekt; im Task festlegen.
6. **Settings-Zugang & showSettings-Flag**
   - Locked: Gear bleibt auf dem Timer-Screen über den Tabs. `showSettings` ist heute `remember` (nicht saveable) — Prozess-Tod im Settings wirft zurück zum Timer. Optional while-touching: `rememberSaveable`. Kleine Entscheidung im Plan (keine User-Rückfrage nötig).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 17 (Temurin) | Gradle/AGP-Build | ✓ | 17.0.20 | — |
| Android SDK | Build (compileSdk 37) | ✓ | platforms android-33…37.0, build-tools, platform-tools | — |
| Gradle Wrapper | Build | ✓ | 9.5.0 | — |
| Gradle-Cache (Compose/Room-Resolver) | Offline-Build-Beschleunigung | ✓ | BOM 2026.06.01, material3 1.4.0 u. a. vorgehalten | — |
| Android-Emulator/AVD | Visuelle Checks (Kit, tnum, e2e), Zero-Tap-UAT | ✓ (SDK emulator + system-images + mind. 1 AVD; adb aktuell ohne Gerät) | AVD-Details beim Start prüfen | Physisches Gerät |
| Python + fontTools 4.63.0 (lokal) | Font-Verifikation (bereits erfolgt) | ✓ | 3.10.8 / 4.63.0 | — |

**Missing dependencies with no fallback:** keine.
**Missing dependencies with fallback:** kein adb-Gerät verbunden — Emulator-Plugin/AVD deckt die Verifikationsschritte.

## Validation Architecture

> SKIPPED laut `.planning/config.json` → `workflow.nyquist_validation: false` (Schlüssel vorhanden und explizit false).

**Stattdessen verbindliche Verifikationsform dieser Phase (Kriterium 3):** Es existieren **keine automatisierten Tests** (verifiziert: `app/src` enthält nur `main/`). Regressionsschutz = **manueller v1.0-UAT-Re-Run des Zero-Tap-Kern-Loops** nach dem Theme-Austausch, auf dem Emulator mit Accelerometer-Fallback (Hardware-Trigger-Sensoren sind im Emulator nicht simulierbar — wie in v1.0): Session starten → ablegen (Set läuft, Ring voller Lime-Bogen) → aufheben (Rest-Countdown läuft, schrumpfender Bogen) → Overtime (Notification colorized Lime #DFFE24) → Skip/„Nächster Satz"/„Zurücksetzen" → Settings öffnen/schließen. Plus die im UI-SPEC verankerten visuellen Checks (F-1 Lime-Ziffern-Lesbarkeit, tnum-Stabilität, Statusbar-Icons hell/dunkel-System-Dark-Mode, Notification-Screens Running/Overtime/Paused/Idle + Lock-Screen).

## Security Domain

> `security_enforcement: true`, ASVS Level 1, block_on: high — Phase berührt keine Auth-/Session-/Krypto-/Eingabe-Flächen; relevant sind Konfigurations- und Daten-Expositionspunkte.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Keine Accounts/Netzwerk (offline-only) |
| V3 Session Management | no | — |
| V4 Access Control | no | Keine geschützten Ressourcen; alles device-lokal |
| V5 Input Validation | no | Keine neuen Eingaben (Sound-Picker existiert unverändert) |
| V6 Cryptography | no | — |
| V14 Config | yes | **Permission-Diff = null** (Room/Satoshi/M3 fügen keine Permission hinzu; INTERNET bleibt verboten — Manifest verifiziert); `allowBackup` unberührt (POL-01, Phase 9 — bewusst NICHT in Phase 4 ziehen, obwohl Room-Setup passiert, da DB erst Phase 5 live geht) |
| V8 Data Protection | partially | Notification-Inhalte unverändert (keine Sensibilisierung nötig; VISIBILITY_PUBLIC besteht für Timer-Countdown — akzeptiert laut Milestone-PITFALLS „Security Mistakes"-Tabelle); keine neuen Datenflüsse |

### Known Threat Patterns for {Android-Compose-Restyle}

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Neue Permissions durch Dependency-Creep (z. B. Google-Fonts-Lib → INTERNET) | Information Disclosure | Kein `ui-text-google-fonts`; gebundelte OTFs; Manifest-Diff als Review-Check |
| Trainings-Metadaten via Auto-Backup (allowBackup=true bleibt bis Phase 9) | Information Disclosure | Out of scope dieser Phase (keine DB-Daten vorhanden bis Phase 5); POL-1-Reihenfolge ist Roadmap-entscheidung |
| Maliziöse Font-Herkunft | Supply Chain | Satoshi aus lokalem `satoshi/`-Ordner (User-geliefert), Lizenz dokumentiert im BRAND-SYSTEM — keine Download-Quelle im Build |

## Sources

### Primary (HIGH confidence)
- **Lokale Code-Verifikation (2026-08-16):** `app/build.gradle.kts`, `gradle/libs.versions.toml`, Root-`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.5.0), `MainActivity.kt`, `FlowtimerTheme.kt`/`FlowtimerColors.kt`/`FlowtimerTypography.kt`, `TimerScreen.kt`, `CountdownRing.kt`, `PrimaryButton.kt`, `GhostButton.kt`, `PresetSelector.kt`, `SensitivitySelector.kt`, `SettingsScreen.kt`, `TimerNotificationBuilder.kt`, `FlowtimerApp.kt`, `AndroidManifest.xml`, `values/themes.xml`, `values/colors.xml`, `values/strings.xml`, `res/font/raleway_family.xml`, `drawable/ic_back.xml`, `satoshi/`-Dateiliste + Größen
- **Lokale Gradle-Cache-Verifikation:** `~/.gradle/caches/.../androidx.compose.material3/material3(-android)/1.4.0` ← BOM 2026.06.01
- **Lokale fontTools-Analyse (4.63.0):** tnum-GSUB-Substitutionen + uniforme 0,66-em-Vorschübe in Satoshi-Regular/Medium/Bold/Black; Default-Ziffern proportional; Doppelpunkt 0,282/0,328 em
- [Display content edge-to-edge — developer.android.com](https://developer.android.com/develop/ui/views/layout/edge-to-edge) — enableEdgeToEdge-Defaults, SystemBarStyle.auto/light/dark-Semantik, API-Level-Matrix, statusBarColor-Deprecation ab targetSdk 35
- [Set up edge-to-edge (Compose) — developer.android.com](https://developer.android.com/develop/ui/compose/system/setup-e2e) — Compose-Setup, Insets, isAppearanceLightStatusBars
- [Implement dark theme — developer.android.com](https://developer.android.com/develop/ui/views/theming/darktheme) — Force-Dark-Mechanik (nur Light-Themes), forceDarkAllowed als Theme-Item, setForceDarkAllowed
- [Application element reference — developer.android.com](https://developer.android.com/guide/topics/manifest/application-element) — Attributliste: kein `android:forceDarkAllowed`
- [Fonts in XML — developer.android.com](https://developer.android.com/develop/ui/views/text-and-emoji/fonts-in-xml) — res/font, OTF-Support, Naming-Regeln, API 26+ nativ, Compose-FontFamily-Pattern
- [TextStyle reference — developer.android.com](https://developer.android.com/reference/kotlin/androidx/compose/ui/text/TextStyle) — `fontFeatureSettings` (CSS font-feature-settings-Format)
- [NavigationBarItemDefaults reference — developer.android.com](https://developer.android.com/reference/kotlin/androidx/compose/material3/NavigationBarItemDefaults) + [M3 Navigation-Bar-Spec — m3.material.io](https://m3.material.io/components/navigation-bar/specs) — Indicator=secondaryContainer, Container=surfaceContainer
- **Projekt-Research (Milestone, 2026-08-15):** `.planning/research/STACK.md` (Room/KSP-Pinning + Gradle-Diff), `SUMMARY.md` (Build-Order, Flags), `PITFALLS.md` (Pitfall 5/7/8/9 + Checklisten), `ARCHITECTURE.md` (via SUMMARY referenziert)
- `04-UI-SPEC.md` (approved, LOCKED) — alle Design-Verträge; `04-CONTEXT.md` (D-46..D-58)

### Secondary (MEDIUM confidence)
- [e-Foundation AOSP-Mirror-Commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/22714f1c65680a095d3e68bcd9cb4616570bf9ef) + [Notifee FGS-Docs](https://notifee.app/react-native/docs/android/foreground-service/) — Colorized-Beschränkung auf FGS-/Call-/Media-Notifications (A-1)
- [Webview dark theme — developer.android.com](https://developer.android.com/develop/ui/views/layout/webapps/dark-theme) — Force-Dark-Deprecation targetSdk 33+ (A-3)

### Tertiary (LOW confidence)
- — (keine unverifizierten WebSearch-Only-Claims im Fluss dieser Research; die MEDIUM-Punkte sind im Assumptions Log deklariert)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — Material3 1.4.0 lokal im Cache verifiziert, null neue UI-Deps nötig; Room-Familie von STACK.md übernommen (dort HIGH gegen Release-Pages)
- Architecture: HIGH — Theme-Bridge, Scaffold-Pattern und Restyle-Inventar direkt aus dem lokalen Code abgeleitet; M3-Defaults gegen offizielle Referenz verifiziert
- Pitfalls: HIGH — alle Pitfalls an konkreten lokalen Dateien/-Zeilen verankert; die zwei externen Mechaniken (SystemBarStyle.auto, Force-Dark-Scope) offiziell dokumentiert
- Typografie/tnum: HIGH — fontTools-Messung an exakt den 4 zu bündelnden Dateien (kein Sampling, kein Training-Wissen)

**Research date:** 2026-08-16
**Valid until:** 2026-09-15 (stabile Plattform; einzige Jahresends-Frischhaltung: Room 3.0.1-Fallback-Entscheidung aus STACK.md bleibt gültig)

---

*Phase: 4-Design-System & App-Skeleton*
*Researcher: gsd-phase-researcher (general-purpose runtime)*
