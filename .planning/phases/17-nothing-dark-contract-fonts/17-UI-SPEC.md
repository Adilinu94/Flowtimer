---
phase: 17
slug: nothing-dark-contract-fonts
status: approved
reviewed_at: 2026-10-10
shadcn_initialized: false
preset: none
created: 2026-10-10
---

# Phase 17 — UI Design Contract

> Visual- und Interaktions-Vertrag für Phase 17 „Nothing Dark Contract + Fonts". Erzeugt von gsd-ui-researcher, verifiziert durch gsd-ui-checker. Consumiert von gsd-planner, gsd-executor, gsd-ui-auditor. Ersetzt die Token-Tabellen aus `04-UI-SPEC.md` (Kit-Light/Lime/Satoshi) für den Dark-Mode; Light-Werte bleiben interim und gehören Phase 21.

**Quellen-Basis (vorausgewertet, keine Rückfrage nötig):**
- `.planning/REQUIREMENTS.md` ND-DARK-01..04, ND-TYPE-01..04 — Zitate in den Sektionen
- `.planning/PROJECT.md` v3.0-Entscheid (Nutzer 2026-10-10): Dark-first, Doto-Timer ja, Glas verbessert behalten, Zero-Tap-Loop unverändert, 4 Tabs bleiben
- `nothing-design/references/tokens.md` + `components.md` + `platform-mapping.md` (Skill v3.0.0) — alle Hex-/Skalen-Werte unten sind daraus verifiziert, nicht geraten
- Codebase-Scout: `ui/theme/` (5 Dateien), `res/font/` (4 Satoshi-OTFs), `themes.xml` + `values-v29`, `colors.xml`, `CountdownRing.kt`, `RollingNumber.kt`, `GlassSurface.kt`, `AmbientBackground.kt`, 85 Lime-Matches, 21 GlassSurface-Matches, 17 Satoshi-Matches
- Vorgänger-Vertrag `04-UI-SPEC.md` (approved) — dieser Vertrag ersetzt seine Farb-/Typo-/Spacing-Tabellen im Dark-Mode

**Was dieser Vertrag deckt:** Token-Layer-Neubau (Farben, Fonts, Typo-Skala, Spacing, Radien, M3-Mapping), Font-Bundling (Doto/Grotesk/Mono, Satoshi-Entfernung), Splash-/System-Bar-Dark-Regeln, CountdownRing-Default-Swap, AmbientBackground-Entfernung (Gradient-Verbot), Notification-Akzent-Weiß via Konstanten-Rename, Glas-Audit-Umfang + Glas-Ziel-Tokens (deklariert, Umsetzung Phase 20).
**Was er NICHT deckt:** siehe Phasen-Grenze unten (Phasen 18–21).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | **none** — natives Android, kein Web-Frontend/keine Registry |
| Preset | not applicable |
| Component library | **Jetpack Compose Material3** (BOM 2026.06; `NavigationBar`, `Surface`, `Scaffold`, `Switch`, `TextField`); Custom-Canvas für Ring/Segment-Balken (Präzedenz `CountdownRing.kt`) |
| Icon library | **Bestand:** hand-gebundene Outline-Vektor-XMLs (`res/drawable/`, 2 dp Stroke). **Ziel (deklariert, umgesetzt Phasen 18–20):** Monoline 1.5 px, no fill, Round caps/joins, Farbe erbt Textfarbe (tokens.md §5). Kein Icon-Redraw in Phase 17 |
| Font | **Doto** (Display, 36 sp+ only) + **Space Grotesk** (UI) + **Space Mono** (Daten/Labels, ALL CAPS). Alle OFL-lizenziert (Google Fonts), **lokal gebundelt in `res/font/`** — kein INTERNET-Permission (Offline-Doktrin). Satoshi wird vollständig entfernt (ND-TYPE-04) |
| Theming-Architektur | CompositionLocals (`LocalFlowtimerColors`, Typo-/Spacing-/Radius-Objekte) bleiben als Mechanismus erhalten; **Feldnamen und Werte werden auf Nothing-Vokabular umgestellt** (Mapping-Tabellen unten) + M3-`darkColorScheme`-Neubau. Light-Scheme kompiliert mit Interim-Werten weiter (Phase 21 finalisiert) |
| Dark Mode | **Dark-only in dieser Phase.** `FlowtimerTheme(isDark = true)` ist der verifizierte Pfad; der `isDark=false`-Pfad + Settings-Toggle bleiben funktional, bekommen aber kein Redesign (Phase 21) |

**Font-Declaration (Skill-Workflow Schritt 1; Dateimetadaten am 2026-10-16 korrigiert):** Doto Variable (wght 100–900, interner Default 900, ROND 0–100; verwendet werden explizit 500/600; 1 TTF), Space Grotesk 400 + 500 (2 TTFs), Space Mono 400 + 700 (2 TTFs). 5 Dateien, keine Italics, keine weiteren Schnitte. Family-XMLs: `doto_family.xml`, `grotesk_family.xml`, `mono_family.xml`; Compose referenziert die TTFs direkt.

