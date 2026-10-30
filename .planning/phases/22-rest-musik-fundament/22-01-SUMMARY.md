---
phase: 22-rest-musik-fundament
plan: 01
subsystem: data + library-ui
tags: [audio-core, room-v10, datastore, saf-import, robolectric, rest-music]
requires:
  - phase: 261026-2A
    provides: "Room v9 (calibration_profiles mit FK) als Ausgangspunkt fuer v10"
provides:
  - ":audio-core als reines JVM-Modul mit TrackAnalysis/Waveform/DropCandidate"
  - "Room v10: rest_tracks inkl. Index auf lastPlayedAt, MIGRATION_9_10, 10.json"
  - "Vier DataStore-Keys rest_music_* plus RestMusicSettings mit geklemmtem Offset"
  - "TrackImporter (SAF -> Datei -> Dauer -> Insert) und RestTrackRepository"
  - "RestMusicLibraryScreen samt Settings-Einstieg"
affects: [phase-23, phase-24, phase-25]
tech-stack:
  added: []
  patterns:
    - "Datei-Wahrheit: Zeile ist die Quelle, Datei folgt — Insert erst nach erfolgreichem Kopieren"
    - "Seam fuer nicht-Robolectric-faehige Android-APIs (MediaProbe)"
    - "Host-Migrationsbeweis durch Oeffnen einer echten Datei-DB via Room.databaseBuilder"
key-files:
  created:
    - audio-core/build.gradle.kts
    - audio-core/src/main/kotlin/com/flowtimer/audio/AnalysisModels.kt
    - audio-core/src/test/kotlin/com/flowtimer/audio/ModuleSmokeTest.kt
    - app/src/main/java/com/flowtimer/app/entity/RestTrackEntity.kt
    - app/src/main/java/com/flowtimer/app/data/db/RestTrackDao.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicMode.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicSettings.kt
    - app/src/main/java/com/flowtimer/app/restmusic/TrackImporter.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestTrackRepository.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryScreen.kt
    - app/src/main/res/drawable/ic_music.xml
    - app/src/test/java/com/flowtimer/app/restmusic/RestMusicSettingsTest.kt
    - app/src/test/java/com/flowtimer/app/restmusic/TrackImporterTest.kt
    - app/src/test/java/com/flowtimer/app/restmusic/RestTrackRepositoryTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryUiTest.kt
    - app/src/test/java/com/flowtimer/app/data/db/RestTrackDaoTest.kt
  modified:
    - settings.gradle.kts
    - app/build.gradle.kts
    - app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt
    - app/src/main/java/com/flowtimer/app/data/db/Migrations.kt
    - app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values-de/strings.xml
    - app/src/test/java/com/flowtimer/app/data/db/RoomMigrationChainTest.kt
    - app/src/androidTest/java/com/flowtimer/app/data/db/MigrationTest.kt
key-decisions:
  - "Kein SQL-DEFAULT in der 9->10-DDL: Kotlin-Defaults sind die einzige Quelle, niemand schreibt per Raw-SQL"
  - "Latenz-Offset kommt aus framesPerBuffer/sampleRate, weil AudioManager.PROPERTY_OUTPUT_LATENCY @hide ist"
  - "Dateiname ist immer eine UUID + gefilterte Endung; der Display-Name kann keinen Pfad adressieren"
  - "Import-Reihenfolge kopieren -> Dauer -> Insert, damit jeder Fehler genau eine Aufraeumaktion hat"
  - "Bibliothek oeffnet als eigene Overlay-Route ueber Settings; Back fuehrt zurueck nach Settings"
  - "Kein Modus- oder Latenz-Regler im Screen: das ist Phase 25, hier bewusst nicht vorweggenommen"
requirements-completed: [RM-FND-01, RM-LIB-01, RM-LIB-02, RM-LIB-03, RM-SET-01]
duration: single session
completed: 2026-10-30
---

# Phase 22 Plan 01: Fundament (Welle 1)

**Das Fundament steht: ein JVM-Modul für die DSP-Modelle, Room v10 mit der Song-Bibliothek, vier DataStore-Keys, ein sauberer Import-/Löschpfad und ein Bibliotheks-Screen. Wiedergabe, Analyse und Drop-Markierung sind bewusst noch nicht enthalten.**

## Accomplishments

