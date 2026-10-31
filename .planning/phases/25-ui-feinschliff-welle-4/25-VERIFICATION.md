---
phase: 25-ui-feinschliff-welle-4
status: passed
verified_at: 2026-10-31
verifier: main-agent
---

# Phase 25: Verifikation (UI-Feinschliff, Welle 4)

## Ergebnis

**Status: passed.** Beide Plaene sind umgesetzt, die Automatik-Gates sind gruen,
und der komplette Bedienweg wurde einmal auf dem Xiaomi 21081111RG
(Android 14) durchgeklickt. Der v4.0-Geraete-UAT bleibt als eigener Punkt
offen, weil er echte Songs, 200-%-Schrift und Light-Mode-Kontrast am Panel
verlangt.

## Must-Haves

| Kriterium | Beleg | Status |
|---|---|---|
| Rest-Karte zeigt Off/NoTracks/Playing/NoFit in gleicher Hoehe | `25-01-SUMMARY.md`, 9 Robolectric-Faelle; Gerät: Karte in REST sichtbar | PASS |
| Langes Druecken oeffnet den Modus-Dialog; FIXED ohne Song gesperrt | `RestMusicCardUiTest`; Gerät: Dialog mit Hinweis | PASS |
| Settings zeigen Modus, gewaehlten Song und Latenz (±10 ms, ±200 ms) | `RestMusicSettingsSectionUiTest`; Gerät: Sektion sichtbar | PASS |
| Bibliothek setzt und markiert den festen Song | `RestMusicLibraryUiTest`; Gerät: Bibliothek oeffenbar | PASS |
| Karte zwischen Set-Punkten und Presets, Orchestrator-Zustand gelesen | `SessionScreen.kt`, Gerät: Position bestaetigt | PASS |
| Moduswechsel wirkt ohne Neustart | Gerät: Badge "ZUFÄLLIG" nach Auswahl; DataStore-Flow | PASS |
| Tippen oeffnet die Bibliothek, Zurueck schliesst sie vor der Stage | Gerät: Zurueck fuehrte in die laufende Pause | PASS |
| Settings schreiben ueber `RestMusicSettings`, kein UI-Zugriff auf den Player | Code-Review `25-REVIEW.md` | PASS |
| Beide Sprachen vollstaendig, Light-Mode ueber Tokens, keine Deko-Animation | `ResourceParityTest`, Light-Render-Test, Code-Review | PASS |

## Requirement-Abdeckung

| Requirement | Plan | Status |
|---|---|---|
| RM-UI-01 | 25-01, verdrahtet in 25-02 | PASS |
| RM-UI-02 | 25-02 | PASS |
| RM-UI-03 | 25-01, verdrahtet in 25-02 | PASS |
| RM-UI-04 | 25-01, verdrahtet in 25-02 | PASS |
| RM-UI-05 | 25-02 | PASS |

## Automatik-Gates

| Befehl | Ergebnis |
|---|---|
| `:app:compileDebugKotlin` | BUILD SUCCESSFUL |
| `:app:compileReleaseKotlin` | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` | 329 Tests, 0 Failures, 0 Errors, 0 Skipped |
| `:audio-core:test` | 45 Tests, 0 Failures |
| `:sensor-core:test` / `:training-core:test` | BUILD SUCCESSFUL, Tests up-to-date |
| `:app:lintDebug` | BUILD SUCCESSFUL, 0 Errors, keine Befunde in den geaenderten Dateien |

## Geraete-Nachweis

Auf dem Xiaomi 21081111RG, Android 14, einmal durchgefuehrt:

1. Onboarding uebersprungen, Uebung angelegt, Training gestartet.
2. Zwei Saetze geloggt; REST zeigte die Karte an der geplanten Stelle.
3. Modus-Dialog und Moduswechsel ("Zufaellig") inklusive Badge.
4. Settings-Sektion mit Modus, gewaehltem Song, Latenz-Stepper und Bibliotheks-Knopf.
5. Bibliothek aus der Pause geoeffnet, Zurueck fuehrte in die laufende Pause.
6. Kein `FATAL EXCEPTION` im Log.

Nicht ausgefuehrt: instrumentierter `MigrationTest`. Das Geraet lehnt die
Test-APK-Installation mit `INSTALL_FAILED_USER_RESTRICTED` ab. Die
Host-Variante `RoomMigrationChainTest` bleibt der Ersatz.

## Offene Punkte

- v4.0-Geraete-UAT mit echtem importiertem Song, echter Drop-Wiedergabe,
  200-%-Schrift, Light-Mode-Kontrast und Predictive Back.
- `ExoRestMusicPlayer.release()` wird nie gerufen, Ducking (N3) und
  Editor-Zoom (N2) fehlen. Stoff fuer Phase 26.
- DataStore/Robolectric-Ordnungseffekt kann den Test-Gate sporadisch rot
  machen; im zweiten Lauf waren alle 329 Tests gruen.

---
*Verifikation: 2026-10-31*
