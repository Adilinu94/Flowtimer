---
phase: 4
slug: design-system-app-skeleton
status: approved
reviewed_at: 2026-08-15
shadcn_initialized: false
preset: none
created: 2026-08-15
---

# Phase 4 — UI Design Contract

> Visual- und Interaktions-Vertrag für Phase 4 „Design-System & App-Skeleton". Erzeugt von gsd-ui-researcher, verifiziert durch gsd-ui-checker. Consumiert von gsd-planner, gsd-executor, gsd-ui-auditor.

**Quellen-Basis (wertet alle voraus, keine erneute Frage nötig):**
- `04-CONTEXT.md` — LOCKED Decisions **D-46 bis D-58** (alle)
- `design/figma/KIT-ANALYSE.md` — pixelgemessene Design-Tokens (PRIMARY-Design-Quelle)
- `design/figma/design_screen_2.png` (User-Referenz Fortschrittsring, D-57/D-58), `design_screen_3.png` (Timer-Struktur), `design_screen_1.png` (Onboarding-Gradient, nur Token-Ableitung)
- `.planning/research/STACK.md` / `SUMMARY.md` — M3 `NavigationBar`, kein Nav-Framework, Room-Pinning
- v1.0-Code: `FlowtimerColors.kt`, `FlowtimerTheme.kt`, `FlowtimerTypography.kt`, `CountdownRing.kt`, `MainActivity.kt`, alle `ui/components/`

**Was dieser Vertrag deckt:** vollständiger Theme-Austausch Dark→Kit-Light inkl. Satoshi-Typografie, M3-lightColorScheme-Ableitung, Restyle aller Bestands-Screens bei eingefrorenem Timer-Layout, Bottom-Navigation-Skeleton mit Verlauf-Empty-State, Ring-Restyle (Statement-Piece), System-Bars/Edge-to-Edge, Notification-Lime-Akzent, Struktur des BRAND-SYSTEM-Neubaus.
**Was er NICHT deckt** (Phasen-Grenze, vgl. 04-CONTEXT.md): Layout-Umbau des Timer-Screens (Phase 6), History-/Dashboard-Inhalte (Phase 7), Onboarding-UI (Phase 8), App-Icon (Phase 9), Dark Mode (D-51 → v2-Backlog).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | **none** — natives Android, kein Web-Frontend/keine shadcn-Registry |
| Preset | not applicable |
| Component library | **Jetpack Compose Material3** (bereits im Stack via BOM 2026.06.01 — `Button`, `OutlinedButton`, `NavigationBar`, `Surface`, `Scaffold`); Custom-Canvas für den Fortschrittsring (Präzedenz `CountdownRing.kt`) |
| Icon library | **Hand-gebundene Outline-Vektor-XMLs** (`res/drawable/`, Material-Symbols-Outline-Äquivalente, 2 dp Stroke, geometrisch — kein Runtime-Icon-Dep, Offline-Prinzip) |
| Font | **Satoshi** (Indian Type Foundry / Fontshare, Lizenz erlaubt kommerzielle Nutzung + Bundling) — lokal gebundelt aus `satoshi/` als OTF in `res/font/`: Regular 400, Medium 500, Bold 700, Black 900 (D-46/D-47). Raleway wird vollständig entfernt (D-50) |
| Theming-Architektur | Bestehende CompositionLocals (`LocalFlowtimerColors`, `FlowtimerTypography`, `FlowtimerSpacing`, `FlowtimerRadius`) bleiben erhalten (Namen unverändert, Werte ausgetauscht) **+ ergänzendes M3 `lightColorScheme`** in `FlowtimerTheme` (siehe Color-Sektion) — M3-Komponenten (`NavigationBar`) lesen `MaterialTheme.colorScheme` |
| Dark Mode | **Light-only** (D-51): kein `values-night`, `android:forceDarkAllowed="false"` im Manifest |

---

## Spacing Scale

