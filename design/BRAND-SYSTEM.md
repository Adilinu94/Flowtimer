# Flowtimer Brand & Design System — v1.1 „Kit-Light"

> **Verbindliche Token-Quelle für alle v1.1-Screens** (DESIGN-03). Code-Gegenstück: `FlowtimerColors.kt` / `FlowtimerTypography.kt` / `FlowtimerTheme.kt` (`FlowtimerRadius` / `FlowtimerSpacing`) — Werte sind identisch; bei Abweichung gewinnt dieses Dokument für Design-Fragen, der Code für Compile-Fragen.
> Basis: KIT-ANALYSE.md (pixelgemessene Tokens aus `design/figma/kit-preview.webp`), 04-UI-SPEC (approved 2026-08-15), F-3/F-4-Nachmessung vom 2026-08-16. Löst die v1.0-Dark-Fassung (Raleway, Primary Black-Hintergrund, `#DFFF2F`) vollständig ab.

---

## 1. Lizenz & Herkunft — Satoshi

| Punkt | Wert |
|---|---|
| Schrift | **Satoshi** © **Indian Type Foundry**, vertrieben über **Fontshare** |
| Lizenz | Kommerzielle Nutzung **und** Bundling in der App erlaubt |
| Quelle | Lokaler Ordner `satoshi/`, gebundelt als OTF in `app/src/main/res/font/` |
| Gebundelte Schnitte | `satoshi_regular.otf` (400), `satoshi_medium.otf` (500), `satoshi_bold.otf` (700), `satoshi_black.otf` (900) + `satoshi_family.xml` |
| Weight-Mapping (D-47) | **Medium 500** übernimmt die SemiBold-Rolle (v1.0: Raleway 600), **Black 900** die Hero-Rolle (v1.0: ExtraBold 800) |
| Entfernt | Raleway vollständig (D-50) — Satoshi ist die EINZIGE FontFamily (D-46) |

---

## 2. Farbtokens

### 60/30/10-Vertrag

| Rolle | Wert | Verwendung |
|---|---|---|
| Dominant (60 %) | `#B7D0F9` LightBlue + `#E3EBF5` BlueWhite | Timer-Screen-Hintergrund / App-Scaffold (Settings, Verlauf, hinter NavigationBar) |
| Secondary (30 %) | `#FDFDFD` PureWhite + `#0D0E10`/`#1B1B1B` Ink | Weiße Karten/Pills/NavigationBar + Near-Black-Kontrastflächen (Set-Counter-Pill; Phase-6-Detail-Karte) |
| Accent (10 %) | `#DFFE24` AccentLime | siehe Reservierungsliste — die EINZIGE Signalfarbe |

### Lime-Reservierungsliste (`#DFFE24`, exhaustiv)

