---
phase: 25-ui-feinschliff-welle-4
plan: 02
subsystem: ui
tags: [compose, rest-music, navigation, settings, device-uat]
requires:
  - phase: 25-ui-feinschliff-welle-4
    plan: 01
    provides: RestMusicCard, RestMusicSettingsContent, Bibliotheks-Aktion
  - phase: 24-rest-musik-wiedergabe
    provides: RestMusicOrchestrator, RestMusicUiState, RestMusicSettings
provides:
  - RestMusicCard in RestView zwischen Set-Punkten und Presets
  - Bibliotheks-Navigation aus der Pause mit korrekter Zurueck-Reihenfolge
  - Rest-Musik-Sektion in den Einstellungen mit echtem Schreibpfad
  - eine gemeinsame Definition von "spielbar"
affects: [26-haertung, v4-device-uat]
tech-stack:
  added: []
  patterns:
    - "Gemeinsame Fachregel statt zweiter Kopie: isPlayable() fuer Orchestrator und UI"
    - "Overlays vor der Stage in der Predictive-Back-Kette"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/restmusic/RestTrackPlayability.kt
  modified:
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicOrchestrator.kt
    - app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
key-decisions:
  - "Zurueck schliesst erst Editor, Bibliothek und Settings, dann die Stage: die Bibliothek liegt deckend ueber der laufenden Pause."
  - "Die Settings-Zeile nennt den konfigurierten Song auch ohne Analyse; 'nicht spielbar' gehoert in die Bibliothek."
  - "isPlayable() ist die einzige Regel fuer 'spielbar'; keine zweite Kopie im UI."
requirements-completed: [RM-UI-02, RM-UI-05]
duration: 30min (grob, ohne Vorlauf)
completed: 2026-10-31
---

# Phase 25 Plan 02: Verdrahtung, Navigation und Geraete-Smoke-Test

**Die Rest-Karte sitzt jetzt in der laufenden Pause, die Bibliothek laesst sich von dort oeffnen und Zurueck fuehrt zuerst dorthin zurueck. Die Einstellungen zeigen Modus, gewaehlten Song und Latenz und schreiben ueber RestMusicSettings. Auf dem Xiaomi 21081111RG wurde der komplette Weg einmal durchgeklickt.**

## Performance

- **Duration:** etwa 30 Minuten (erster Produktions-Commit 17:32:33, Abschluss 17:46)
- **Tasks:** 5
- **Files modified:** 5 (1 neu, 4 geaendert)

## Accomplishments

- `RestTrackPlayability.isPlayable()` ist die einzige Definition von "spielbar"; der Orchestrator filtert damit unveraendert wie zuvor.
- Die Rest-Karte steht zwischen Set-Punkten und Preset-Zeile, liest Orchestrator-Zustand, Modus und festen Song und oeffnet beim Tippen die Bibliothek.
- Langes Druecken oeffnet den Modus-Dialog; "Fester Song" bleibt ohne spielbaren Song deaktiviert und nennt den Grund.
- Die Einstellungen zeigen drei Modus-Segmente, den gewaehlten Song und den Latenz-Stepper (±10 ms, geklemmt auf ±200 ms) und schreiben ueber `RestMusicSettings`.
- Zurueck schliesst jetzt Editor, Bibliothek und Settings vor der Stage. Damit landet ein Zurueck aus der Bibliothek wieder in der laufenden Pause statt auf dem Tab.
- Auf dem Geraet verifiziert: Karte sichtbar, Modus-Dialog, Moduswechsel mit Badge, Settings-Sektion, Bibliothek oeffnen und Zurueck in die Pause. Kein Absturz im Log.

## Task Commits

1. **Task 1: eine Regel fuer spielbare Songs** — `e0f821f` (feat)
2. **Tasks 2 bis 4: Verdrahtung, Navigation, Settings** — `019b44d` (feat)
3. **Task 5: Gates und dieses SUMMARY** — folgt mit dem Dokumentations-Commit

Tasks 2 bis 4 teilen sich `AppTab.kt` und `SettingsScreen.kt`. Getrennte Commits haetten einen nicht kompilierbaren Zwischenstand erzeugt; deshalb liegen sie in einem buildbaren Commit.

## Files Created/Modified

Created:
- `restmusic/RestTrackPlayability.kt` — `isPlayable()` als gemeinsame Regel.

Modified:
- `restmusic/RestMusicOrchestrator.kt` — Filter auf `isPlayable()` umgestellt.
- `ui/session/SessionScreen.kt` — `onOpenRestMusic`, Zustands-Sammlung und Karte in `RestView`.
- `ui/AppTab.kt` — Karten-Navigation, Zurueck-Reihenfolge, Settings-Werte.
- `ui/components/SettingsScreen.kt` — neue Parameter und echte Sektion statt Platzhalter.

## Messwerte