Bestehende `FlowtimerSpacing` wird übernommen und **auf die tatsächlich genutzten Werte getrimmt** (80/96/120 dp v1.0-Legacy entfallen — kein Screen nutzt sie; Alle Werte sind Vielfache von 4):

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4 dp | Icon-Gaps, Inline-Padding |
| sm | 8 dp | Kompakte Abstände, Pill-Row-Gaps |
| md | 12 dp | Ring-zu-Label, Preset-Sub-Row |
| base | 16 dp | Standard-Elementabstand, Screen-Horizontal-Padding |
| lg | 24 dp | Screen-Padding (Timer/Settings), Sektionen |
| xl | 32 dp | Große Layout-Gaps (Button zu Ring) |
| xxl | 48 dp | Major-Section-Breaks (Ring-Block) |
| xxxl | 64 dp | Page-Level-Reserve (z. Bsp. Empty-State-Vertikalzentrum) |

**Exceptions (bewusst, keine Spacing-Tokens):**
- Touch-Targets ≥ **48 dp** (IconButton, Pills, NavigationBarItem — M3-Defaults erfüllen das)
- Primary-/Ghost-Button-Höhe **56 dp** (Bestand, Kit-CTA-Proportion)
- Kleine Pills (Presets, Adjust, Sensitivity) **40 dp** hoch (Bestand)
- `NavigationBar`-Höhe: M3-Default (~80 dp inkl. Label) — nicht customizen

---

## Typography

**Schrift:** Satoshi ist die EINZIGE FontFamily der App (D-46). 4 Schnitte gebundelt (D-47): `satoshi_regular.otf` (400), `satoshi_medium.otf` (500), `satoshi_bold.otf` (700), `satoshi_black.otf` (900) — Umbenennung auf Kleinbuchstaben+Unterstrich beim Kopieren nach `res/font/`, plus `satoshi_family.xml`. Raleway-TTFs + `raleway_family.xml` löschen (D-50). **Weight-Mapping (D-47):** Medium 500 übernimmt die SemiBold-Rolle, Black 900 die Hero-Rolle von ExtraBold 800.

Abgeleitet aus den Kit-Screens („große fette Zahlen, luftige Labels", D-48). bewusst 6 Größen / 4 Gewichte — die 4 Gewichte sind durch D-47 LOCKED (Template-Default „2 Gewichte" gilt hier nicht; Begründung: Display-Font-System einer Timer-App).

