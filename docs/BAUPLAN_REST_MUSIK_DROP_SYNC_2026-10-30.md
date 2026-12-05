# Bauplan — Rest-Musik mit Drop-Synchronisation

Stand: 2026-10-30
Branch: `feat/sensor-ble-umbau`
Status: Planung abgeschlossen, Umsetzung offen

---

## 1. Ziel

Während der Pause läuft ein vom Nutzer gewähltes Lied so, dass ein markierter **Drop exakt auf 0:00 des Pausen-Countdowns** fällt. Der Nutzer verwaltet eine eigene Song-Bibliothek, prüft die automatisch erkannten Drops im Editor, korrigiert sie per Ziehen und kann beliebig viele Drops pro Song markieren. Verlängert oder verkürzt er den laufenden Countdown, richtet sich das Lied sofort neu aus.

### Nicht-Ziel

- Kein Auto-DJ, keine Übergänge zwischen Songs, kein Beatmatching gegen anderen Ton.
- Keine Cloud, kein Streaming — ausschließlich lokale Dateien.
- Kein zweiter Player im Hintergrund neben Spotify; wir nehmen uns den Audio-Fokus (transient) und geben ihn zurück.
- Keine Änderung am bestehenden Chime-/Announcement-Verhalten.

---

## 2. Fixierte Entscheidungen

| # | Entscheidung |
|---|---|
| E1 | Ausrichtung ausschließlich an `TimerState.targetEndElapsed` (ms, `SystemClock.elapsedRealtime`). `remainingSeconds` ist zu grob. |
| E2 | Sollposition = `dropMs − remaining − latencyOffsetMs`. Prüfung alle Zustandsemissionen (200 ms), Korrektur nur bei Abweichung > 300 ms. |
| E3 | Media3 ExoPlayer mit `SeekParameters.EXACT`; kein zweiter Foreground-Service, Player lebt im Prozess des bestehenden `TimerService`. |
| E4 | Audio-Fokus: `AUDIOFOCUS_GAIN_TRANSIENT` selbst anfordern (`handleAudioFocus = false`), damit Spotify/YouTube nach der Pause automatisch weiterspielen. |
| E5 | Lied startet bei Restbeginn, läuft über 0:00 hinaus bis zum natürlichen Ende. Kein Fade-out. Bei `Paused` pausiert es, bei Fortsetzung wird neu ausgerichtet. |
| E6 | Mehrere Drops pro Song; einer ist „primär". Passt der primäre nicht, wird der nächste passende genommen, sonst kein Song + Hinweis. |
| E7 | Analyse einmalig beim Import, gecacht. In der Pause sind nur analysierte Songs wählbar. |
| E8 | Datei wird beim Import nach `filesDir/resttracks/` kopiert; kein Laufzeit-Permission-Dialog (SAF, `OpenDocument`). |
| E9 | Bibliothek in Room v10 (v9 ist durch Quick-Task `261026-2A` vergeben, siehe §6); Modus und Latenz-Offset in DataStore (`TimerPreferences`). |
| E10 | Modi: **Aus**, **Fester Song**, **Zufällig** (nie derselbe wie zuletzt). Global, kein Pro-Übung-Override. |
| E11 | Latenz-Feinabgleich −200…+200 ms in den Einstellungen, Startwert aus `AudioManager.PROPERTY_OUTPUT_LATENCY`. |
| E12 | Chime bleibt kopfhörer-gated und unverändert. Der Drop ist der akustische Cue, wenn Musik läuft. |
| E13 | Reine DSP-Logik in neuem Modul `:audio-core` (kotlin.jvm, JVM-Tests). Dekodierung und Wiedergabe in `:app`. |

---

## 3. Kernmechanik

```
Restbeginn (t0)                                         Deadline (t0 + D)
|                                                              |
|  Song pos = dropMs − D  ──────────────────────────────────►  |  Drop hörbar
|                                                              |
|◄────────────────────── Countdown D ─────────────────────────►|
```

- Ein einziger Zeitanker: `targetEndElapsed`.
- Bei jedem `TimerEngine.startRest(...)` — egal ob neue Pause oder Nudge — setzt der Orchestrator die Sollposition neu und seekt.
- Der kurze `Idle`-Zwischenzustand in `TimerEngine.startRest()` (Zeile 710–723: erst `Idle`, dann `resume()`) wird **nicht** als Restende interpretiert, weil `restTargetSeconds` dabei bereits > 0 ist.

### 3.1 Restende erkennen (ohne `TimerState` zu ändern)

