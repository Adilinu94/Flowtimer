# Flowtimer V3 — Design-Redesign „Distance-First, Trust-First"

> Status: **teilweise umgesetzt, teils revidiert** — verbindlicher Abgleich in §0 (2026-09-13).
> Die implementierte Basis bleibt V2.1-STAGE-MOTION-REDESIGN.md; V3 liefert die Designabsicht darüber.
> **Umsetzungsplan für die offenen Punkte (§0.4) und die technischen Schulden: `V4-UMBAU.md`.**
> Grundlage: Mobile-UX-Recherche (Gym-Kontext, Thumb-Zone, Lifter-Pain-Points, Hevy/Strong/Fitbod, WHOOP/Oura, M3-Expressive-Motion, Acuity-Snellen, Onboarding, Haptics, Icon-Systeme)

## 0. Abgleich mit dem Code (2026-09-13)

> Dieser Plan stand einer 4-Tab-Realität gegenüber, ohne dass eine Quelle als
> gültig markiert war. Hier steht, was davon schon im Code steckt, was verworfen
> ist, was verbessert wurde und was offen bleibt.

### 0.1 Schon umgesetzt (Basis V2.1, im Code verifiziert)

| V3-Idee | Stand im Code |
|---|---|
| Einsame Bühne, 3 Session-Modi (ARMED / WORK / REST) | `SessionScreen.kt`: WORK/REST/DONE als `AnimatedContent`-Phasen mit `theatrical()`; Set-Dots als Shared Element |
| Sensor-Trust sichtbar | „Sensor bereit“ / „Ablegen zum Starten“ / „Set läuft“, Lime-Trigger-Flash, Doppel-Tick (`RestFeedback.sensorTrigger`) |
| Countdown als Hero (84sp) | `DIGIT_RING_RATIO` (84 sp / 296 dp) — seit 2026-09-13 ring-relativ statt fix |
| Presets ±30 s / Skip mit 48 dp | `RestPresetRow`: Nudge 52 dp / Skip 68 dp; Preset-Pills jetzt 48 dp Trefferfläche bei 8 dp Abstand |
| Reduced-Motion-Pfad für Deko | `rememberReducedMotion()` in allen Deko-Pfaden — jetzt live beobachtet statt einmalig gelesen |
| Eine Farbe, eine Bedeutung (Lime) | `FlowtimerColors` (Stage/Ink/AccentLime/Danger), Dark-First als Default |
| Radius-/Typo-Skala | `FlowtimerRadius`, `FlowtimerTypography` (Satoshi) |

### 0.2 Revidiert

- **§7 Navigation: es bleiben 4 Tabs** (E2 → nein). Material erlaubt 3–5 Ziele; „Bauen“ (Workout zusammenstellen) ist ein eigener Job und kein Reiter von „Trainieren“, und alle vier Tabs tragen dauerhaft sichtbare Labels. Ein Umbau auf 3 Tabs würde `AppTab.kt`, `BuilderScreen`, `HistoryScreen` und die Glass-Nav-Pill gleichzeitig anfassen, ohne ein Nutzerproblem zu lösen — die V3-Ideen mit echtem Nutzen (Dock, Trust, Bühne) sind davon unabhängig.
- **§8 Session-Signatur** samt PNG-Export: gestrichen. Nutzen = Trophäe, Preis = zweiter Rendering-Pfad plus Share-Flows; der DONE-Screen trägt Dauer/Sätze/Volumen bereits.
- **§2 Palette:** die Semantik ist umgesetzt, aber `FlowtimerColors` ist die Wahrheit — die Hex-Werte hier sind nur Referenz.

### 0.3 Verbesserungen aus dem Mobile-Design-Review (umgesetzt)

1. **Touch-Targets (48 dp, 8 dp Lücke):** Die Goal-Pills im Dashboard waren 40 dp und 7×48 dp hätten die Zeile überlaufen lassen → die Zeile scrollt jetzt horizontal. Session-Presets: 6 → 8 dp Abstand, 40 dp Optik, 48 dp Trefferfläche.
2. **200 %-Font-Scale:** Ein fixer 296-dp-Ring um fixe 84-sp-Ziffern klippt bei 200 % („1:30“ braucht ~400 dp Breite). Der Ring folgt jetzt Font-Scale (Cap 1.35×) und verfügbarer Breite, die Ziffern sind ring-relativ — sie können den Ring nicht mehr überlaufen.
3. **Reduced Motion live:** `rememberReducedMotion()` beobachtet `ANIMATOR_DURATION_SCALE` per `ContentObserver`; vorher wurde die Einstellung erst nach einem Prozess-Neustart wirksam.
4. **Akku/Trust:** Der PARTIAL_WAKE_LOCK wurde für *jede* aktive Session gehalten, auch wenn beide Hardware-Trigger laufen. Jetzt nur noch, wenn der Accelerometer-Fallback registriert ist (`TimerService.handleWakeLock` + `MotionDetector.pipeline`).
5. **Diagnose statt Vermutung:** Settings zeigt „Sensor-Diagnose“ (Hardware-Trigger vs. Accelerometer pro Richtung) — die Geräte-UAT liest damit ab, welche Pipeline ein Gerät fährt, statt aus „fühlt sich unzuverlässig an“ zu raten.
6. **Notification-Kosten:** Der 200-ms-Tick postete 5×/s dieselbe Notification inkl. Chronometer-Re-Sync. Jetzt wird nur bei echter Inhaltsänderung gepostet.
7. **Session überlebt Rotation:** `SessionViewModel` (activity-scoped) hält den `SessionController`; vorher finalisierte jede Activity-Recreation die laufende Session als COMPLETED und startete eine neue (siehe 0.4/O3).

### 0.4 Offen

| # | Punkt | Warum noch offen |
|---|---|---|
| O1 | Active-Session-Dock (§6) | Die Voraussetzung (activity-scoped Session-Ownership in `SessionViewModel`) ist seit 2026-09-13 da; der Home-Umbau selbst ist eine Designentscheidung. |
| O2 | Quick-Start Top-3 (§6) | Braucht eine Nutzungs-Rangfolge aus der Historie — sinnvoll erst nach der Geräte-UAT, damit sie auf echten Daten basiert. |
| O3 | Adaptives Layout ≥ 600 dp | Android 16 ignoriert `screenOrientation="portrait"` auf großen Screens bei targetSdk 36. Die Session überlebt Rotation jetzt zwar korrekt, aber Rail/List-Detail vs. bewusst phone-only ist nicht entschieden. |
| O4 | Segment-Ring (60/90/120 Segmente à 1 s) | Reine Optik; der aktuelle Ring ist ein glatter `spring`-Bogen. Nach der UAT einsortieren. |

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

**Revidiert 2026-09-13: es bleiben 4 Tabs** — Heute / Übungen / Bauen / Fortschritt (siehe §0.2). Settings im Header. Der Active-Session-Dock bleibt als Idee offen (§0.4/O1).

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
| E2 | 3 Tabs statt 4? | **nein** (2026-09-13, Begründung in §0.2) |
| E3 | Lime + Danger #FF7A6B für Overtime + destruktiv? | ja (Variante b) |
| E4 | Session-Signatur als PNG teilbar? | ja |

## 12. Implementierungs-Reihenfolge (8–10 Sessions)

1. Tokens (Dual-Theme) → 2. Sensor-Trust → 3. Session-Bühne (×2) → 4. Nav+Dock → 5. Home → 6. Signatur → 7. Polish/Motion. Build + Tests + Lint nach jeder Session.
