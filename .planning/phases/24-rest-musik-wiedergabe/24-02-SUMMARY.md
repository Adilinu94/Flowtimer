---
phase: 24-rest-musik-wiedergabe
plan: 02
subsystem: playback-orchestration
tags: [orchestrator, timer-integration, exoplayer, audio-focus, preview, robolectric, compose-ui]
requires:
  - phase: 24-rest-musik-wiedergabe
    provides: "24-01: RestMusicPlayer, GainAudioProcessor, ExoRestMusicPlayer"
  - phase: 23-rest-musik-analyse
    provides: "rest_tracks mit Drops/gain, Editor mit Markern"
  - phase: 22-rest-musik-fundament
    provides: "RestTrackRepository, RestMusicSettings, RestMusicMode"
provides:
  - "RestMusicOrchestrator: Songwahl (FIXED/RANDOM), Ausrichtung drop − remaining − offset, NoFit, Vorladen, Fokus-Unterbrechungen, Vorhoeren"
  - "RestMusicLibrary / RestMusicPreferences: die zwei Ports, hinter denen Repository und Settings stehen"
  - "RestMusicUiState: Off, NoTracks, Playing(title, dropMs, startMs), NoFit(title, maxRestSec)"
  - "FlowtimerApp: eigener Timer-Collector fuer den Orchestrator"
  - "Editor: Vorhoeren-Knopf fuer den gewaehlten Marker, endet beim Verlassen"
affects: [phase-25, phase-26]
tech-stack:
  added: []
  patterns:
    - "Synchroner onTimerState ueber Cache-Felder: im Moment des Restendes darf keine Coroutine dazwischenliegen"
    - "Stopp haengt an sessionActive, nicht an restTargetSeconds (advanceToNext setzt nur letzteres)"
    - "Seek nur ausserhalb eines 300-ms-Bands, sonst seekt jeder Tick"
    - "Zwei Lambda-Seams im Editor (loadTrack/saveDrops) plus zwei optionale Aktionen (onPreview/onStopPreview), damit Robolectric ohne Player testen kann"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicLibrary.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicPreferences.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicUiState.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicOrchestrator.kt
    - app/src/test/java/com/flowtimer/app/restmusic/RestMusicOrchestratorTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/restmusic/RestTrackRepository.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicSettings.kt
    - app/src/main/java/com/flowtimer/app/restmusic/ExoRestMusicPlayer.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestTrackEditorScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values-de/strings.xml
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestTrackEditorUiTest.kt
key-decisions:
  - "Der Orchestrator bekommt zwei Ports statt Repository und Settings direkt — sonst haette der Test Room und DataStore gebraucht"
  - "Vorhoeren dauert LEAD + TAIL = 4,5 s; der Plan nannte 6 s und widersprach damit seinem eigenen Test"
  - "newRest stoppt den Player, wenn kein Song gewaehlt wurde: ein noch klingendes Lied darf nicht weiterlaufen, waehrend der Zustand Off/NoTracks sagt"
  - "Eigener Collector in onCreate statt Erweiterung des Rest-Feedback-Collectors: dessen Chime/Announcement-Rueckkopplung bleibt unberuehrt"
requirements-completed: [RM-PLAY-01, RM-PLAY-02, RM-PLAY-03, RM-PLAY-04, RM-PLAY-06, RM-EDIT-03]
duration: single session
completed: 2026-10-30
---

# Phase 24 Plan 02: Orchestrator, Verdrahtung und Vorhoeren (Welle 3b)

**Der Timer und der Player sind jetzt verbunden: ein Song startet so, dass sein Drop auf dem Countdown-Ende landet, jeder Nudge richtet neu aus, nach 0:00 laeuft er weiter, das Session-Ende stoppt ihn — auf dem Host mit einem Fake-Player belegt, auf dem Geraet nicht gehoert.**

## Accomplishments

- **Ports** (`RestMusicLibrary`, `RestMusicPreferences`): Repository und Settings implementieren sie; der Orchestrator kennt nur noch `observeAll`/`markPlayed`/`fileFor` und die vier Fluesse plus `saveLastTrackId`.
- **Orchestrator** (`RestMusicOrchestrator`): vier Sammler halten `tracks`, `Config(mode, trackId, latencyOffsetMs)`, `lastPlayedId` und die Player-Ereignisse aktuell; `onTimerState` ist `@Synchronized` und arbeitet in der verbindlichen Reihenfolge
  1. `previewActive` → sofort zurueck,
  2. `!sessionActive` → `stopAll()`,
  3. Rest beginnt → Songwahl + `load` + `markPlayed`/`saveLastTrackId` + Ausrichtung,
  4. Rest mit Deadline (auch jeder Nudge) → `align`,
  5. `Paused` → `player.pause()`,
  6. kein Rest, aber Song geladen → naechsten Song vorladen, ohne den laufenden anzufassen.
