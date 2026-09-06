# Flowtimer V3 — Design-Redesign „Distance-First, Trust-First"

> Status: Plan (vorgelegt zur Freigabe E1–E4) · Ablöst: V2.1-STAGE-MOTION-REDESIGN.md
> Grundlage: Mobile-UX-Recherche (Gym-Kontext, Thumb-Zone, Lifter-Pain-Points, Hevy/Strong/Fitbod, WHOOP/Oura, M3-Expressive-Motion, Acuity-Snellen, Onboarding, Haptics, Icon-Systeme)

## 1. Kernthesen

1. **Distance-First:** Erfolg = Nutzer erfasst in 1,5 m alles, ohne das Handy aufzuheben. Layout in 3 Distanz-Klassen; kein Element bedient zwei Distanzen.
2. **Trust vor Tap:** Der Sensor muss sichtbar vertrauenswürdig sein — Armed-Zustand immer sichtbar, hörbarer/fühlbarer Doppel-Tick beim Trigger, Inline-Korrektur statt Dialog.
3. **Eine Farbe, eine Bedeutung:** Lime = „System arbeitet jetzt", Weiß = Nutzerdaten, Grau = inaktiv. Keine Deko-Farbe.
4. **Trophäe durch Verhalten, nicht Tap:** Der Finish-Screen zeigt die generative Session-Signatur (echte Set-/Pausenzeiten) statt Badge-Spam.

## 2. Palette (Dark-First)

| Token | Wert | Kontrast (AA geprüft) |
|---|---|---|
| Stage | #08090B | — (Boden) |
| S1 | #15171B | — |
| S2 | #22252B | — |
| S3 | #2E323A | — |
| Hair | #3A3F49 | 1.45:1 (Trennung per Hairline + Elevation, Fill-Delta nur 1.11–1.19) |
| T1 | #F5F6F8 | auf S1/S2 ✓ |
| T2 | #A2A9B5 | auf S2 ✓ |
| T3 | #7B828F | nur ≥24sp |
| Accent Lime | #D8FF3E | — |
| OnAccent | #08090B | Lime↔OnAccent ✓ |
| Danger | #FF7A6B | Overtime + destruktiv |

Light als sekundäre Option (abgeleitet, gleiche Semantik).

## 3. Typografie (Satoshi bleibt)

| Rolle | Größe | Einsatz |
|---|---|---|
| display | 140sp Black | Bench-Modus (fallback) |
| hero | 84sp | Rest-Countdown (2m: 20/66 ✓) |
| stat | 56sp Bold | Übungsname, Signatur-Zahlen |
| h1 | 40sp | |
| h2 | 24sp | tnum ab hier |
| body | 16sp | |
| caption | 14sp | |
| smallLabel | 12sp | +2% Tracking, nur Uppercase-Labels |

Radius: xs 8 / sm 12 / pill / card 24 / floating 32 (lg entfällt).

## 4. Sensor-Trust-System

- **Armed-Indikator:** 1 Hz atmende Lime-Puls-Welle am unteren Rand (alpha 0.4–0.6).
- **Trigger:** 200 ms Lime-Flash + Doppel-Tick (`CLOCK_TICK` + `CONTEXT_CLICK`).
- **State-Disclosure:** Confidence-Punkte + Inline-Korrektur (falsch erkannt → sofort korrigierbar).

## 5. Session-Bühne — 3 Modi

### ARMED (Hand-Tier)
Übungsname 56sp, „Letztes Mal", vorausgefüllte Stepper, PR-Hint, „Ablegen zum Starten", Armed-Indikator, manueller Fallback.

### WORK = BENCH-MODUS (Distanz-Tier)
Nur Übungsname 56sp + „SET 2/3" + Armed-Atmung. Keine Buttons. Reiner Stage-Hintergrund ohne Shader (Akku).

### REST (Hand-Tier)
Countdown 84sp, Segment-Ring, Next-Up, Stats des geloggten Sets, Presets ±30 s / Skip (48 dp). <10 s: Ziffern-Pulse. 0 s: Vollbild-Flash + Vibration.

**Segment-Ring statt Bogen:** 60/90/120 Segmente à 1 s, `tween(120)`-Erlöschen, letzte 5 in Danger — aus 2 m abzählbar.

## 6. Home (umgekehrt)

Active-Session-Dock (falls aktiv) → „Heute"-Karte („Bankdrücken 80×8 · schlagen?", 32sp, einziger Lime-Akzent) → Quick-Start Top-3 → Week-Strip → Streak/Stats ans Ende.

## 7. Navigation

3 Tabs: **Trainieren / Verlauf / Übungen** (Builder als Reiter). Settings im Header. Active-Session-Dock-Pill über der Nav mit `theatrical()` Slide.

## 8. Session-Signatur

Generatives Polygon aus echten Set-/Pause-Zeiten (x = kumulative Minuten, y = % Plan-Max) ersetzt Trophy. Optional exportierbares PNG (E4).

## 9. Motion-Inventar (~15)

press() überall · Odometer-Ziffern · Segment-Erlöschen · SetDot `expressive()` · Armed-Atmung · Trigger-Flash · Stepper-Roll · PR-Reveal (`expressive()`+milestone) · Tab-Slide+Crossfade · Dock-Slide · Last-5s-Pulse 2 Hz · Ende-Flash · Done-Screen: Signatur zeichnet sich selbst (900 ms) + Stats-Stagger. Kein Pull-to-Refresh. Alle mit Reduced-Motion-Pfad.

## 10. Grafik-Inventar

25-Icon-Custom-Familie (24 dp, 2 dp Stroke, runde Caps) · Pfeile · Platten-Grafik · Muskel-Body-Map (SVG-Silhouette + Lime-Highlight) · PR-Badge · deterministische Glyph-Tiles pro Übung · Line-Art-Empty-States. **Explizit kein 3D-Trophy, kein Emoji.**

## 11. Offene Entscheidungen (Nutzer)

| # | Frage | Empfehlung |
|---|---|---|
| E1 | Dark-First? | ja |
| E2 | 3 Tabs statt 4? | ja |
| E3 | Lime + Danger #FF7A6B für Overtime + destruktiv? | ja (Variante b) |
| E4 | Session-Signatur als PNG teilbar? | ja |

## 12. Implementierungs-Reihenfolge (8–10 Sessions)

1. Tokens (Dual-Theme) → 2. Sensor-Trust → 3. Session-Bühne (×2) → 4. Nav+Dock → 5. Home → 6. Signatur → 7. Polish/Motion. Build + Tests + Lint nach jeder Session.
