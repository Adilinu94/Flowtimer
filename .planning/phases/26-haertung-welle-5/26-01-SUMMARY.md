---
phase: 26-haertung-welle-5
plan: 01
subsystem: restmusic
tags: [rest-music, exoplayer, foreground-service, measurement, device-uat, focus-loss]
requires:
  - phase: 24-rest-musik-wiedergabe
    provides: RestMusicOrchestrator, ExoRestMusicPlayer, RestMusicUiState
  - phase: 25-ui-feinschliff-welle-4
    provides: RestMusicCard mit PlaybackFailed-Zustand
provides:
  - RestMusicMeasurement und ein Debug-Log pro beendeter Pause
  - mediaPlayback im Foreground-Service samt Permission
  - PlaybackFailed bei defekter oder fehlender Audiodatei
  - permanenter Fokusverlust bleibt pausiert
  - Geraete-Messung mit audibleDelta = -9 ms
affects: [v4-device-uat, 26-verification]
tech-stack:
  added: []
  patterns:
    - "Mess-Seam statt Log im Orchestrator: die Rechnung ist testbar, der Debug-Build loggt nur Zahlen"
    - "Datei-Existenz vor dem Player pruefen, damit eine geloeschte Datei nicht als Playing erscheint"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicMeasurement.kt
  modified:
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicOrchestrator.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicPlayer.kt
    - app/src/main/java/com/flowtimer/app/restmusic/ExoRestMusicPlayer.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicUiState.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicLibrary.kt
    - app/src/main/java/com/flowtimer/app/restmusic/RestTrackRepository.kt
    - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicCard.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values-de/strings.xml
    - app/src/test/java/com/flowtimer/app/restmusic/RestMusicOrchestratorTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicCardUiTest.kt
key-decisions:
  - "deltaMs ist die Dateiposition minus Drop; audibleDeltaMs addiert den Latenz-Ausgleich. Akzeptiert wird |audibleDeltaMs| <= 50."
  - "Eine fehlende Datei wird vor dem Player geprueft, nicht erst vom ExoPlayer-Fehler erwartet."
  - "Das DataStore-Singleton-Experiment wurde zurueckgenommen; es hat die Robolectric-Suite nicht stabilisiert."
requirements-completed: []
duration: 60min (grob, inkl. Geraete-Checkpoint)
completed: 2026-10-31
---

# Phase 26 Plan 01: Messung, Foreground-Typ und Wiedergabe-Haertung

**Die reale Abweichung ist gemessen: `drop=89980`, `positionAtDeadline=89966`, `deltaMs=-14`, `offset=5`, `audibleDelta=-9 ms`. Der Prozess-Tod wurde als RECOVERED verarbeitet, eine geloeschte Audiodatei zeigt „Nicht abspielbar“, und der TimerService laeuft im Hintergrund mit Notification. Fokusverlust und Kopfhoerer-Trennung bleiben als manuelle Geraetepunkte offen, ebenso das zweite Messgeraet.**

## Performance

- **Duration:** etwa 60 Minuten inklusive Geraete-Checkpoint
- **Tasks:** 5 (4 automatisch, 1 blockierender Geraete-Checkpoint)
- **Files modified:** 13 (1 neu, 12 geaendert)

## Accomplishments

- `RestMusicMeasurement` + Debug-Log: genau eine Zeile pro beendeter Pause mit `drop`, `deadline`, `seek`, `positionAtDeadline`, `deltaMs`, `offset`, `audibleDelta`. Der Overshoot des 200-ms-Ticks wird herausgerechnet.
- `TimerService` deklariert `specialUse|connectedDevice|mediaPlayback`; `FOREGROUND_SERVICE_MEDIA_PLAYBACK` ist gesetzt. Lint und `assembleRelease` gruen, die Notification traegt `FLAG_FOREGROUND_SERVICE`.
- `PlayerInterruption.PlaybackFailed` und `onPlayerError` beenden die Wiedergabe sichtbar statt in einer Retry-Schleife. Die Karte zeigt den Song und „Nicht abspielbar · waehle einen anderen Song“.
- `RestMusicLibrary.exists()` prueft vor `newRest`/`prepareNext`, ob die Datei noch da ist. Auf dem Xiaomi verifiziert: Datei geloescht, neue Pause -> PlaybackFailed; Datei zurueck, naechste Pause spielt wieder.
- Permanenter Fokusverlust ist auf der JVM belegt (`permanentFocusLossNeverAutoResumes`); die naechste Pause startet wieder.