| Role | Size | Weight | Line Height | Usage |
|------|------|--------|-------------|-------|
| Display | 72 sp | Black 900 | 1.0 (72 sp) | Countdown-Ziffern im Ring; Tracking −1 %; **feste Ziffernbreite** (siehe unten) |
| DisplaySmall | 40 sp | Bold 700 | 1.05 (42 sp) | Stat-Werte / Wochenring-Wert (Deklaration jetzt, Konsum Phase 7) |
| Headline | 24 sp | Bold 700 | 1.2 (29 sp) | Screen-Titel („Einstellungen"), Karten-Titel, „Set läuft"-Slot (ersetzt v1.0-h4) |
| Body | 16 sp | Regular 400 | 1.5 (24 sp) | Fließtext, Empty-State-Body, Hint-Texte |
| BodyMedium | 16 sp | Medium 500 | 1.5 (24 sp) | Hervorgehobener Fließtext / Werte in Karten (frühere SemiBold-Rolle) |
| Label | 14 sp | Medium 500 | 1.4 (20 sp) | Buttons, Pills, Listenzeilen, Settings-Werte |
| LabelSmall | 12 sp | Medium 500 | 1.3 (16 sp) | UPPERCASE-Sektions-Labels (Settings), NavigationBar-Labels; Tracking +2 % |

**Code-Mapping (bestehende Namen bleiben):** `FlowtimerTypography.hero` → Display 72/Black; `h1`→DisplaySmall 40/Bold; `h2`→Headline 24/Bold; `body`→Body 16/400; `bodyLarge`→BodyMedium 16/500; `caption`→Label 14/500; `smallLabel`→LabelSmall 12/500 caps. (`h3`/`h4` entfallen; Verwendungen auf Headline mappen.)

**Feste Ziffernbreite (D-49):** Satoshi liefert KEINE verlässlichen tabellarischen Ziffern (tnum) — umsetzen per **fester Zeichen-Slots**: jede Ziffer in einem zentrierten Slot fester Breite (**0.62 em**), Doppelpunkt **0.35 em** („m:ss"-Format bleibt). Kein Layout-Wackeln beim Sekundentick. Beim Einbau einmalig prüfen, ob `fontFeatureSettings = "tnum"` zufällig greift — falls ja, darf es die Slot-Lösung ersetzen; falls nein, Slots (verpflichtend).

---

## Color

### 60/30/10-Vertrag

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60 %) | `#B7D0F9` (Light-Blue) + `#E3EBF5` (Blue-White) | Timer-Screen-Hintergrund / App-Scaffold (Settings, Verlauf-Tab, hinter NavigationBar) — die Blau-Weiß-Flächenfamilie des Kits |
| Secondary (30 %) | `#FDFDFD` (Weiß) + `#0D0E10`/`#1B1B1B` (Near-Black) | Weiße Karten/Pills (Settings-Cards, Ghost-Pills, NavigationBar) + Near-Black-Kontrastflächen (Set-Counter-Pill; Deklaration der Detail-Karte für Phase 6) |
| Accent (10 %) | `#DFFE24` (Accent-Lime) | siehe Reservierungsliste unten — die EINZIGE Signalfarbe |
| Destructive | — | **Keine destruktiven Aktionen in Phase 4.** Token wird in Phase 7 (Session löschen) festgelegt; Empfehlung: M3-Standard-Fehlerrot `#B3261E` (Kit liefert keine Rot-Referenz) |

**Accent (`#DFFE24`) reserviert für — exhaustiv, nie „alle interaktiven Elemente":**
1. Primary-CTA-Flächen: „Session starten" / „Start"·„Pause" (PrimaryButton)
2. Fortschrittsbogen des CountdownRings (Statement-Piece, D-57)
3. Selektierte Pills (PresetSelector, SensitivitySelector, Min-Dauer-Adjust)
4. Aktiver NavigationBar-Indikator (Lime-Pill) 
5. Notification: `setColor`-Akzent + colorisierte Lime-Vollfläche in Overtime (D-52)

Alles andere (inaktive Pills, Ghost-Buttons, Icons, Labels) ist Weiß/Blue-Grey/Near-Black.

### Kit-Farbtoken (`FlowtimerColors`-Rewrite; gemessen laut KIT-ANALYSE.md, außer gekennzeichnete Ableitungen)

| Token (Name) | Wert | Quelle | Usage |
|---|---|---|---|
| `AccentLime` | `#DFFE24` | gemessen | Siehe Reservierungsliste; Notification-Akzent (ersetzt v1.0 `#DFFF2F`!) |
| `LimeSoft` | `#E6FB5E` | gemessen | Countdown-Ziffern (Screen-3-Messung „Lime-Ziffern-Display") |
| `LimeSofter` | `#E2F68B` | gemessen | Verlaufsstufen-Reserve (Konsum ab Phase 7) |
| `LightBlue` | `#B7D0F9` | gemessen | Timer-Screen-Hintergrund (D-54) |
| `BlueWhite` | `#E3EBF5` | gemessen | Scaffold-Hintergrund (Settings, Verlauf, Karten-Ground) |
| `BlueWhiteDeep` | `#DBE9FF` | gemessen | Flächen-Variante (Reserve) |
| `BlueWhiteSoft` | `#E9F2FF` | gemessen | Flächen-Variante (Reserve) |
| `BlueGrey` | `#A4B4CE` | gemessen | Track-Kreis des Rings (D-58), inaktive Ringe, Divider/Hairlines |
| `PureWhite` | `#FDFDFD` | gemessen | Karten, Pills, NavigationBar-Fläche |
| `Ink` | `#0D0E10` | gemessen | Primärtext, schwarze Pills, Text auf Lime |
| `InkSurface` | `#1B1B1B` | gemessen | Near-Black-Kontrastkarten (Phase-6-Detail-Karte) |
| `InkSurfaceSoft` | `#1E1E1F` | gemessen | Kontrastflächen-Variante |
| `InkMuted` | `#5C6B87` | **abgeleitet** (BlueGrey abgedunkelt) | Sekundärtext — Kit hat keinen gemessenen Sekundärtext-Token; Kontrast ≈ 5.3:1 auf `PureWhite` ✓, ≈ 4.4–4.5:1 auf `BlueWhite` (an der WCAG-Grenze — betroffene Nutzung: Empty-State-Body; bei F-3-Re-Messung prüfen, ggf. eine Stufe abdunkeln) |
| `GradientLime` | `#E6F940` | gemessen | Onboarding-Gradient Start (Deklaration jetzt, UI-Bau Phase 8) |
| `GradientBlue` | `#E6F0FF` | gemessen | Onboarding-Gradient Ende (dito) |

**Abgeleitete Rollen (Kompositions-Ebene):** `Background = LightBlue` (Timer-Tab), `ScaffoldBackground = BlueWhite`, `Surface = PureWhite`, `ContrastSurface = InkSurface`, `Primary = AccentLime`, `OnPrimary = Ink`, `TextPrimary = Ink`, `TextSecondary = InkMuted`, `Track = BlueGrey`.

### M3 `lightColorScheme`-Mapping (neu in `FlowtimerTheme` — verpflichtend, Constraint 7)

```kotlin
private val KitLightColors = lightColorScheme(
    primary = AccentLime,            // DFFE24
    onPrimary = Ink,                 // 0D0E10
    primaryContainer = LimeSoft,     // E6FB5E
    onPrimaryContainer = Ink,
    secondary = BlueGrey,            // A4B4CE
    onSecondary = Ink,
    secondaryContainer = AccentLime, // DFFE24 → NavigationBarItem-Indikator = Lime-Pill
    onSecondaryContainer = Ink,      // aktiver Tab: Icon+Label Near-Black
    tertiary = LimeSoft,             // E6FB5E
    onTertiary = Ink,
    background = BlueWhite,          // E3EBF5
    onBackground = Ink,
    surface = PureWhite,             // FDFDFD
    onSurface = Ink,
    surfaceVariant = BlueWhite,
    onSurfaceVariant = InkMuted,     // inaktive Tabs/sekundäre M3-Texte, lesbar
    surfaceContainer = PureWhite,    // → NavigationBar-Fläche wird weiß
    surfaceContainerHigh = PureWhite,
    outline = BlueGrey,              // Divider/Borders in M3-Komponenten
    outlineVariant = BlueGrey.copy(alpha = 0.4f),
    error = Color(0xFFB3261E)        // Platzhalter bis Phase-7-Festlegung
)
```

Eigene Composables lesen weiterhin die CompositionLocals; M3-Komponenten bekommen durch das Scheme korrekte Kit-Farben ohne Per-Use-Overrides. `FlowtimerTheme` wrappt künftig `MaterialTheme(colorScheme = KitLightColors) { CompositionLocalProvider(...) { content() } }`.

**Kontrast-Notizen (Checker-relevant):** `Ink` auf `AccentLime` ≈ 16:1 ✓; `Ink` auf `LightBlue`/`BlueWhite` ≈ 11–12:1 ✓; `InkMuted` auf `PureWhite` ≈ 5.3:1 ✓. **Bewusster Kit-Stil-Bruch:** Countdown-Ziffern `LimeSoft #E6FB5E` auf `LightBlue #B7D0F9` ≈ 1.4:1 — kit-authentisch (Screen 3), nur für das 72 sp/Black-Display-Element zulässig; visueller Emulator-Check ist Pflicht (siehe Flags).

---

## Copywriting Contract

| Element | Copy |
|---------|------|
| Primary CTA | **„Session starten"** (bestehender String `session_start`) |
| Sekundäre CTAs | „Start" / „Pause" (`action_start`/`action_pause`), „Skip" (`action_skip`), „Nächster Satz" (`action_next_set`), **„Zurücksetzen"** (NEU als String — ersetzt den aktuell hardcodierten Literal „Reset" in `TimerScreen.kt`; alle Controls künftig ausschließlich über String-Ressourcen, keine Inline-Literale mehr) |
| Tab-Labels | **„Timer"** / **„Verlauf"** (NEU: `tab_timer`, `tab_history`) |
| Empty state heading | **„Noch keine Sessions"** (Verlauf-Tab, D-56 — finales Kit-Empty-State-Design, kein Wegwerf-Interim) |
| Empty state body | **„Starte auf dem Timer-Tab deine erste Session — nach dem Beenden erscheint sie hier in deiner Übersicht."** (next step enthalten) |
| Error state | **Keine Fehler-UI in Phase 4.** Offline-App ohne Netzwerkfehler; Sound-Import-Fehler bleibt still best-effort (D-28, unverändert) |
| Destructive confirmation | — (keine destruktiven Aktionen in Phase 4; Löschen-Flow + Bestätigungs-Copy folgt in Phase 7) |
| Bestehende Settings-Texte | unverändert (`settings_title`, `settings_sound`, `settings_sensitivity`, `settings_min_duration`, Hints, Sensitivitäts-Levels) |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| nicht anwendbar | — | Natives Android-Projekt ohne Web-Component-Registry. Alle UI-Assets lokal gebundelt (Satoshi-OTFs aus `satoshi/`, Icon-XMLs handgeschrieben) — konsistent mit der Offline-Doktrin (kein INTERNET-Permission). Neue Gradle-Deps (Room 3.0.1, KSP 2.3.11, Room-Gradle-Plugin) sind Build-Stack aus `.planning/research/STACK.md`, kein UI-/Registry-Risiko |

---

## Komponenten-Vertrag (Phase-4-Inventory)

Alle Bestands-Komponenten werden auf Kit-Tokens umgestellt — **Namen und Layout bleiben, Werte/Colors/Typo tauschen** (D-54: Voll-Restyle bei erhaltenem v1.0-Layout).

| Komponente | Vertrag |
|---|---|
| **CountdownRing** (Statement-Piece, D-57/D-58) | Geometrie siehe eigener Abschnitt unten. Ring-Box **260 dp** (Layout eingefroren), Stroke **20 dp** (≈ 7.7 % des Durchmessers — Kit-Referenz `design_screen_2.png` misst ~8 %), Progress-Bogen `AccentLime #DFFE24`, Track-Vollkreis `BlueGrey #A4B4CE` („dezenter heller Track", Blau-Grau-Tonalität der Kit-Flächen), `StrokeCap.Round`, Start 12 Uhr, Bogen schrumpft mit verbleibender Zeit (**Semantik unverändert** — Engine-Blacklist, Kriterium 3). Spring-Animation bleibt (`DampingRatioNoBouncy`, `StiffnessMediumLow`). „Set läuft"-Zustand: voller Lime-Bogen (D-41, recolored); Overtime: Bogen leer |
| Countdown-Ziffern | `FlowtimerTypography.hero` (72 sp/Black, `LimeSoft`), feste Ziffernbreite gemäß Typography-Sektion; Overtime-Anzeige „+m:ss" in **`Ink #0D0E10`** (abgeleitete Entscheidung — Kit kennt keinen Overtime-Zustand; Lime-auf-Hellblau wäre vom Normalzustand nicht unterscheidbar, der laute Lime-Alarm-Moment lebt in der colorisierten Notification weiter, D-52). Farbwechsel weiterhin animiert (`animateColorAsState`) |
| **PrimaryButton** | `AccentLime`-Fläche, `Ink`-Text, Pill (999), 56 dp hoch, Label 16 sp Bold, Satoshi — hex getauscht `#DFFF2F`→`#DFFE24` |
| **GhostButton** → Kit-White-Pill | **Weiße** Pill `PureWhite #FDFDFD` OHNE Border, Text/Icon `Ink`, 56 dp (Skip/Next Set/Reset/Beenden). Angelehnt an Screen-3-White-Pills; Klassenname bleibt (Doc-Comment aktualisieren) |
| **PresetSelector / SensitivitySelector / AdjustPills** | Unselektiert: `PureWhite`-Pill, Text `Ink` 60 % (bzw. `InkMuted`), 40 dp hoch. Selektiert: `AccentLime`-Fläche, `Ink`-Text, ohne zusätzliche Border (Lime-Reserve-Punkt 3) |
| **Set-Counter** („Set 2 · 90 s") | Kit-Black-Pill (Screen-1-Muster „schwarze Pill-Highlights"): `Ink #0D0E10`-Pill, Text `PureWhite`, Label 14 sp Medium — reiner Token-Restyle am bestehenden Platz, kein Layout-Umbau |
| **„Set läuft"-Slot** | Reservierter Slot (D-41) bleibt; Text `Headline` 24 sp Bold in `Ink` ( Lime wäre auf Hellblau illegibel — 1.4:1) |
| **SettingsScreen** (FINALER Kit-Look, D-55) | Hintergrund `BlueWhite #E3EBF5`; jede Sektion (Sound, Sensitivität, Min-Dauer) als `PureWhite`-Card, Radius 24 dp, Padding lg (24) / horizontal base (16), flach (Elevation 0); Sektions-Labels `LabelSmall` 12 sp Medium UPPERCASE `InkMuted`; Back-Icon + Titel `Headline` in `Ink` — Back-Icon mit `contentDescription = "Zurück"` (Accessibility, verpflichtend); Action-Buttons als `PureWhite`-Pills mit `Ink`-Text (bisher Outline-Transparent); Adjust-Pills weiß mit `Ink`. Card-Liste statt freier Spalten = die finale Optik, keine spätere Umbau-Phase |
| **Bottom-Navigation-Skeleton** (NEU) | M3 `NavigationBar` mit 2 `NavigationBarItem`s (`enum AppTab { Timer, History }`, `rememberSaveable`); `containerColor` via `surfaceContainer = PureWhite`; aktiv: Lime-Indikator-Pill + `Ink` Icon/Label; inaktive: `InkMuted`. Icons: `ic_tab_timer` (Outline-Uhr, Material-Symbols „schedule"-Äquivalent), `ic_tab_history` (Outline-Verlauf/„history"), 24 dp, 2 dp Stroke. Labels immer sichtbar (`alwaysShowLabel`-Default), `LabelSmall`. Kein Nav-Framework |
| **HistoryPlaceholder** (NEU, D-56) | Finales Kit-Empty-State auf `BlueWhite`: zentriertes Outline-Icon (`ic_tab_history`, 48 dp, `BlueGrey`) + Heading „Noch keine Sessions" (`Headline 24 Bold`, `Ink`) + Body (`Body 16/400`, `InkMuted`) — Phase 7 baut die echte Liste exakt hierauf |
| **MainActivity-Surface** | Hardcoded `PrimaryBlack` entfällt → `FlowtimerColors.Background` (`LightBlue`) bzw. `colorScheme.background` je Kontext; Scaffold-Struktur: Content-Fläche + `NavigationBar` als Bottom-Bar, Edge-to-Edge dahinter |

### Fortschrittsring — exakte Geometrie (D-57/D-58, Referenz `design_screen_2.png`)

- Durchmesser: **260 dp** (Box-Size bleibt, D-54 Layout-Freeze)
- Stroke: **20 dp** für Track UND Progress (Track 360°, Progress = `progress × 360°`, beide `StrokeCap.Round`, Inset `stroke/2` wie bestehende Implementierung)
- Track: `BlueGrey #A4B4CE` — Ring bleibt als voller Kreis sichtbar, auch bei wenig Fortschritt (D-58)
- Progress: `AccentLime #DFFE24` — der dicke Lime-Ring ist das Statement-Piece; er führt das Lime-Budget des Screens
- Zustände: Rest läuft = schrumpfender Lime-Bogen; „Set läuft" (ablegen) = voller Lime-Bogen; Overtime = leerer Track

---

## System-Bars, Edge-to-Edge & Notification

| Fläche | Vertrag |
|---|---|
| Manifest | `android:forceDarkAllowed="false"` ergänzen (D-51, Light-only-Schutz); `allowBackup` UNBERÜHRT (POL-01, Phase 9) |
| Status-Bar | Edge-to-Edge aktiv (`enableEdgeToEdge()` o. ä.), transparenter Scrim über `LightBlue`, **dunkle Icons** (`isAppearanceLightStatusBars = true` bzw. `SystemBarStyle.light`) — kein Weiß-auf-Blau-Rest aus v1.0 |
| Navigation-Bar (System) | Gleiches Light-Styling, dunkle Icons/Gesture-Hint; kein `values-night`-Gegenstück |
| Notification (D-52/D-53) | `setColor` = `#DFFE24` (Konstante auf Kit-Lime umstellen); Overtime-Phase weiterhin `setColorized(true)` mit Lime-Vollfläche — der eine laute Alarm-Moment. Hintergrund folgt weiter dem Gerät-Theme (System-Rendering, kein RemoteViews). **KEIN Channel-Eingriff** (`timer_channel` inkl. Settings unverändert) |
| Window-Hintergrund | `themes.xml`/`colors.xml`: Window-Background auf `#B7D0F9` angleichen (kein Dark-Flash beim Kaltstart) |

---

## Interaction Contract

- **Tab-Wechsel:** state-basiert (`enum AppTab`), kein Animations-Requirement über M3-Defaults hinaus; aktiver Tab überlebt Prozess-Wiederherstellung (`rememberSaveable`). System-Back auf dem Verlauf-Tab führt zum Timer-Tab (abgeleitete Empfehlung — FLAG F-5), Back auf Timer beendet die App (Default).
- **Zero-Tap-Loop unverändert** (Kriterium 3): `TimerEngine`/`TimerService`/`MotionDetector` sind von jeglicher Änderung ausgeschlossen (Blacklist); nach dem Austausch läuft der manuelle v1.0-UAT (ablegen = Set, aufheben = Rest) erneut. Der Ring-Restyle ist rein visuell — Parameter wie `progress`-Semantik, Startwinkel, Tick-Verhalten bleiben unverändert.
- **Animationen (Bestand bleibt):** Ring-Spring (`NoBouncy`/`StiffnessMediumLow`), Zeit-Farbwechsel-Animation. Neue Animationen in Phase 4: keine.
- **Touch-Targets:** ≥ 48 dp überall (M3-Defaults + bestehende 40-dp-Pills innerhalb OutlinedButton-Minziel).
- **Portrait-Lock** und Single-Activity bleiben (kein struktureller Eingriff).

---

## Deliverable: BRAND-SYSTEM.md-Neubau (DESIGN-03)

`design/BRAND-SYSTEM.md` wird in dieser Phase komplett neu gefasst und ist ab dann die verbindliche Token-Quelle. Struktur des Neubaus (Plant-Referenz):

1. **Lizenz & Herkunft** — Satoshi © Indian Type Foundry (Fontshare), kommerzielle Nutzung + Bundling erlaubt, Quelle `satoshi/` (D-46)
2. **Farbtokens** — die komplette Kit-Tabelle dieser Spec (gemessen vs. abgeleitet gekennzeichnet) inkl. 60/30/10-Vertrag und Lime-Reservierungsliste
3. **Typografie** — Satoshi-Skala (Tabelle oben), feste Ziffernbreiten-Regel (D-49)
4. **Spacing / Radien / Elevation** — Scale oben; Radien: `pill = 999`, `card = 24 dp`, `floating = 32 dp` (Kit-Schätzung — gegen Referenz-PNGs verifizieren, FLAG F-4); Elevation 0 (flaches Kit, Trennung über Farbe statt Schatten; optional Hairline `BlueGrey` 40 %)
5. **Komponenten-Tokens** — Ring-Geometrie, Button-/Pill-/Card-/NavigationBar-Spezifikationen dieser Spec
6. **System-Bars & Notification-Akzent** — Light-only-Regel, `#DFFE24`
7. **Offenpunkte aus KIT-ANALYSE.md — geschlossen:** #1 Screen-3-Texte (Verifikation, FLAG F-3), #2 Typografie → Satoshi, #3 Token-Set → dieses Dokument, #4 Dark-Mode → Light-only (D-51)

---

## Offene Punkte / Flags (abgeleitete Entscheidungen — zur Verifikation, keine User-Rückfrage möglich)

| # | Flag | Empfehlung |
|---|---|---|
| F-1 | **Kontrast Lime-Ziffern:** `LimeSoft #E6FB5E` auf `LightBlue #B7D0F9` ≈ 1.4:1 — kit-authentisch (Screen 3), aber unter jedem WCAG-Wert | Beibehalten für das 72 sp/Black-Display (rein dekorativ-groß); verpflichtender visueller Emulator-Check. Falls unlesbar: Fallback `Ink #0D0E10` für die Ziffern, Lime bleibt dem Ring/CTA vorbehalten. Phase 6 kann eine Kontrastfläche hinter den Ziffern ergänzen |
| F-2 | **Overtime-Ziffern in Near-Black** ist abgeleitet (Kit hat keinen Overtime-Zustand) | Wie spezifiziert; der Lime-Alarm-Moment lebt in der colorisierten Notification (D-52). In Phase 6 mit Layout-Freiheit neu bewerten |
| F-3 | **Screen-3-Texte** (KIT-ANALYSE Offenpunkt #1): Bildanalyse lieferte Kandidaten (Karten-Felder wirken „Workout/Task/Scheduled/Duration/Time"-artig, CTA „Mark as completed"-artig) — halluzinationsgefährdet, NICHT als final behandeln | In Phase 4 gegen `design_screen_3.png` verifizieren und verbatim ins BRAND-SYSTEM übernehmen (DESIGN-03); Flowtimer-Texte (deutsch) bleiben davon unberührt — Kit-Texte sind nur Struktur-Referenz |
| F-4 | **Radien 24/32 dp + Stroke-Maß 20 dp** sind aus den Referenz-PNGs abgeleitet (Screens sind 1070×2190 @~3x) | Beim Implementieren einmal gegen `design_screen_2.png`/`design_screen_3.png` messen; Toleranz ±2 dp |
| F-5 | **Back-Verhalten Verlauf-Tab** (→ Timer-Tab statt App-Exit) ist nicht durch User-Entscheid gedeckt | Wie empfohlen umsetzen (`BackHandler`), im Plan als kleine Entscheidung vermerken |
| F-6 | **`InkMuted #5C6B87`** ist der einzige nicht-gemessene Gebrauchs-Token (Kit ohne Sekundärtext-Messwert) | So ins BRAND-SYSTEM mit „abgeleitet"-Kennzeichnung; May be re-measured bei Screen-3-Textverifikation (F-3) |
| F-7 | **Destructive-Farbe** offen (Phase 7, Session löschen) | M3 `#B3261E` als Platzhalter im Scheme; final in Phase 7 festlegen |

**Kein Blocker:** Alle kontraktkritischen Werte sind durch D-46..D-58, KIT-ANALYSE-Messungen oder explizite Defaults determiniert.

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS (FLAG: Back-Icon-Accessibility — oben als verpflichtend aufgenommen)
- [x] Dimension 3 Color: PASS (FLAG: InkMuted-Kontrast-Claim korrigiert, ≈ 4.4–4.5:1 auf BlueWhite an der Grenze)
- [x] Dimension 4 Typography: PASS (6 Größen / 4 Gewichte — D-47/D-48-locked, Abweichung vom Template-Default dokumentiert)
- [x] Dimension 5 Spacing: PASS (FLAG: `md = 12 dp` Legacy-Layout-Token — in Phase 6 auf 8/16 konsolidieren)
- [x] Dimension 6 Registry Safety: PASS (natives Offline-Projekt, keine Registry)

**Approval:** approved (gsd-ui-checker, 2026-08-15 — 6/6 Dimensionen, 0 Blocker, 3 nicht-blockierende Empfehlungen eingearbeitet)
