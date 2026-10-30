---
phase: 24-rest-musik-wiedergabe
plan: 01
subsystem: playback
tags: [media3, exoplayer, audio-focus, pcm-gain, wake-mode, noisy]
requires:
  - phase: 23-rest-musik-analyse
    provides: "rest_tracks mit Drops, primaryDropMs, gain; analysisVersion"
  - phase: 22-rest-musik-fundament
    provides: "RestMusicSettings (Modus, Song, Latenz-Offset, lastTrackId)"
provides:
  - "RestMusicPlayer: die Schnittstelle, hinter der der Orchestrator den Player sieht"
  - "PlayerInterruption: FocusLostTransient/FocusLostPermanent/FocusRegained/HeadphonesUnplugged"
  - "GainAudioProcessor + scalePcm16: Lautheits-Normung als PCM-Verstaerker, weil ExoPlayer setVolume bei 1.0 klemmt"
  - "RestMusicRenderersFactory: AudioSink mit eingehangenem Gain-Prozessor"
  - "ExoRestMusicPlayer: ExoPlayer mit transientem Fokus, Wake-Mode, EXACT-Seek, Noisy-Erkennung und thread-freier Positionsschaetzung"
affects: [phase-25, phase-26]
tech-stack:
  added:
    - "androidx.media3:media3-exoplayer:1.11.0 (ohne -session, ohne -ui)"
  patterns:
    - "Gain als AudioProcessor statt player.volume: nur so wirkt eine Normung ueber 1.0 hinaus"
    - "Position aus Anker + Uhr schaetzen, weil currentPosition nur auf dem App-Looper gelesen werden darf"
    - "Fokus selbst verwalten (handleAudioFocus = false), damit der Orchestrator den Verlust als Ereignis sieht"
key-files:
  created:
    - app/src/main/java/com/flowtimer/app/restmusic/RestMusicPlayer.kt
    - app/src/main/java/com/flowtimer/app/restmusic/GainAudioProcessor.kt
    - app/src/main/java/com/flowtimer/app/restmusic/ExoRestMusicPlayer.kt
    - app/src/test/java/com/flowtimer/app/restmusic/GainAudioProcessorTest.kt
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
key-decisions:
  - "Nur media3-exoplayer, nicht -session und nicht -ui: keine Lock-Screen-Bedienung in diesem Milestone, also kein Sitzungs-Overhead"
  - "setLooper statt setPlaybackLooper: media3 1.11 lehnt den Main-Looper als Playback-Looper in setPlaybackLooper ab (checkState im Bytecode), gemeint war der App-Looper"
  - "queueInput liest bytesPerFrame erst nach flush(): BaseAudioProcessor setzt inputAudioFormat genau dort"
  - "isActive() nicht ueberschrieben: der Default (pendingOutputAudioFormat != NOT_SET) ist bereits das richtige Signal"
requirements-completed: [RM-PLAY-05, RM-PLAY-07]
duration: single session
completed: 2026-10-30
---

# Phase 24 Plan 01: Media3-Player (Welle 3a)

**Ein Player, dessen Lautstaerke auch ueber 1.0 hinaus normieren kann, der den Audio-Fokus transient anfordert und jeden Verlust als Ereignis meldet — auf dem Host belegt bis zur PCM-Arithmetik, auf dem Geraet nicht ausgefuehrt.**

## Accomplishments

