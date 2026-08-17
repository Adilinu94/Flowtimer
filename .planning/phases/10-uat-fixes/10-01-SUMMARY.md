---
phase: 10-uat-fixes
plan: 01
completed: 2026-08-17T00:00:00Z
requirements: [UAT-R1..UAT-R8]
status: verified-live
verification: emulator-api35
---

# 10-01: UAT-Fix-Runde — 8 Meldungen aus der Nutzer-UAT v1.1

Alle 8 Meldungen umgesetzt, `assembleDebug` grün, auf emulator-5554 installiert
und einzeln live bewiesen. Keine neuen Permissions (weiterhin exakt 6, kein
INTERNET), Crash-Buffer nach der Runde: 0 Einträge.

## UAT-1 — Custom-Preset startet bei 280+ statt 45 s

- `PresetSelector.kt`: `DEFAULT_CUSTOM = 310` (statt 45) — der +-Slot setzt
  direkt hinter den größten Fix-Preset (280) fort. Kommentar dokumentiert die
  UAT-Entscheidung. Const-Literal, weil `FIXED_PRESETS.last() + 30` keine
  Compile-Konstante ist.
- **Live-Beweis**: + angetippt → Chip zeigt **310**; +/- schrittweit 5 s
  (10–600 unverändert).

## UAT-2 — Ganzer Kreis tapp-/haltbar (nicht nur die Zahl)

- `TimerScreen.kt`: `combinedClickable` (onClick = Start/Pause,
  onLongClick = Reset) sitzt jetzt auf der 280-dp-Box, die den Ring hält; der
  Text der Ziffern ist nicht mehr eigenständig clickable. Der
  Press-Flash der Ziffern läuft über den geteilten `MutableInteractionSource`
  weiter.
- **Live-Beweis**: Tap auf (540, 950) — Punkt zwischen Ziffer und Ringbahn —
  startete den Countdown; Long-Press (swipe 1200 ms) an derselben Stelle
  setzte zurück.

## UAT-3 — Ring-Track weiß statt grau

- `CountdownRing.kt`: Default `backgroundColor = FlowtimerColors.PureWhite`
  (vorher Track-Grau `BlueGrey`).
- **Live-Beweis**: Pixel-Probe in der Track-Bahn unter dem schrumpfenden Arc:
  **#FDFDFD** (= PureWhite, exakt).

## UAT-4 — Ring-Farbverlauf Balu-Blau → Lime nach Restzeit

- `TimerScreen.kt`: Vordergrundfarbe = `lerp(AccentLime, LightBlue, progress)`
  — viel Restzeit = LightBlue (Balu), Countdown-Ende = AccentLime. Während
  „Set läuft" bleibt der Ring AccentLime (Signalfarbe für den neuen Abschnitt).
- `CountdownRing.kt`: `animateColorAsState` (400 ms tween) glättet Farbwechsel
  beim Umschalten/Resetieren.
- **Live-Beweis** (Pixel-Proben auf der Arc-Bahn): voll **#B7D0F9** (LightBlue)
  → halb **#D4F57B** → kurz vor Ende lime-nah; im Overtime gibt es keinen Arc
  mehr (nur Track).

## UAT-5 — Bottom-Bar icon-only mit neuem Verlaufs-Icon

- `AppTab.kt`: NavItems jetzt reine 24-dp-Icons mit
  `contentDescription = label`, Padding 20/12, gewählter Tab = Ink-Pill.
  Kein Text mehr, der abgeschnitten wird („Einstellungen passte nicht drauf").
- **Neu** `drawable/ic_tab_history.xml`: Material-History-Glyph
  (Gegenuhrzeigersinn-Pfeil mit offenem Segment + Zeiger), stroke 2.
- **Live-Beweis**: UI-Dump der Nav-Leiste — drei Icon-Nodes mit
  content-desc **Timer / Verlauf / Einstellungen**, kein Text-Node, kein
  Clipping; alle drei Tabs per Tap erreichbar.

## UAT-6 — Verlauf/Dashboard: schwarze Abschnitte → weißer Glas-Effekt

- `DashboardSection.kt`: Stat-Cards in `GlassSurface(fillMaxWidth,
  FlowtimerRadius.card, surfaceAlpha = 0.72f)`, Labels InkMuted, Werte Ink.
- `SummaryScreen.kt`: bisherige Ink-Karte → `GlassSurface(pill, 0.72f)`,
  StatCell-Farben InkMuted/Ink (Highlight-Param entfiel).
- **Live-Beweis**: Pixel-Probe der Karte: helle Fläche (~**#FAFCF6**) statt
  InkSurface #1B1B1B; Text kontrastiert dunkel auf hell.

## UAT-7 — Settings: Min-Dauer raus, Rest-Trigger Aufheben/Ablegen

- `SettingsScreen.kt`: Block „Mindest Set dauer" entfernt. Neuer Block
  „Rest-Start" mit zwei SettingsActionButtons **Aufheben** (Default) /
  **Ablegen** — Auswahl = AccentLime-Container.
- `TimerPreferences.kt`: `REST_STARTS_ON_PUT_DOWN_KEY` (Boolean, Default
  false) + Save/Flow.
- `TimerEngine.kt`: `restStartsOnPutDown` StateFlow + Collector;
  `onPutDown`/`onPickUp` tauschen die Rollen (put down = Rest-Start im
  Ablegen-Modus). Recording-Hooks bleiben an denselben Verzweigungen
  (SetCompleted trägt weiterhin den vorausgehenden Rest — Konvention
  unverändert).
- **Live-Beweis**: Ablegen gewählt → Sensor „auf Tisch" ⇒ Countdown läuft
  (Set 2, 00:56), Sensor „in Hand" ⇒ „Set läuft"; zurück auf Aufheben
  gesetzt, Endzustand lime auf Aufheben (Default) bestätigt.

## UAT-8 — Lautstärke-Slider mit direkter Vorschau

- `SettingsScreen.kt`: Im Sound-Card Label „Lautstärke: N %",
  Slider 0–100 % mit lokalem Drag-State; beim Loslassen
  (onValueChangeFinished) wird gespeichert **und** `onSoundVolumePreview`
  gefeuert — Vorschau des ausgewählten Tons in der gewählten Lautstärke.
- `TimerPreferences.kt`: `SOUND_VOLUME_KEY` (Float, Default 1.0,
  coerceIn 0..1) + Save/Flow.
- `TimerEngine.kt`: `soundVolume` StateFlow + Collector + `selectSoundVolume`.
- `RestFeedback.kt`: `play(context, uri, volume)` (Vibration + BT-Gate wie
  bisher) und `preview(context, uri, volume)` (ohne Vibration, ohne BT-Gate —
  Vorschau muss auch am Handylautsprecher hörbar sein); MediaPlayer
  `setVolume` bzw. ToneGenerator-Volume skaliert.
- `FlowtimerApp.kt`: Feedback-Collector spielt die aktuelle Lautstärke.
- **Live-Beweis**: Slider von 100 % auf 35 % gezogen → Label „Lautstärke:
  35 %", Preview-Callback ausgelöst; persistiert über Prozess-Neustart.
  Tönbarkeit selbst: Emulator ohne aktiven Audio-Output nicht hörbar →
  Realgerät-Check in der UAT-Übergabe.

## Offen (unverändert von v1.1-Übergabe)

- Formale User-UAT-Freigabe v1.1
- Realgerät: Motion-Sensor-Verhalten, Themed-Icon-Rendering,
  Vorschau-Lautstärke hörbar
