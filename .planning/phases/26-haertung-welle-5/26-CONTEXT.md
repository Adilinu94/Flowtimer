# Phase 26: Härtung (Welle 5) — Kontext

## Ziel

Die Rest-Musik über den glücklichen Pfad hinaus absichern. Die Welle prüft die
reale Timing-Abweichung, erklärt den Foreground-Service-Typ für Medien,
übersteht Prozess-Tod und Fokusverlust, fängt defekte Dateien ab und lehnt
sehr lange Songs ab, bevor sie kopiert werden.

Quelle: `docs/BAUPLAN_REST_MUSIK_DROP_SYNC_2026-10-30.md`, Welle 5 und §12.
Nachfolger von Phase 25 (UI-Feinschliff), die am 2026-10-31 abgeschlossen wurde.

## Umfang

| Punkt | Umsetzung in |
|---|---|
| Reale Abweichung messen, ≤ 50 ms nach Feinabgleich | 26-01, Debug-Log + Geräte-Checkpoint |
| Manifest/FGS-Typ `mediaPlayback` | 26-01 |
| Prozess-Tod ohne Waise und ohne Absturz | 26-01, Geräte-Checkpoint |
| Fokusverlust und Kopfhörer ab | 26-01, Test + Geräte-Checkpoint |
| Defekte Dateien bei Import, Analyse und Wiedergabe | 26-01 (Wiedergabe), 26-02 (Import) |
| Sehr lange Songs | 26-02, Vorabprüfung vor dem Kopieren |

## Entscheidungen

1. **Messgröße.** Der Debug-Log schreibt `positionAtDeadline`, `deltaMs` und
   `audibleDeltaMs`. `deltaMs` ist die reine Dateiposition minus Drop und liegt
   bei korrektem Latenz-Ausgleich nahe `-offset`. Akzeptiert wird
   `|audibleDeltaMs| ≤ 50`, also `deltaMs + latencyOffsetMs`. Das ist die
   hörbare Abweichung, soweit sie ohne Loopback messbar ist. Ein echter
   Ausgabe-Loopback bleibt ein manueller Hörtest.
2. **Zwei Geräte.** Der Xiaomi 21081111RG ist das erste Gerät. Das zweite Gerät
   ist ein blockierender Checkpoint. Falls keins verfügbar ist, wird das ehrlich
   als offener UAT-Punkt dokumentiert, nicht als bestanden gezählt.
3. **Defekte Wiedergabe.** Ein `onPlayerError` bekommt einen eigenen
   UI-Zustand `PlaybackFailed` und eine Suspension, damit der nächste Tick
   nicht erneut startet. Kein Endlos-Retry, keine stille „Playing"-Anzeige.
4. **Lange Songs.** `AnalysisLimits` (25 s bis 12 min) wird schon im Importer
   geprüft, zuerst an der Quelle, damit keine große Datei kopiert wird. Die
   Bibliothek nennt den konkreten Grund statt „Import failed".

## Bewusst nicht in dieser Phase

- N2 Editor-Zoom (Waveform-Fenster on demand). Eigenes UI-Thema, nicht Härtung.
- N3 Ducking gegen Chime und Ansage. Das ist eine neue Audio-Funktion.
- `ExoRestMusicPlayer.release()` beim Sitzungsende. Der Player lebt bewusst so
  lange wie der Prozess; ein Release würde für die nächste Pause einen neuen
  Player verlangen. Bleibt als Aufräum-Notiz.
- DataStore/Robolectric-Ordnungseffekt. Der Test-Gate kann sporadisch kippen;
  die Ursache ist der prozessweite DataStore-Singleton. Eine saubere Lösung
  berührt alle Präferenzen und gehört in einen eigenen Quick-Task.

## Gerätekontext

- Xiaomi 21081111RG, Android 14, per USB verbunden.
- MIUI blockiert wiederholte `adb install`-Versuche mit
  `INSTALL_FAILED_USER_RESTRICTED`, sobald der Bildschirm gesperrt war.
  Installation läuft dann über `adb shell input keyevent KEYCODE_WAKEUP`,
  `wm dismiss-keyguard` und einen erneuten Versuch, oder manuell über die
  heruntergeladene APK.
- Der instrumentierte `MigrationTest` ist auf diesem Gerät weiterhin nicht
  installierbar. Die Host-Variante bleibt der Ersatz.

## Erfolg

- Debug-Log pro Pause genau einmal, `|audibleDeltaMs| ≤ 50` nach Feinabgleich
  auf mindestens einem Gerät, zweites Gerät als offener Punkt.
- Kein Absturz und keine hängende „Playing"-Anzeige bei defekter Datei,
  Prozess-Tod oder Fokusverlust.
- Import unter 25 s oder über 12 min wird vor dem Kopieren mit Grund abgelehnt.
- Alle Gates grün: `testDebugUnitTest`, `lintDebug`, `assembleRelease`.