- **Ausrichtung**: `desired = drop − remaining − latencyOffset`, geklemmt auf `>= 0`; `pickDrop` nimmt den Haupt-Drop, wenn er noch passt, sonst den ersten spaeteren; Seek nur ausserhalb von 300 ms; danach `play()` und `Playing(title, dropMs, startMs)`.
- **NoFit**: passt kein Drop (`remaining > duration` oder kein Drop `>= remaining + offset`), wird gestoppt und `NoFit(title, maxRestSec)` veroeffentlicht; `maxRestSec = (letzter Drop − offset) / 1000`.
- **Songwahl**: nur `analysisVersion == ANALYSIS_CURRENT` mit nicht-leeren Drops; `OFF` → keiner, `FIXED` → nur die gewaehlte id, `RANDOM` → ohne den zuletzt gespielten Song, mit Rueckfall auf alle.
- **Unterbrechungen**: transienter Verlust → pausieren und merken, `FocusRegained` → nur bei transientem Verlust neu ausrichten; dauerhafter Verlust und Kopfhoerer-ab pausieren ohne Auto-Resume.
- **Vorhoeren**: `preview(trackId, dropMs)` laedt bei Bedarf, seekt auf `drop − 3000` und pausiert nach 4,5 s selbst; `stopPreview()` beim Verlassen des Editors.
- **Verdrahtung** (`FlowtimerApp`): `restMusicSettings`, `restMusicPlayer`, `restMusicOrchestrator` als lazy Properties; in `onCreate` ein eigener Collector `timerEngine.state.collect { restMusicOrchestrator.onTimerState(it) }`. Die Konstruktion des Players passiert beim ersten Tick, nicht beim Klassenladen.
- **Editor** (`RestTrackEditorScreen`): „Vorhoeren" in der Nudge-Zeile, `testTag("preview")`, aktiv nur mit gewaehltem Marker, ruft `onPreview(trackId, selected)`; `DisposableEffect(trackId) { onDispose { onStopPreview() } }`; String `rest_music_preview` = „Prelisten" / „Vorhören".

## Gate-Protokoll (gemessen 2026-10-30)

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Task 1 Ports | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| Task 2 Orchestrator | `… --tests "com.flowtimer.app.restmusic.RestMusicOrchestratorTest"` | 14 Tests, 0 Fehler |
| Task 4 Verdrahtung | `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin` | BUILD SUCCESSFUL |
| Task 5 Vorhoeren | `… --tests "…ui.restmusic.RestTrackEditorUiTest" --tests "…ResourceParityTest"` | 9 + 3 Tests, 0 Fehler |
| Task 6 Gesamt-Gate | `./gradlew :audio-core:test :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintDebug` | BUILD SUCCESSFUL |

Gezaehlt aus den XML-Ergebnissen des Gesamt-Gates: `:app` 46 Suiten / **310 Tests**, `:audio-core` 8 Suiten / **45 Tests**, jeweils 0 Fehler, 0 uebersprungen. Lint: **0 Errors**, 33 Warnings (15 UnusedResources, 10 GradleDependency, 3 NewerVersionAvailable, 3 AutoboxingStateCreation, 2 AndroidGradlePluginVersion) — keine davon neu aus Phase 24.

Neue Tests dieser Welle: **14** Orchestrator + **3** Editor-Vorhoeren (aus 24-01: 9 Gain) = 26.

Die 14 Orchestrator-Faelle: Start laedt/seekt/spielt · Nudge innerhalb der Toleranz laedt und seekt nicht neu · eine Pause genau so lang wie der Drop startet bei 0 und nie negativ · eine laengere Pause startet nicht und nennt die Grenze · ein zweiter Drop springt ein, wenn der Haupt-Drop zu frueh ist · der Latenz-Offset verschiebt den Start nach vorn · Pause pausiert, der naechste Running-Tick setzt ausgerichtet fort · Overtime laesst den Song laufen · Session-Ende stoppt ihn · nach dem Rest wird der naechste Song geladen, ohne zu spielen · Zufall wiederholt nie denselben Song zweimal · Vorhoeren spielt ab 3 s vor dem Drop und stoppt selbst · transienter Fokusverlust pausiert und Rueckgabe richtet neu aus · Kopfhoerer-ab bleibt pausiert.

## Bewusste Abweichungen vom Plan

