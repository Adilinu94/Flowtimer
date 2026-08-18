# UI-Kit-Analyse — v1.1 Design-Referenz

**Quelle:** `design/figma/kit-preview.webp` (3810×2858 px, 3 Screens) — vom Nutzer als Design- und Funktionsreferenz für Milestone v1.1 vorgegeben.
**Screens:** `design_screen_1.png` (Onboarding), `design_screen_2.png` (Dashboard), `design_screen_3.png` (Timer).

## Methodik

- **Segmentierung:** Spalten-/Zeilen-Varianzanalyse (PIL) → 3 Screens à ~1050×2150 px Content.
- **Farben:** Per Pixel-Sampling und Median-Cut-Quantisierung **objektiv gemessen** — keine Schätzwerte.
- **Struktur:** OpenCV (HoughCircles, Canny-Kantenprofile) → Position/Größe von Ringen, Karten, Buttons.
- **Inhalte:** Screens 1+2 per Bildanalyse; **Screen-3-Texte stehen noch aus** (API gedrosselt) → in der Design-Phase gegen Referenz verifizieren.
- Zahlwerte aus der Bildanalyse (z. B. „24/30") sind **nicht pixelgesichert** — vor Umsetzung am Referenzbild prüfen (Lesson aus v1.0: Bildanalyse kann UI-Texte halluzinieren).

## Design-Tokens (gemessen)

| Token | Wert | Verwendung im Kit |
|---|---|---|
| **Accent-Lime** | `#DFFE24` | Buttons (full-width CTA), Progress-Ring, Zeit-Ziffern — praktisch identisch zum bisherigen Flowtimer-Lime `#DFFF2F` |
| **Lime-Soft** | `#E6FB5E`, `#E2F68B` | Timer-Zeitziffern, Verlaufsstufen |
| **Light-Blue-BG** | `#B7D0F9` | Timer-Screen-Hintergrund |
| **Blue-White-Flächen** | `#E3EBF5`, `#DBE9FF`, `#E9F2FF` | Dashboard-Flächen/Karten |
| **Blue-Grey** | `#A4B4CE` | Sekundärflächen, inaktive Ringe |
| **Weiß** | `#FDFDFD` | Karten-Highlights, Ring-Innenflächen |
| **Near-Black** | `#0D0E10` / `#1B1B1B` / `#1E1E1F` | Text, große Detail-Karte (Screen 3) |
| **Onboarding-Gradient** | `#E6F940` (lime) → `#E6F0FF` (hellblau) | Screen-1-Hintergrund, große dekorative Kreise/Blobs |

**Designsprache:** Hell-Theme mit Blau-Weiß-Flächen; Schwarz als Kontrast-Kartenfläche (nicht als App-Hintergrund); Lime als einzige Signal-Farbe; große Kreis-Progress-Elemente; schwarze Pill-Highlights in Headlines; full-width Lime-CTAs mit schwarzem Icon-Kreis.

## Screen 1 — Onboarding

- Vertikaler Gradient lime→hellblau, große dekorative Blob-Kreise (u. a. `#DDF854`).
- Headline „Take control of your schedule" — Schlüsselwort („control") in **schwarzer Pill mit Lime-Text**.
- Kalender-+ Uhr-Illustration (Stundenplan-Motiv).
- Page-Dots unten, full-width **Lime-Button „Get started"** mit schwarzem Pfeil-Kreis rechts.

## Screen 2 — Dashboard / Progress

- Header: Avatar, personalisierte Begrüßung, Notification-Bell.
- **Großer Kreis-Progress „Weekly goal"** (Werte aus Bildanalyse: 24/30) mit **Lime-Ring `#DFFE24`**, darunter „See all".
- **Stat-Cards-Grid** (2×2): Total tasks, Focus time, Current streak, Best streak (Bildanalyse-Werte: 12 / 120m / 5 days / 8 days — verifizieren).
- Blaue Grundfläche (`#E3EBF5`), weiße Karten, Bottom-Navigation (4 Items, aktiver Zustand farbig).
- Edel-struktur: Kartenkanten bei ~63 %/73 %/75 %/85 %/90 % Höhe (gemessen).

## Screen 3 — Timer (laufend)

- Hintergrund **hellblau `#B7D0F9`**, oben Close-Icon.
- **Zirkulärer Timer** zentriert bei (50 %, 33 %), Radius ~0,22×Breite: weißer Ring, darunter großes **Lime-Zeitziffern-Display** (`#E6FB5E`, y≈45 %), kleines dunkles Label bei y≈33 % (Messung: `#111111`).
- Ab y≈59 %: **große Near-Black-Karte** (`#1B1B1B`) mit Task-Details (Felder mit Icons, Sektionstrenner bei ~76 %/~87 % — Texte ausstehend).
- Full-width **Lime-CTA** bei y≈90 % (`#DFFE24`, „Complete task"-artig — Text verifizieren).

## Funktions-Übernahme: Kit → Flowtimer

| Kit-Funktion | Flowtimer v1.1 |
|---|---|
| Onboarding mit „Get started" + Page-Dots | Erststart-Einführung: Zero-Tap-Loop erklären (ablegen = Set, aufheben = Rest) |
| Weekly-goal-Ring + Stat-Cards (Total/Focus/Streaks) | **Dashboard/Home**: Wochenziel (z. B. Sessions pro Woche), Trainings-Streaks, gesamt/Ø-Rest, Overtime-Bilanz |
| Bottom-Navigation | Navigation **Timer ↔ Verlauf** (neu) — Einstellungen bleiben per Gear erreichbar |
| Timer-Screen mit Task-Detail-Karte + Complete-CTA | Timer-Screen: aktueller Satz/Session-Infos in schwarzer Karte, CTA „Set abgeschlossen" |
| Streaks/Best-Werte (implizit Historie) | **Session-Historie** mit Detail-Ansicht (Room DB, lokal) |

**Bewusst NICHT übernommt** (Kit-Funktionen ohne Flowtimer-Pendant): Notification-Bell (keine Push-Benachrichtigungen), Avatar/Profil (kein Account), Aufgaben-/Todo-Verwaltung (Workout-Fokus).

## Offen — in der Design-Phase zu leisten

1. Screen-3-Texte verbatim verifizieren (Vision-Retry nach Cooldown oder Abgleich durch Nutzer).
2. Typografie festlegen (Kit wirkt nach geometric Sans, z. B. Poppins/Inter-Klasse) + Skala definieren.
3. Vollständiges Token-Set (Spacing, Radii, Elevation) aus Referenz ableiten und `design/BRAND-SYSTEM.md` neu schreiben.
4. Dark-Mode-Frage klären (Kit ist hell — previously Lime/Black-Dark; Standard = Kit-Light).