## Task Commits

1. **Mess-Seam:** `a9a5924` (mit PlaybackFailed und Fokus-Tests)
2. **Manifest/FGS:** `2212798`
3. **Fehlende Datei:** `7cb8128`
4. **Gate:** `:app:compileDebugKotlin`, `:app:compileReleaseKotlin`, `:app:lintDebug`, `:app:assembleRelease`, gezielte Restmusic-Tests gruen
5. **Geraete-Checkpoint:** teilweise bestanden (siehe unten)

## Geraete-Nachweis (Xiaomi 21081111RG, Android 14)

| Punkt | Ergebnis |
|---|---|
| Messung | `drop=89980 deadline=626131351 seek=89006 positionAtDeadline=89966 deltaMs=-14 offset=5 audibleDelta=-9` -> **-9 ms**, innerhalb 50 ms |
| Hintergrund | TimerService mit Notification, `FLAG_FOREGROUND_SERVICE`, kein Absturz |
| Prozess-Tod | `am force-stop` waehrend der Pause, Neustart: keine Musik, kein Absturz, Session `status=RECOVERED` |
| Defekte Datei | Datei geloescht, neue Pause -> „Nicht abspielbar · waehle einen anderen Song“; Datei wiederhergestellt, naechste Pause spielt |
| Fokusverlust | nicht am Geraet ausgeloest (Poweramp nahm keinen Fokus); JVM-Test gruen |
| Kopfhoerer ab | nicht moeglich (kein physischer Eingriff) |
| Zweites Geraet | nicht verfuegbar; Messung dort offen |

## Deviations from Plan

- **DataStore-Experiment:** Ein WeakHashMap-/Pfad-Ansatz sollte die bekannte Robolectric-Flake beheben. Er hat die Suite nicht stabilisiert (weiterhin IOException, Defaults- und Hintergrundfehler) und wurde mit `d9932b0` zurueckgenommen. Die Flake bleibt als Test-Infrastruktur-Thema offen.
- **Fehlende-Datei-Pruefung:** Beim Geraetest zeigte sich, dass ExoPlayer eine bereits geoeffnete, danach geloeschte Datei weiter abspielt. `exists()` schliesst diese Luecke vor dem Laden.
- **Tasks 1 und 3** teilen sich `RestMusicOrchestrator.kt` und den Test; sie wurden in einem buildbaren Commit zusammengefasst.

## Issues Encountered

- MIUI blockiert wiederholte `adb install`-Versuche, sobald der Bildschirm gesperrt ist. `KEYCODE_WAKEUP` + `wm dismiss-keyguard` loest es.
- Der volle `testDebugUnitTest`-Lauf ist order-abhaengig: 340 Tests, zuletzt 2 Fehler in `TimerPreferencesMigrationTest` und `RestMusicSettingsDefaultsTest` (DataStore/Background-Collector), waehrend die geaenderten Restmusic-/Importer-Tests isoliert gruen sind. Das ist die bekannte Flake, keine Regression der neuen Tests.
- `Poweramp` nahm den Audio-Fokus nicht an; ein anderer Player oder ein manueller Test bleibt noetig.

## Next Phase Readiness

- 26-02 ist umgesetzt und gated.
- Fuer den Abschluss von Phase 26 fehlen: Fokusverlust am Geraet, Kopfhoerer-Trennung, zweites Messgeraet.
- Die Test-Infrastruktur (DataStore-Singleton + App-Scope-Collectoren) braucht einen eigenen Quick-Task.

---
*Summary: 2026-10-31*
