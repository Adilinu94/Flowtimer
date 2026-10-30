---
phase: 23-rest-musik-analyse
plan: 01
subsystem: dsp
tags: [audio-core, dsp, loudness, decimator, butterworth, drop-detection, jvm-tests]
requires:
  - phase: 22-rest-musik-fundament
    provides: ":audio-core als reines JVM-Modul mit TrackAnalysis/Waveform/DropCandidate"
provides:
  - "Loudness: BS.1770-4 Port mit Gate, -14 LUFS Ziel und Peak-Deckel (-1 dBFS, 0.5..2.0)"
  - "Decimator: 44,1/48 kHz -> 6 kHz, 127-Tap-Blackman-FIR, 256 Phasen"
  - "BassSplit: zero-phase Lowpass 150 Hz (zwei Biquads vorwaerts/rueckwaerts)"
  - "FrameEnergy + Percentiles: 20-ms-Frames in dB, lineares Hochband-Residuum"
  - "WaveformBuilder: 1600 Spalten, p99.5-normiert, streamend"
  - "DropDetector + DropRefiner: Einheiten-Jump, Aktivitaetsmaske, 24-s-Abstand, +/-1 s Verfeinerung"
  - "TrackAnalysisPipeline: ein Dekodier-Durchlauf -> TrackAnalysis (Waveform, Bands, Drops, Gain)"
  - "AnalysisLimits: 25 s .. 12 min als stabile Grund-Codes"
  - "SyntheticTrack: reproduzierbares 128-BPM-Fixture mit Bass-Onset bei 16 s"
affects: [phase-23-02, phase-24]
tech-stack:
  added: []
  patterns:
    - "Streaming ueber den ganzen Pfad: Akkumulatoren statt Gesamtpuffer, nur der dezimierte Basspfad wird gepuffert"
    - "Ground Truth statt Selbstbezug: Fixture-Inhalt ist die Wahrheit, die DSP rechnet nur"
    - "dB nur fuer Anzeige/Schwelle, Bandtrennung immer in linearer Energie"
key-files:
  created:
    - audio-core/src/main/kotlin/com/flowtimer/audio/Loudness.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/Decimator.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/BassSplit.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/Percentiles.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/FrameEnergy.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/WaveformBuilder.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/DropDetector.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/DropRefiner.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/AnalysisLimits.kt
    - audio-core/src/main/kotlin/com/flowtimer/audio/TrackAnalysisPipeline.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/Signals.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/SyntheticTrack.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/LoudnessTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/DecimatorTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/BassSplitTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/FrameEnergyTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/WaveformBuilderTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/DropDetectorTest.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/TrackAnalysisPipelineTest.kt
  modified: []
key-decisions:
  - "127 Taps statt der 63 des Originals: die 5-kHz-Sperre liegt damit sicher unter -50 dB, die Kosten bleiben trivial"
  - "Butterworth vorwaerts und rueckwaerts (filtfilt), weil ein kausaler Filter 42 % eines 80-Hz-Tons in die Nachbarband liess"
  - "p99.5-Normierung faellt bei leerer Huellkurve auf das Maximum zurueck, sonst macht ein einzelner Klick im Stillen die Wellenform unsichtbar"
  - "Aktivitaetsmaske bekommt einen absoluten Bass-Boden (-60 dB): ohne ihn gilt ein bassfreies Stueck wegen p90 = -80 dB ueberall als aktiv"
  - "Der 24-s-Abstand wird gegen alle bereits angenommenen Drops geprueft, nicht nur gegen den zuletzt angenommenen"
  - "Gain darf anheben (N1), weil der Peak-Tracker den Sample-Spitzenwert kennt"
requirements-completed: [RM-ANL-01, RM-ANL-02, RM-ANL-03, RM-ANL-04]
duration: single session
completed: 2026-10-30
---

# Phase 23 Plan 01: Analyse-Kern (Welle 2a)

**Die Analyse rechnet: ein Dekodier-Durchlauf liefert Waveform, drei Bandpegel, Drop-Kandidaten und einen Lautheits-Gain — alles gegen synthetisches Material mit bekannter Wahrheit belegt, ohne Android, Dekoder oder UI.**