1. Primary-CTA-Flächen (PrimaryButton: „Session starten", „Start"/„Pause")
2. Fortschrittsbogen des CountdownRings (Statement-Piece, D-57)
3. Selektierte Pills (Preset-, Sensitivity-, Min-Dauer-Adjust)
4. Aktiver NavigationBar-Indikator (Lime-Pill)
5. Notification: `setColor`-Akzent + colorisierte Lime-Vollfläche in Overtime (D-52)

Alles andere (inaktive Pills, Ghost-Buttons, Icons, Labels) ist Weiß/BlueGrey/Ink.

### Token-Tabelle (15 Tokens, `FlowtimerColors`)

| Token | Wert | Quelle | Verwendung |
|---|---|---|---|
| `AccentLime` | `#DFFE24` | gemessen | Reservierungsliste; Notification-Akzent (ersetzt v1.0 `#DFFF2F`) |
| `LimeSoft` | `#E6FB5E` | gemessen | Countdown-Ziffern (Screen-3-Messung) |
| `LimeSofter` | `#E2F68B` | gemessen | Verlaufsstufen-Reserve (Phase 7+) |
| `LightBlue` | `#B7D0F9` | gemessen | Timer-Screen-Hintergrund (D-54) |
| `BlueWhite` | `#E3EBF5` | gemessen | Scaffold-Hintergrund (Settings, Verlauf) |
| `BlueWhiteDeep` | `#DBE9FF` | gemessen | Flächen-Variante (Reserve) |
| `BlueWhiteSoft` | `#E9F2FF` | gemessen | Flächen-Variante (Reserve) |
| `BlueGrey` | `#A4B4CE` | gemessen | Ring-Track (D-58), Divider/Hairlines |
| `PureWhite` | `#FDFDFD` | gemessen | Karten, Pills, NavigationBar-Fläche |
| `Ink` | `#0D0E10` | gemessen | Primärtext, schwarze Pills, Text auf Lime |
| `InkSurface` | `#1B1B1B` | gemessen | Near-Black-Kontrastkarten (Phase 6) |
| `InkSurfaceSoft` | `#1E1E1F` | gemessen | Kontrastflächen-Variante |
| `InkMuted` | `#5C6B87` | **abgeleitet** (BlueGrey abgedunkelt; FLAG F-6 — Kit ohne gemessenen Sekundärtext-Token) | Sekundärtext; Kontrast ≈ 5.3:1 auf PureWhite ✓, ≈ 4.4–4.5:1 auf BlueWhite (WCAG-AA-Grenze) |
| `GradientLime` | `#E6F940` | gemessen | Onboarding-Gradient Start (UI-Bau Phase 8) |
| `GradientBlue` | `#E6F0FF` | gemessen | Onboarding-Gradient Ende (Phase 8) |

### Abgeleitete Rollen

`Background = LightBlue` (Timer-Tab) · `ScaffoldBackground = BlueWhite` · `Surface = PureWhite` · `ContrastSurface = InkSurface` · `Primary = AccentLime` · `OnPrimary = Ink` · `TextPrimary = Ink` · `TextSecondary = InkMuted` · `Track = BlueGrey`

### M3-Brücke (`KitLightColors` in `FlowtimerTheme.kt`)

`primary = AccentLime`, `onPrimary = Ink`, `primaryContainer = LimeSoft`, `secondary = BlueGrey`, `secondaryContainer = AccentLime` (→ Lime-Indikator-Pill), `onSecondaryContainer = Ink`, `background = BlueWhite`, `surface/surfaceContainer(/High) = PureWhite` (→ weiße NavigationBar), `onSurfaceVariant = InkMuted`, `outline = BlueGrey`, `outlineVariant = BlueGrey 40 %`, `error = #B3261E` (Platzhalter bis Phase 7). Eigene Composables lesen die CompositionLocals/Token-Objekte; M3-Komponenten erhalten Kit-Farben ohne Per-Use-Overrides.

**Kontrast-Notizen:** Ink auf AccentLime ≈ 16:1 ✓; Ink auf LightBlue/BlueWhite ≈ 11–12:1 ✓. **Bewusster Kit-Stil-Bruch:** Countdown-Ziffern LimeSoft auf LightBlue ≈ 1.4:1 — kit-authentisch (Screen 3), nur für das 72-sp/Black-Display zulässig.

---

## 3. Typografie — Satoshi-Skala

| Rolle | Size | Weight | Line-Height | Verwendung | Code (`FlowtimerTypography`) |
|---|---|---|---|---|---|
| Display | 72 sp | Black 900 | 1.0 | Countdown-Ziffern im Ring; Tracking −1 % | `hero` |
| DisplaySmall | 40 sp | Bold 700 | 1.05 | Stat-Werte/Wochenring (Phase 7) | `h1` |
| Headline | 24 sp | Bold 700 | 1.2 | Screen-Titel, Karten-Titel, „Set läuft"-Slot | `h2` |
| Body | 16 sp | Regular 400 | 1.5 | Fließtext, Empty-State-Body, Hints | `body` |
| BodyMedium | 16 sp | Medium 500 | 1.5 | Hervorgehobener Fließtext (ehem. SemiBold-Rolle) | `bodyLarge` |
| Label | 14 sp | Medium 500 | 1.4 | Buttons, Pills, Settings-Werte | `caption` |
| LabelSmall | 12 sp | Medium 500 | 1.3 | UPPERCASE-Sektions-Labels, NavigationBar-Labels; Tracking +2 % | `smallLabel` |

(`h3`/`h4` entfallen; Verwendungen mappen auf `h2`.)

### Feste Ziffernbreite (D-49) — GELÖST per tnum

Satoshi liefert ein GSUB-`tnum`-Font-Feature mit uniformen Tabularziffern (**0.66 em**, lokal per fontTools in allen 4 Schnitten verifiziert). Umsetzung: `fontFeatureSettings = "tnum"` auf dem `hero`-Style. Die frühere Slot-Idee (0.62-em-Zeichen-Slots) ist **obsolet**. Kein Layout-Wackeln beim Sekundentick.

---

## 4. Spacing / Radien / Elevation

### Spacing-Scale (Vielfache von 4; `FlowtimerSpacing`)

| Token | Wert | Verwendung |
|---|---|---|
| `xs` | 4 dp | Icon-Gaps, Inline-Padding |
| `sm` | 8 dp | Kompakte Abstände, Pill-Row-Gaps |
| `md` | 12 dp | Ring-zu-Label, Preset-Sub-Row (Legacy-Layout-Token; Phase 6 auf 8/16 konsolidieren) |
| `base` | 16 dp | Standard-Elementabstand, Screen-Horizontal-Padding |
| `lg` | 24 dp | Screen-Padding (Timer/Settings), Sektionen |
| `xl` | 32 dp | Große Layout-Gaps |
| `xxl` | 48 dp | Major-Section-Breaks (Ring-Block) |
| `xxxl` | 64 dp | Page-Level-Reserve (Empty-State-Vertikalzentrum) |

**Exceptions (bewusst keine Tokens):** Touch-Targets ≥ 48 dp · Primary/Ghost-Button 56 dp · kleine Pills 40 dp · NavigationBar-Höhe M3-Default.

### Radien (`FlowtimerRadius`) — F-4-Nachmessung 2026-08-16

| Token | Wert | Messung (Screen 2/3, ~3x) | Befund |
|---|---|---|---|
| `pill` | 999 dp (Stadium) | Pills vollständig gerundet | bestätigt |
| `card` | 24 dp | ≈ 64–72 px ≈ 21–24 dp | bestätigt (±2 dp) |
| `floating` | 32 dp | keine messbare Referenzfläche im Kit | **abgeleitet** — bleibt stehen, keine Referenzmessung möglich |

### Elevation

**0** — flaches Kit; Trennung über Farbe statt Schatten. Optional Hairline `BlueGrey` 40 %.

### Ring-Stroke (F-4)

Referenzmessung Screen 2: Stroke ≈ 38 px auf Ø ≈ 486 px = **≈ 7.8 %** — Code: 20 dp auf 260 dp = 7.7 % → **innerhalb ±2 dp, bestätigt**.

---

## 5. Komponenten-Tokens

| Komponente | Spezifikation |
|---|---|
| **CountdownRing** | Box 260 dp; Stroke 20 dp (Track UND Progress, `StrokeCap.Round`, Start 12 Uhr, Inset stroke/2); Track `BlueGrey` (voller Kreis, D-58); Progress `AccentLime`; Zustände: Rest = schrumpfender Bogen, „Set läuft" = voller Lime-Bogen (D-41), Overtime = leerer Track; Spring `NoBouncy`/`StiffnessMediumLow` |
| **Countdown-Ziffern** | `hero` 72 sp/Black in `LimeSoft`, tnum; Overtime „+m:ss" in `Ink` (F-2 — Lime-Alarm lebt in der colorisierten Notification) |
| **PrimaryButton** | `AccentLime`-Pill, `Ink`-Text (Label 16 sp Bold), 56 dp |
| **GhostButton** (Kit-White-Pill) | `PureWhite`-Pill OHNE Border, `Ink`-Text, `caption`-Label, 56 dp — Klassenname bleibt |
| **Pills** (Preset/Sensitivity/Adjust) | 40 dp; unselektiert `PureWhite` + `InkMuted`; selektiert `AccentLime` + `Ink`; `caption`; Adjust-Werte 18 sp Bold |
| **Set-Counter** | `Ink`-Pill, `PureWhite`-Text (`caption`), Padding base/xs — am bestehenden Platz |
| **„Set läuft"-Slot** | `h2` in `Ink` (Lime auf Hellblau illegibel) |
| **SettingsCards** | `BlueWhite`-Scaffold; Sektionen als `PureWhite`-Cards (Radius card 24 dp, Elevation 0), Padding lg/base; Sektions-Labels `smallLabel` UPPERCASE `InkMuted`; Titel/Back `h2`/`Ink`; Action-Buttons `PureWhite`-Pills 48 dp; Adjust-Pills 40 dp |
| **NavigationBar** | M3; Fläche `surfaceContainer = PureWhite`; aktiv: Lime-Indikator + Ink Icon/Label; inaktiv `InkMuted`; Labels immer sichtbar (`smallLabel`); Icons 24 dp Outline (2 dp Stroke) |
| **HistoryPlaceholder** | `BlueWhite`; Icon `ic_tab_history` 48 dp `BlueGrey`; Titel „Noch keine Sessions" (`h2`/`Ink`); Body (`body`/`InkMuted`) — Phase 7 baut die Liste hierauf |
| **Icons** | Handgebundene Outline-Vektor-XMLs, Material-Symbols-Outline-Äquivalente, 24-dp-Viewport, 2 dp Stroke, kein Fill (Tint zur Laufzeit) |

---

## 6. System-Bars & Notification

| Fläche | Regel |
|---|---|
| Dark Mode | **Light-only** (D-51): kein `values-night`; Dark Mode im v2-Backlog |
| Edge-to-Edge | `enableEdgeToEdge` mit **`SystemBarStyle.light(TRANSPARENT, TRANSPARENT)`** für Status- UND Navigation-Bar — NICHT `auto` (auto folgt dem System-Dark-Mode → weiße Icons auf Hellblau) |
| Status-Bar | `windowLightStatusBar = true` (themes.xml); dunkle Icons |
| Force-Dark-Schutz | `android:forceDarkAllowed="false"` als **Theme-Item in `values-v29/themes.xml`** (korrigierter Ort — KEIN Manifest-Attribut) |
| Window-Background | `#B7D0F9` (kein Dark-Flash beim Kaltstart) |
| Notification | `setColor = #DFFE24` (Kit-Lime); Overtime: `setColorized(true)` Lime-Vollfläche; Hintergrund folgt Gerät-Theme (System-Rendering, kein RemoteViews); KEIN Channel-Eingriff (D-52/D-53) |

---

## 7. Offenpunkte aus KIT-ANALYSE.md — geschlossen

| # | Offenpunkt | Ergebnis | Datum |
|---|---|---|---|
| 1 | Screen-3-Texte verbatim | **Verifiziert** (FLAG F-3): „Task 1 of 4", „№128", „Task details", „Active", „Complete task" (CTA), „Today:", „1:12:28" (Timer-Anzeige), „9:41" (Device-Statusleiste). Weniger sicher transkribiert: „Watch design tutorial", „Complete one lesson on UI animation basics". **Methodik-Hinweis:** Read-Tool liefert in dieser Umgebung keine Inline-Bildansicht; Transkription per Vision-Tool mit strikter Verbatim-Disziplin („nicht lesbar" statt Raten); KIT-ANALYSE-Kandidaten wurden NICHT als Quelle übernommen — die unabhängig transkribierte CTA lautet „Complete task", nicht der frühere Kandidat „Mark as completed". Kit-Texte sind Struktur-Referenz; deutsche Flowtimer-Texte stehen in `strings.xml` | 2026-08-16 |
| 2 | Typografie festlegen | **Satoshi** (Indian Type Foundry/Fontshare), 4 Schnitte 400/500/700/900, Skala Abschnitt 3; D-46–D-49 | 2026-08-15 (D-46..D-48), tnum 2026-08-16 (D-49) |
| 3 | Vollständiges Token-Set | **Dieses Dokument** — 15 Farbtokens, Spacing/Radien/Elevation, Komponenten-Tokens; Code-Quelle `FlowtimerColors`/`FlowtimerTypography`/`FlowtimerTheme` | 2026-08-16 |
| 4 | Dark-Mode-Frage | **Light-only** (D-51); Dark Mode v2-Backlog; Force-Dark-Schutz via values-v29-Theme-Item | 2026-08-15 |

**Offen (an andere Phasen delegiert):** Destructive-Farbe Phase 7 (Platzhalter `#B3261E`) · Onboarding-Gradient-UI Phase 8 · `allowBackup` POL-01 Phase 9.

---

*v1.1 Kit-Light-Neufassung: 2026-08-16 (Phase 4, Plan 04-06). Ersetzt die v1.0-Fassung vollständig.*