---

## Spacing Scale

Nothing 8-px-Basis (tokens.md §3). `md = 12 dp` aus 04-SPEC entfällt endgültig (dort bereits als Legacy markiert); alle Werte Vielfache von 4 (2 dp nur optisch):

| Token | Value | Usage |
|-------|-------|-------|
| xxs | 2 dp | Optische Korrekturen only (Dot-Gaps, Segment-Gaps sind 2 px) |
| xs | 4 dp | Icon-zu-Label-Gaps, enges Innen-Padding |
| sm | 8 dp | Komponenten-Innenabstand |
| md | 16 dp | Standard-Padding, Element-Gaps (ersetzt altes `base`) |
| lg | 24 dp | Gruppen-Trennung |
| xl | 32 dp | Sektions-Abstände |
| xxl | 48 dp | Major Section Breaks; Hero-Atemraum unten |
| xxxl | 64 dp | Page-Level-Rhythmus |
| xxxxl | 96 dp | Hero-Atemraum (Doto-Hero zu Content) |

**Migration:** `FlowtimerSpacing.md (12)` entfällt — Call Sites auf `sm` (8) oder `md` (16) mappen (nächster Nachbar, kein Mittelwert). Alle anderen Namen bleiben, Werte identisch.

**Exceptions (bewusst, keine Spacing-Tokens):**
- Touch-Targets ≥ **48 dp** überall (unverändert, `FlowtimerSize.touchTarget`)
- Primary-CTA-Höhe **56 dp** (bleibt; erfüllt Nothing-Minimum 44 dp)
- Segmented-Control-Höhe 36–44 dp, Pill-Visual 40 dp mit 48-dp-Hit-Area (Muster bleibt)
- Segment-Balken-Gaps **2 px**, Dot-Grid 12–16 px (werden Phase 18)

## Radien (ergänzt Spacing — Nothing Anti-Pattern-Regel)

| Token | Value | Usage |
|-------|-------|-------|
| technical | 4 dp | Technische Elemente, Chips (eckig) |
| compact | 8 dp | Kompakte Container, Dropdowns, Inputs |
| card | 16 dp | Cards, Dialoge, Bottom-Sheets (ersetzt alte 24 dp) |
| pill | 999 dp | Buttons, Segmented-Active, Pills |

**Migration:** `FlowtimerRadius.xs (8)` → `compact`, `sm (12)` → `compact` oder `card` (nächster Sinnträger), `card (24)` → `card (16)`, `floating (32)` → **entfällt** (Modals nutzen `card`), `pill` bleibt. Keine Ad-hoc-`RoundedCornerShape` an Call Sites (Shape-Lock bleibt).

---

## Typography

**Regel-Budget (tokens.md §2.2, ND-TYPE-03):** pro Screen max 3 Größen + 2 Weights; Labels immer Space Mono ALL CAPS 11–12 sp. Der Token-Layer stellt 10 Rollen + 1 Action-Rolle; Phasen 18–20 setzen das Budget pro Screen durch.

| Role | Font | Size | Weight | Line Height | Tracking | Usage |
|------|------|------|--------|-------------|----------|-------|
| displayXl | Doto | 72 sp | SemiBold 600 | 1.0 (72 sp) | −2.16 sp (−0.03 em) | Rest-Countdown-Hero (ND-TYPE-01: 72–96 sp) |
| displayLg | Doto | 48 sp | Medium 500 | 1.05 (50 sp) | −0.96 sp (−0.02 em) | Stat-Heroes (Streak, DONE-Stats) |
| displayMd | Doto | 36 sp | Medium 500 | 1.1 (40 sp) | −0.72 sp (−0.02 em) | Section-Heroes; FLOOR für Doto (nie darunter) |
| heading | Space Grotesk | 24 sp | Medium 500 | 1.2 (29 sp) | −0.24 sp (−0.01 em) | Screen-/Sektions-Titel |
| subheading | Space Grotesk | 18 sp | Medium 500 | 1.3 (23 sp) | 0 | Unter-Titel |
| body | Space Grotesk | 16 sp | Regular 400 | 1.5 (24 sp) | 0 | Fließtext |
| bodyStrong | Space Grotesk | 16 sp | Medium 500 | 1.5 (24 sp) | 0 | Hervorgehobener Fließtext/Werte (einzige 500-Nutzung im Body) |
| bodySm | Space Grotesk | 14 sp | Regular 400 | 1.5 (21 sp) | +0.14 sp (+0.01 em) | Sekundärer lesbarer Text |
| caption | Space Mono | 12 sp | Regular 400 | 1.4 (17 sp) | +0.48 sp (+0.04 em) | Timestamps, Metadaten, Footnotes (nicht ALL CAPS Pflicht) |
| label | Space Mono | 11 sp | Bold 700 | 1.2 (13 sp) | +0.88 sp (+0.08 em) | **Immer ALL CAPS** — Instrument-Labels, Sektions-Labels (Bottom-Nav: siehe Nav-Icon-Hinweis unten) |
| action | Space Mono | 13 sp | Bold 700 | 1.2 (16 sp) | +0.78 sp (+0.06 em) | **Immer ALL CAPS** — Button-Texte, Segment-Texte (einzige Ausnahme von der Skala, aus components.md §2/§8) |

