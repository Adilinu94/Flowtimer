---
phase: 23-rest-musik-analyse
plan: 02
subsystem: analysis-ui
tags: [mediacodec, background-analysis, room-update, waveform-editor, compose-ui, robolectric]
requires:
  - phase: 23-rest-musik-analyse
    provides: "23-01: TrackAnalysisPipeline, DropDetector/Refiner, Waveform, Loudness-Gain"
  - phase: 22-rest-musik-fundament
    provides: "rest_tracks, TrackImporter, RestTrackDao, Bibliotheks-Screen"
provides:
  - "MediaCodecTrackAnalyzer: Extractor + synchroner MediaCodec-Zyklus -> mono FloatArray -> Pipeline (kompiliert, unausgefuehrt)"
  - "RestMusicAnalysisRunner: StateFlow je Track (Queued/Running/Failed), Mutex-Serialisierung, Schreiben nach Erfolg/Ablehnung"
  - "RestTrackDao.updateAnalysis/updateDrops als reine UPDATE-Queries"
  - "RestTrackRepository.saveDrops: sortiert, filtert Negative, Haupt-Drop-Fallback"
  - "Bibliothek mit Analyse-Zustand, OpenMultipleDocuments, Editor-Einstieg"
  - "RestTrackEditorScreen + WaveformCanvas: Marker waehlen, 10-ms-Nudge, Setzen/Entfernen/Haupt-Drop, Speichern"
affects: [phase-24, phase-25, phase-26]
tech-stack:
  added: []
  patterns:
    - "Hintergrundjob mit sichtbarem Zustand statt Spinner: die Zeile ist ab dem Import da, die Analyse meldet sich in derselben Zeile"
    - "Ein offener Auftrag je Track ueber die Zustands-Map erkannt, nicht ueber ein zweites Set"
    - "Editor liest und schreibt ueber zwei Lambda-Seams (loadTrack/saveDrops), damit Robolectric ohne Dekoder testen kann"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/restmusic/TrackAnalyzer.kt
    - app/src/main/java/com/flowtimer/app/restmusic/AnalysisFormats.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicAnalysisRunner.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/WaveformCanvas.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestTrackEditorScreen.kt
    - app/src/test/java/com/flowtimer/app/restmusic/RestMusicAnalysisRunnerTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestTrackEditorUiTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/entity/RestTrackEntity.kt
    - app/src/main/java/com/flowtimer/app/data/db/RestTrackDao.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestTrackRepository.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values-de/strings.xml
    - app/src/test/java/com/flowtimer/app/restmusic/RestTrackRepositoryTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryUiTest.kt
key-decisions:
  - "Kein repository.analyse(id): der Runner ist der einzige Einstieg, die Bibliothek reiht nach dem Import direkt ein — sonst haenge der Runner zirkulaer am Repository"
  - "Doppel-Einreihung wird an der Zustands-Map erkannt, nicht an einem pending-Set: ein retry unmittelbar nach Failed ginge sonst verloren"
  - "Nudge verschiebt den Haupt-Drop mit; sonst zeigte primaryDropMs nach dem Speichern auf eine Zeit, die es nicht mehr gibt"
  - "Editor-Spalte scrollt statt weight-Spacer: Speichern bleibt auf kleinen Geraeten erreichbar"
  - "Waveform-Kodierung liegt in AnalysisFormats (Runner + Editor lesen/schreiben dasselbe Format), nicht im Entity"
requirements-completed: [RM-ANL-01, RM-ANL-04, RM-EDIT-01, RM-EDIT-02]
duration: single session
completed: 2026-10-30
---

# Phase 23 Plan 02: Analyse beim Import und Drop-Editor (Welle 2b)

**Aus dem geprueften DSP-Kern wird eine echte Analyse: der Dekoder liest die importierte Kopie, ein Hintergrundjob schreibt Waveform/Drops/Gain in die Zeile, und der Editor laesst den Nutzer jeden Marker bestaetigen oder um 10 ms verschieben — auf dem Host belegt, auf dem Geraet noch nicht gelaufen.**

