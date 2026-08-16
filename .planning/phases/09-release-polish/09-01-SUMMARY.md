---
phase: 09-release-polish
plan: 01
completed: 2026-08-16T19:55:00Z
requirements: [POL-01, POL-02, POL-03]
status: verified-live
verification: emulator-api35
---

# 09-01: Release-Polish — allowBackup, Sound-Cleanup, Kit-Icon

## POL-01 — allowBackup=false

- `app/src/main/AndroidManifest.xml`: `android:allowBackup="true"` → `"false"`.
- **Live-Beweis**: `dumpsys package com.flowtimer.app` → `pkgFlags=[ DEBUGGABLE HAS_CODE ALLOW_CLEAR_USER_DATA ]` — kein `ALLOW_BACKUP`-Flag. Historie/DB landen in keinem Cloud-Backup.

## POL-02 — Sound-Datei-Cleanup

- **Neu** `app/src/main/java/com/flowtimer/app/data/SoundStore.kt` (object):
  - `import(context, src)`: kopiert nach `filesDir/sounds/custom_chime_<ts>`, löscht danach jede andere Datei im Ordner; bei Fehlschlag wird die partielle Datei entfernt (auch Fehler akkumulieren nichts). Returns Uri? (D-28 Best-Effort bleibt).
  - `cleanup(context, activeUri)`: löscht jede Sound-Datei, auf die die aktive Preference nicht zeigt.
- `AppTab.kt`: Kopier-Logik im Launcher-Callback ersetzt durch `SoundStore.import` (UI wird dünner, `java.io.File`-Import entfällt).
- `FlowtimerApp.onCreate`: einmaliger Cleanup-Aufruf im appScope (nach `soundUri.first()`), try/catch — Cleanup-Fehler blockiert nie.

**Live-Beweise (Emulator):**
| Szenario | Ergebnis |
|---|---|
| 2 stale Dateien per run-as eingesät, App-Neustart | ✅ Ordner leer (Startup-Cleanup) |
| Import #1 via echtem Document-Picker („Knight In Shining Prada.mp3") | ✅ genau 1 Datei, 10.533.010 B |
| Import #2 („MUD TRACKS.mp3") | ✅ genau 1 Datei, 7.849.590 B, neuer Timestamp — Alter gelöscht |

## POL-03 — Kit-App-Icon

- `values/colors.xml`: `ic_launcher_background` `#0D0D0D` → `#B7D0F9` (LightBlue).
- `drawable/ic_launcher_foreground.xml`: Ring jetzt Ink `#0D0E10` (stroke 7), Center-Dot AccentLime `#DFFE24` — derselbe Lime-Ring-Mark wie v1.0, ins Helle gekehrt.
- **Neu** `drawable/ic_launcher_monochrome.xml`: gleiche Geometrie, einfarbig `#FFFFFF` (System tintet).
- `mipmap-anydpi-v26/ic_launcher.xml`: `<monochrome android:drawable="@drawable/ic_launcher_monochrome" />` ergänzt.

**Live-Beweise:**
- Launcher-Screenshot (visuell per Bildanalyse bestätigt): hellblauer Kreis, dunkler Ring, Lime-Dot — Kit-Light. 
- `aapt dump xmltree app-debug.apk res/mipmap-anydpi-v26/ic_launcher.xml` → `E: background / E: foreground / E: monochrome` — Layer kompiliert im APK.
- **Einschränkung**: Das visuelle Themed-Icon-Rendering konnte auf diesem Emulator nicht geprüft werden — `settings put secure themed_icons_enabled 1` + Launcher-Restart zeigte keinen Effekt (Pixel-Launcher-Build des Emulators wendet den Hack nicht an; die Wallpaper-&-Style-UI bietet den Toggle nicht). Monochrome-Layer ist im APK bewiesen; das Rendering greift auf Realgeräten mit aktivierten Themed Icons. → Realgerät-Check in die UAT-Übergabe aufgenommen.

## Cleanup nach Tests

Test-WAV aus Downloads entfernt, eingesetzte/importierte Sound-Dateien gelöscht (Preference zeigt auf nicht mehr existierende Datei → RestFeedback-Fallback-Ton, D-28-Muster).