## Accomplishments

- **Lautheit** (`Loudness`): BS.1770-4 vollstaendig (K-Wichtung als zwei Biquads, 400-ms-Bloecke mit 100-ms-Schritt, absolute Schwelle −70 LUFS, relative Schwelle −10 dB, Offset −0,691). Referenzprobe: ein 1-kHz-Sinus mit −20 dBFS misst −23,01 LUFS (±0,3). Gain klemmt auf 0,5…2,0 und respektiert einen Deckel von −1 dBFS.
- **Dezimierer** (`Decimator`): rational 44,1/48 kHz → 6 kHz mit einem 127-Tap-Blackman-FIR in 256 Phasen. 80 Hz bleibt innerhalb 1 dB, 5 kHz liegt unter −50 dB, und 5,9 kHz faltet sich nicht auf 100 Hz (Goertzel < 0,0005). Chunkweise Eingabe ist bitgleich zur Einzelzufuhr; kein Sample geht am Ende verloren.
- **Bass-Split** (`BassSplit`): 4. Ordnung Butterworth bei 150 Hz, vorwaerts und rueckwaerts angewandt (zero-phase), Impulsantwort symmetrisch auf 500 Offsets. 80 Hz bleibt, 5 kHz unter −40 dB, und der Filter rechnet auch bei 6 kHz korrekt.
- **Frame-Energie** (`FrameEnergy`): 20-ms-Frames, dB geklemmt auf −80…0, Hochband als lineares Residuum (nie negativ), Akkumulator ueber Chunk-Grenzen bitgleich.
- **Wellenform** (`WaveformBuilder`): 1600 Spalten, Maximum je Spalte, Normierung auf das 99,5-Perzentil, Ausgabe als Short bis `Short.MAX_VALUE`.
- **Drop-Erkennung** (`DropDetector` + `DropRefiner`): Einheiten zu 2 s, Jump ueber je vier Einheiten vor/nach (Total + Bass), Aktivitaetsmaske (Bass > p90−10 dB, Hochband > p90−9 dB, 3 von 4 Einheiten), absolute Schwelle 6 dB, relative 0,4 × bester Jump, 24-s-Abstand, hoechstens vier; danach Verfeinerung auf ±1 s in 20-ms-Schritten ueber den Bass-Anstieg.
- **Pipeline** (`TrackAnalysisPipeline`): eine Signatur `feed(...)` / `finish() -> TrackAnalysis`; Waveform, Lautheit, Frame-Akkumulator und Dezimierer laufen streamend, nur der Basspfad wird dezimiert gepuffert (12 min ≈ 4,3 M Floats ≈ 17 MB statt 127 MB bei voller Rate).
- **Grenzen** (`AnalysisLimits`): 25 s bis 12 min mit den stabilen Codes `too_short` / `too_long`.
- **Fixture** (`SyntheticTrack`): 128 BPM, Stille/Build/Full/Noise als FloatArray-Bausteine; der Build traegt bewusst keinen Bass (Kick bei 400 Hz, Snare aus drei hohen Partialen), damit der einzige Bass-Onset der echte Drop ist.

## Gate-Protokoll (gemessen 2026-10-30)

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Task 1 Lautheit | `./gradlew :audio-core:test --tests "…LoudnessTest"` | 7 Tests, 0 Fehler |
| Task 2 Baender | `… --tests "…DecimatorTest" --tests "…BassSplitTest"` | 5 + 5 Tests, 0 Fehler |
| Task 3 Frames/Wellenform | `… --tests "…FrameEnergyTest" --tests "…WaveformBuilderTest"` | 6 + 6 Tests, 0 Fehler |
| Task 4 Detektor/Refiner | `./gradlew :audio-core:compileKotlin` | BUILD SUCCESSFUL (bewusst ohne Test) |
| Task 5 Ground Truth | `… --tests "…DropDetectorTest"` | 6 Tests, 0 Fehler |
| Task 6 Modul gesamt | `./gradlew :audio-core:test` | 8 Suiten, 45 Tests, 0 Fehler, 0 uebersprungen |