**Alte→neue Migration (mechanisch, kein Layout-Umbau):**

| Alt (`FlowtimerTypography`) | Neu | Anmerkung |
|---|---|---|
| `hero` (84, Black, tnum) | `displayXl` | REST-Countdown + DONE-Hero = Hero-Momente ✓ |
| `stat` (56, Bold, tnum) | `displayLg` | Numerals bleiben Dot-Matrix bis Phase 18/19 sie pro Screen zuordnen |
| `h1` (40, Bold, tnum) | `displayMd` | Nicht-Hero-Texte (z. B. Übungsnamen) mit `TODO-NOTHING-19` flaggen → Phase 19 ordnet sie Grotesk zu |
| `h2` (24, Bold) | `heading` | Weight 700→500 (Nothing: Regular + Medium only für Grotesk) |
| `body` (16, 400) | `body` | Nur Family-Swap Satoshi→Grotesk |
| `bodyLarge` (16, 500) | `bodyStrong` | Nur Family-Swap |
| `caption` (14, 500) | **Regel:** Metadaten → `caption` (Mono 12); lesbarer Zweit-Text → `bodySm` (Grotesk 14). Jede Call Site einmalig klassifizieren | Größte manuelle Entscheidung dieser Phase |
| `smallLabel` (12, 500) | `label` (Mono 700, 11 sp, UPPERCASE erwingen) | Caller-seitiges Uppercase bleibt, wird aber Pflicht |
| Button-/Segment-Texte (diverse) | `action` | Mechanisch, Formen/Flächen erst Phase 20 |

**tnum-Entfernung:** `fontFeatureSettings = "tnum"` entfällt überall — Space Mono und Doto sind von Bauart festbreitend. Einmaliger Emulator-Check: Doto-Countdown 60 s laufen lassen, kein horizontales Jitter (Fallback: `letterSpacing = 0`, im Plan vermerken).

**Betroffene Hero-Call-Sites (Doto-Swap en miniature — Schriftwechsel only, kein Layout):** `SessionScreen.kt` REST-Countdown (~Z. 899 `hero.copy(...)`) und WORK/DONE-Styles (~Z. 650, 695, 1111) rendern nach dem Swap automatisch Doto; Balken/Einheit/Layout dazu gehören Phase 18.

---

## Color

### 60/30/10-Vertrag (ND-DARK-01, ND-DARK-02)

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60 %) | `#000000` (Black, OLED) | Screen-Floor, Scaffold, System-Bars — ununterbrochenes Schwarz |
| Secondary (30 %) | `#111111` (Surface) + `#1A1A1A` (SurfaceRaised) + `#222222`/`#333333` (Border/BorderVisible) | Erhöhte Flächen, Divider, technische Borders — Trennung über Border, nie über Schatten |
| Accent (10 %) | `#FFFFFF` (TextDisplay = Weiß-Signal) | siehe Reservierungsliste — das EINZIGE Signal im Normalzustand |
| Interrupt | `#D71921` (InterruptRed) | Overtime, Fehler, destruktive Aktionen — nie Dekor (ND-DARK-03) |
| Daten-Status | `#4A9E5C` Success / `#D4A843` Warning / `#D71921` Bad | Nur auf den **Wert selbst** (Zahl/Pfeil), nie auf Hintergründe/Labels (ND-DARK-04). Tokens deklariert, Anwendung Phasen 18–19 |

**Weiß-Signal reserviert für — exhaustiv:**
1. Primary-CTA-Fläche (weiße Pill, schwarzer Text)
2. Countdown + Fortschritt im Normalzustand (Doto-Numerals + Track-Füllung weiß)
3. Aktiver Nav-Zustand (weißer Dot hinter dem Glyphen) — siehe Hinweis unten
4. Aktives Segment in Segmented Controls (invertiert: weiß bg/schwarz Text)
5. Notification-`setColor`-Akzent (weiß; Overtime-Vollfläche rot erst Phase 20)

**Rot reserviert für — exhaustiv:** Overtime-Phase (Numerals + Balken), Fehler-States (Border + `[FEHLER: …]`), destruktive Aktionen (Border + Text). Phase-17-Gate: Screenshots aller 4 Tabs im Normalzustand enthalten **null Rot**; Overtime-Screenshot enthält Rot.