| Gate | Ergebnis |
|---|---|
| `:app:compileDebugKotlin` | BUILD SUCCESSFUL |
| `:app:compileReleaseKotlin` | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` | 329 Tests, 0 Failures, 0 Errors, 0 Skipped |
| `:audio-core:test` | 45 Tests, 0 Failures |
| `:app:lintDebug` | BUILD SUCCESSFUL, 0 Errors, 33 Hinweise (vorbestehende Versions-/Gradle-Hinweise), keiner in den geaenderten Dateien |

## Geraete-Smoke-Test (Xiaomi 21081111RG, Android 14)

Ablauf auf dem angeschlossenen Handy:

1. Debug-APK installiert und gestartet; Onboarding uebersprungen.
2. Uebung "Bank-druecken" angelegt, Training gestartet, zwei Saetze geloggt.
3. REST zeigte die Karte mit "Rest-Musik aus" und "Tippen, um einen Song zu waehlen" zwischen Set-Punkten und Presets.
4. Langes Druecken oeffnete den Modus-Dialog; "Fester Song" zeigte den Hinweis auf die Bibliothek.
5. "Zufaellig" gewaehlt: die Karte zeigte danach das Badge "ZUFÄLLIG".
6. Einstellungen zeigten Modus-Segmente, "Gewaehlter Song: Keiner" und den Latenz-Stepper (Startwert 5 ms aus der Geraete-Latenz).
7. "Bibliothek oeffnen" zeigte die leere Bibliothek; Zurueck fuehrte zurueck in die Settings.
8. Aus der laufenden Pause die Karte geoeffnet und Zurueck gedrueckt: die Pause blieb stehen, die Session wurde **nicht** minimiert.
9. Kein `FATAL EXCEPTION` im Log. Testdaten danach ueber `pm clear` entfernt, App neu gestartet (Onboarding sichtbar).

Nicht ausgefuehrt: `:app:connectedDebugAndroidTest`. Das MIUI-Geraet lehnt die Test-APK-Installation mit `INSTALL_FAILED_USER_RESTRICTED` ab, auch nach Wecken, Entsperren und `svc power stayon usb`. Der instrumentierte `MigrationTest` bleibt damit weiterhin ungeprueft; die Host-Variante `RoomMigrationChainTest` bleibt der Ersatz.

## Deviations from Plan

**1. [Rule 3 - Blocking] Tasks 2 bis 4 in einem Commit**
- **Found during:** Task-Commit
- **Issue:** `AppTab.kt` traegt sowohl die Karten-/Navigations-Verdrahtung (Task 3) als auch die Settings-Werte (Task 4). Ein Zwischen-Commit nur mit `SessionScreen` haette nicht kompiliert.
- **Fix:** Ein buildbarer Commit fuer die drei Zusammenhaenge.
- **Verification:** `compileDebugKotlin` und `compileReleaseKotlin` gruen.

**2. [Rule 1 - Bug] DataStore-Tests flackerten im ersten Gesamtlauf**
- **Found during:** Task 5
- **Issue:** `TimerPreferencesTest` und `RestMusicSettingsTest` scheiterten einmal mit `IOException: Unable to rename … preferences_pb.tmp`. Ursache ist der prozessweite `preferencesDataStore`-Singleton, der nach dem Robolectric-Testklassenwechsel noch auf das geloeschte Temp-Verzeichnis der ersten Klasse zeigt.
- **Fix:** Kein Produktionsumbau. Die beiden Klassen allein und der zweite Gesamtlauf waren gruen (329/329). Der Fehler ist vorbestehend und orderabhaengig; er bleibt als Testinfrastruktur-Schuld notiert.
- **Verification:** Zweiter voller Lauf ohne Fehler.

## Issues Encountered

- MIUI blockiert die Installation von Test-APKs ueber Gradle. Die Haupt-App liess sich nach Wecken und Entsperren einmal installieren; danach war auch eine erneute Haupt-App-Installation gesperrt. Ein `adb uninstall` scheiterte mit `DELETE_FAILED_INTERNAL_ERROR`.
- `svc power stayon usb` und `screen_off_timeout` wurden fuer den Test gesetzt und danach zurueckgestellt (`stayon false`, 30 s).
- Der DataStore/Robolectric-Ordnungseffekt ist nicht neu, aber er kann den Test-Gate sporadisch rot machen. Eine saubere Loesung waere eine Test-Regel, die den DataStore-Singleton je Klasse zuruecksetzt.

## Next Phase Readiness

- Phase 25 ist mit diesem Plan vollstaendig: Karte, Dialog, Bibliotheks-Sprung und Settings-Sektion sind verdrahtet und auf der JVM plus einmal auf dem Geraet belegt.
- Offen bleibt der v4.0-Geraete-UAT: Schriftgroessen 200 %, echte Touch-Zonen, Light-Mode-Kontrast am Panel, Predictive-Back-Zusammenspiel und eine echte Drop-Wiedergabe mit importiertem Song.
- Ebenfalls offen: `ExoRestMusicPlayer.release()` wird nie gerufen, Ducking (N3) und der Editor-Zoom (N2) fehlen. Das ist Stoff fuer Phase 26.
- Phase 26 (Haertung) ist noch nicht geplant.

---
*Phase: 25-ui-feinschliff-welle-4*
*Completed: 2026-10-31*
