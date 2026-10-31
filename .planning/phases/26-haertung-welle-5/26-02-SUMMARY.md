---
phase: 26-haertung-welle-5
plan: 02
subsystem: restmusic-import
tags: [rest-music, import, analysis-limits, error-messages, tests]
requires:
  - phase: 26-haertung-welle-5
    plan: 01
    provides: Geraete-Checkpoint und PlaybackFailed
  - phase: 23-rest-musik-analyse
    provides: TrackImporter, AnalysisLimits, RestMusicLibraryScreen
provides:
  - Dauer-Vorabpruefung an der Quelle vor dem Kopieren
  - zweite Dauerpruefung an der kopierten Datei
  - TrackImportException mit AnalysisLimits-Code
  - grundspezifische Importfehlermeldung in DE/EN
affects: [26-verification]
tech-stack:
  added: []
  patterns:
    - "Quelle zuerst pruefen, dann kopieren: grosse Dateien kosten keinen Speicher"
    - "Stabile Fehlercodes im Importer, Uebersetzung erst in der UI"
key-files:
  created: []
  modified:
    - app/src/main/java/com/flowtimer/app/restmusic/TrackImporter.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryScreen.kt
    - app/src/test/java/com/flowtimer/app/restmusic/TrackImporterTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryUiTest.kt
key-decisions:
  - "Die Quelldauer wird ueber MediaMetadataRetriever gelesen, bevor der resttracks-Ordner angelegt oder kopiert wird. Liefert der Provider nichts, entscheidet die kopierte Datei."
  - "TrackImportException.reason traegt den AnalysisLimits-Code; die Bibliothek mappt nur TOO_SHORT/TOO_LONG, alles andere bleibt die allgemeine Meldung."
requirements-completed: []
duration: 25min (grob)
completed: 2026-10-31
---

# Phase 26 Plan 02: Import-Haertung fuer grosse und defekte Dateien

**Eine 13-Minuten-Datei wird jetzt abgelehnt, bevor sie in den App-Ordner kopiert wird. Der Fehler nennt „zu lang“ oder „zu kurz“ statt einer allgemeinen Meldung. Eine unlesbare Kopie hinterlaesst weder Zeile noch Datei.**

## Performance

- **Duration:** etwa 25 Minuten
- **Tasks:** 3 (2 automatisch, 1 Gate)
- **Files modified:** 4

## Accomplishments

- `TrackImporter.import` prueft die Quelldauer mit `AnalysisLimits.rejectReason` **vor** `mkdirs`/`copyTo`. Bei `TOO_SHORT`/`TOO_LONG` fliegt eine `TrackImportException` mit `reason`, ohne dass der Zielordner entsteht.
- Nach dem Kopieren wird die Dauer erneut geprueft; eine abweichende Ziel-Dauer wird ebenfalls mit Grund abgelehnt und die Kopie geloescht.
- `TrackImportException` hat ein optionales `reason`-Feld. Die Bibliothek faengt sie und zeigt `rest_music_too_short`/`rest_music_too_long`; `null` und andere Fehler bleiben bei `rest_music_import_failed`.
- Neue Tests: zu kurze Quelle, zu lange Quelle, Quelle ohne Dauer (Fallback auf die Kopie), zu lang gewordene Kopie. Die bestehenden Testdauern wurden von 1 s auf 60 s angehoben, weil 1 s jetzt korrekt als zu kurz abgelehnt wird.
- `importFailureText` ist `internal` und wird in `RestMusicLibraryUiTest` fuer DE/EN-Format und Fallback geprueft.

## Task Commits

1. **Importer + UI + Tests:** `53d73f2` — `feat(26-02): Importdauer vor dem Kopieren pruefen`
2. **Gate:** gezielte Importer-/Bibliotheks-/Parity-Tests gruen; `compileReleaseKotlin`, `lintDebug`, `assembleRelease`, `audio-core:test`, `sensor-core:test`, `training-core:test` gruen.

## Deviations from Plan

- Keine funktionalen Abweichungen. Die bestehenden Importer-Tests mussten ihre Dummy-Dauer von 1 s auf 60 s aendern, weil die neue Vorabpruefung 1 s zu Recht ablehnt.

## Issues Encountered

- Der volle `testDebugUnitTest`-Lauf ist wegen der bekannten DataStore-/Background-Collector-Flake nicht stabil. Die geaenderten Importer- und Bibliothekstests laufen isoliert gruen. Die Flake ist in 26-01 dokumentiert.
- Ein echter 13-Minuten-Import wurde nicht am Geraet wiederholt; die JVM-Tests decken Quelle, Ziel und Loeschpfad ab.

## Next Phase Readiness

- Der Import ist fuer „sehr lange Songs“ und „defekte Dateien“ gehaertet.
- Offen bleiben die manuellen Geraetepunkte aus 26-01 (Fokusverlust, Kopfhoerer, zweites Messgeraet).

---
*Summary: 2026-10-31*