## Accomplishments

- **Dekoder** (`TrackAnalyzer`): `MediaExtractor` + synchroner `MediaCodec`-Zyklus, Rate/Kanalzahl/PCM-Kodierung aus `INFO_OUTPUT_FORMAT_CHANGED` statt aus dem Container, 16-Bit/Float/8-Bit gelesen, Downmix `(L+R)*0.5`, Fortschritt hoechstens alle 100 ms, Ablehnung ueber `AnalysisLimits` vor dem ersten Puffer (`TrackAnalysisRejected`).
- **Analyse-Zustand** (`RestMusicAnalysisRunner`): `Queued` / `Running(progress)` / `Failed(reason)` je Track, ein Mutex serialisiert die Dekoder, Erfolg schreibt Waveform-Bytes, CSV, Haupt-Drop, Gain und `analysisVersion = 1`, Ablehnung/Fehler schreiben `-1` mit leerer Waveform.
- **Schreibpfad** (`RestTrackDao`, `RestTrackRepository`): `updateAnalysis` und `updateDrops` als reine `@Query`-UPDATEs; `saveDrops` sortiert, verwirft negative Zeiten und laesst den Haupt-Drop auf den ersten Marker zurueckfallen.
- **Bibliothek**: `OpenMultipleDocuments` (N4), jede Datei sofort als Zeile mit Fortschritt, Zustaende „laeuft", „fehlgeschlagen + Erneut analysieren", „noch nicht analysiert + Analysieren", „Dauer · Drop-Anzahl · Haupt-Drop"; Loeschen raeumt den Runner-Zustand ab; nur eine fertige Analyse oeffnet den Editor.
- **Editor** (`RestTrackEditorScreen`, `WaveformCanvas`): Waveform als Zeitleiste, Tippauswahl im 24-dp-Radius, Nudge ±10 ms geklemmt auf `0..durationMs`, „Drop setzen" mit 1 s Abstand, Entfernen, „Als Haupt-Drop", Speichern nur bei Aenderung; danach zurueck in die Bibliothek.
- **Navigation**: Editor als eigene Route ueber der Bibliothek (`editorTrackId` in `rememberSaveable`), Back schliesst Editor → Bibliothek → Settings.
- **Strings**: 18 neue Ressourcen in beiden Sprachen inkl. `plurals` fuer die Drop-Anzahl und Grund-Codes fuer `too_short` / `too_long` mit den Grenzen aus `AnalysisLimits` als Format-Argument.

## Gate-Protokoll (gemessen 2026-10-30)

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Task 1 Dekoder | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL (kein Host-Test moeglich, s. Grenzen) |
| Task 2 Zustand/DAO | `… :app:testDebugUnitTest --tests "…RestMusicAnalysisRunnerTest" --tests "…RestTrackRepositoryTest"` | 5 + 8 Tests, 0 Fehler |
| Task 3 Bibliothek/Route | `… --tests "…ResourceParityTest" :app:compileDebugKotlin` | 3 Tests, 0 Fehler; BUILD SUCCESSFUL |
| Task 4 Editor | `… --tests "…ui.restmusic.RestTrackEditorUiTest"` | 6 Tests, 0 Fehler |
| Task 5 Gesamt-Gate | `./gradlew :audio-core:test :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintDebug` | BUILD SUCCESSFUL |

Gezaehlt aus den XML-Ergebnissen des Gesamt-Gates: `:audio-core` 8 Suiten / 45 Tests, `:app` 44 Suiten / 284 Tests, jeweils 0 Fehler, 0 Fehlerhaft-Ausgefuehrte, 0 uebersprungen. Lint: 0 Errors, 29 Warnings, 3 Hints. Die Rest-Musik-Klassen dieser Phase: 8 (Repository) + 5 (Runner) + 6 (Editor-UI) + 2 (Bibliotheks-UI) = 21 Tests.

## Bewusste Abweichungen vom Plan