### Bottom-Nav: Icon-only (Nutzerentscheid 2026-10-19)

Die vier Tabs zeigen **nur Icons**, keine Textzeile. Grund: der deutsche Name
„Fortschritt" braucht in der Label-Rolle (Space Mono Bold 11 sp + 0,88 sp
Tracking) 83,7 dp, die Tab-Spalte bietet 72 dp — der Name wurde mitten im
Wort abgeschnitten. Ein Sicht-Text war mit dem Label-Contract nicht
darstellbar; die Icon-only-Variante löst den Konflikt und erfüllt
ND-DARK-02 (Weiß als einziges Signal) sauberer.

| Aspekt | Festlegung |
|---|---|
| Auswahl-Zustand | Weißer **Dot** (44 dp) hinter dem aktiven Glyphen, Glyphe schwarz. Kein gefüllter Block, keine Textzeile. |
| Inaktive Tabs | Glyphe `TextSecondary`, kein Hintergrund. |
| Namen | Nur noch als Accessibility-Beschriftung des fokussierbaren Tab-Knotens (`contentDescription`), nicht als sichtbarer Text. Die Tab-Namen selbst sind unverändert. |
| Glyphen | `ic_tab_home` (Haus), `ic_tab_exercises` (Hantel), `ic_tab_build` (Planzeilen + Plus), `ic_tab_progress` (Balkendiagramm). 28 dp, 2 dp Stroke, runde Enden, kein Fill. |
| Maße | Item 56 × 48 dp (Trefferfläche ≥ 48 dp), Pill gesamt 248 dp statt 344 dp — auf einem 392-dp-Screen ist das eine deutliche Entlastung (Nutzerentscheid 2026-10-20: „Pill ist viel zu breit, Symbole größer"). |
| Rail (≥ 600 dp) | Identische Anatomie und identischer Auswahl-Dot, damit beide Layouts nicht auseinanderlaufen. |
| Tab-Anzahl | Unverändert 4 (V3 §0.2). |

### Home-Kopfzeile (Nutzerentscheid 2026-10-20)

| Aspekt | Festlegung |
|---|---|
| Begrüßung | Entfällt. „Guten Morgen / Guten Tag / Guten Abend" war eine eigene Zeile ohne Information — der Tag stand darunter. Die drei Strings sind aus `strings.xml` und `values-de/strings.xml` entfernt. |
| Datum | Eine Zeile, Mono-CAPS-Label (11 sp, Tracking), `TextSecondary`. Kein 24-sp-`heading` mehr — der Header war die größte Typografie der Seite, obwohl er nur ein Datum trug. Entspricht der Phase-19-Vorgabe „Datum/Fakt in Mono-Caps (kein Greeting)". |
| Einstellen-Symbol | Zahnrad ohne Glasfläche, 48-dp-Trefferfläche, 24-dp-Glyphe, `contentDescription` unverändert. Der Glaskreis war eine zweite Fläche direkt neben den Karten darunter. |

### Nothing-Dark-Token (`FlowtimerColors`-Rewrite; alle Werte aus tokens.md verifiziert)

| Token (neu) | Wert | Ersetzt (alt, Dark-Wert) |
|---|---|---|
| `Black` | `#000000` | `LightBlue` (#08090B Stage), `BlueWhiteSoft` (#101114), `Background`, `ContrastSurface` (#08090B) |
| `Surface` | `#111111` | `BlueWhite` (#15171B), `InkSurface` (#15171B), `BentoInk` (#15171B), `Surface` (#22252B), `ScaffoldBackground` (#15171B) |
| `SurfaceRaised` | `#1A1A1A` | `BlueWhiteDeep` (#22252B), `InkSurfaceSoft` (#22252B) |
| `Border` | `#222222` | `Track` (#3A3F49 Hair) — Divider in Listen (dekorativ) |
| `BorderVisible` | `#333333` | — (neu; intentionale Borders, Wireframe-Linien, M3-`outline`) |
| `TextDisabled` | `#666666` | — (neu; nur Disabled + Deko, Regel s. Kontrast-Tabelle) |
| `TextSecondary` | `#999999` | `BlueGrey` (#A2A9B5), `InkMuted` (#A2A9B5) |
| `TextPrimary` | `#E8E8E8` | `Ink` (#F5F6F8) |
| `TextDisplay` | `#FFFFFF` | `PureWhite` (#FDFDFD), `AccentLime` (#D8FF3E — Normal-Kontexte) |
| `InterruptRed` | `#D71921` | `Danger` (#FF7A6B), `AccentLime` in **Overtime-Kontexten** (s. Sonderregel) |
| `Success` | `#4A9E5C` | — (neu; ND-DARK-04) |
| `Warning` | `#D4A843` | — (neu; ND-DARK-04) |
| `Interactive` | `#5B9BF6` | — (neu; tappbarer Text: Links, Picker-Werte — nie Buttons) |
| `Primary` / `OnPrimary` | `#FFFFFF` / `#000000` | `Primary` (Lime) / `OnPrimary` (#08090B) |
| `Background` / `ScaffoldBackground` / `CardSurface` | `#000000` / `#000000` / `#111111` | wie oben |
| `Danger` | `#D71921` (= InterruptRed) | Rolle bleibt als Name für M3-`error` |
| `Track` | `#222222` (= Border) | Rolle bleibt als Name für Ring-Tracks |
| `isDark` | — | bleibt |

**Gelöscht ohne Ersatz:** `LimeSoft`, `LimeSofter`, `GradientLime`, `GradientBlue` (alle Gradient-Verbräuche sterben mit `AmbientBackground`-Flattening), `ACCENT_LIME_ARGB` → ersetzt durch `SIGNAL_WHITE_ARGB = 0xFFFFFFFF` (einzige Non-Compose-Konstante; `TimerNotificationBuilder` liest sie).

**Overtime-Sonderregel (Weiß/Rot-Trennung):** `AccentLime` mappt auf `TextDisplay`, **außer** in Overtime-Zweigen → dort `InterruptRed`. Bekannte Stellen (Phase 17 stellt um, Phase 18 gestaltet): `SessionScreen.kt` Z. 904 (Overtime-Numerals), Z. 923 (Overtime||Paused → Overtime rot, Paused `TextSecondary`), Z. 201 (`sensorFlashColor` → `TextDisplay`, weißer Flash), `SetDots` done → `TextDisplay`, `WeekStrip` selected → `TextDisplay`, Selektor-/Pill-Selected-Flächen → `TextDisplay` mit schwarzem Text (invertierter Look bleibt Nothing-korrekt erhalten).

### M3-Scheme-Mapping (Dark-Neubau in `FlowtimerTheme`)

```kotlin
darkColorScheme(
    primary = TextDisplay, onPrimary = Black,
    primaryContainer = SurfaceRaised, onPrimaryContainer = TextDisplay,
    secondary = TextSecondary, onSecondary = TextPrimary,
    secondaryContainer = SurfaceRaised, onSecondaryContainer = TextDisplay,
    tertiary = TextSecondary, onTertiary = TextPrimary,
    background = Black, onBackground = TextPrimary,
    surface = Surface, onSurface = TextPrimary,
    surfaceVariant = SurfaceRaised, onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface, surfaceContainerHigh = SurfaceRaised,
    outline = BorderVisible, outlineVariant = Border,
    error = InterruptRed,
)
```

Light-Mapping: Struktur identisch, Werte = Interim (nächstliegende alte Light-Werte, damit es kompiliert); **Phase 21 finalisiert Light** (`#F5F5F5`-Papier, schwarze Tinte, `#FFFFFF`-Cards). Keine Light-Politur in Phase 17.

### Kontrast-Tabelle (Checker-relevant, auf `#000000`)

| Paar | Kontrast | Urteil |
|---|---|---|
| TextDisplay `#FFFFFF` / Black | 21:1 | ✓ Hero, CTA-Text auf Weiß-Pill (Black auf White 21:1) |
| TextPrimary `#E8E8E8` / Black | 17.14:1 | ✓ Body |
| TextSecondary `#999999` / Black | 7.37:1 | ✓ Labels, Captions; auf Surface `#111` 6.63:1 ✓ |
| Success `#4A9E5C` / Black | ≈ 6.3:1 | ✓ Daten-Werte |
| Warning `#D4A843` / Black | 9.48:1 | ✓ Daten-Werte |
| Interactive `#5B9BF6` / Black | 7.46:1 | ✓ Tappbarer Text |
| InterruptRed `#D71921` / Black | ≈ 4.0:1 | ⚠ **Regel:** Rot-Text nur Bold ≥ 13 sp caps bzw. ≥ 18 sp (Large-Scale-Floor 3:1), sonst rote Border + weißer Text. Overtime-Numerals (72 sp) ✓, Destructive-Buttons (13 sp Bold + rote Border) ✓ mit dokumentierter Abweichung |
| TextDisabled `#666666` / Black | 3.66:1 | ⚠ **Regel:** nur echte Disabled-States + dekorative Dot-Grids; Timestamps/Hints nutzen `TextSecondary` |

Messkorrektur 2026-10-16: sRGB-Kontraste aus den unveränderten Hex-Werten neu berechnet. Die 13-sp-Bold-Rot-Regel ist eine bewusst dokumentierte Vertragsabweichung, **kein WCAG-AA-Pass** für kleinen Text. Das 4.5:1-Ziel gilt für regulären Text; große Overtime-Numerals erfüllen 3:1.

---

## Copywriting Contract

Phase 17 ändert **keinen sichtbaren String** (deutsche Strings, 4 Tab-Namen, CTA-Texte bleiben). Vertrag = Reservierungen für Folgephasen:

Zwei dokumentierte Abweichungen kamen später aus **Nutzerentscheiden** und
stehen hier, damit der Vertrag nicht lügt:

- **Begrüßung auf dem Home-Screen entfernt** (2026-10-20). Die drei
  `home_greeting_*`-Strings sind gelöscht, nicht umbenannt.
- **Dock-Statuszeilen gekürzt** (2026-10-20): „Bereit für den nächsten Satz" →
  „Nächster Satz", „Pause läuft · %s" → „Pause · %s", „Letzter Satz — Fertig
  antippen" → „Letzter Satz". Grund: die Zeile wurde im Dock hart
  abgeschnitten. Die englischen Pendants wurden gleichlang gezogen.

| Element | Copy |
|---------|------|
| Primary CTA | unverändert (kein Copy-Wechsel in Phase 17; Weiß-Pill-Regel wirkt auf bestehenden Text) |
| Tab-Namen | unverändert als Strings; im Bottom-Nav nur noch als Accessibility-Beschriftung, nicht sichtbar (siehe „Bottom-Nav: Icon-only") |
| Home-Kopfzeile | Begrüßung entfällt (Nutzerentscheid), Datum als Mono-CAPS-Label (siehe „Home-Kopfzeile") |
| Empty state heading/body | unverändert; Nothing-Muster (zentriert, 1 Satz, optional Dot-Matrix, keine Maskottchen) wird Phase 19 angewendet |
| Error state | Reserviert: `[FEHLER: …]` — Space Mono, `caption`, InterruptRed, rote 1-px-Border am Formular/am Feld. Kein roter Hintergrund, kein Banner (components.md §15) |
| Inline-Status | Reserviert: `[GESPEICHERT]` / `[LADE …]` — Space Mono `caption`, `TextSecondary`, nahe am Auslöser (statt Toasts/Skeletons) |
| Destructive confirmation | „Alle Daten löschen" (2-Tap bleibt): Destructive-Button transparent + rote Border + roter Text; keine Copy-Änderung in Phase 17, Rot-Applikation Phase 20 |
| Dot-Matrix-Momente | Reserviert: `[SET NN FIXIERT]` (Phase 18 Einrast-Moment) |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| nicht anwendbar | — | Natives Android-Projekt ohne Web-Component-Registry. Fonts (Doto, Space Grotesk, Space Mono) sind OFL-lizenziert (Google Fonts) und werden als TTFs lokal in `res/font/` gebundelt — Bundling erlaubt, keine Laufzeit-Netzwerkabhängigkeit, keine Manifest-Änderung (kein INTERNET). Keine neue Gradle-Dependency in Phase 17 |

---

## Komponenten-Vertrag (Phase-17-Token-Inventar)

Jede Zeile ist eine Pluto-Pflicht für den Plan (Datei → Änderung). Namen/Layout/Verhalten bleiben, Tokens tauschen — außer wo explizit „Rewrite/Delete" steht.

### A. Rewrite / Delete (Token-Layer)

| Datei | Vertrag |
|---|---|
| `ui/theme/FlowtimerColors.kt` | **Rewrite** auf obige Feldliste + Dark-Werte; Light = Interim (kompilierfähig, Phase 21 finalisiert). `ACCENT_LIME_ARGB` → `SIGNAL_WHITE_ARGB = 0xFFFFFFFF`; `AccentLimeColor` entfällt. KDoc (Kit/V3/Lime) neu fassen |
| `ui/theme/FlowtimerTypography.kt` | **Rewrite**: `Satoshi`-Objekt löschen; 3 Families (Doto/Grotesk/Mono) + 11 Rollen aus Typo-Tabelle; `tnum` überall entfernen |
| `ui/theme/FlowtimerTheme.kt` | M3-Dark-Mapping aus Farb-Sektion; `FlowtimerRadius`-/`FlowtimerSpacing`-Tabellen aus Spacing-Sektion (inkl. Löschungen). Mechanismus (CompositionLocals, `FlowtimerTheme(isDark)`) unverändert |
| `ui/theme/AmbientBackground.kt` | **Flatten**: beide Branches → flache `Box`-Füllung (`Background` dark / `ScaffoldBackground` light). AGSL-Shader + Gradient-Stopps **löschen** (Nothing: no gradients). Signatur bleibt (Call Sites unberührt) |
| `res/font/` | **Delete** `satoshi_black/bold/medium/regular.otf`; **add** 5 TTFs + 3 Family-XMLs (s. Design-System-Sektion) |
| `res/values/colors.xml` | `flowtimer_stage` `#08090B` → `#000000` (+ Kommentar-Sync auf `FlowtimerColors.Black`); `kit_light_blue` + `ic_launcher_background` **unberührt** (Phase 21) |
| `res/values/themes.xml` + `res/values-v29/themes.xml` | Keine Strukturänderung (Dark-first-Mechanik via `LaunchTheme`/`setTheme` bleibt); Verifikationspflicht: Kaltstart-Dark rendert `#000000` ohne hellen Frame |
| `service/TimerNotificationBuilder.kt` | Import `ACCENT_LIME_ARGB` → `SIGNAL_WHITE_ARGB`; `setColor(...)` → weiß. Overtime-Vollfläche + ProgressStyle-Segmente **unberührt** (Phase 20). KDoc-§2.5 (Lime-Drift) aktualisieren |
| `ui/components/WeekBars.kt:115` | Canvas-Typeface `R.font.satoshi_medium` → Space Mono (Daten-Chart → Mono-Regel) |

### B. Default-Swap (1-Zeiler, Geometrie/Animation unberührt)

| Datei | Vertrag |
|---|---|
| `ui/components/CountdownRing.kt` | Defaults: `trackColor` `Surface` → `Border` (`#222222`, „empty = border"); `arcColor` `AccentLime` → `TextDisplay` (weißer Fortschritt). Stroke/Geometrie/Spring-Animation **unverändert** (Phase 18/21) |
| `ui/components/RollingNumber.kt` | **Keine Änderung** — `AnimatedContent`-Odometer + Reduced-Motion-Pfad sind bereits Nothing-kompatibel (ND-MOTION-02-Vorgriff); Hero-Call-Sites bekommen Doto automatisch via Typo-Remap |

### C. Mechanischer Remap (Call Sites, keine Layouts)

| Inventar | Vertrag |
|---|---|
| ~85 Lime-Matches in ~25 Dateien (AppTab, ActiveSessionDock, DashboardSection, BuilderScreen, GlassIconButton, MinSetDurationSelector, PrimaryButton, HomeScreen, SensitivitySelector, SetDots, SettingsScreen, AdaptiveScaffold, WeekStrip, HistoryScreen, OnboardingScreen, ExerciseDetail/Screens, SessionScreen, SessionDetailScreen) | Jede Stelle nach Farb-Mapping-Tabelle + Overtime-Sonderregel umstellen. Zuerst `SessionScreen` Overtime-Zweige (Z. 904/923), dann Rest |
| ~29 `FlowtimerTypography.*`-Usages in `SessionScreen.kt` + Rest der App | Jede Stelle nach Typo-Migrations-Tabelle; `caption` pro Call Site klassifizieren (Meta→`caption`, lesbar→`bodySm`); nicht-Hero-`h1` mit `TODO-NOTHING-19` flaggen |
| Satoshi-Kommentare (`HomeScreen.kt:58`, `BuilderScreen.kt:251`, KDocs) | Vokabular auf Doto/Grotesk/Mono aktualisieren |
| `MainActivity.kt` / `SessionScreen.kt` System-Bar-Blöcke | Keine Logikänderung; verifizieren: dark → `isAppearanceLight* = false` (helle Icons auf OLED). SessionScreen-Force-Dark (Z. 178–185) bleibt bis Phase 21 |

### D. Lime-Eliminierungs-Gates (Grep, Build-Gate im Plan)

- `Satoshi|satoshi` → 0 Treffer (Code + `res/font/` + Kommentare)
- `AccentLime|LimeSoft|LimeSofter|D8FF3E|DFFE24|ACCENT_LIME` → 0 Treffer, **ausgenommen** `res/drawable/ic_launcher_foreground.xml` (deferred, Phase 21 — dokumentierte Ausnahme)
- `GradientLime|GradientBlue|RuntimeShader|AMBIENT_GRADIENT` → 0 Treffer
- `tnum` → 0 Treffer
- `GlassSurface(` = 13 Textvorkommen in 10 Dateien: 12 Aufrufe + 1 Definition (unverändert, s. Glas-Audit)
- Build + Unit-Tests + Lint grün; Zero-Tap-UAT-Re-Run (Emulator-Fallback) bestanden

### E. Glas-Audit-Umfang (deklariert, Umsetzung Phase 20 — in Phase 17 NICHT anfassen)

Alle 12 `GlassSurface`-Aufrufe plus Definition (ND-GLASS-03-Inventar, Zeilen der Baseline `cb43fe7`):

| Stelle | Schicht (Einordnung für Phase 20) |
|---|---|
| `AppTab.kt:479` (Bottom-Nav) | Nav-Layer → behalten mit Ziel-Tokens |
| `AdaptiveScaffold.kt:76` (Nav) | Nav-Layer → behalten |
| `ActiveSessionDock.kt:97` (Dock) | Nav-Layer → behalten |
| `SessionScreen.kt:509, 672, 1247` | Content → auf Surface+Border umstellen |
| `HomeScreen.kt:109, 299` | Content → umstellen |
| `WeekStrip.kt:82` | Content → umstellen |
| `DashboardSection.kt:131` | Content → umstellen |
| `OnboardingScreen.kt:99` | Overlay → Phase 20 entscheidet (Overlay-Regel: Surface + Border) |
| `GlassIconButton.kt:64` | Komponente → folgt je Verwendungskontext |
| `GlassSurface.kt:35` | Funktionsdefinition, keine Call-Site → Ziel-KDoc in Phase 17, Implementierung Phase 20 |

**Glas-Ziel-Tokens (deklariert, ND-GLASS-02):** Tint = `Surface #111111` @ 0.72 (identisch zum <API-33-Fallback → visuell identisch ✓), Hairline `BorderVisible`, Blur 10 dp bleibt, **Vibrancy + Lens entfallen** (kein Farb-Bloom, flach/monochrom). `GlassSurface.kt`-Signatur bleibt in Phase 17 unangetastet.

---

## System-Bars, Edge-to-Edge & Splash

| Fläche | Vertrag |
|---|---|
| Kaltstart Dark | `Theme.Flowtimer` → `flowtimer_stage #000000`; kein heller Frame (ND-LIGHT-03-Vorgriff für Dark; Kriterium 1). `LaunchTheme`-Spiegel + `setTheme`-vor-`super.onCreate()` bleiben Mechanismus |
| Kaltstart Light | `Theme.Flowtimer.Light` unverändert (Phase 21) |
| Status-/Nav-Bars Dark | Helle Icons auf OLED (`isAppearanceLight* = false`); `enableEdgeToEdge`-Mechanik unverändert |
| `forceDarkAllowed=false` (values-v29) | bleibt |
| Launcher-Icon | **Deferred Phase 21** (Lime-Dot `#DFFE24` auf LightBlue-Kachel ist ein Light-Asset; wird mit dem Light-Pass neu gezeichnet inkl. Monochrome-Layer) |

---

## Interaction Contract

Phase 17 fügt **keine** Interaction hinzu und ändert **kein** Verhalten (Zero-Tap-Loop: Sensor → Service → Recording unberührt — Kriterium 5):

- Keine neuen Animationen; `FlowtimerMotion` (Spring-Vokabular), `FlowtimerDuration`, `FlowtimerStagger`, `rememberReducedMotion` bleiben bis Phase 21 (dort Ease-out-Vertrag 150–250/300–400 ms, kein Spring/Bounce)
- CountdownRing-Spring + `animateColorAsState` bleiben (Retune Phase 21); `RollingText`-Odometer bleibt (ist bereits die ND-MOTION-02-Mechanik)
- Touch-Targets, Portrait-Lock, Single-Activity, Back-Verhalten, Permission-Set (kein INTERNET) — alles unverändert
- Dark-Mode-Toggle in Settings bleibt funktional (schaltet nur Schemes)

---

## Phasen-Grenze (was Phase 17 NICHT abdeckt → Eigner-Phasen)

| Ausgeschlossen | Eigner |
|---|---|
| Segment-Balken, Einrast-Moment (Invert + `[SET NN FIXIERT]` + Doppel-Tick), WORK-Stepper-Rows, Trust-Zone, DONE-Layout, Distanz-Check | Phase 18 |
| Divider-Listen, Segmented Controls, Tabellen, State-Patterns (`[LADE …]`/`[FEHLER: …]`), Card-Stack-Abriss, `h1`-Reassignment (TODO-NOTHING-19) | Phase 19 |
| Settings-Rows, Dock-Redesign, Notification-Visuals (Overtime-Rot, Segmente), 280-Preset-Klärung, Button-Flächen, Glas-Umbau (12 Aufrufe + Definition) | Phase 20 |
| Light-Mode-Vertrag, Launcher-Icon-Neuzeichnung, Motion-System, Reduced-Motion-Finish, M3-Expressive, Screenshot-Matrix | Phase 21 |
| Icon-Redraw (1.5-px-Monoline), Dot-Grid-Motive, pro-Screen-3-Größen/2-Weights-Disziplin | Phasen 18–20 je Screen |
| Funktionale Änderungen (Sensor/Service/Recording/Notification-Posting-Channels) | Out of Scope (alle Phasen) |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: FLAG (Token-Layer 10 Größen + 4 Weights > 4/2-Cap, aber per-Screen-Budget max 3 + 2 via ND-TYPE-03 begrenzt; Empfehlung: Budget in Phasen 18–20 pro Screen durchsetzen, 11/12/13-sp-Mono nie mischen)
- [x] Dimension 5 Spacing: FLAG (xxs 2dp nur optische Gaps, xxxxl 96dp nur Hero-Atemraum; Empfehlung: 2dp nie als Layout-Padding, 96dp kein Sektions-Abstand)
- [x] Dimension 6 Registry Safety: PASS (keine Registry, Fonts OFL-lokal, kein INTERNET)

**Approval:** approved (gsd-ui-checker, 2026-10-10 — 4× PASS, 2× FLAG nicht-blockierend)