Der Akzeptanzfall aus §10 Welle 2 laeuft in `DropDetectorTest` und `TrackAnalysisPipelineTest`: Stille 0–8 s, Build 8–16 s, Full ab 16 s ergibt **genau einen** Drop bei 16 s, roh auf der Einheitengrenze und nach der Verfeinerung innerhalb ±100 ms. Die Gegenfaelle sind ebenfalls gruen: konstantes Rauschen ueber 60 s, ein lauter Abschnitt ohne Bass (Pegelsprung ~60 dB) und weniger als 16 Einheiten ergeben keine Drops; zwei gleich starke Kandidaten im Abstand von 12 s ergeben einen; mehr als vier starke Kandidaten werden auf vier gekuerzt.

Testzuwachs: 39 neue Tests in `:audio-core` (6 Smoke-Tests aus Welle 1 unveraendert). Kein App-Code angefasst.

## Bewusste Abweichungen vom Plan

1. **Absoluter Bass-Boden in der Maske (−60 dB).** §7.3 definiert nur `bass > p90(bass) − 10 dB`. In einem Stueck ganz ohne Bass ist p90 = −80 dB, damit gilt jede Einheit als bassaktiv und der geforderte Gegenfall „Drop ohne Bass wird verworfen" waere nicht erfuellbar. −60 dB liegt unter jedem echten Bass-Anteil und ueber dem Frame-Boden von −80 dB.
2. **24-s-Abstand gegen alle angenommenen Drops.** Der Plan sagt „Abstand zur letzten Annahme"; in der Reihenfolge absteigender Jumps koennten damit zwei Drops naeher als 24 s zusammenliegen. Geprueft wird deshalb gegen jede bereits angenommene Einheit.
3. **p99.5-Normierung mit Maximum-Fallback.** Bei einer fast leeren Huellkurve (ein Klick im Stillen) ist das 99,5-Perzentil 0 und die ganze Wellenform wuerde unsichtbar. Der Fallback greift nur dort und aendert nichts an der Klickfestigkeit fuer echte Musik.
4. **Build-Kick bei 400 Hz statt 55 Hz.** Ein 55-Hz-Kick haette dem Build Bass-Energie gegeben und den Gegenfall „ohne Bass" unbrauchbar gemacht. Die Snare besteht aus drei hohen Partialen statt aus bandgepasstem Rauschen — deterministisch und ohne Filterabhaengigkeit im Fixture.
5. **`primaryDropIndex = 0` bei leerer Drop-Liste** statt −1: `primaryDrop` ist ueber `getOrNull` ohnehin `null`, und der Index bleibt ein gueltiger Zeiger in die (leere) Liste.

## Grenzen / offene Punkte

1. **Noch keine echte Audiodatei analysiert.** In diesem Plan gibt es keinen Dekoder; MediaCodec kommt mit 23-02. Alle Zahlen sind gegen synthetisches Material gemessen, nicht gegen einen echten MP3-Export.
2. **Schwellen sind geerbt, nicht kalibriert.** 6 dB, 0,4 × bester Jump, 24 s, p90−10 / p90−9 stammen aus dem Audioplayer-Prototyp und dem Bauplan. Belegt ist der Akzeptanzfall, nicht ein Korpus echter EDM-Tracks.
3. **Speicherdecke.** Der Basspfad wird komplett gepuffert (12 min ≈ 17 MB). Fuer die Einzelanalyse eines Songs in Ordnung; parallel analysierte Titel wuerden sich addieren, was 23-02 deshalb serialisiert.
4. **Verfeinerung auf 20 ms genau.** Genauer wird nicht behauptet; der Bauplan verlangt ≤ 100 ms, das ist mit Reserve erfuellt.
5. **Instrumentierte Tests bleiben unausgefuehrt** (`INSTALL_FAILED_USER_RESTRICTED` auf dem Testgeraet) — dieser Plan enthaelt aber ohnehin keinen Android-Code.