1. **Kein `RestTrackRepository.analyse(id)`.** Ein Repository, das den Runner kennt, und ein Runner, der das Repository braucht, waere ein Zyklus. Der Runner bekommt DAO + `fileFor`-Lambda; die Bibliothek reiht nach dem Import direkt ein. Einziger Einstiegspunkt bleibt `runner.enqueue`.
2. **`AnalysisFormats.kt` als eigenes File.** Der Plan wollte die Waveform-Kodierung im Runner. Sie liegt jetzt in `WaveformCodec`/`DropTimes`, weil Editor und Repository dasselbe Format lesen und schreiben — eine Kopie waere die naechste Stelle, an der die Formate auseinanderlaufen.
3. **Doppel-Einreihung ueber die Zustands-Map statt eines `pending`-Sets.** Mit einem zweiten Set war `retry` direkt nach `Failed` verlierbar (das Set wurde erst im `finally` geraeumt). Jetzt entscheidet allein `states`.
4. **Task 4 vor Task 3 implementiert und committet.** Die Bibliothek kann den Editor erst oeffnen, wenn es ihn gibt; die Commit-Reihenfolge (Editor, dann Bibliothek + Route) haelt jeden Commit kompilierbar.
5. **Editor scrollt.** Der urspruengliche `weight(1f)`-Spacer schob den Speichern-Knopf im 470-dp-Testviewport aus dem Bild. Eine scrollende Spalte ist auch auf echten kleinen Geraeten die richtige Antwort.
6. **`rest_music_too_long` zusaetzlich aufgenommen** (der Plan nannte nur `too_short`) und **`rest_music_saved` entfernt**, weil der Editor nach dem Speichern sofort zurueckgeht und der String sonst als unbenutzte Ressource im Lint stand.
7. **`rest_music_empty_body` umformuliert** („Analyse folgt spaeter" war ab dieser Welle falsch).
8. **Editor-Seams `loadTrack`/`saveDrops`** als interne Parameter von `RestTrackEditorContent`; der oeffentliche `RestTrackEditorScreen` haengt sie an das Repository. Ohne diesen Schnitt waere „Speichern ruft das Repository mit der geaenderten Liste" nicht ohne echten Dekoder pruefbar.

## Grenzen / offene Punkte

1. **`MediaCodecTrackAnalyzer` ist nicht ausgefuehrt.** Auf diesem Arbeitsplatz ist keine Installation moeglich (`INSTALL_FAILED_USER_RESTRICTED`), und MediaCodec hat keinen Host-Ersatz. Belegt ist nur: der Code kompiliert, und die Pipeline dahinter ist gegen synthetisches Material gruen (23-01). Echte MP3/M4A/FLAC-Dateien sind **nicht** verifiziert — Formatwechsel (Float-Ausgabe, 8-Bit, mehr als zwei Kanaele) sind implementiert, aber ungemessen.
2. **Kein Ende-zu-Ende-Lauf.** Import → Dekodieren → Zeile aktualisieren ist auf dem Geraet nicht durchlaufen; die Zustands- und Schreibseite ist mit Fake-Analyzer und In-Memory-Room geprueft, die Dekodierseite gar nicht.
3. **Schwellen weiterhin geerbt.** Der Editor ist der Ort, an dem echte Titel die 23-01-Schwellen kalibrieren koennen — dieser Korpus-Lauf steht aus.
4. **Loeschen waehrend einer Analyse bricht den Job nicht ab.** `forget` raeumt nur den Zustand; der laufende Dekoder beendet sich, sein `updateAnalysis` trifft keine Zeile mehr (No-op). Kein Datenfehler, aber Arbeit, die niemand mehr braucht.
5. **Weiterhin offen (gehoert zu Phase 24/25):** Vorhoeren im Editor, Zoom-Fenster, Rest-Karte, eigentliche Wiedergabe und Ausrichtung. Der Editor markiert nur (N2).
6. **Fortschritt ist grob.** Er kommt aus dekodierten Frames gegen die Container-Dauer; bei VBR ohne belastbare Dauer kann er am Ende springen. Kein Abbruch-Knopf in dieser Phase.