**Korrektur aus dem Review 2026-10-30:** `restTargetSeconds > 0 && phase != Overtime` reicht **nicht**. `SessionController.advanceToNext()` ruft bei 0:00 `engine.stop()` auf (`SessionController.kt:403`, Kommentar „no countdown while working"), und `stop()` setzt `phase = Idle` **und** `restTargetSeconds = 0` (`TimerEngine.kt:689-699`). Der Zustand am Restende ist damit äußerlich nicht vom Session-Ende zu unterscheiden — das Lied würde exakt am Drop abbrechen.

Der Unterschied liegt in `sessionActive`: `stop()` lässt es unangetastet, `endSession()` setzt es auf `false` (`TimerEngine.kt:645-657`).

```kotlin
// Ausrichten nur während einer laufenden Pause.
val resting = state.sessionActive && state.restTargetSeconds > 0 && state.phase != TimerPhase.Overtime
// Stoppen nur, wenn die Session wirklich vorbei ist.
val sessionOver = !state.sessionActive
```

Ablauf:

| Ereignis | `TimerState` | `resting` | Wirkung |
|---|---|---|---|
| `startRest` (neu) | Idle(Ziel>0) → Running | false → true | **neuer Rest**: Songauswahl, Ausrichtung |
| Nudge +30 s | Idle(Ziel>0) → Running | true → true | Ausrichtung neu, gleicher Song |
| Countdown 0:00 | Overtime → `stop()` → Idle, `sessionActive` bleibt `true` | true → false | **Song läuft weiter**, keine Ausrichtung |
| Pause übersprungen | dito (`doSkipRest` → `advanceToNext`) | true → false | Song läuft weiter |
| Letzter Satz geloggt | `stop()`, `sessionActive` bleibt `true` | false | Song läuft bis zum natürlichen Ende, Summary-Screen inklusive |
| Satz geloggt → neue Pause | Running | false → true | neuer Rest, ggf. neuer Zufallssong |
| `finish()` → `endSession()` | Idle, `sessionActive = false` | false | **Song stoppen** |

Damit braucht `TimerState` **kein** neues Feld. Die Regel „Stop nur bei `!sessionActive`" ist gleichzeitig der Regressionstest für den oben beschriebenen Fehler.

### 3.2 Greift die Ausrichtung bei jedem Nudge?

`SessionController.nudgeRest()` (`:547-557`) setzt `remaining + delta`, persistiert das als neuen Übungs-Standard und ruft `engine.startRest()`. `startRest()` setzt `restTargetSeconds = seconds` und `targetEndElapsed = now + seconds*1000`. Der Orchestrator rechnet daraus sofort `dropMs − remaining` — ohne Sonderfall.

---

## 4. Architektur

```
TimerEngine.state ──► FlowtimerApp.appScope
                          │
                          ├─► RestFeedback (Chime, unverändert)
                          └─► RestMusicOrchestrator
                                  │  uiState: StateFlow<RestMusicUiState>
                                  ├─► RestMusicPlayer (ExoPlayer-Fassade)
                                  ├─► RestTrackRepository  (Room)
                                  └─► TimerPreferences    (Modus, Offset, letzter Song)
```

Der Orchestrator sitzt im `appScope` (wie der bestehende Chime-Collector, `FlowtimerApp.kt:158-207`), überlebt Navigation und Minimieren.

---

## 5. Dateien

### 5.1 Neues Modul `:audio-core` (kotlin.jvm)

| Datei | Inhalt |
|---|---|
| `audio-core/build.gradle.kts` | wie `sensor-core/build.gradle.kts`: JVM 17, junit4, truth |
| `audio-core/src/main/kotlin/com/flowtimer/audio/WaveformBuilder.kt` | PCM → 1600 Peak-Spalten |
| `audio-core/src/main/kotlin/com/flowtimer/audio/Decimator.kt` | Anti-Alias-FIR + Dezimierung auf 6 000 Hz für den Bass-Pfad |
| `audio-core/src/main/kotlin/com/flowtimer/audio/BassSplit.kt` | Butterworth 4. Ordnung, 150 Hz, zero-phase (forward + backward); SOS-Koeffizienten zur Laufzeit per Bilineartransform für die jeweilige Rate |
| `audio-core/src/main/kotlin/com/flowtimer/audio/FrameEnergy.kt` | 20-ms-Frames, RMS in dB, Gesamt/Bass/Hoch |
| `audio-core/src/main/kotlin/com/flowtimer/audio/Loudness.kt` | Integrierte Lautheit (LUFS) + Zielverstärkung, Parameter aus `Audioplayer/prototyp/klangbild/lufs.py` |
| `audio-core/src/main/kotlin/com/flowtimer/audio/DropDetector.kt` | Kandidaten via 4-Einheiten-Jump, Aktivitätsmaske, Abstand, relative Schwelle |
| `audio-core/src/main/kotlin/com/flowtimer/audio/DropRefiner.kt` | Feinsuche des Einsatzes in 20-ms-Schritten |
| `audio-core/src/main/kotlin/com/flowtimer/audio/AnalysisModels.kt` | `TrackAnalysis`, `DropCandidate`, `Waveform` |
| `audio-core/src/test/.../SyntheticTrack.kt` | Generator: 128 BPM, 55-Hz-Kick, Snare, Stille-Intro, Build, Drop |
| `audio-core/src/test/.../DropDetectorTest.kt` | Ground-Truth-Tests |

`settings.gradle.kts`: `include(":audio-core")` (neben `:sensor-core`).

### 5.2 Neue Dateien in `:app`

| Datei | Inhalt |
|---|---|
| `data/db/entity/RestTrackEntity.kt` | Room-Entity der Bibliothek |
| `data/db/dao/RestTrackDao.kt` | CRUD + Beobachtung |
| `restmusic/RestTrackRepository.kt` | DB + Dateisystem, Analyse-Trigger |
| `restmusic/TrackImporter.kt` | SAF-URI → Datei kopieren → Metadaten → Analyse → Insert |
| `restmusic/TrackAnalyzer.kt` | `MediaExtractor` + `MediaCodec` → Mono 22 050 Hz → `:audio-core` |
| `restmusic/RestMusicPlayer.kt` | Interface (fakebar) |
| `restmusic/ExoRestMusicPlayer.kt` | ExoPlayer-Implementierung, Fokus, Seek |
| `restmusic/RestMusicOrchestrator.kt` | Zustandsmaschine, Auswahl, Ausrichtung |
| `restmusic/RestMusicSettings.kt` | Modus, Offset, letzter Song (DataStore-Wrapper) |
| `ui/restmusic/RestMusicLibraryScreen.kt` | Bibliothek (Vollbild-Overlay) |
| `ui/restmusic/RestTrackEditorScreen.kt` | Waveform-Editor |
| `ui/restmusic/WaveformCanvas.kt` | Canvas-Komponente mit Zoom + Marker |
| `ui/restmusic/RestMusicCard.kt` | Karte im Rest-Screen |
| `ui/restmusic/RestMusicViewModel.kt` | Import/Fortschritt/Editor-State |

### 5.3 Geänderte Dateien

| Datei | Änderung |
|---|---|
| `settings.gradle.kts` | `include(":audio-core")` |
| `app/build.gradle.kts` | `implementation(project(":audio-core"))`, `media3-exoplayer`, `media3-common` |
| `gradle/libs.versions.toml` | Media3-Version |
| `data/db/SessionDb.kt` | `version = 10`, Entity + DAO |
| `data/db/Migrations.kt` | `MIGRATION_9_10`, in `FLOWTIMER_MIGRATIONS` |
| `app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/10.json` | generiert |
| `data/TimerPreferences.kt` | Keys `restMusicMode`, `restMusicTrackId`, `restMusicLatencyMs`, `restMusicLastTrackId` (Muster: `duckAudio` `:164`, `saveDuckAudio` `:261`) |
| `FlowtimerApp.kt` | Orchestrator-Singleton + Kollektor neben dem Chime-Collector (`:158-207`) |
| `ui/AppTab.kt` | Overlay-Routen `RestMusicLibrary`, `RestTrackEditor` |
| `ui/components/SettingsScreen.kt` | Sektion „Rest-Musik" (Modus, Latenz, Bibliothek) |
| `ui/session/SessionScreen.kt` | `RestMusicCard` in `RestView` (`:760`), oberhalb der `RestPresetRow` (`:989`) |
| `AndroidManifest.xml` | `FOREGROUND_SERVICE_MEDIA_PLAYBACK` + `mediaPlayback` in `foregroundServiceType` des `TimerService`. Verifiziert: Android 14 kennt für `mediaPlayback` **keine** Laufzeit-Voraussetzung, und „kontinuierliche Wiedergabe von Audio im Hintergrund" ist ausdrücklich dieser Typ — `specialUse` gilt nur für Fälle, die kein anderer Typ abdeckt. Der bestehende Aufruf `startForeground(id, notification)` ohne Typ-Argument (`TimerService.kt:99-102`) übernimmt die Manifest-Deklaration; am Service ändert sich kein Code. |
| `res/values/strings.xml` + `res/values-de/strings.xml` | alle neuen Texte (Parity-Test beachten) |

---

## 6. Datenmodell

```sql
CREATE TABLE rest_tracks (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  title         TEXT    NOT NULL,
  fileName      TEXT    NOT NULL,      -- relativ zu filesDir/resttracks/
  durationMs    INTEGER NOT NULL,
  waveform      BLOB    NOT NULL,      -- 1600 × int16, little endian
  dropsMsCsv    TEXT    NOT NULL,      -- "45200,118300,201450"
  primaryDropMs INTEGER NOT NULL,
  gain          REAL    NOT NULL DEFAULT 1.0,  -- Lautheitsnormung, 0.5…2.0
  analysisVersion INTEGER NOT NULL DEFAULT 1,
  createdAt     INTEGER NOT NULL,
  lastPlayedAt  INTEGER NOT NULL DEFAULT 0
);
```

- `dropsMsCsv` folgt dem bestehenden Muster von `encodeRestMap` (`TimerPreferences.kt`, `"id=seconds;id=seconds"`).
- `gain` normalisiert die Lautheit auf −14 LUFS, geklemmt auf 0,5…2,0 (±6 dB). Ohne das springt der Zufallsmodus zwischen leisen und lauten Songs. Wird als `player.volume` gesetzt, die Geräte-Lautstärke bleibt unberührt.
- `analysisVersion` erlaubt „neu analysieren", wenn sich der Algorithmus ändert; Einträge mit älterer Version zeigt die Bibliothek mit einem Hinweis.
- `waveform` = 3,2 KB pro Song, unkritisch.
- Löschen entfernt Zeile **und** Datei.

Migration `9 → 10`: reines `CREATE TABLE` + Index auf `lastPlayedAt`. `MigrationTest` erweitern (Instrumented, `app/src/androidTest/.../MigrationTest.kt`).

> **Kollisionshinweis (2026-10-30):** v9 ist bereits vergeben. Der noch nicht ausgeführte Plan `2A` („Room repair and codec") des Quick-Tasks `.planning/quick/261026-sensor-integration/261026-PLAN.md` erzeugt `MIGRATION_8_9` + `9.json` und baut `calibration_profiles` mit FK-CASCADE neu. Stand heute ist `SessionDb.kt` auf `version = 8` und `app/schemas/` enthält nur `1.json`–`8.json` — die v9-Arbeit liegt also noch ahead. Rest-Musik baut deshalb **auf** v9 auf, erzeugt es nicht, und der DB-Teil von Welle 1 ist hinter `261026-2A` zu sequenzieren. Überlappende Dateien: `SessionDb.kt`, `Migrations.kt`, `AndroidManifest.xml`, `FlowtimerApp.kt`.

DataStore-Keys:

| Key | Typ | Default |
|---|---|---|
| `rest_music_mode` | String (`OFF`/`FIXED`/`RANDOM`) | `OFF` |
| `rest_music_track_id` | Long | `-1` |
| `rest_music_latency_ms` | Int | aus `PROPERTY_OUTPUT_LATENCY`, geklemmt auf −200…+200 |
| `rest_music_last_track_id` | Long | `-1` |

---

## 7. Analyse-Pipeline

### 7.1 Dekodierung (`TrackAnalyzer`) — ein Durchlauf, kein Resampling der Analyserate

Die erste Fassung sah eine Dezimierung auf 22 050 Hz durch Mittelung benachbarter Samples vor. Das ist unnötig und fehleranfällig: Die Audioplayer-Doku warnt ausdrücklich, dass Ketten-Resampler Ergebnisse unmerklich, aber messbar verschieben. Stattdessen:

1. `MediaExtractor` auf die lokale Kopie, erster Audio-Track; `MediaCodec` → 16-bit PCM mit **nativer Rate** (44 100/48 000).
2. Downmix `(L + R) * 0.5` → float.
3. Chunk-weise (64 k Samples) in **einem** Durchlauf:
   - **Waveform-Peaks** laufend in die 1600 Spalten (Maximum pro Spalte),
   - **`totalDb`** pro 20-ms-Frame (`10·log10(mean(x²) + 1e-10)`, geklemmt −80…0),
   - **Bass-Puffer**: Dezimierung auf 6 000 Hz mit Anti-Alias-FIR (windowed sinc, Grenzfrequenz 2,4 kHz) → `FloatArray`. 5 min = 1,8 M Samples = **7,2 MB**.
4. Nach dem Durchlauf: Zero-Phase-Butterworth 4. Ordnung, 150 Hz, forward **und** backward über den 6-kHz-Puffer → `bassDb` pro 20-ms-Frame; `highDb = 10·log10(max(0, E_total − E_bass))`.
5. Guard: < 25 s ablehnen; > 12 min analysieren, mit Hinweis.

Begründung der Bauweise:

- **Zero-Phase ist Pflicht.** Ein kausaler Filter leakt im Audioplayer-Projekt ~42 % eines 80-Hz-Tons ins Nachbarband — genau das würde die Bass-Bedingung der Drop-Erkennung weichspülen.
- **Zero-Phase braucht das Signal rückwärts**, also einen Puffer. Bei 6 kHz sind das 7 MB; bei 48 kHz 57 MB.
- **Die Analyse rechnet in Millisekunden-Frames, nicht in Samples.** Die Abtastrate ist dadurch egal, und im Analysepfad entfällt jede Resampling-Stufe.
- **Kein FFT nötig.** Die Bandtrennung läuft über einen IIR-Filter. Der Port von `Fft.kt` aus dem Audioplayer entfällt ersatzlos.

Kosten: ~8 MB Speicher-Spitze, ~1–3 s für einen 4-min-Song, ein Dekoder-Durchlauf.

### 7.2 Wellenform (`WaveformBuilder`)

- **1600 Spalten** über die Gesamtdauer.
- Pro Spalte `max(|sample|)`.
- Normalisierung auf `percentile(peaks, 99.5)` (lineare Interpolation, `Double`-Rechnung), clamp 0…1, Speicherung als `Short`.
- Bewusst nur die Hüllkurve, kein RGB-Spektrogramm: Der Audioplayer zeigt, dass die reine Peak-Hülle ~20× schneller ist und für eine Scrub-Leiste reicht.

### 7.3 Drop-Erkennung (`DropDetector` + `DropRefiner`)

Übernommen aus `G:\AI Agentur\Audioplayer\android\core\src\main\kotlin\de\klangbild\core\Profil.kt` (`drops()` Zeile 108–141, `_drop_genau` 146–159), adaptiert auf eine feste Zeiteinheit statt eines Beat-Rasters.

**Frames** (native Dekodier-Rate, 20 ms → 882 Samples bei 44,1 kHz / 960 bei 48 kHz), kein Overlap → 50 Frames/s.
Pro Frame in dB (`10·log10(mean(x²) + 1e-10)`, geklemmt −80…0):

- `totalDb`
- `bassDb` (nach Zero-Phase-Lowpass 150 Hz)
- `highDb` = Energie von `total − bass` (lineare Energiedifferenz, dann dB) — Ersatz für die Drum-Spur

**Analyse-Einheit:** 2 000 ms (100 Frames) — entspricht bei 120 BPM exakt einem 4/4-Takt.

**Jump** (Prefix-Summen, wie im Original):

```
jump[k] = (avg(totalDb, k..k+4) − avg(totalDb, k−4..k))
        + (avg(bassDb,  k..k+4) − avg(bassDb,  k−4..k))
```

**Aktivitätsmaske** (`full[k]`, mindestens 3 der 4 folgenden Einheiten):

```
bassActive[u] = bassDb[u] > p90(bassDb) − 10 dB
drumProxy[u]  = highDb[u] > p90(highDb)  −  9 dB
```

**Auswahl:** absteigend nach `jump`, akzeptiere solange

- `jump ≥ 6.0 dB` (absolut; Original 9,0 dB über drei Zeilen → hier zwei Zeilen),
- `jump ≥ 0.4 · besterJump` (relativ),
- `full[k]` wahr,
- Abstand zur letzten Annahme ≥ 24 s,

höchstens **4** Drops. Sortiert nach Zeit.

**Verfeinerung** (`DropRefiner`), ersetzt das Bar-Snapping des Originals:

```
suche t in [taktStart − 1000 ms … taktStart + 1000 ms], Schritt 20 ms
score(t) = avg(bassDb, t … t+500) − avg(bassDb, t−500 … t)
dropMs   = argmax score   (bei Gleichstand: erster)
```

**Confidence** = `jump` in dB (kein erfundenes 0…1). Wird im Editor als „Sicherheit" angezeigt; unter 1,0 dB Abstand zum Zweitplatzierten erscheint ein Hinweis.

### 7.4 Was übernommen und was bewusst verworfen wird

**Übernommen**

- 4-Einheiten-Differenz mit Prefix-Summen statt Einzelframe-Schwelle (robust gegen Pickups).
- Relative Schwelle 40 % plus absolute Schwelle.
- Mindestabstand und Maximum von 4 Drops.
- „Drop braucht Bass und Drums" als harte Bedingung.
- Verfeinerung auf die erste voll gefüllte Einheit (im Original die häufigste Fehlerklasse „ein Takt zu früh").
- Confidence als dB-Margin, nicht als Wahrscheinlichkeit.
- „Ablehnen statt verschieben" — ein einmal gesetzter Marker wird nie automatisch verschoben.
- Golden-Fixtures aus synthetischem Material statt echter Musik.
- numpy-Fallstricke in Kotlin: `Math.rint` statt `Math.round`, `Math.floorMod`, `Math.floorDiv`, Perzentil mit linearer Interpolation, stabil sortieren, erster Maximalwert bei Gleichstand.

**Verworfen (mit Begründung)**

| Verworfen | Grund |
|---|---|
| Beat-This!-Modell (ONNX, 23,6 MB) für das Takt-Raster | Für einen Pausentimer unverhältnismäßig (Modell + ONNX Runtime + Mel-Pipeline). Der Nutzer bestätigt den Drop ohnehin im Editor. |
| Demucs-Stems | Echtzeit-Kosten, 671 s pro Titel auf dem Gerät. Drum-Proxy über das Hochband reicht. |
| Foote-Novelty als Drop-Detektor | Im Audioplayer dokumentiert fehlerhaft (invertierter Kernel) und als Abschnittsdetektor unbrauchbar. |
| Spektrogramm-Wellenform (RGB, 100 Spalten/s) | Studio-Feature; die Peak-Hülle ist ~20× schneller. |
| Vollsignal-Resampling auf 22 050 Hz | Entfällt. Frames sind in ms definiert, die Rate ist egal. Nur der Bass-Pfad wird auf 6 kHz dezimiert, weil Zero-Phase einen Puffer braucht. |

### 7.5 Kosten

- Ein Dekoder-Durchlauf, ~1–3 s für 4 min auf `Dispatchers.Default`.
- Speicher-Spitze ~8 MB (6-kHz-Bass-Puffer) — nicht 57 MB, wie ein Float-Puffer bei 48 kHz kosten würde.
- Kein Prefix-Array über Samples: das wären 8 Byte pro Sample, im Original 254 MB bei 12 min. Pro Frame direkt summieren.
- Persistiert werden nur 3,2 KB Waveform plus die Drop-Liste.

---

## 8. Wiedergabe und Orchestrierung

### 8.1 Player

- `media3-exoplayer`, `setAudioAttributes(USAGE_MEDIA, CONTENT_TYPE_MUSIC, handleAudioFocus = false)`.
- Fokus selbst: `requestAudioFocus(…, AUDIOFOCUS_GAIN_TRANSIENT, …)`, `abandon` beim Stoppen.
- `setSeekParameters(SeekParameters.EXACT)`.
- Dateien liegen lokal → kein Buffering-Problem, Seek ist schnell.

### 8.2 Orchestrator

```kotlin
class RestMusicOrchestrator(
    private val player: RestMusicPlayer,
    private val tracks: RestTrackRepository,
    private val settings: RestMusicSettings,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    val uiState: StateFlow<RestMusicUiState>
    fun onTimerState(state: TimerState)
    fun setPreviewMode(active: Boolean)
    fun stop()
}
```

Ablauf pro Emission:

```
resting     = state.sessionActive && state.restTargetSeconds > 0 && state.phase != Overtime
sessionOver = !state.sessionActive

if (sessionOver)                       → player.stop(); currentTrack = null; wasResting = false
else if (resting && !wasResting)       → newRest(): Song wählen (FIXED/RANDOM), merken, vorladen
else if (resting && deadline != null)  → align(deadline)
else if (state.phase == Paused)        → player.pause()
else if (!resting && currentTrack != null) → vorbereiten (siehe 8.6), nicht abspielen
wasResting = resting
```

Der `else if (!resting …)`-Zweig ist bewusst kein Stopp: Nach 0:00 ruft `advanceToNext()` `engine.stop()` auf, `sessionActive` bleibt aber `true`. Das Lied läuft weiter, und der Zweig nutzt die Arbeitsphase, um den nächsten Song vorzubereiten.

`align(deadline)`:

```
remaining = deadline − clock()                  // ms, kann ≤ 0 sein → Overtime kommt gleich
wenn remaining <= 0 → return                    // Lied läuft einfach aus
track = currentTrack ?: return                  // Modus AUS / noch nicht analysiert
drop  = pickDrop(track, remaining)
wenn drop == null → uiState = KeinDropPasst; player.stop(); return
desired = drop − remaining − latencyOffsetMs
wenn track != player.currentTrack → player.load(track)
wenn |player.positionMs − desired| > 300 → player.seekTo(max(0, desired))
player.play()
```

`pickDrop`:

```
primär, wenn primaryDrop − remaining − offset ≥ 0
sonst alle Drops aufsteigend, erster mit drop − remaining − offset ≥ 0
sonst null
```

Damit ist jeder Nudge automatisch abgedeckt; es gibt keinen Sonderpfad für „verlängern" oder „verkürzen".

Eine kurze Pause passt immer: Bei 5 s Pause und einem Drop bei 0:45 startet das Lied bei 0:40 und der Drop liegt auf 0:00. Der einzig unmögliche Fall ist `drop < remaining` — die Pause ist länger als der Weg zum Drop.

### 8.3 Zustände für UI und Benachrichtigung

```kotlin
sealed interface RestMusicUiState {
    data object Off : RestMusicUiState
    data object NoTracks : RestMusicUiState
    data object Selecting : RestMusicUiState
    data class Playing(val title: String, val dropMs: Int, val startMs: Int) : RestMusicUiState
    data class NoFit(val title: String, val shortestNeededSec: Int) : RestMusicUiState
    data class AnalysisRunning(val title: String, val progress: Float) : RestMusicUiState
}
```

### 8.4 Editor-Vorhören

Der Editor benutzt **denselben** Player über `setPreviewMode(true)`; währenddessen ignoriert der Orchestrator Timer-Emissionen. Beim Schließen `setPreviewMode(false)` — die nächste Emission richtet automatisch wieder aus.

### 8.5 Grenzfälle

| Fall | Verhalten |
|---|---|
| Kein passender Drop (Pause länger als der Weg zum Drop) | Kein Song, Hinweis in der Rest-Karte mit der maximal passenden Pausenlänge, Chime bleibt. |
| Song ohne Drop | Für Auto-Ausrichtung gesperrt; Editor zeigt „Drop fehlt". |
| Zufall, nur ein Song | Dieser Song. |
| Pause übersprungen (`doSkipRest`) | Song läuft weiter bis zum natürlichen Ende — identisch zum regulären Restende. |
| Letzter Satz geloggt (DONE) | Song läuft weiter, auch auf dem Summary-Screen. Gestoppt wird erst durch `finish()`. |
| Datei gelöscht/verschoben | Die Kopie in `filesDir/resttracks/` ist maßgeblich. Fehlt sie, wird der Eintrag als defekt markiert und übersprungen. |
| App im Hintergrund, Bildschirm aus | Läuft weiter. Der Wakelock des `TimerService` gilt nur bei `Running`/`Overtime`/Accelerometer-Fallback (`TimerService.kt:153-155`) — während des Satzes hält **die hörbare Wiedergabe selbst** den Prozess wach. Der FGS stoppt sich während einer Session nie selbst (`handleIdleTimeout` nur bei `Idle && !sessionActive`, `TimerService.kt:168`). |
| Prozess wird beendet | Musik stoppt; kein Auto-Resume. |
| Anruf/Navi übernimmt Fokus | `AUDIOFOCUS_LOSS` → pausieren; bei `LOSS_TRANSIENT` nach Rückgabe neu ausgerichtet weiter. |
| Kopfhörer abgezogen | `ACTION_AUDIO_BECOMING_NOISY` → pausieren. Nicht weiterspielen über den Lautsprecher in einem vollen Gym. |
| Kein Kopfhörer | Musik über Lautsprecher. Der Chime bleibt wie heute stumm (`RestFeedback.kt:77`) — der Drop ist dann der einzige akustische Cue, was genau der Zweck der Funktion ist. |
| Bildschirm-Route ändert sich auf A2DP | Latenz springt auf 150–300 ms. Der Feinabgleich gilt pro Route nicht; Hinweis in den Einstellungen. |

### 8.6 Vorladen während des Satzes

Ohne Vorladen kostet der Start einer Pause `prepare()` + Seek — real 200–600 ms. Das allein würde das Ziel von ±50 ms kippen, bevor Latenz überhaupt im Spiel ist.

Deshalb: sobald `resting == false` und die Session läuft, wird der **nächste** Song geladen und vorbereitet, ohne zu spielen:

```
player.load(track)          // setMediaItem, playWhenReady = false
player.prepare()            // Puffer und Dekoder stehen
```

Bei Restbeginn bleibt dann nur `seekTo(desired)` + `playWhenReady = true`. Ein vorbereiteter Player seekt lokal in deutlich unter 100 ms.

Bei `RANDOM` wird der nächste Song schon am Ende der laufenden Pause gezogen und vorbereitet; die Auswahl bleibt damit unsichtbar, kostet aber nichts zur kritischen Zeit.

Wechselt der Nutzer während des Satzes den festen Song oder den Modus, wird neu geladen. `setMediaItem(item, startPositionMs)` wird nur benutzt, wenn noch nichts vorbereitet ist.

---

## 9. UI

### 9.1 Rest-Screen

`RestMusicCard` zwischen `CountdownRing` und `RestPresetRow` (`SessionScreen.kt:760`/`:989`):

- Zeile 1: `♪ Titel` bzw. „Rest-Musik aus".
- Zeile 2: Zustand — „Drop bei 00:45 · startet bei 01:15", „Kein Drop passt (Pause zu lang)", „Analysiert …".
- Tap → Bibliothek. Langes Drücken → Modus-Dialog (Aus/Fest/Zufällig).

Optik: vorhandene Bausteine (`SensorIslandSurface`, `PrimaryButton`, `GhostButton`), Farben aus `LocalFlowtimerColors`, Typo `NothingTypography`.

### 9.2 Bibliothek (Vollbild-Overlay)

- Liste: Titel, Dauer, Drop-Anzahl, Primär-Drop, Marker „aktiv" beim festen Song.
- Aktion oben: „Song hinzufügen" → `ActivityResultContracts.OpenDocument("audio/*")` → Import mit Fortschritt.
- Pro Zeile: Als festen Song setzen · Bearbeiten · Löschen (mit Rückfrage).
- Leerzustand mit Erklärung „Analysiere deine Songs, markiere den Drop — der Rest passiert automatisch."

### 9.3 Editor

- Kopfzeile: Titel, Zurück, Speichern (nur aktiv, wenn min. 1 Drop).
- `WaveformCanvas`: Peak-Hülle, Abspielposition, Drop-Marker (primär gefüllt, übrige als Ringe), Pinch-Zoom + horizontaler Scroll, Tap auf Marker wählt ihn.
- Transport: Play/Pause, „Ab Drop − 8 s" (übernommen aus dem Hörproben-Workflow des Audioplayers), 4-s-Loop um den gewählten Drop.
- Feinjustierung: −100 / −10 / +10 / +100 ms plus Drag am Marker; optionales Einrasten auf 20-ms-Raster.
- Buttons: „Drop hier setzen", „Als primären Drop setzen", „Marker löschen".
- Hinweis bei niedriger Sicherheit: „Erkennung unsicher — bitte vorhören."

### 9.4 Einstellungen

Neue Sektion „Rest-Musik":

- Modus: Aus / Fester Song / Zufällig.
- Zeile „Song-Bibliothek" mit Anzahl → öffnet die Bibliothek.
- Latenz-Feinabgleich: Slider −200…+200 ms, Erklärtext „Wenn der Drop hörbar zu spät kommt, Wert erhöhen."

### 9.5 Strings

Alle Texte in `values/strings.xml` (Englisch = Default) **und** `values-de/strings.xml`. `ResourceParityTest` schlägt sonst fehl.

---

## 10. Wellen

### Welle 1 — Fundament

Modul `:audio-core` (leer, kompilierend), Room v10 + Entity/Dao + Migration + `10.json`, DataStore-Keys, `TrackImporter` (kopieren, Dauer lesen, ohne Analyse), Bibliotheks-Screen ohne Editor.

**Voraussetzung:** Quick-Task-Plan `261026-2A` muss zuerst landen — er besitzt `MIGRATION_8_9`/`9.json` und berührt dieselben vier Dateien (`SessionDb.kt`, `Migrations.kt`, `AndroidManifest.xml`, `FlowtimerApp.kt`). Solange `SessionDb.kt` auf `version = 8` steht, ist Welle 1 blockiert.

**Akzeptanz:** App startet, Migration 9→10 grün (und die Kette 8→9→10), Song lässt sich importieren und erscheint in der Liste; Löschen entfernt Datei.

### Welle 2 — Analyse

Wellenform, Bass-Split, Frame-Energie, Drop-Erkennung, Verfeinerung, synthetische Fixtures. Analyse beim Import mit Fortschritt. Editor (ohne Vorhören).

**Akzeptanz:** Synthetik-Test — Stille 0–8 s, Build 8–16 s, Drop ab 16 s → genau ein Drop, Abweichung ≤ 100 ms. Konstanter Rauschpegel → kein Drop. Song < 25 s → abgelehnt. Editor zeigt Waveform und Marker, Nudge in 10-ms-Schritten.

### Welle 3 — Wiedergabe

ExoPlayer, Fokus, Orchestrator, `FlowtimerApp`-Wiring, Latenz-Offset, Vorhören im Editor.

**Akzeptanz:** Fake-Player-Tests decken ab: Start bei Restbeginn, Nudge ±, Nudge in den negativen Bereich, kein passender Drop, Pause/Resume, Overtime, Session-Ende, Zufall ohne Wiederholung. Auf dem Gerät: Song startet hörbar mit dem Restbeginn, Drop bei 0:00.

### Welle 4 — UI-Feinschliff

Rest-Karte, Settings-Sektion, Moduswechsel, Hinweis-Zustände, Dark/Light, reduzierte Bewegung.

**Akzeptanz:** Kompletter Durchlauf ohne Einstellungen zu öffnen möglich; deutsch und englisch; keine Layout-Sprünge.

### Welle 5 — Härtung

Messung der realen Abweichung, Manifest/FGS-Typ, Prozess-Tod, Fokusverlust, defekte Dateien, sehr lange Songs.

**Akzeptanz:** Messprotokoll (siehe §12) mit ≤ 50 ms Abweichung nach Feinabgleich auf mindestens zwei Geräten; keine Regression in `testDebugUnitTest`, `lintDebug`, `assembleRelease`.

---

## 11. Testplan

**`:audio-core` (JVM, JUnit4 + Truth)**
- `SyntheticTrack`: 128 BPM, 55-Hz-Kick mit 25-ms-Decay, Snare 1,5–5 kHz auf 2 und 4, 60 s, 44 100 Hz — Vorlage: `Audioplayer/werkzeuge/golden_anker.py`.
- Drop-Erkennung: ein Drop, Position ±100 ms; relative Schwelle greift; Abstand 24 s; Maximum 4; Bass-Pflicht (Drop ohne Bass wird verworfen).
- `WaveformBuilder`: Normalisierung auf p99.5, 1600 Spalten, Clipping.
- `BassSplit`: 80-Hz-Ton landet im Bassband, 5-kHz-Ton nicht (Zero-Phase-Kontrolle gegen das dokumentierte 42-%-Leck eines kausalen Filters).

**`:app` (JUnit4 + Truth + Robolectric, handgeschriebene Fakes)**
- `FakePlayer` + `FakeClock` → `RestMusicOrchestratorTest` (Fälle siehe Welle 3).
- `RestTrackRepositoryTest` mit In-Memory-Room.
- `MigrationTest` 8→9.
- `ResourceParityTest` deckt die neuen Strings automatisch ab.

**Manuell**
- Import mp3, m4a, flac, wav, ogg.
- Editor: Waveform trifft den Drop auditiv.
- Rest mit 60/90/180/280 s und Nudge ±15/±30 während das Lied läuft.
- Zufallsmodus über 5 Pausen: keine direkte Wiederholung.
- Bildschirm aus, App im Hintergrund, Kopfhörer ab/an.

---

## 12. Messung „exakt"

Debug-Log (nur Debug-Build) beim Erreichen der Deadline:

```
RESTMUSIC drop=45200 deadline=T seek=12300 positionAtDeadline=p deltaMs=p−drop
```

Akzeptanz: `|deltaMs| ≤ 50` nach Feinabgleich, auf zwei Geräten. Ohne Feinabgleich ≤ 120 ms.

Der ehrliche Hinweis gehört in die Settings-Beschreibung: darunter ist es geräteabhängige Audio-Latenz, keine Rechenungenauigkeit.

---

## 13. Risiken

| Risiko | Gegenmaßnahme |
|---|---|
| VBR-MP3-Seek ungenau | `SeekParameters.EXACT`; Datei liegt lokal; bei Bedarf Datei beim Import in ein seek-freundlicheres Format umkodieren (nicht in V1). |
| `mediaPlayback` deklariert, obwohl nicht durchgehend Medien laufen | Kein Laufzeit-Fehler (Android 14 prüft bei diesem Typ nichts). Play-Richtlinien verlangen, dass der Typ zur Nutzung passt — er passt, sobald Rest-Musik aktiv ist. `specialUse` allein für Audio wäre die eigentliche Verletzung. |
| Exotische Codecs (ALAC, WMA, DRM) | Import lehnt mit klarer Meldung ab; kein FFmpeg. |
| Doppelte Audio-Ausgabe bei Announcement-Modus | Announcement läuft nur kopfhörer-gated; Musik läuft weiter, Drop bleibt der Cue. Bewusst so belassen. |
| Chime zu spät (200-ms-Tick) | Bestehendes Verhalten, nicht Teil dieses Umbaus; die Musik nutzt die Deadline direkt und ist dadurch genauer als der Chime. |
| Speicherverbrauch durch Kopien | Größe in der Bibliothek anzeigen; Löschen entfernt die Datei. |

---

## 14. Offene Punkte

1. Soll die Rest-Musik auch im Legacy-Flow ohne Session laufen? Derzeit nein: Die Ausrichtung verlangt `sessionActive == true`. Der Legacy-Timer hat kein `restTargetSeconds`-Semantik und kein `advanceToNext`, er ließe sich aber über denselben Orchestrator anschließen, sobald geklärt ist, woran dort das Restende zu erkennen ist.
2. Feinabgleich pro Audio-Route getrennt speichern (Lautsprecher / Kabel / A2DP)? Die Latenz unterscheidet sich um 100–250 ms. V1 speichert einen globalen Wert; getrennte Werte pro Route sind eine kleine Erweiterung, falls das im Test stört.
3. Einrasten auf Beat-Raster (optional) erst nach V1, wenn echte Nutzung zeigt, dass 10-ms-Nudges zu fein sind.
4. **Unbelegt:** Die Annahme, dass `SeekParameters.EXACT` bei lokalem Audio sample-genau landet, beruht auf Vorwissen, nicht auf einer geprüften Quelle — die Referenzseite ließ sich nicht laden. Welle 3 muss das mit der §12-Messung am Gerät bestätigen, bevor das ±50-ms-Ziel als erreichbar gilt. Fällt die Seek-Genauigkeit schlechter aus, ist die Gegenmaßnahme eine kurze Vorlauf-Korrektur (Seek auf `desired − 250 ms`, dann `setPlaybackParameters`/Positionsabgleich bis zum Treffpunkt) statt eines erneuten Seeks.

---

## 15. Review 2026-10-30 — Korrekturen und Ergänzungen

### 15.1 Korrekturen am ersten Entwurf

| # | Fehler im Entwurf | Folge ohne Korrektur | Fix |
|---|---|---|---|
| K1 | Restende über `restTargetSeconds`/`phase` erkannt | `advanceToNext()` ruft bei 0:00 `engine.stop()` auf (`SessionController.kt:403`), das setzt beide Felder zurück. Der Zustand ist vom Session-Ende nicht zu unterscheiden — **das Lied bricht exakt am Drop ab.** | Stopp nur bei `!sessionActive`; `stop()` lässt es unangetastet, `endSession()` löscht es (§3.1) |
| K2 | Analyse auf 22 050 Hz dezimiert, Bass-Koeffizienten hartkodiert | Ketten-Resampling verschiebt Ergebnisse messbar; Koeffizienten passen nicht zur tatsächlichen Dekodier-Rate | Ein Durchlauf bei nativer Rate, nur der Bass-Pfad auf 6 kHz, Koeffizienten zur Laufzeit (§7.1) |
| K3 | Start ohne Vorladen | `prepare()` + Seek kostet real 200–600 ms. Damit ist ±50 ms unerreichbar, bevor Latenz überhaupt ins Spiel kommt | Vorladen während des Satzes (§8.6) |
| K4 | `mediaPlayback`-FGS-Typ als „muss geprüft werden" | Entweder überflüssige Arbeit oder ein Policy-Verstoß, weil Audio unter `specialUse` läuft | Geklärt: Typ deklarieren, Android 14 prüft dafür nichts zur Laufzeit (§5.3) |
| K5 | Hintergrund-Wiedergabe mit dem Wakelock des `TimerService` begründet | Falsche Begründung: Der Lock gilt während des Satzes oft nicht (`TimerService.kt:153-155`). Das Ergebnis stimmt trotzdem | Begründung korrigiert — hörbare Wiedergabe hält den Prozess wach, der FGS stoppt sich während einer Session nie selbst (§8.5) |

### 15.2 Ergänzungen

**N1 — Lautheitsnormung.** `gain` pro Song auf −14 LUFS, geklemmt ±6 dB (§6). Ohne das springt der Zufallsmodus zwischen leisen und lauten Titeln — und genau der Zufallsmodus ist der Modus, in dem die Funktion im Alltag laufen soll. Parameter aus `Audioplayer/prototyp/klangbild/lufs.py`: 400-ms-Blöcke, 100-ms-Schritt, −70 LUFS absolutes Gate, −10 LU relatives Gate, Offset −0,691.

**N2 — Zoom-Auflösung im Editor.** 1600 Spalten über 4 min sind 150 ms pro Spalte. Nudges in 10-ms-Schritten wären damit blind. Lösung: globales Bild aus der DB; beim Zoomen ein ±20-s-Fenster on demand mit 20 ms pro Spalte neu dekodieren (~0,2 s, nur im Speicher). Der Marker sitzt dann sichtbar auf derTransienten.

**N3 — Ducking gegen Chime und Ansage.** `RestFeedback.play()` und `announce()` feuern nur bei verbundenen Kopfhörern (`RestFeedback.kt:77`, `:130`) — also genau dann, wenn sie gegen das Lied konkurrieren. Rest-Musik für 1,5 s auf 40 % ziehen, sobald ein Kopfhörer verbunden ist. Ohne Kopfhörer entfällt das, weil der Chime stumm bleibt.

**N4 — Import als Hintergrundjob, Mehrfachauswahl.** `OpenMultipleDocuments("audio/*")`; der Eintrag erscheint sofort im Zustand „wird analysiert", die Analyse läuft auf `Dispatchers.Default`. Mehrere Songs auf einmal anlegen, ohne zu warten — die Bibliothek soll vor der Session stehen, nicht in der Pause.

**N5 — Ground-Truth-Protokoll.** Debug-Ausgabe pro Analyse (erkannte Drops, Sprung in dB, Sicherheit) und im Editor jede Nutzerkorrektur „erkannt → gesetzt" in eine JSON-Datei. Das Audioplayer-Projekt hat seinen einzigen Drop-Datensatz genau so erzeugt — 7 erkannt, 6 bestätigt, 1 falsch bei 60,1 s — und damit seine Schwellen kalibriert. Ohne dieses Protokoll bleiben `6,0 dB` und `0,4` aus der Umrechnung von drei auf zwei Zeilen geraten.

**N6 — Fake-Player mit Seek-Latenz.** `FakePlayer` muss eine Seek-Verzögerung modellieren. Sonst testen die Orchestrator-Tests eine Welt, in der Seeken instant ist — und genau dort liegt das Risiko der ganzen Funktion.

**N7 — Frühes Aus.** `remaining > durationMs` → sofort `NoFit`, ohne die Drop-Liste zu prüfen.

**N8 — „Neu analysieren"** pro Song, sobald `analysisVersion` steigt (§6).

### 15.3 Bewusst nicht aufgenommen

| Idee | Warum nicht |
|---|---|
| BPM-Schätzung für die Analyse-Einheit | `DropDetector` bekommt `unitMs` als Parameter; 2 s entsprechen bei 120 BPM exakt einem 4/4-Takt, und die Fenster (4 Einheiten = 8 s) bleiben musikalisch sinnvoll. Eine BPM-Schätzung bringt erst bei sehr langsamen oder sehr schnellen Titeln etwas und kostet einen eigenen Fehlerpfad. Entscheidung nach N5, wenn echte Daten vorliegen. |
| Beat-Snap im Editor | Offener Punkt 3. Erst aufnehmen, wenn 10-ms-Nudges in der Praxis zu fein sind. |
| MediaSession / Lockscreen-Transport | Kein Mehrwert: Skip würde die Ausrichtung brechen, Play/Pause gibt es im Rest-Screen. Spart die `media3-session`-Abhängigkeit. |
| Eigenes `AudioTrack`-PCM-Rendering für Sample-Genauigkeit | Mehrere hundert Zeilen, eigener Dekoder-Pfad — und die Ausgabelatenz bleibt trotzdem. Der Feinabgleich (E11) löst dasselbe Problem in rund zwanzig Zeilen. |
| Pro-Übung-Song-Override | E10 bleibt global. Ein Override verdoppelt die Zustände in Orchestrator, Bibliothek und UI, ohne dass der Anwendungsfall klar benannt ist. |
| Zweiter Foreground-Service für Medien | Android erlaubt das Starten aus dem Hintergrund nur eingeschränkt; der bestehende `TimerService` läuft bereits und hält den Prozess. Ein zweiter Service bringt Risiko ohne Nutzen. |