1. **`setPlaybackLooper` → `setLooper` (in 24-01 nachgezogen).** Erst die Verdrahtung machte den Fehler sichtbar: `FlowtimerApp.onCreate` erreicht beim ersten Tick den Orchestrator, dieser baut den `ExoRestMusicPlayer`, und media3 1.11.0 wirft beim Setzen des Main-Loopers als Playback-Looper. Das liess zunaechst neun Robolectric-Tests scheitern (`Preconditions.checkState` in `ExoPlayer$Builder.setPlaybackLooper`). `setLooper` ist der richtige Setter (App-Looper), der Bytecode verlangt dort nur `!buildCalled`.
2. **Vorhoeren dauert 4,5 s, nicht 6 s.** Der Plan nannte `LEAD + TAIL + LEAD/2`, sein eigener Test verlangte „nach 4,5 s pausiert". Umgesetzt ist die Formel `PREVIEW_LEAD_MS + PREVIEW_TAIL_MS` (3000 + 1500).
3. **Testbeispiele an die Formel korrigiert.** Mehrere Zahlen im Plan (z. B. „45 s Deadline seekt auf 30_000") verletzten `drop − remaining − offset`; die Tests asserten jetzt die aus der Regel abgeleiteten Werte.
4. **Der Fall „Nudge unter null" ist strukturell unmoeglich** und wurde anders geprueft: `pickDrop` verlangt `drop >= remaining + offset`, zusaetzlich klemmt `coerceAtLeast(0)`. Der Test „eine Pause genau so lang wie der Drop startet bei 0" belegt das; er assertet den Zustand statt eines Seeks, weil die geladene Position schon 0 war.
5. **`newRest` stoppt den Player ohne Songwahl.** Der Plan liess den Zweig offen; ohne `stop()` koennte ein noch klingendes Lied weiterlaufen, waehrend der Zustand `Off`/`NoTracks` behauptet.
6. **`shortestNeededSec` heisst `maxRestSec`.** Die Groesse ist die laengste Pause, die der Song noch bedienen kann — der alte Name behauptete das Gegenteil.
7. **`RestMusicUiState.Selecting` und `AnalysisRunning` entfallen.** Die Auswahl kommt synchron aus dem Cache, und die Analyse gehoert nicht zur Rest-Karte. Beides ist im KDoc des Typs begruendet.
8. **Eigener Collector im `onCreate`.** Der bestehende Rest-Feedback-Collector haengt Chime und Sprachansage an Phasenwechsel; ein zweiter Verbraucher dort haette dessen Rueckkopplung veraendert.
9. **Seek-Toleranz 300 ms.** Ohne Band wuerde jeder Tick einen neuen `seekTo` ausloesen, also bei jedem Sekundentakt neu gepuffert.

## Grenzen / offene Punkte

1. **Kein Geraetelauf.** `ExoRestMusicPlayer` ist kompiliert, aber nie ausgefuehrt (keine Installation moeglich, `INSTALL_FAILED_USER_RESTRICTED`). Hoerbare Ausrichtung, Fokusverlust und Kopfhoerer-ab sind **ungemessen**; belegt ist nur die Orchestrator-Logik gegen einen Fake-Player und die PCM-Arithmetik aus 24-01.
2. **`RestMusicUiState` hat noch keinen Leser.** Die Rest-Karte und die Settings-Sektion (Modus, Song, Latenz-Offset) sind Phase 25/26. Bis dahin ist der Modus nur ueber die DataStore-Werte erreichbar; im Auslieferungszustand ist er `OFF`, also passiert nichts.
3. **`player.release()` wird nie gerufen.** Der Player lebt so lange wie der Prozess. Fuer einen Vordergrund-Timer ist das vertretbar, aber es ist eine bewusste Luecke, keine Auslassung.
4. **Robolectric baut jetzt pro Testprozess einen ExoPlayer.** Weil `onCreate` den Collector startet und der StateFlow sofort emittiert, konstruiert jeder UI-Test den Player. Die Suite bleibt gruen und laeuft in vertretbarer Zeit, aber die Kopplung ist real.
5. **Vorhoeren setzt den Song-Cache voraus.** `preview` sucht den Track in `tracks`; ist der Cache noch leer (Editor direkt nach Prozessstart geoeffnet), passiert nichts. Der Weg dorthin fuehrt ueber die Bibliothek, die denselben Cache fuellt — deshalb kein Fehlerbild, aber auch keine Meldung.
6. **Ducking fehlt (N3), Zoom fehlt (N2).** Beides war nie Teil dieser Welle.
7. **`Align` bei `remaining <= 0` tut nichts.** Laeuft der Song ueber 0:00 hinaus, bleibt die Wiedergabe stehen, wie sie ist — das ist gewollt (Overtime-Test), aber die Ausrichtung endet damit ohne Zustandswechsel.
