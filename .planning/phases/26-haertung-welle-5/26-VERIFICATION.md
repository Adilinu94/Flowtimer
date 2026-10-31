---
phase: 26-haertung-welle-5
status: human_needed
verified_at: 2026-10-31
verifier: main-agent
---

# Phase 26: Verifikation (Haertung, Welle 5)

## Ergebnis

**Status: human_needed.** Die Messung und der Prozess-Tod sind am Xiaomi
bestanden, die defekte Datei ist am Geraet belegt, und die Wiedergabe-Haertung
ist auf der JVM gruen. Fokusverlust und Kopfhoerer-Trennung brauchen einen
manuellen Eingriff; ein zweites Messgeraet stand nicht zur Verfuegung. Der
volle `testDebugUnitTest`-Lauf ist wegen der bekannten DataStore-/
Background-Collector-Flake nicht stabil, die geaenderten Bereiche laufen
isoliert gruen.

## Must-Haves

| Kriterium | Beleg | Status |
|---|---|---|
| Debug-Log pro Pause genau einmal | Geraete-Log: eine `RESTMUSIC`-Zeile | PASS |
| `|audibleDelta| <= 50 ms` nach Feinabgleich | `audibleDelta=-9` auf dem Xiaomi | PASS (1 Geraet) |
| Messung auf zwei Geraeten | zweites Geraet nicht verfuegbar | OPEN |
| `mediaPlayback` + Permission, Hintergrund ohne Absturz | Manifest, Lint, Release, Notification mit `FLAG_FOREGROUND_SERVICE`, kein Crash | PASS |
| Defekte/fehlende Datei -> PlaybackFailed, kein Retry | JVM-Test + Geraet: Datei geloescht -> „Nicht abspielbar“; wiederhergestellt -> spielt | PASS |
| Permanenter Fokusverlust pausiert dauerhaft | `permanentFocusLossNeverAutoResumes` | PASS (JVM); Geraet OPEN |
| Kopfhoerer ab bleibt pausiert | `headphonesUnpluggedKeepsTheSongPaused` | PASS (JVM); Geraet OPEN |
| Prozess-Tod ohne Waise/Absturz | `am force-stop`, Session `status=RECOVERED`, keine Musik | PASS |
| Quelle <25 s oder >12 min vor dem Kopieren abgelehnt | `TrackImporterTest` (Quelle, Ziel, kein Ordner) | PASS (JVM) |
| Importfehler nennt den Grund DE/EN | `importFailureText`-Test, `ResourceParityTest` | PASS |
| Keine Regression in `testDebugUnitTest` | 340 Tests, aber order-abhaengige DataStore-/Collector-Flake; geaenderte Tests isoliert gruen | PARTIAL |

## Requirement-Abdeckung

Phase 26 hat keine eigenen Requirement-IDs; sie haertet RM-UI-01 bis RM-UI-05.
Die Messung, der Fehlerzustand und der Import sind belegt. Der v4.0-Geraete-UAT
bleibt offen.

## Automatik-Gates

| Befehl | Ergebnis |
|---|---|
| `:app:compileDebugKotlin` | BUILD SUCCESSFUL |
| `:app:compileReleaseKotlin` | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` (gezielt: RestMusicOrchestrator, TrackImporter, RestMusicCard, RestMusicLibrary, ResourceParity) | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` (voll) | 340 Tests, zuletzt 2 order-abhaengige Fehler (`TimerPreferencesMigrationTest`, `RestMusicSettingsDefaultsTest`); bekannt, nicht in den neuen Tests |
| `:app:lintDebug` | BUILD SUCCESSFUL, 0 Errors |
| `:app:assembleRelease` | BUILD SUCCESSFUL |
| `:audio-core:test` | 45 Tests, 0 Fehler |
| `:sensor-core:test` | 173 Tests, 0 Fehler |
| `:training-core:test` | 46 Tests, 0 Fehler |

## Geraete-Nachweis

Xiaomi 21081111RG, Android 14.

- **Messung:** `RESTMUSIC drop=89980 deadline=626131351 seek=89006 positionAtDeadline=89966 deltaMs=-14 offset=5 audibleDelta=-9`. Eine Zeile, -9 ms.
- **Hintergrund:** TimerService mit Notification, `FLAG_FOREGROUND_SERVICE`; kein Absturz.
- **Prozess-Tod:** `am force-stop` waehrend der Pause, Neustart: Home, keine Musik, Session `status=RECOVERED`, kein `FATAL EXCEPTION`.
- **Defekte Datei:** `run-as ... rm files/resttracks/<name>.wav`, neue Pause -> „Nicht abspielbar · waehle einen anderen Song“; Datei aus `.bak` zurueck, naechste Pause spielt wieder.
- **Nicht am Geraet:** Fokusverlust (Poweramp nahm keinen Fokus an), Kopfhoerer-Trennung, zweites Geraet.
- Der Test-Geraetestand bleibt installiert: eine Uebung „Testen“, ein Song „Flowtimer-DropTest“ (2:00, Drop 1:29), keine aktive Session. Die WAV liegt zusaetzlich unter `/sdcard/Download/Flowtimer-DropTest.wav`.

## Offene Punkte

1. Fokusverlust mit einem echten Player am Geraet pruefen (Musik starten, Flowtimer pausiert, kein Auto-Resume).
2. Kopfhoerer waehrend einer Pause trennen; Musik muss pausiert bleiben.
3. Zweites Geraet fuer die Messung; sonst bleibt die Zwei-Geraete-Akzeptanz offen.
4. Test-Infrastruktur: DataStore-Singleton und App-Scope-Collectoren lecken zwischen Robolectric-Tests. Ein eigener Quick-Task sollte die Klassenisolation oder einen Reset-Hook sauber loesen.

---
*Verifikation: 2026-10-31*