- **Abhaengigkeit** (`libs.versions.toml`, `app/build.gradle.kts`): `media3 = 1.11.0`, `androidx.media3.exoplayer`; bewusst ohne `-session` und `-ui`. 1.11.0 liegt im Gradle-Cache, `--offline` baut.
- **Schnittstelle** (`RestMusicPlayer`): `interruptions`, `currentTrackId`, `isPlaying`, `positionMs`, `load`, `seekTo`, `play`, `pause`, `stop`, `release`. `PlayerInterruption` unterscheidet transienten und dauerhaften Fokusverlust, Rueckgabe und Kopfhoerer-ab.
- **Gain** (`GainAudioProcessor`, `scalePcm16`): 16-Bit-PCM wird sampleweise skaliert und auf `-32768..32767` geklemmt; fremde Kodierungen werden mit `AudioFormat.NOT_SET` abgelehnt. `RestMusicRenderersFactory` baut den `DefaultAudioSink` mit `setEnableFloatOutput(false)` und dem Prozessor.
- **Player** (`ExoRestMusicPlayer`): `ExoPlayer.Builder(appContext, factory).setLooper(mainLooper)`, `setAudioAttributes(USAGE_MEDIA/CONTENT_TYPE_MUSIC, handleAudioFocus = false)`, `SeekParameters.EXACT`, `C.WAKE_MODE_LOCAL`, `setHandleAudioBecomingNoisy(true)`.
  - Fokus: `AUDIOFOCUS_GAIN_TRANSIENT` in `play()`, `abandon` in `pause()/stop()/release()`; `LOSS_TRANSIENT` → pausieren + `FocusLostTransient`, `LOSS` → pausieren + `FocusLostPermanent`, `GAIN` → nur `FocusRegained` (der Orchestrator entscheidet neu).
  - Noisy: `PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY` → `HeadphonesUnplugged`.
  - Thread-Bindung: jede oeffentliche Methode laeuft ueber `onPlayerThread`, der Zustand (`currentTrackId`, `isPlaying`, `positionMs`) steht in `@Volatile`/`AtomicLong`-Feldern, die ein `Player.Listener` pflegt.

## Gate-Protokoll (gemessen 2026-10-30)

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Task 1 Abhaengigkeit | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| Task 2 Gain | `… --tests "com.flowtimer.app.restmusic.GainAudioProcessorTest"` | 9 Tests, 0 Fehler |
| Task 3 Player | `./gradlew :app:compileDebugKotlin :app:lintDebug` | BUILD SUCCESSFUL, keine neuen Lint-Errors |

Die 9 Gain-Tests: unity/double/half, Klemmen bei `+32767` und `-32768` (`Short.MAX_VALUE * 2`, `Short.MIN_VALUE * 2`), Gain 0, 16-Bit akzeptiert (aktiv), Float abgelehnt (NOT_SET, inaktiv), Puffer-Rundreise mit Gain 2.

## Bewusste Abweichungen vom Plan

1. **`setLooper` statt `setPlaybackLooper`.** Der Plan (und der erste Entwurf) rief `setPlaybackLooper(Looper.getMainLooper())`; media3 1.11.0 wirft dort `IllegalStateException`, sobald der Playback-Looper der Main-Looper ist (im Bytecode ein `checkState`). `setLooper` ist der App-Looper und wurde nachgezogen, sichtbar erst beim Verdrahten in 24-02 (siehe dort).
2. **`queueInput` rechnet mit `inputAudioFormat.bytesPerFrame`,** das laut Bytecode erst in `flush()` gesetzt wird — der Test konfiguriert und flusht deshalb vor dem ersten Puffer.
3. **`isActive()` bleibt beim Default.** Der Plan wollte eine eigene Implementierung; `BaseAudioProcessor.isActive()` ist bereits `pendingOutputAudioFormat != NOT_SET`, und `configure` ist `final`.
4. **Kein `setVolume`-Pfad.** Der Gain laeuft ausschliesslich ueber den Prozessor; `ExoPlayer.volume` bleibt bei 1.0. Damit gibt es nur eine Stelle, an der Lautstaerke entsteht.

## Grenzen / offene Punkte

1. **`ExoRestMusicPlayer` ist nicht ausgefuehrt.** Auf diesem Arbeitsplatz ist keine Installation moeglich (`INSTALL_FAILED_USER_RESTRICTED`), und ExoPlayer braucht einen echten Audio-Ausgabepfad. Belegt ist: der Code kompiliert, und die PCM-Arithmetik dahinter ist gruen. Hoerbarer Start, Fokusverlust und Kopfhoerer-ab sind **ungemessen**.
2. **Der Gain-Prozessor ist nur gegen synthetische Puffer geprueft.** Ob die Kette RenderersFactory → DefaultAudioSink → Prozessor auf dem Geraet tatsaechlich greift, zeigt erst ein Geraetelauf.
3. **`release()` wird von niemandem gerufen.** Der Player lebt so lange wie der Prozess (siehe 24-02).