- `:audio-core` als reines Kotlin/JVM-Modul eingebunden (`TrackAnalysis`, `Waveform`, `DropCandidate`) mit eigenem Testlauf.
- Room auf v10 gehoben: `rest_tracks` (BLOB-Waveform, Drops als CSV, `analysisVersion` statt magischer Drop-Werte), Index auf `lastPlayedAt`, `MIGRATION_9_10`, KSP-Schema `10.json`.
- Migrationsweg auf dem Host bewiesen: `RoomMigrationChainTest` öffnet echte v3-, v8- und v9-Datei-Datenbanken über `Room.databaseBuilder` und lässt Room validieren; der instrumentierte `MigrationTest` kennt jetzt zusätzlich 9→10 und die 3→10-Kette.
- Vier DataStore-Keys (`rest_music_mode`, `_track_id`, `_latency_ms`, `_last_track_id`) plus `RestMusicSettings`-Fassade; Offset auf −200…+200 geklemmt beim Lesen **und** Schreiben, unbekannter Modus liest als `OFF`.
- `TrackImporter` kopiert die SAF-Quelle nach `filesDir/resttracks/<uuid>.<endung>`, liest die Dauer über den `MediaProbe`-Seam und fügt erst dann die Zeile ein; jeder Fehler räumt die kopierte Datei ab.
- `RestTrackRepository` mit `observeAll` / `import` / `remove` / `markPlayed`; Löschen entfernt Zeile zuerst, eine fehlende Datei ist kein Fehler.
- `RestMusicLibraryScreen` mit Import (`OpenDocument`, keine Laufzeit-Permission), Liste mit Titel/Dauer/„noch nicht analysiert", Löschdialog mit betonter Sicherheitsoption und Empty-State; Einstieg über eine neue Settings-Karte.
- Alle Strings in `values/` und `values-de/` ergänzt (`ResourceParityTest` grün).

## Gate-Protokoll (gemessen 2026-10-30)

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Modul-Test | `./gradlew :audio-core:test` | 1 Suite, 6 Tests, 0 Fehler |
| Unit-Tests App | `./gradlew :app:testDebugUnitTest` | 42 Suiten, 270 Tests, 0 Fehler, 0 übersprungen |
| Release-Kompilierung | `./gradlew :app:compileReleaseKotlin` | BUILD SUCCESSFUL |
| Lint | `./gradlew :app:lintDebug` | BUILD SUCCESSFUL, keine Findings in neuem Code |

Testzuwachs gegenüber dem Stand vor dem Plan: 25 Tests (v3-Kette erweitert, v9→v10-Fall, DAO, Importer, Repository, Settings, UI).

## Bewusste Abweichungen vom Plan

1. **`PROPERTY_OUTPUT_LATENCY` ist nicht öffentlich.** Die Konstante ist `@hide` und kompiliert nicht gegen das SDK. Die Geräte-Latenz wird deshalb aus `PROPERTY_OUTPUT_FRAMES_PER_BUFFER` und `PROPERTY_OUTPUT_SAMPLE_RATE` abgeleitet (eine Pufferlänge als Untergrenze). Unsinnige Werte werden zu 0.
2. **Keine SQL-DEFAULTs in der 9→10-DDL**, obwohl der Bauplan sie skizziert: Kotlin-Defaults sind die einzige Quelle, und es gibt keinen Raw-SQL-Insert-Pfad. Room validiert das Schema ohne sie.
3. **Der Bibliotheks-Screen hat einen `ic_music`-Glyph** für die Settings-Karte; der Bestand enthielt kein Musik-Icon.

## Grenzen / offene Punkte

1. **Instrumentierte Tests sind weiterhin nicht ausgeführt**: `INSTALL_FAILED_USER_RESTRICTED` auf dem Testgerät. `MigrationTest` (9→10, 3→10) kompiliert, ist aber nicht auf Hardware gelaufen; der Host-Beweis ist `RoomMigrationChainTest`.
2. **Kein echter Gerätelauf der UI.** Der Screen ist über Robolectric-Compose-Tests mit der echten `FlowtimerApp`, Room-DB und Repository geprüft (Empty-State, Zeile, Löschdialog). Layout auf Hardware, SAF-Picker und Audiofokus sind ungeprüft.
3. **Analyse existiert noch nicht**: `waveform` ist leer, `dropsMsCsv` leer, `analysisVersion = 0`. Die Bibliothek zeigt deshalb bei jedem Song „noch nicht analysiert".
4. **Keine Auswahl für die Pause**: `rest_music_mode`/`track_id` sind gespeichert, aber noch nirgends gelesen — das ist Phase 25.
5. **Waveform-Speicherung ungetestet in Größe**: `10.json` deklariert `waveform` als BLOB ohne Längenprüfung; die 1600-Spalten-Konvention lebt in `:audio-core`, nicht im Schema.
6. **Kein Aufräumen verwaister Dateien beim Start**: nur `SoundStore` macht das bisher für Klingeltöne; für `resttracks/` fehlt das analog (Phase 23 kann es beim ersten Playback ergänzen).
