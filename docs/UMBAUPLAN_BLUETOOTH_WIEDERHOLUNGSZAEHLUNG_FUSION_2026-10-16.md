# Umbauplan: Bluetooth-/IMU-Wiederholungszählung aus Fusion in Flowtimer übernehmen

**Datum:** 2026-10-16
**Status:** Entwurf zur Umsetzung (Dokumentationsplan, keine Implementierung)
**Geltungsbereich:** Flowtimer (Ziel) · Fusion (Quelle)
**Quellrevisionen:** Flowtimer `346b4fad7dc15803b166a089c8c2de0a11656719` (Arbeitsbaum mit offenen Nutzeränderungen) · Fusion `cf54db8162d2e92a6482d8c249e8d708dda75377`
**Verbindlichkeit:** Dieses Dokument ist eine Bauanleitung. Es enthält **keine** Aussage über eine bereits erfolgte Funktions- oder Hardwareverifikation.

<!-- source-root: FLOWTIMER | G:\AI Agentur\Flowtimer -->
<!-- source-root: FUSION | G:\AI Agentur\Fusion -->

---

## Auftrag und Nicht-Ziele

### Was mit diesem Auftrag erreicht werden soll

Flowtimer bekommt die vollständige, aus Fusions `domain:sensor` / `data:sensor` / `feature:workout` stammende **Wiederholungszählung per Bluetooth-Sensor** (M5StickC-Plus2, GATT `fee0`/`fee1`/`fee2`/`fee4`): Rohdaten vom Chip, Deduplizierung, Jitter-Puffer, IMU-Signalverarbeitung, Peak-/Template-/Phasen-/Qualitäts-Prüfung, geführte Kalibrierung pro Übung und Gerät, Live-Zählung, Plausibilitätsprüfung, Nachzählung am Satzende, Diagnose und Lernpfad.

Der Zähler liefert dabei **nur die Wiederholungszahl eines Satzes**. Er verändert nichts am bestehenden Kern-Loop von Flowtimer: Wann ein Satz beginnt und endet und wann die Pause startet, entscheidet weiterhin ausschließlich das Handy (Ablegen/Aufheben) beziehungsweise der Nutzer (manueller Modus).

### Was ausdrücklich nicht Gegenstand ist

| # | Nicht-Gegenstand | Begründung |
|---|---|---|
| N-1 | Kein Umbau, Ersetzen oder Verändern des Zero-Tap-Kern-Loop (`MotionDetector` → `TimerEngine` → `RestControl` → `SessionController`) | Der Kern-Loop ist Flowtimers Kernwert. Die Zählung ist eine zusätzliche Datenquelle, kein Ersatz für die Steuerung. |
| N-2 | Keine Fusion-Bestandteile, die nicht die Wiederholungszählung betreffen (Musikplayer, DropSync, DSP, Playback, Health-Connect, Media3, TTS) | Umfang des Auftrags. |
| N-3 | Kein Wechsel des UI-Systems **außerhalb der neuen Zähler-Flächen** | Flowtimers bestehende Bildschirme bleiben in der Nothing-Dark-Sprache (Doto/Space Grotesk/Space Mono, Weiß als Signal, `#D71921` nur für Alarm/Überzeit/Destruktiv). Die **neuen Chip-Flächen** werden als geschlossene Design-Insel in Fusion-Optik realisiert (Nutzerentscheidung, s. `## Fusion-Design in Flowtimer`). |
| N-4 | Keine Änderung an der bestehenden Trainingsdatenlogik, an PR-Mathematik, an Volumen-/Streak-/Wochen-Berechnung | `training-core` und `domain/` bleiben unverändert. Die Zählung ist eine Quelle **für** `reps`, nicht eine neue Wahrheit für Volumen oder PR. |
| N-5 | Kein Sensor-Trigger im Manifest ohne dazugehörige FGS-/Berechtigungslogik | Android 14+ verlangt `foregroundServiceType` plus passende Berechtigung. |
| N-6 | Keine Änderung am fremden Fusion-Repository | Fusion bleibt unverändert; dieser Plan liest Fusion nur. |
| N-7 | Keine Performance-, Akku- oder Genauigkeits-Zusage vor der Geräteabnahme | Siehe `## Abnahme und Freigabegrenzen`. |

### Leitplanken des Auftrags

1. **Trennung der Steuerungswege.** Telefon-Ablegen/Aufheben und BLE-Wiederholungszählung bleiben getrennte Steuerungswege. Es gibt genau eine Stelle, an der beide zusammentreffen: das Reps-Feld eines zu loggenden Satzes.
2. **Nachvollziehbarkeit.** Jede übernommene Fusion-Funktion ist mit Quelldatei, Symbol, Zeilenbereich und Übernahmeentscheidung erfasst (`## Quellen- und Funktionsinventar`, `## Übernahmematrix`).
3. **Ehrlichkeit über den Evidenzstand.** Was auf synthetischen Signalen belegt ist, wird als solches gekennzeichnet; was auf echter Hardware unbestätigt ist, wird als offener Nachweis geführt (`## Blocker und offene Nachweise`).
5. **Ein Designsystem pro Bildschirm.** Die Chip-Flächen folgen dem Fusion-Design (Nutzerentscheidung), der Rest der App dem Nothing-Contract. Beide Systeme sind in sich geschlossen; die Grenze liegt an genau einer Stelle (dem Zählerblock in der Bühne). Details: `## Fusion-Design in Flowtimer: Übernahme der Oberflächensprache`.
4. **Schutz des Nutzer-Arbeitsstands.** Vorhandene schmutzige UI-Dateien sind Nutzerarbeit und bleiben unverändert. Der Umbau baut auf diesem Stand auf, er überschreibt ihn nicht.

---

## Quellenwurzeln und Evidenzstand

### Quellenwurzeln

<!-- source-ref: FLOWTIMER | settings.gradle.kts | 33-42 | include training-core -->
<!-- source-ref: FUSION | docs/design/2026-08-22-flowtimer-integration-design.md | 16-21 | Kontext beider Repos -->

* **Flowtimer-Wurzel:** `G:\AI Agentur\Flowtimer` — Gradle-Root mit `:app` und dem eingebundenen Kern `:training-core`.
* **Fusion-Wurzel:** `G:\AI Agentur\Fusion` — Gradle-Root mit 29 Modulen; die für diesen Auftrag relevanten sind `:domain:sensor`, `:data:sensor`, `:feature:workout`, `:core:common`, `:core:testing`.

### Ausgangsrevisionen und Arbeitsbaum

| Kennzahl | Wert |
|---|---|
| Flowtimer HEAD | `346b4fad7dc15803b166a089c8c2de0a11656719` |
| Flowtimer nachverfolgter Dateibestand | 1169 Dateien, Prüfsumme `b6a235c919e9545e3680b761c4038b67efac94e4c4d0db5478d32d78177cc118` |
| Flowtimer geänderte Dateien | 30 (davon **24 UI-/Ressourcen-Dateien** der Phase 17 sowie 6 Planungs- und Testdateien: `.planning/STATE.md`, `17-02-SUMMARY.md`, `17-03-SUMMARY.md`, `17-04-SUMMARY.md`, `17-UI-SPEC.md` und `app/src/test/…/ComponentGalleryUiTest.kt`). Der Bestand wurde **während** der Erstellung dieses Dokuments fortgeschrieben (Phase 17 lief parallel weiter); die Zeilenzahlen aller nachfolgend zitierten Flowtimer-Dateien wurden am Ende gegen den aktuellen Stand gegengeprüft und sind unverändert. |
| Fusion HEAD | `cf54db8162d2e92a6482d8c249e8d708dda75377` |
| Fusion unversionierte Dateien | ausschließlich `graphify-llm-*.log` (6 Stück, Werkzeuglogs) |

Der Flowtimer-Arbeitsbaum enthält eine **nicht abgeschlossene Phase-17-Arbeit** (Nothing-Dark-Contract-Umbau). Siehe `## Konflikt mit dem laufenden UI-Arbeitsstand`.

### Evidenzgrade

Jede Aussage in diesem Dokument trägt einen der folgenden Grade:

| Grad | Bedeutung |
|---|---|
| **BELEGT** | Im Quellcode nachgelesen und mit Datei/Linienbereich zitiert. |
| **BELEGT-DOK** | In einem Projekt-Dokument (ADR, Design-Doku, Testplan) nachgelesen und zitiert. |
| **ABGELEITET** | Logische Schlussfolgerung aus belegten Fakten; die Kette ist im Text offengelegt. |
| **VORGESCHLAGEN** | Entwurf dieses Plans; noch nicht implementiert, nicht getestet. |
| **OFFEN** | Erforderlicher Nachweis, der weder im Code noch in den Dokumenten vorliegt. |

### Was der Quellbestand bereits belegt (Kurzform)

* **BELEGT:** Flowtimer besitzt **keinen** BLE-Code. `BLUETOOTH_CONNECT` ist zwar im Manifest deklariert (`app/src/main/AndroidManifest.xml`), wird aber von keiner Codezeile angefordert oder geprüft; `BLUETOOTH_SCAN` fehlt vollständig.
  <!-- source-ref: FLOWTIMER | app/src/main/AndroidManifest.xml | 5-11 | uses-permission -->
* **BELEGT:** Fusions Zählpipeline ist ein reines JVM-Modul ohne Android-Typen (`domain/sensor/build.gradle.kts` deklariert nur `kotlinx.coroutines.core` als Abhängigkeit) und damit ohne Android-Abhängigkeit in Flowtimer portierbar.
* **BELEGT-DOK:** Fusions Zählpipeline zählt bereits live, obwohl die fünf Hardware-Freigabeszenarien (Gate 11b) nie gelaufen sind — formal dokumentiert in ADR-0014.
* **BELEGT-DOK:** Die drei für die Zählrobustheit eingeführten Schwellen (15 % Mindesttiefe, 0,5 × Rep-Dauer, 500 ms Lückeninterpolation) sind **Startwerte aus synthetischen Signalen**, keine Messung an echten Sätzen (ADR-0028).
* **BELEGT-DOK:** Fusions `accelEnabled` und `orientationTrackingEnabled` bleiben bis Gate 11b auf `false`; die Release-Gates (Precision ≥ 98 %, Recall ≥ 97 %) haben ohne echte Traces keine Datengrundlage (`docs/Kritische Befunde.md`).
* **BELEGT-DOK:** Fusions Protokollspezifikation liegt nur noch im Archiv (`docs/archive/flowrep-import/docs/reference/protocol.yaml`); der im Code-Kommentar genannte aktive Pfad `docs/reference/protocol.yaml` existiert im Fusion-Repository **nicht**.

### Verifikation dieses Dokuments

Siehe `## Dokumentationsvalidierung`.

---

## Quellen- und Funktionsinventar

Dieses Inventar ist die vollständige Aufnahme aller Dateien und Funktionen, die für die Übernahme der BLE-/IMU-Wiederholungszählung aus Fusion in Flowtimer **erforderlich** sind. Jede Zeile nennt Quelle, Verantwortung, Ein-/Ausgaben, Seiteneffekte, vorhandene Tests und die Übernahmeentscheidung.

Die Kennungen `F-…` (Fusion) und `T-…` (Flowtimer-Ziel) sind stabil und werden in `## Übernahmematrix`, `## Dateiänderungsmatrix und Implementierungswellen` und `## Testplan und Zuverlässigkeitsmessung` weiterverwendet.

### F-1 · BLE-Transport und Protokoll (Fusion `data:sensor`)

<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 20-131 | BleProtocolParser -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Seiteneffekte | Tests | Übernahme |
|---|---|---|---|---|---|---|
| F-1.1 | `data/sensor/.../BleProtocolParser.kt` · `BleProtocolParser` | Zerlegt BLE-Nutzdaten in `SensorSample`-Liste. v1 = 52 Byte (Gyro-Skala 0,01), v2 = 53 Byte (Versionsbyte 2, Gyro-Skala 0,02); 4 Samples je Batch, 12 Byte je Sample, Accel-Skala 0,001 g. | `parseBatch(ByteArray): List<SensorSample>`, `timestampOf(ByteArray): Int`, `encodeBatch(...)` | wirft `BleProtocolException` bei unbekannter Version/Größe | `BleProtocolParserTest` (96 Z.) | **anpassen** — s. A-1 (v1-Intra-Batch-Zeitbasis) |
| F-1.2 | `data/sensor/.../BleSensorProvider.kt` · `BleSensorProvider` | Vollständige BLE-Anbindung: Scan nach Advertise-Name, MTU-Verhandlung, Service-Discovery, Characteristic-Bindung, Notify-Transport mit Poll-Fallback, Batch-Verarbeitung, Device-Events, zentrales Cleanup, Health-Aktualisierung. | `SensorProvider`-Interface | GATT-Objekt, Coroutine-Scopes, JitterBuffer, Dedup-Tracker, Fan-out | `BleGattClientTest` (471 Z.) | **anpassen** — s. B-2, B-3 |
| F-1.3 | `data/sensor/.../GattTransport.kt` · `GattTransport`, `AndroidGattTransport`, `GattTransportListener` | Kapselt alle Android-BLE-Aufrufe hinter einem schmalen Port; SDK-Verzweigung (Tiramisu vs. Legacy) bleibt im Android-Teil. | `connect/close/getService/requestMtu/discoverServices/setCharacteristicNotification/writeDescriptor/readCharacteristic/writeCharacteristic` | hält das einzige `BluetoothGatt` | — | **anpassen** — s. A-4 |
| F-1.4 | `data/sensor/.../GattOperationQueue.kt` · `GattOperationQueue` | Serialisiert GATT-Operationen (Android erlaubt nur eine ausstehende Operation); Timeout je Operation, Typ-/ID-Guard gegen späte Callbacks. | `enqueue(type) { … }`, `opDone(type)`, `clear()` | Timer-Jobs, Zustand `opInFlight` | `BleGattClientTest` | **anpassen** — Logik identisch, Dispatcher-Wahl an Flowtimer |
| F-1.5 | `data/sensor/.../MtuNegotiator.kt` · `MtuNegotiator`, `MtuNegotiationSession` | Reiner Entscheidungskern der MTU-Verhandlung: Ziel-MTU 185 (HyperOS-517-Grenzfehler), Fallback 23, max. 2 Retries, Status 133 = Retry-Trigger. | `onMtuChanged(mtu, status, retriesUsed): Decision`, `onTimeout(retriesUsed): Decision` | keine | `MtuNegotiatorTest` | **anpassen** — s. A-5 (GATT-Status-Konstante) |
| F-1.6 | `data/sensor/.../BatchDedupTracker.kt` · `BatchDedupTracker` | Erkennt doppelt gelesene Batches (Byte-Identität über Wire-Timestamp), schätzt verlorene Batches aus Timestamp-Lücken, führt ein Gleitfenster für Paketverlustrate und größten Gap. | `shouldSkip(timestampMs): Boolean` | Zähler `duplicateSkips`, `estimatedMissedBatches`, `largestGapMs`, `recentPacketLossRate` | `BatchDedupTrackerTest` | **anpassen** — Kernlogik identisch |
| F-1.7 | `data/sensor/.../JitterBuffer.kt` · `JitterBuffer<T>` | Wandelt stoßweise BLE-Batches in einen ebenen 50-Hz-Strom (Tick alle 20 ms, Puffer 12 = 2 Batches + Reserve, Drop-oldest). | `add/addBatch`, `start/stop`, `dropRate`, `underrunRate` | Timer-Job, Ringpuffer | `JitterBufferTest` | **anpassen** — s. A-6 (Ablauf-Bereich) |
| F-1.8 | `data/sensor/.../SensorSampleFanout.kt` · `SensorSampleFanout` | Einziger Verteilpunkt für rohe Samples an alle Verbraucher (Zählpipeline, Wellenform, Kalibrierung); Backpressure `DROP_OLDEST` mit Zähler. | `samples: SharedFlow<SensorSample>`, `emit(sample)`, `droppedSamples` | eigener Ringpuffer + Drain-Coroutine | `SensorSampleFanoutTest` | **anpassen** — Kernlogik identisch |
| F-1.9 | `data/sensor/.../SwitchingSensorProvider.kt` · `SwitchingSensorProvider` | Schaltet zur Laufzeit zwischen echtem BLE-Provider und Fake um; `distinctUntilChanged()` verhindert, dass die Umschaltlücke Samples verliert. | `SensorProvider`-Implementierung | `flatMapLatest` über alle Flows | `SwitchingSensorProviderTest` | **anpassen** — s. B-7 (kein Hilt in Flowtimer) |
| F-1.10 | `data/sensor/.../FakeSensorProvider.kt` · `FakeSensorProvider` | Provider ohne Chip; liefert keine Samples, `SensorTransport.FAKE`. | `SensorProvider`-Implementierung | keine | — | **anpassen** — s. B-7 |
| F-1.11 | `data/sensor/.../BleErrorMapper.kt` · `BleErrorMapper` | Bildet BLE-Fehlerausnahmen auf typisierte `SensorErrorReason`-Werte ab; Textwahl erst in der UI-Schicht. | `classify(Throwable): SensorErrorReason`, `map/error(...)` | keine | `BleErrorMapperTest` | **anpassen** — `AppError` existiert in Flowtimer nicht, s. B-8 |
| F-1.12 | `data/sensor/.../InMemorySetDiagnosticsLog.kt` · `InMemorySetDiagnosticsLog` | Hält nur den **letzten** Diagnose-Snapshot im Speicher (kein Persistieren). | `record(diagnostics)`, `last: StateFlow<SetDiagnostics?>` | Speicher | — | **anpassen** |
| F-1.13 | `data/sensor/.../di/SensorDataModule.kt` · `SensorDataModule` | Hilt-Verdrahtung der Sensor-Schicht. | `@Provides` für `SensorProvider`, `CalibrationProfileRepository`, `SetDiagnosticsLog` | keine | — | **ersetzen** — Flowtimer hat kein Hilt, s. B-9 |
| F-1.14 | `data/sensor/src/main/AndroidManifest.xml` | BLE-Berechtigungen des Fusion-Moduls: `BLUETOOTH_SCAN` mit `neverForLocation`, `BLUETOOTH_CONNECT`, Legacy-`BLUETOOTH`/`BLUETOOTH_ADMIN` mit `maxSdkVersion=30`. | — | Manifest-Merge | — | **übernehmen** (Muster), s. B-10 |
| F-1.15 | `data/sensor/.../DataStoreCalibrationProfileRepository.kt` · `DataStoreCalibrationProfileRepository` | Persistiert Kalibrierprofile pro Übung+Gerät mit Revisionen, Schema-Versionierung (v4/v5/v6 lesbar), Kandidat/Promotion/Rollback. | `load/loadHistory/save/noteValidatedSet/rollback/delete` | DataStore `sensor_calibration` | `DataStoreCalibrationProfileRepositoryTest` (375 Z.) | **ersetzen** — s. B-11 (Room statt DataStore) |

### F-2 · Zählpipeline (Fusion `domain:sensor`)

<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 52-432 | RepCounter -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 158-674 | ExerciseEnginePipeline -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Seiteneffekte | Tests | Übernahme |
|---|---|---|---|---|---|---|
| F-2.1 | `domain/sensor/.../SensorModels.kt` · `SensorSample`, `ProcessedFrame`, `CalibrationProfile`, `RepEngineVersion`, `RepSignalKind`, `ProfileStatus` | Datenmodell des ganzen Stacks. `CalibrationProfile` trägt Rotationsachse, Gyro-Bias, Rep-Template, erwartete Prominenz, kalibrierte Schwelle, Rauschboden, erwartete Dauer, Revision/Kette/Status, Accel-Schwelle und drei B3-Schwellen. | — | — | indirekt über Pipeline-Tests | **anpassen** — s. B-12 (`exerciseId: Long → String`) |
| F-2.2 | `domain/sensor/.../SignalChain.kt` · `SignalChain`, `OneEuroFilter`, `EnvelopeDetector` | Rohgyro → Bias-Abzug → Projektion auf kalibrierte Achse → One-Euro → Hüllkurve; zweiter Zweig für Accel (Magnitudenabweichung von 1 g); `isSettled`-Freigabesperre; `updateCalibration` setzt Filter bei Achsenwechsel zurück. | `process(...) → ProcessedFrame` | Filterzustand | `SignalChainAccelTest`, `SignalChainOrientationTest` | **übernehmen** |
| F-2.3 | `domain/sensor/.../PeakDetector.kt` · `PeakDetector` | Adaptiver Peak-Detektor (Pan-Tompkins-Variante): Zustandsautomat IDLE→RISING→FALLING, kalibrierte Schwelle direkt, Refraktärzeit adaptiv (30 % der erwarteten Rep-Dauer, 100–2000 ms), Prominenz-Gate gegen das Profil-Peak-Level, Zeitmessung über Zeitstempel. | `process(frame) → PeakEvent?` | SPK/NPK-EMA | `PeakDetectorTest` | **übernehmen** |
| F-2.4 | `domain/sensor/.../TemplateMatcher.kt` · `TemplateMatcher` | Formvergleich des Rep-Fensters gegen einen Pool bestätigter Templates (DTW mit Sakoe-Chiba-Band 8 als Default, NCC verfügbar), Admission-Schwelle für neue Pool-Einträge. | `match(window) → MatchResult`, `setTemplate`, `addToPool` | Template-Pool | `TemplateMatcherTest` | **übernehmen** |
| F-2.5 | `domain/sensor/.../PhaseValidator.kt` · `PhaseValidator` | Verlangt auf dem signierten GP-Signal **beide** Halbwellen (konzentrisch + exzentrisch), Mindestphasenlänge und plausibles Verhältnis (0,15–0,85). | `validate(window) → PhaseResult` | keine | `PhaseValidatorTest` | **übernehmen** |
| F-2.6 | `domain/sensor/.../QualityScorer.kt` · `QualityScorer` | Gewichteter Qualitätsscore: Korrelation 40 %, ROM/Prominenz 25 %, Tempo 20 %, Symmetrie 15 %; einseitige Toleranzen (Ermüdung 1,45 / verdächtig 0,80). | `score(...) → QualityResult`, `updateExpectations(...)` | Erwartungswerte | `QualityScorerAsymmetryTest`, `QualityDurationSeedTest` | **übernehmen** |
| F-2.7 | `domain/sensor/.../RepCounter.kt` · `RepCounter` | Orchestriert `PeakDetector → TemplateMatcher → PhaseValidator → QualityScorer`; Pending-Fenster wird erst nach **vollständigem Zyklus** geschlossen (min. 15 % negative Tiefe, Rückkehr zum Ausgangsniveau), Dauer aus Zeitstempeln, Accel-Voting, adaptive Erwartungswerte (Median, Ausreißerfilter 2,0). | `process(frame) → RepResult` | Zählerstand, `recentDurationsMs` | `RepPipelineTest`, `RepCounterFatigueDriftTest`, `CountingRobustnessTest` | **übernehmen** |
| F-2.8 | `domain/sensor/.../ExerciseEnginePipeline.kt` · `ExerciseEnginePipeline`, `ExerciseEngineConfig`, `RepEvent` | Vollständige Pipeline inkl. ZUPT-Bias-Nachführung, Lückeninterpolation bis 500 ms, Abtastraten-Schätzung und -Durchreichung, Signal-Ringpuffer, Klassifizierung der Ablehnungsgründe, `checkPlausibility()`. | `processSample(...)`, `repCount: StateFlow<Int>`, `repEvents: SharedFlow<RepEvent>` | diverse Zähler | `ExerciseEnginePipelineIsolationTest`, `CountingRobustnessTest` | **übernehmen** |
| F-2.9 | `domain/sensor/.../ZuptDetector.kt` · `ZuptDetector` | Erkennt Ruhefenster (Gyro < 8 °/s, Accel-Abweichung < 0,06 g, ≥ 400 ms), misst therein den Gyro-Bias nach; verwirft einen offenen Pending-Rep erst nach `max(400 ms, 0,5 × erwartete Rep-Dauer)`. | `onSample(...) → Result` | Segmentzustand | `ZuptDetectorTest` | **übernehmen** |
| F-2.10 | `domain/sensor/.../OrientationTracker.kt` · `OrientationTracker` | Madgwick-IMU-Filter (6 DOF, kein Magnetometer) zur Online-Nachführung der kalibrierten Rotationsachse. | `update(ax,ay,az,gx,gy,gz)`, `rotateVector(...)` | Quaternion | `OrientationTrackerTest` | **übernehmen, aber vorerst deaktiviert** — s. B-13 |
| F-2.11 | `domain/sensor/.../SampleRateEstimator.kt` · `SampleRateEstimator` | Median-basierte Schätzung der tatsächlichen Abtastrate aus Timestamps; Lücken > 150 ms fließen nicht ein. | `onSample(timestampMs)`, `estimatedRateHz`, `isConfident` | Ringpuffer | `SampleRateEstimatorTest` | **übernehmen** |
| F-2.12 | `domain/sensor/.../RepCountPlausibility.kt` · `RepCountPlausibility` | Autokorrelations-Prüfung als **unabhängige** Zweitmeinung; Urteile `CONSISTENT/BORDERLINE/SUSPICIOUS/INCONCLUSIVE`. | `check(signal, sampleRateHz, countedReps, hasLargeGap) → Result` | keine | `RepCountPlausibilityTest` | **übernehmen** |
| F-2.13 | `domain/sensor/.../SetRecount.kt` · `SetRecount` | Nachzählung eines abgeschlossenen Satzes aus den Rohsamples (Nullphasen-Tiefpass, satzrelative Peak-Höhe, Autokorrelations-Periode); Ergebnis ist **Vorschlag**, nie stille Überschreibung. | `count(samples, axis, bias, liveCount, sampleRateHz) → Result?` | keine | `SetRecountTest` | **übernehmen** |
| F-2.14 | `domain/sensor/.../RecountSignal.kt` · `RecountSignal` | Signalaufbereitung der Nachzählung: Rasterung, Nullphasen-Tiefpass, Periodenschätzung, Peak-Auswahl, Kettenbildung. | diverse `internal` Funktionen | keine | — | **übernehmen** |
| F-2.15 | `domain/sensor/.../ActiveSetController.kt` · `ActiveSetController` | Lebenszyklus eines **live gezählten** Satzes: Countdown → Engine → Sample-Puffer → Rep-Events; `start/stop/abort/finishAndTakeTrace/close`; Puffer-Sperre gegen späte Collector; Plausibilität und Nachzählung beim Stopp. | `phase`, `countedReps`, `currentSignalQuality`, `lastPlausibility`, `lastRecount`, `lastDiagnostics`, `repEvents` | Jobs, Puffer | `ActiveSetControllerTest` (694 Z.), `ActiveSetControllerStopTest` | **anpassen** — s. B-14 (Auslöser: Telefon statt Button) |
| F-2.16 | `domain/sensor/.../ActiveSetPhase.kt` · `ActiveSetPhase`, `SetAbortReason` | Zustands- und Abbruchgründe des gezählten Satzes. | Enum-Werte | — | — | **anpassen** — s. B-14 |
| F-2.17 | `domain/sensor/.../SetDiagnostics.kt` · `SetDiagnostics` | Unveränderlicher Diagnose-Snapshot eines Satzes (Zähler, Gaps, ZUPT, gemessene Rate, Ablehnungsgründe, Plausibilität, Nachzählung). | Datenklasse | — | — | **übernehmen** |
| F-2.18 | `domain/sensor/.../SetTrace.kt` · `SetTrace` | Unveränderlicher Mitschnitt eines Satzes (Samples, Rep-Events, Profilrevision, Diagnose) — einzige Eingabe des Lernpfads. | Datenklasse | — | — | **anpassen** — s. B-15 (Profil pro Gerät) |
| F-2.19 | `domain/sensor/.../RepRejectionReason.kt` · `RepRejectionReason` | Klassifizierte Ablehnungsgründe: `ACCEL_VOTING`, `TEMPLATE_MATCH`, `PHASE_VALIDATION`, `QUALITY`. | Enum | — | — | **übernehmen** |
| F-2.20 | `domain/sensor/.../SensorHealth.kt` · `SensorHealth`, `SignalQuality`, `SensorTransport` | Transport-Gesundheit: empfangene/duplizierte/verlorene Batches, Parse-Fehler, Jitter-Verluste, größter Gap, Paketverlustrate, Transportweg, MTU; daraus `quality` (GOOD/DEGRADED/UNRELIABLE). | Datenklasse | — | `SensorHealthTest` | **anpassen** — s. B-16 (Fusion-Health-Felder umbenennen) |
| F-2.21 | `domain/sensor/.../SensorErrorReason.kt` · `SensorErrorReason` | Typisierte Fehlergründe: `PERMISSION_DENIED`, `BLUETOOTH_OFF`, `ADAPTER_UNAVAILABLE`, `NOT_FOUND`, `SERVICE_MISSING`, `TIMEOUT`, `PROTOCOL`, `DISCONNECTED`, `UNKNOWN`. | Enum + Token-Präfix | — | — | **anpassen** — s. B-8 |
| F-2.22 | `domain/sensor/.../SensorProvider.kt` · `SensorProvider`, `ExerciseEngine` | Vertrag zwischen Datenschicht und Verbrauchern. | `connectionState`, `samples`, `deviceEvents`, `connectedDeviceId`, `health`, `connect/disconnect/startStreaming/stopStreaming` | — | — | **anpassen** — s. B-7 |
| F-2.23 | `domain/sensor/.../DeviceEvent.kt` · `DeviceEventId`, `DeviceEvent` | Gerätetasten-Ereignisse (M5 BtnA → `COUNT_PRIMARY`). | `seq`, `id` | — | — | **anpassen** — s. B-17 (Zuordnung zum Flowtimer-Setablauf) |
| F-2.24 | `domain/sensor/.../SensorSampleMagnitudes.kt` | Erweiterungen `accelMagnitude`, `gyroMagnitude`. | — | — | — | **übernehmen** |
| F-2.25 | `domain/sensor/.../CalibrationProfileRepository.kt` · `CalibrationProfileRepository`, `PromotionResult` | Vertrag der Profilpersistenz (load/loadHistory/save/noteValidatedSet/rollback/delete). | — | — | — | **ersetzen** — s. B-11 |
| F-2.26 | `domain/sensor/.../SetDiagnosticsLog.kt` · `SetDiagnosticsLog` | Zugriff auf den letzten Diagnose-Snapshot über ViewModel-Grenzen. | `last`, `record(...)` | — | — | **übernehmen** |
| F-2.27 | `core/common/.../Clock.kt`, `DispatcherProvider.kt`, `AppError.kt`, `AppResult.kt` | Zeitquelle, Dispatcher-Vertrag, geschlossener Fehlervertrag. | — | — | `AppResultTest` | **anpassen** — Flowtimer hat keinen `AppResult`/`AppError`-Vertrag, s. B-8 |

### F-2b · Test- und Werkzeugbauenden der Zähldomäne (Fusion `domain/sensor/src/test`)

Diese Dateien sind **kein** Test der Zählung, sondern die **Werkzeuge**, mit denen die Zählung ohne Gerät geprüft und verbessert wird. Sie gehören deshalb zum Umfang: ohne sie gibt es kein Regressions-Gate und keine Parameter-Suche.

<!-- source-ref: FUSION | domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/SyntheticTrace.kt | 14-21 | SyntheticTrace -->

| ID | Datei / Symbol | Verantwortung | Übernahme |
|---|---|---|---|
| F-2b.1 | `SyntheticTrace.kt` · `SyntheticTrace`, `trace(seed, …)` | Deterministische synthetische Sätze (Sinus-Lappen, Rauschen, Tempo- und Amplitudenjitter, Ermüdung) mit eingebetteter Wahrheit. Ersetzt **keine** echten Aufnahmen. | **übernehmen** — Grundlage der Robustheitstests (TP-2.4). |
| F-2b.2 | `sweep/CorpusFiles.kt` · `CorpusSample`, `CorpusLiveRecord`, `CorpusWindow` | Lese-Schicht des JSONL-Korpusformats (das der `JsonlShadowSessionRecorder` schreibt): Sample-Zeilen, Satzfenster mit Profilfeldern, Live-Seite des Satzes. | **übernehmen** — gemeinsame Formatbasis für Recorder und Sweep. |
| F-2b.3 | `sweep/CorpusSweepHarness.kt` · `CorpusSweepHarness`, `ParameterSet`, `SweepRow` | Offline-Replay des Korpus gegen variierte Pipeline-Parameter; erzeugt eine Mess-CSV (Parametersatz, Szenario, Satz, erwartet, gezählt, Delta, Abstandsmetriken). Re-deridiert die Accel-Schwelle in zwei Stufen, weil der Korpus nur deren Ergebnis trägt. | **übernehmen** — das Werkzeug, mit dem die Schwellen aus B-Code-7 nachgeführt werden. |
| F-2b.4 | `sweep/SyntheticCorpus.kt` | Erzeugt den synthetischen Goldkorpus (JSONL) für das CI-Gate. | **übernehmen** — liefert das Regressions-Gate ohne Gerät. |
| F-2b.5 | `sweep/CorpusRegressionGateTest.kt` | CI-Gate: fixiert Replay-Count, Live-gegen-Replay-Delta und die Ablehnungs-/ZUPT-Diagnose je Satz. | **übernehmen** — das verbindliche Gate für jede Pipeline-Änderung. |
| F-2b.6 | `sweep/CorpusLiveComparisonTest.kt` | Stellt Live- gegen Replay-Diagnose gegenüber (Rate, Gaps, ZUPT, Filterframes, Ablehnungen). | **übernehmen** |
| F-2b.7 | `sweep/CorpusReplayDeterminismTest.kt` | Beweist, dass das Replay deterministisch ist (gleiches Ergebnis bei wiederholtem Lauf). | **übernehmen** — Voraussetzung für ein belastbares Gate. |
| F-2b.8 | `sweep/CorpusSweepHarnessTest.kt` | Prüft die Sweep-Mechanik selbst (ohne echten Korpus). | **übernehmen** |

### F-3 · Kalibrierung (Fusion `domain:sensor/calibration`)

<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 120-746 | CalibrationController -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Tests | Übernahme |
|---|---|---|---|---|---|
| F-3.1 | `calibration/CalibrationController.kt` · `CalibrationController`, `Stage`, `CalibrationThresholds` | Geführte Kalibrierung 2.0: Stufen REST → SINGLE_REP → KNOWN_SET → SLOW_SET → REVIEW; Ruhe-Gate (≥ 2 s, Gyro-Mittel < 15 °/s, Accel-σ < 0,05 g); Achsen-PCA; Kandidatensignale; bekannte-Zahl-Sweep; robuste Schwelle (Median − k·MAD); Extraktion des Median-Templates; **gemessene** Accel-Schwelle; Review-Fakten. | `start/onSample/finishStage/finalize/repeatStage/redoFrom` | `CalibrationControllerWizardTest` | **anpassen** — s. B-18 (Übungsschlüssel `String`) |
| F-3.2 | `calibration/CalibrationSweep.kt` · `restStats`, `axisAnalysis`, `candidateSignals`, `signalMeta`, `knownCountSweep`, `medianMinusKMad`, `stufeC` | Reine Signalanalyse der Kalibrierung; Kandidatensignale werden mit **denselben** Filtern wie die Live-Kette gefiltert (sonst beschreibt die Schwelle ein Signal, das live nicht auftritt). | diverse `internal fun` | — | **übernehmen** |
| F-3.3 | `calibration/CalibrationCounting.kt` · `zaehleEdge` | Kantenzähler der Kalibrierung; bewusst getrennt von der Live-Zählung. | `zaehleEdge(signal, hz, theta, refractoryS, baseline, ...) → List<RepMark>` | — | **übernehmen** |
| F-3.4 | `calibration/CalibrationLiveEstimator.kt` · `CalibrationLiveEstimator` | Live-Schätzung „Reps erkannt: n" für die Wizard-Anzeige; führt denselben Zähler auf denselben Puffern aus. | `activityBursts`, `provisionalRepCount`, `gyroProjection` | — | **übernehmen** |
| F-3.5 | `calibration/CalibrationRefiner.kt` · `CalibrationRefiner` | Lernpfad: analysiert den gepufferten Satz gegen die bestätigte Rep-Zahl, erzeugt einen Kandidaten und **revidiert ihn durch die echte Live-Pipeline**; nur bei Reproduktion wird er gespeichert. | `refine(samples, correctedReps, profile) → CalibrationProfile?` | `CalibrationRefinerTest` | **anpassen** — s. B-15 |
| F-3.6 | `calibration/ProfileLearningPolicy.kt` · `ProfileLearningPolicy` | Promotionsregel (3 validierte Sätze) und Rollback-Regel (2 Sätze in Folge ≥ 3 Abweichung). | `shouldRollback(recentDiffs)`, `PROMOTION_SETS` | `ProfileLearningPolicyTest` | **übernehmen** |
| F-3.7 | `calibration/ProfileLearningEvent.kt` · `ProfileLearningEvent` | Ergebnis-Ereignisse des Lernpfads (`Refined`, `RolledBack`, `Skipped*`). |密封 Typ | — | **übernehmen** |
| F-3.8 | `calibration/CalibrationFailure.kt` · `CalibrationFailure` | Typisierte Kalibrierfehler mit Messwerten (kein Text in der Domäne). |密封 Typ | — | **übernehmen** |
| F-3.9 | `calibration/Pca.kt` · `principalAxis`, `jacobiEigen3` | Hauptrotationsachse per 3×3-PCA über das Kovarianzfenster; Jacobi-Eigenzerlegung. | `internal fun` | — | **übernehmen** |
| F-3.10 | `calibration/JacobiResult.kt` · `JacobiResult` | Ergebnis der Eigenzerlegung. | Datenklasse | — | **übernehmen** |

### F-4 · Feature-Integration (Fusion `feature:workout`)

<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 113-1554 | TrainViewModel -->

| ID | Datei / Symbol | Verantwortung | Übernahme |
|---|---|---|---|
| F-4.1 | `TrainViewModel.kt` · `TrainViewModel` | Bindeglied: hält `ActiveSetController`, lädt das Profil je Übung+Gerät (Kombination der Flows), startet/stoppt den Zählsatz, übernimmt die Nachzählung, fährt den Lernpfad, liefert Plausibilitäts-/Nachzählhinweise, Fehlerereignisse und Satz-Report. | **anpassen** — s. B-19 (Flowtimer trennt Session-Orchestrierung und Aufzeichnung) |
| F-4.2 | `TrainViewModel.kt` · `startCountedSet()` / `stopCountedSet()` | Startet bzw. stoppt den Zählsatz; die drei stillen `return`s wurden in Fusion bereits als getrennte Fehlerereignisse behoben. | **anpassen** — s. B-14 |
| F-4.3 | `TrainViewModel.kt` · `logSet()` / `undoLastSet()` | Satzloggen inklusive Lernpfad und Nachzählungs-Übernahme. | **anpassen** — Flowtimer hat keine Undo-Funktion (s. B-20) |
| F-4.4 | `TrainViewModel.kt` · `learnFromTrace(...)` | Lernpfad: Kandidat erzeugen, speichern, validiertes Set zählen, Rollback bei zwei schlechten Sätzen. | **anpassen** — s. B-15 |
| F-4.5 | `SetEntryHero.kt` · `SetEntryHero`, `RepHeroSection`, `LiveCountHero`, `LiveCountStartRow`, `RepSourceLine` | UI des Rep-Heros: große Zahl, Quellenzeile (`AUTO` / `MANUELL KORRIGIERT` / `MANUELL` / `SENSOR GETRENNT`), Start-/Stopp-Aktion, Begründungstexte, wenn keine Kalibrierung oder kein Chip vorhanden ist. | **anpassen** — s. B-21 (Struktur und Optik werden in Fusion-Design übernommen, s. FD-4.1) |
| F-4.6 | `SetEntryHero.kt` · `SensorHeaderRow` | Sensor-Kopfzeile: Verbindungszustand, Signalqualität, Fehlertext, Connect/Disconnect. | **anpassen** — s. B-21 (Fusion-Optik, aber umbenannt in Zähler, s. FD-4.2) |
| F-4.7 | `SetEntryHero.kt` · `RecountSuggestionRow`, `PlausibilityHintRow`, `CountedZeroHint` | Hinweise zu Nachzählvorschlag, Plausibilität und Null-Reps-Fall. | **anpassen** — s. B-21 (Fusion-Optik) |
| F-4.8 | `RepSourceTracker.kt` · `RepSourceTracker` | Zustandsmaschine der Rep-Quelle (gezählt / korrigiert / manuell / Sensor getrennt) inklusive der Regel, dass nur ein **zuvor wirklich streamender** Chip einen Abriss zählt. | **anpassen** — s. B-22 |
| F-4.9 | `WorkoutConsoleState.kt` · `RepsSource`, `repsSourceOf` | Ableitung der Rep-Quelle als reine Funktion (testbar). | **anpassen** — s. B-22 |
| F-4.10 | `PlausibilityHint.kt` · `PlausibilityHint`, `toHintOrNull` | Anzeigeform der Autokorrelations-Zweitmeinung; nur `SUSPICIOUS` wird gezeigt, `null` bedeutet „keine Aussage". | **anpassen** — s. B-21 (Fusion-Optik) |
| F-4.11 | `RecountSuggestion.kt` · `RecountSuggestion`, `toSuggestionOrNull` | Nachzählvorschlag mit konkreter Zahl; nur bei `Confidence.HIGH` **und** Abweichung. | **anpassen** — s. B-21 (Fusion-Optik) |
| F-4.12 | `SetReportText.kt` · `SetReportText` | Satz-Report-Text (voll fürs Diagnose-Panel, knapp für die Snackbar). | **anpassen** — s. B-21 |
| F-4.13 | `SensorErrorText.kt` · `SensorErrorReason.messageRes()` | Einzige Stelle, an der ein Sensorfehler zu Text wird. | **anpassen** — s. B-23 (deutsche `values-de/`-Texte) |
| F-4.14 | `SensorWaveform.kt` · `SensorWaveform` | Rollierende Wellenform der Beschleunigungsmagnitude mit Peak-Blitz, feste Skala (Ruhe sieht nicht aus wie Bewegung). | **anpassen** — s. B-21 (1:1 in Fusion-Optik, s. FD-4.6) |
| F-4.15 | `CalibrationViewModel.kt` · `CalibrationViewModel` | Wizard-Zustand: Stufe, Ruhe-Gate, gepufferte Samples, Live-Rep-Schätzung, Review-Fakten, Fehler, Speichern. | **anpassen** — s. B-24 (Flowtimer-ViewModel-Konvention) |
| F-4.16 | `CalibrationWizardScreen.kt` · `CalibrationWizardScreen` | Wizard-UI mit Stepper, Live-Signal, Review-Fakten, Stufenwiederholung und Rücksprung. | **anpassen** — s. B-21 (als Ganzes in Fusion-Optik, s. FD-4.3) |
| F-4.17 | `CalibrationUiError.kt` · `CalibrationUiError` | Typisierte UI-Fehler des Wizards. | **übernehmen** |
| F-4.18 | `TrainErrorEvent.kt` · `TrainErrorEvent` | Einmal-Ereignisse sichtbarer Fehler (u. a. „kein Profil / nicht streamend / kein Chip"). | **anpassen** — s. B-24 |
| F-4.19 | `SetLogController.kt` · `SetLogController` | Erfolgsweg des Satzloggings inkl. Haptik und Undo. | **anpassen** — s. B-20 (kein Undo in Flowtimer) |
| F-4.20 | `TrainScreen.kt` · `TrainScreen` | Bildschirm, der die Konsole rendert. | **nicht übernehmen** — Flowtimer hat eigene Bühne; nur die Zähler-Insel wird übernommen (s. B-21, FD-4.1) |
| F-4.21 | `shadow/ShadowSessionRecorder.kt`, `shadow/JsonlShadowSessionRecorder.kt`, `shadow/di/ShadowRecorderModule.kt` | JSONL-Aufzeichnung von Sätzen, Rohsamples und Diagnose zum Zweck des Live-gegen-Replay-Vergleichs; Rohdaten **nur in debugbaren Builds** (ADR-0023). | **anpassen** — s. B-25 (Werkzeug für die Abnahme) |

### F-5 · Belege, Grenzen und Testprotokoll (Fusion-Dokumentation)

<!-- source-ref: FUSION | docs/HARDWARE_TESTPLAN.md | 46-89 | Teil A Gate 11b -->
<!-- source-ref: FUSION | docs/adr/0014-neue-pipeline-zaehlt-live-ohne-11b-hardwarefreigabe.md | 1-73 | ADR-0014 -->

| ID | Datei | Bedeutung für Flowtimer |
|---|---|---|
| F-5.1 | `docs/HARDWARE_TESTPLAN.md` | Vollständiger Geräte-Testplan (Teil A Rep-Zählung, Teil C Timer/Recovery, Teil D UI/Barrierefreiheit, Teil E Berechtigungen, Teil F instrumentierte Tests, Teil H nur am Gerät prüfbare Szenarien). Das Geräteabnahme-Protokoll ist **leer**. |
| F-5.2 | `docs/adr/0014-…md` | Live-Zählung ohne Gate-11b-Freigabe; `confirmedRepsEdited` als Sicherheitsnetz gegen stille Selbstbestätigung. |
| F-5.3 | `docs/adr/0016-…md` | Geltungsordnung: Flowtimer-Integration hebt vier Punkte des Fusionsdesigns auf; alles andere des Fusionsdesigns bleibt bindend. |
| F-5.4 | `docs/adr/0017-…md` | Accel-Voting aktiviert sich **per kalibrierter Schwelle**, nicht per Feature-Flag; `accelEnabled` ohne `accelThreshold > 0` ist ein Programmierfehler. |
| F-5.5 | `docs/adr/0023-…md` | Sensordaten-Aufzeichnung nur in debugbaren Builds (Datenschutz). |
| F-5.6 | `docs/adr/0028-…md` | Zählrobustheit und Nachzählung; die drei Schwellen sind synthetisch abgeleitete Startwerte; Sequenznummern im BLE-Protokoll bräuchten eine Firmware-Änderung, die **nicht in diesem Repository liegt**. |
| F-5.7 | `docs/archive/flowrep-import/docs/reference/protocol.yaml` | Kanonische Byte-Spezifikation des BLE-Protokolls (v1/v2, UUIDs, Zeitbasis, MTU-Bindung, Steuerbefehle, Geräteereignisse). |
| F-5.8 | `docs/research/2026-09-19-rep-counting-per-uebung.md` | Per-Übung-Parameter und -Güten aus der Literatur; Beleg, dass Rows, Pulldowns, Curls und Presses die **schwierigen** Fälle sind (Precision dort 0,40–0,59, also „zu viele Reps"). |
| F-5.9 | `docs/Kritische Befunde.md` | Historisches Review-Protokoll mit Korrekturtabelle; listet die weiterhin offenen Punkte (Ground-Truth-Traces, Gate 11b, Release-Gates). |
| F-5.10 | `docs/design/2026-08-22-flowtimer-integration-design.md` + `-CONTEXT.md` | Bestehende Flowtimer-Integrationsentscheidungen (gemeinsamer Kern, kein Datenimport, MotionDetector bleibt Flowtimer-exklusiv). **Für diesen Plan nur randständig relevant** — der Kern `training-core` bleibt unberührt. |
| F-5.11 | `docs/design/REP_ZAEHLUNG_UMBAUPLAN_2026-08-12.md` | Vollständiger Umbauplan der Zählpipeline (Punkte 1–9) mit Aufwands- und Risikoeinschätzung. |
| F-5.12 | `tools/golden_shadow_corpus/README.md` | Aufnahme- und Auswertungsprotokoll für die Hardware-Kampagne (Manifest-Schema, Szenarien, Abnahmekriterien). |

### T-1 · Flowtimer-Zielbestand (Ist)

<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 34-744 | TimerEngine -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 33-471 | MotionDetector -->

| ID | Datei / Symbol | Verantwortung | Bezug zur Zählung |
|---|---|---|---|
| T-1.1 | `service/MotionDetector.kt` · `MotionDetector` | Erkennt Ablegen/Aufheben des Handys (Trigger-Sensoren `TYPE_STATIONARY_DETECT` / `PICK_UP_GESTURE` (Typ 25), Accelerometer-Fallback, Gyro-Assist). `DetectionStats`, `SensorPipeline`. | **bleibt unverändert**; liefert weiterhin die Set-/Rest-Grenzen. |
| T-1.2 | `service/TimerEngine.kt` · `TimerEngine` | App-weite Engine: Countdown, `TimerState`, Bewegungs-Trigger, Vordergrunddienst-Verankerung, Aufzeichnungskanal (`sessionEventChannel`), Sensoreinstellungen, `RestTrigger`. | **Erweiterung** um die Zählpipeline (s. B-14, T-3.2). |
| T-1.3 | `service/TimerService.kt` · `TimerService` | Vordergrunddienst: Notification, Wake-Lock-Logik, Idle-Timeout. | **Erweiterung**: zusätzlicher FGS-Typ `connectedDevice`, damit die BLE-Verbindung im Hintergrund zuverlässig bleibt (s. B-10). |
| T-1.4 | `service/RestControl.kt` · `RestControl`, `TrainingListener` | Schmale Schnittstelle, an der die Session-Orchestrierung hängt; dadurch ist der Session-Zyklus ohne Gerät testbar. | **Erweiterung** um den Rep-Zählport (s. T-3.3). |
| T-1.5 | `service/TimerState.kt` · `TimerState`, `TimerPhase`, `SensorSignal` | Zustand der Engine. | **Erweiterung**: Felder für den Live-Zählstand (s. T-3.3). |
| T-1.6 | `service/RestFeedback.kt` · `RestFeedback` | Pausensignal (Vibration + Chime, Audio-Ducking, Kopfhörer-Erkennung). | unverändert; **kein** Zähl-Signal (s. B-26) |
| T-1.7 | `service/TimerNotificationBuilder.kt` · `TimerNotificationBuilder` | Notification mit Live-Update-Progress-Style. | unverändert |
| T-1.8 | `data/recording/SessionEvent.kt` · `SessionEvent` | Aufzeichnungsereignisse: `SessionStarted`, `SetCompleted`, `SessionEnded`, `TrainingDataWiped`; `TriggerSource { SENSOR, MANUAL }`. | **Erweiterung**: neues Feld für die Herkunft der Reps (s. T-5.2). |
| T-1.9 | `data/recording/SessionRecorder.kt` · `SessionRecorder` | Prozessweiter Einzel-Schreiber: Write-Ahead (`sessions`), `session_sets`, `set_logs`, Abschluss-Aggregate, Wiederherstellung offener Sätze. | **Erweiterung**: schreibt die Rep-Herkunft mit (s. T-5.2). |
| T-1.10 | `entity/Entities.kt` · `SessionSetEntity` | Satzzeile: Übung, Name, Satzindex, Gewicht, **Reps**, Ruhezeiten, `trigger`, `isPr`. | **Erweiterung**: Spalte `repSource` (s. T-5.1). |
| T-1.11 | `entity/Entities.kt` · `SetLogEntity` | Kanonischer flacher Satz-Log (Grundlage aller PRs und des e1RM). | unverändert (s. B-20) |
| T-1.12 | `data/db/SessionDb.kt` · `FlowtimerDatabase` | Room-Datenbank, Schema-Version 7, `exportSchema = true`, destruktive Migration nur von v1/v2. | **Erweiterung** auf Version 8 (s. T-5). |
| T-1.13 | `data/db/Migrations.kt` · `FLOWTIMER_MIGRATIONS` | Echte Migrationen ab v3 (Ziel/Training/Indizes/Muskel-Keys/Notiz). | **Erweiterung**: v7→v8 (s. T-5.3). |
| T-1.14 | `data/db/WorkoutSessionDao.kt`, `SetLogDao.kt`, `ExerciseDao.kt`, `TargetDao.kt` | DAO-Schicht. | unverändert bzw. eine neue DAO für Kalibrierprofile (s. T-5.1) |
| T-1.15 | `domain/SessionEngine.kt` · `SessionState`, `Phase`, `doneSet`, `advanceFromRest` | Reiner Sitzungs-Zustandsautomat (WORK/REST/DONE), Satzzählung, Volumen, PR-Erkennung. | unverändert; die Reps-Zahl wird **vor** `doneSet` gesetzt (s. T-3.4). |
| T-1.16 | `domain/RestTiming.kt` · `RestTiming` | Einzige Stelle der Ruhe-/Satz-Buchhaltung (Wanduhr persistiert, monotone Uhr für Deltas, Pausenzeit ausgeschlossen). | unverändert |
| T-1.17 | `domain/Pr.kt` · `bestFor`, `e1RM` | PR-Ableitung über `training-core`. | unverändert |
| T-1.18 | `data/RestTrigger.kt` · `RestTrigger` | `PICK_UP` / `PUT_DOWN` / `MANUAL`. | unverändert; die BLE-Zählung ist **kein** Rest-Trigger (s. B-27) |
| T-1.19 | `data/SessionPreferences.kt` · `SessionPreferences` | Schmale Präferenz-Schnittstelle der laufenden Session. | unverändert |
| T-1.20 | `data/TimerPreferences.kt` · `TimerPreferences` | DataStore-Präferenzen (Rest, Audio, Vibration, Dark Mode, Auto-Modus, Plan-Entwurf). | **Erweiterung** um BLE-relevante Schalter (s. T-4.6) |
| T-1.21 | `ui/session/SessionController.kt` · `SessionController` | Sitzungs-Orchestrator: hält `SessionState`, spricht mit `RestControl`, schreibt `SetCompleted`/`SessionStarted`/`SessionEnded`, steuert Pausenstart und -nudge. | **Erweiterung** um Reps-Übernahme aus dem Zähler (s. T-3.4). |
| T-1.22 | `ui/session/SessionViewModel.kt` · `SessionViewModel` | Besitzer des Controllers; überlebt Activity-Recreation. | unverändert, ggf. zusätzliche Abhängigkeit |
| T-1.23 | `ui/session/SessionScreen.kt` · `SessionScreen` | Die Bühne: WORK (Übung, Satz, Gewicht, Reps, PR, „Satz loggen", Trust-Zone), REST (Ring, Presets, Transport), DONE (Statistik, PRs). | **Erweiterung** um Live-Zählanzeige und Herkunft (s. T-4.1). |
| T-1.24 | `ui/ActiveSessionDock.kt` · `ActiveSessionDock` | Dock „Session läuft, Bühne zu". | **optionale Erweiterung** (s. T-4.5) |
| T-1.25 | `ui/AppTab.kt` · `AppRoot`, `SettingsOverlay` | App-Rahmen, Routen, Settings-Overlay, Quick-Settings-Tile-Einstieg. | unverändert bzw. minimale Erweiterung (s. T-4.6) |
| T-1.26 | `ui/components/SettingsScreen.kt` · `SettingsScreen` | Einstellungen: Bewegungserkennung, Training, Audio, Vibration, Darstellung, Daten. | **Erweiterung**: Block „Wiederholungszähler" (s. T-4.6). |
| T-1.27 | `ui/exercises/ExerciseDetailScreen.kt` · `ExerciseDetailScreen` | Übungsdetail: Muskelgruppe, Bestwert, Start, Ziel. | **Erweiterung**: Kalibriereinstieg je Übung (s. T-4.4). |
| T-1.28 | `ui/history/SessionDetailScreen.kt` · `SessionDetailScreen`, `SetRow` | Session-Detail mit Satzliste, PR-Historie, Notiz, Wiederholen. | **Erweiterung**: Herkunft der Reps anzeigen (s. T-4.3). |
| T-1.29 | `ui/theme/FlowtimerColors.kt` · `DarkFlowtimerColors`, `LightFlowtimerColors`, `SIGNAL_WHITE_ARGB` | Farbtokens: Schwarz `#000000`, Weiß als Signal, `#D71921` nur Alarm/Überzeit/Destruktiv. | unverändert; s. T-4.7 (Farbrollen für den Zählerstatus) |
| T-1.30 | `ui/theme/FlowtimerTypography.kt` · `Doto`, `Grotesk`, `Mono`, `FlowtimerTypography` | Doto (Timer-Hero ≥ 36 sp), Grotesk (UI), Mono (Zahlen/Labels). | unverändert; s. T-4.7 (Zahlrolle für den Zähler) |
| T-1.31 | `ui/theme/FlowtimerTheme.kt` · `FlowtimerTheme` | Theme-Wurzel; Material-Rollen auf Nothing-Rollen gebunden. | unverändert |
| T-1.32 | `ui/components/GlassSurface.kt` · `GlassSurface` | Glas-Optik (Kyant0-Backdrop) mit Fallback unter API 33. | unverändert; für den Zähler-Status zu verwenden (s. T-4.7) |
| T-1.33 | `app/src/main/AndroidManifest.xml` | Berechtigungen, `TimerService` (Typ `specialUse`), `FreeTrainingTileService`. | **Erweiterung**: BLE-Berechtigungen, FGS-Typ (s. T-5.5) |
| T-1.34 | `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml` | Build-Konfiguration (AGP 9.3.0, Kotlin 2.4.0, Compose BOM 2026.06.01, Room 3.0.1, minSdk 26, target/compileSdk 37, kein Hilt). | **Erweiterung** um Modul und ggf. Abhängigkeit (s. T-1.1) |
| T-1.35 | `FlowtimerApp.kt` · `FlowtimerApp` | Prozess-Singletons (`timerEngine`, `database`, `motionDetector`, `sessionRecorder`), Prozess-Lifecycle, Rest-Signal, Aufzeichnungs-Collector. | **Erweiterung**: BLE-Provider als Singleton (s. T-3.1) |
| T-1.36 | `MainActivity.kt` · `MainActivity` | Activity, Themestart, Notification-Berechtigung, externer Einstieg. | **Erweiterung**: BLE-Berechtigungsanfrage (s. T-4.6) |
| T-1.37 | `res/values/strings.xml` (405 Z.) + `res/values-de/strings.xml` (400 Z.) | Zweisprachige Texte (Default Englisch, Übersetzung Deutsch); Parität durch `ResourceParityTest` erzwungen. | **Erweiterung**: neue Texte in **beiden** Dateien (s. T-4.8) |
| T-1.38 | `app/src/test/.../SessionControllerTest.kt` | Acht Unit-Tests des Sitzungszyklus mit `FakeEngine`/`FakePreferences`. | **Erweiterung** um Zähl-Reps-Tests (s. T-6.2) |
| T-1.39 | `app/src/test/.../DaoTest.kt` | DAO-Tests (Robolectric, In-Memory-DB). | **Erweiterung** um Profil-/Migrationstests |
| T-1.40 | `app/src/androidTest/.../MigrationTest.kt` | Migrationskette v3→v7 mit Datenerhalt. | **Erweiterung**: v7→v8 (s. T-6.3) |
| T-1.41 | `app/src/test/.../ResourceParityTest.kt` | Erzwingt, dass jede Ressource in `values/` auch in `values-de/` existiert und dieselben Formatargumente trägt. | unverändert; new strings müssen beide Sprachdateien treffen |
| T-1.42 | `app/src/test/.../ComponentGalleryUiTest.kt` | Rendert die geteilten Komponenten in Dark/Light und 100 %/200 % Fontskala, prüft 48-dp-Ziele und Signal-Kontraste. | **Erweiterung** um die neuen Zähler-Komponenten (s. T-4.7) |
| T-1.43 | `ui/components/RollingNumber.kt` · `RollingText` | Odometer-Text: jede Ziffer rollt über, wenn sich der Wert ändert; der Zählerstand ist eine **Zahl**, die beim Zählen hochzählt. | **übernommen** als Darstellung des Live-Zählstands (s. T-4.7). |
| T-1.44 | `data/db/DebugDump.kt` · `DebugDump` | Ändert den Session-Store in Debug-Builds. Der Zählerstand ist Teil des Satzes und muss dort erscheinen. | **Erweiterung** um die Rep-Herkunft (s. T-4.3). |
| T-1.45 | `ui/history/HistoryScreen.kt` · `HistoryScreen` | Verlauf-Tab; öffnet das Session-Detail, in dem die Herkunft der Reps sichtbar wird. | unverändert |
| T-1.46 | `ui/AppAction.kt` · `AppAction` | Externe Einstiegspunkte (Launcher-Shortcut, Quick-Settings-Tile). | unverändert; die BLE-Berechtigungsanfrage gehört **nicht** hierher (s. T-4.6). |
| T-1.47 | `ui/onboarding/OnboardingScreen.kt` | Erstlauf. Erkennt nur das Ablegen/Aufheben des Handys. | unverändert; die BLE-Funktion wird **nicht** in den Erstlauf aufgenommen (sie wäre ein zweiter Sensor ohne Erklärungsraum). |
| T-1.48 | `domain/Formatters.kt`, `domain/Volume.kt`, `domain/WeekAgg.kt`, `domain/Streak.kt`, `domain/TargetMath.kt`, `domain/DateFormats.kt`, `domain/MuscleGroups.kt`, `ui/components/StatRow.kt`, `ui/components/WeekBars.kt`, `ui/components/WeekStrip.kt`, `ui/components/MuscleLabel.kt`, `data/SoundStore.kt`, `data/LaunchTheme.kt` | Formatierung, Aggregation, Kalender, UI-Bausteine ohne Bezug zur Wiederholungszählung. | unverändert — die Zählung darf diese Aggregate nicht beeinflussen; nur `session_sets.reps` ändert sich (und damit das Volumen, das aus dem **bestätigten** Reps-Wert berechnet wird). |
| T-1.49 | `app/src/test/.../` · 17 weitere Testdateien (`SessionEngineTest`, `PrTest`, `RestTimingTest`, `TimerPreferencesTest`, `RestMapTest`, `NotificationClockTest`, `VolumeTest`, `StreakTest`, `WeekAggTest`, `TargetMathTest`, `FormattersTest`, `DateFormatsTest`, `StatsTest`, `WeekBarsTest`, `PrHistoryTest`, `SessionRepeatTest`, `HomeUiStateTest`) | Bestehende Regressionstests des Kern-Loop und der Aggregate. | **unverändert** — alle müssen nach jedem Umbau-Schritt grün bleiben. `SessionEngineTest` ist dabei der wichtigste Einzeltest: er deckt den Sitzungsautomaten ab, den die Zählung **nicht** verändern darf. |

### T-2 · Abhängigkeitsmatrix (was Flowtimer bereits kann, was fehlt)

| Fähigkeit | Fusion | Flowtimer | Lücke |
|---|---|---|---|
| Reines JVM-Modul ohne Android für die Zähllogik | `:domain:sensor` | `:training-core` (Muster vorhanden) | **keine** — das Muster ist da |
| DI-Container | Hilt (`:data:sensor`, `:feature:workout`) | **keiner** (manuelle Singletons in `FlowtimerApp`) | **B-9** — Binding von Hand, kein Modul |
| Fehlervertrag | `AppResult` / `AppError` | **keiner** (Ergebnisse fließen direkt) | **B-8** — Sensorfehler als typisierter Enum-Wert plus optionaler `Result` |
| Persistenz der Kalibrierprofile | DataStore mit `;`-Codec, Schema v4–v6 | Room (Schema v7) | **B-11** — Table-Entwurf, Migration, FK/CASCADE |
| Übungsschlüssel | `Long` | `String` (UUID) | **B-12** — Typwechsel in Profil, Repository, Kalibrierung |
| Navigation | `navigation-compose` mit Routen | eigener `AppRoot`-Zustand (`AppTab`, Overlays) | **B-24** — Wizard als Overlay, keine Route |
| Undo eines geloggten Satzes | `SetLogController.undoLast()` | **nicht vorhanden** | **B-20** — kein Undo in dieser Ausbaustufe |
| BLE-Berechtigungen | `BLUETOOTH_SCAN` (neverForLocation), `BLUETOOTH_CONNECT`, Legacy-Paar | nur `BLUETOOTH_CONNECT` deklariert, **nie verwendet** | **B-10** — Berechtigungen + FGS-Typ + Laufzeitanfrage |
| Rohdaten-Aufzeichnung | JSONL, nur in debugbaren Builds (ADR-0023) | keine | **B-25** — Werkzeug, nur Debug-Builds |
| Hardware-Korpus | `tools/golden_shadow_corpus/` + Python-Harness | keiner | **B-28** — im Rahmen der Abnahme neu aufzubauen |

---

## Blocker und offene Nachweise

Dieser Abschnitt ist die ehrliche Bilanz: Was vor einer Freigabe zwingend nachgewiesen werden muss und was heute nicht vorliegt.

### B-Code · Harte Blocker (betrroffene Umsetzungsschritte können ohne sie nicht abgeschlossen werden)

| ID | Blocker | Beleg | Betroffene Funktion | Erforderliches Artefakt | Beschränkte Konsequenz, falls ungelöst |
|---|---|---|---|---|---|
| **B-Code-1** | Die **Firmware des M5StickC-Plus2 liegt nicht in beiden Repositories**. Das Protokoll v2 ist spezifiziert, aber laut `protocol.yaml` **nicht auf einem echten Gerät geflasht oder verifiziert** („kein physischer Zugriff verfügbar"). Offen sind laut Protokoll explizit: „Flash + ENG:/samples-Test auf echtem M5StickC Plus2" und die Prüfung, ob die gesunkene Batch-Rate praktisch spürbar ist. | `docs/archive/flowrep-import/docs/reference/protocol.yaml` (Versionen-Block v2, `status`, `open_before_merge`); `docs/adr/0028-…md` („die Firmware liegt nicht in diesem Repo") | Gesamtzählung, Nachzählung, Kalibrierung, Geräteabnahme | Physisches Gerät mit geflashter Sensor-Firmware **oder** das ausdrückliche Wissen, welche Firmware-Version auf den vorhandenen Sticks läuft (v1/v2) | Auf v1-Firmware sind **Intra-Batch-Zeitabstände** nicht 20 ms (bursty); die Zählung ist dann nur mit Korrektur der Zeitbasis belastbar (s. A-1). Ohne Gerät ist **keine** Genauigkeitsaussage möglich. |
| **B-Code-2** | Fusions **Gate 11b** (fünf Hardware-Freigabeszenarien) ist **nie gelaufen**. Das Abnahmeprotokoll in `docs/HARDWARE_TESTPLAN.md` ist leer. | `docs/HARDWARE_TESTPLAN.md` §10 (leeres Protokoll); `docs/Kritische Befunde.md` („Gate 11b: die fünf Hardware-Freigabeszenarien … stehen weiterhin aus") | Freigabe der Zählgenauigkeit | Durchlauf der fünf Szenarien über ≥ 3 unabhängige Sessions, je Übung berichtet | Die Zählung darf nur **als Vorschlag mit Korrekturmöglichkeit** ausgeliefert werden, nicht als verbindliche Reps-Zahl. |
| **B-Code-3** | **Keine Ground-Truth-Trace-Suite.** Der Verzeichnisplatz `domain/sensor/src/test/resources` existiert nicht; die Release-Gates (Precision ≥ 98 %, Recall ≥ 97 %) haben keine Datengrundlage. | `docs/Kritische Befunde.md` (Korrekturtabelle, Zeile „Ground-Truth-Suite fehlt weiterhin") | Regression und Release-Gate | Korpus mit Handzählungs-Wahrheit je Satz | Kein Release-Gate auf Basis von Accuracy-Zahlen. |
| **B-Code-4** | **Fusions Protokollspezifikation liegt nur im Archiv**; der im Code referenzierte aktive Pfad `docs/reference/protocol.yaml` existiert nicht. Das Protokoll-Dokument verlangt selbst, dass Parser und Spezifikation synchron bleiben. | `docs/archive/flowrep-import/docs/reference/protocol.yaml` (Kopfkommentar: „Diese Datei ist die EINZIGE Quelle für das Byte-Format") | Parser-Vertrag, Protokoll-Doku | Kopie der Spezifikation in Flowtimer (`docs/ble/protocol.yaml`) mit Verweis vom Parser | Jede spätere Änderung droht auseinanderzulaufen; das ist in Fusion selbst passiert. |
| **B-Code-5** | **Der BLE-Protokoll-Vertrag ist unvollständig für Flowtimers Zweck**: Das Protokoll kennt **keine Sequenznummern** je Sample. Verlorene Batches sind nur als Zeitlücke sichtbar und **nicht nachforderbar**; Fusion hat das bewusst so entschieden, weil eine Nachforderung eine Firmware-Änderung bräuchte. | `docs/adr/0028-…md` (Abschnitt „Verworfen") | Verlust-Diagnose, Rekonsistenz | Firmware-Änderung am M5Stick (nicht in diesem Plan) | Verlustbleibt eine Lücke; die Pipeline überbrückt bis 500 ms linear und verwirft danach. |
| **B-Code-6** | Fusions **`orientationTrackingEnabled` und `accelEnabled`** sind bewusst deaktiviert, bis Gate 11b grün ist; `accelEnabled` ist zusätzlich an eine **kalibrierte** Schwelle gekoppelt. | `docs/adr/0017-…md`; `docs/STATUS_FORTSCHRITT.md` (Feature-Flag-Notiz) | zweite Kanäle | Gate 11b | Der Zähler läuft mit **einem** Kanal (Gyro-Projektion). Das ist eine bewusste Reduktion, kein Versehen. |
| **B-Code-7** | Fusions **Härtungsschwellen** (15 % Mindesttiefe, 0,5 × Rep-Dauer, 500 ms Lücke) sind **synthetisch abgeleitete Startwerte**, nicht an echten Sätzen gemessen. | `docs/adr/0028-…md` („Konsequenzen") | Zählrobustheit | Kalibrierung gegen echte Traces | Die Werte sind Startwerte und in der ersten echten Kampagne **nachzuführen**. |
| **B-Code-8** | **Flowtimer hat keinen BLE-Code und keine nutzbare Berechtigungsbasis.** `BLUETOOTH_CONNECT` ist deklariert, wird aber nie angefordert oder geprüft; `BLUETOOTH_SCAN` fehlt; es gibt keine FGS-Grundlage für eine Hintergrundverbindung. | `app/src/main/AndroidManifest.xml` (Zeile 9) + Suche im App-Modul: keine Bluetooth-Imports | gesamte BLE-Schicht | Manifest-Erweiterung, Berechtigungsflow, FGS-Typ | Die erste Welle kann ohne Hardware-Vorbereitung umgesetzt werden; **Ablauf und Genauigkeit** bleiben bis zur Kampagne offen. |

### B-Ableitung · Abgeleitete, nicht belegte Punkte (IDs A-1 bis A-6)

| ID | Aussage | Ableitung | Wo zu prüfen |
|---|---|---|---|
| A-1 | **v1-Firmware bricht die Intra-Batch-Zeitbasis.** `BleProtocolParser` stempelt alle vier Samples eines Batches mit `timestampMs + i * 20 ms` — unabhängig von der Protokollversion. `protocol.yaml` beschreibt für v1 aber ausdrücklich „4 Samples faktisch back-to-back erfasst, dann delay(20) EINMAL pro Batch" und reserviert die 20-ms-Garantie **ab v2**. | ABGELEITET aus `BleProtocolParser.parseBatch` (Zeilen 43–92, gemeinsamer `SAMPLE_INTERVAL_MS`-Pfad) und `protocol.yaml` (`versions[1].summary`, `timing.guarantee`). | Gerätekampagne: Zeitstempelspalte der CSV-/JSONL-Aufnahme muss je Protokollversion 20-ms-Schritte (v2) bzw. Burst (v1) zeigen. **Bis dahin ist die Port-Regel in B-1 umzusetzen.** |
| A-2 | Fusions **Notify-Vorlauf** ist HyperOS-spezifisch motiviert; Flowtimer-Zielgeräte sind unbekannt. | ABGELEITET aus den Kommentaren in `BleSensorProvider.startStreamingTransport` (P2-Fix #23) und `MtuNegotiator` (185 statt 512). | Gerätekampagne auf dem Zielgerät; die Logik bleibt portabel, nur die *Voreinstellung* ist zu prüfen. |
| A-3 | Der **BLE-Batch-Durchsatz** der v2-Firmware liegt bei 12,5 Hz (4 × 20 ms = 80 ms je Batch). Für Flowtimers Zählung ist das die **tatsächliche** Nachrichtenrate, nicht 50 Hz. | ABGELEITET aus `protocol.yaml` (`timing`) und `JitterBuffer` (Tick 20 ms). | Gerätekampagne: gemessene Ankunftsrate gegen `SampleRateEstimator` prüfen. |
| A-4 | Die **Genauigkeit ist je Übung stark verschieden**: Rows/Pulldowns/Curls/Presses sind in der Literatur die schwachen Fälle (Precision 0,40–0,59, also „zu viele Reps"). Flowtimers Nutzer trainieren frei, nicht nur an Maschinen. | ABGELEITET aus `docs/research/2026-09-19-rep-counting-per-uebung.md` (Tabellen 1 und 2, Befund 2). | Gerätekampagne **je Übung** berichten, nie aggregiert. Erwartungshaltung: Abweichungen dort sind erwartbar, nicht überraschend. |
| A-5 | **Anker- und Achsen-Bindung:** Fusion trägt die Chips am Handgelenk an Maschinen mit fester Achse. Flowtimers Nutzer legen das Handy frei ab und tragen ggf. **Kurzhantel** oder **Maschine**. | ABGELEITET aus `docs/research/2026-09-19-rep-counting-per-uebung.md` (Abschnitt „Werkzeug-Transparenz", Punkt 7) und aus Flowtimers frei trainierendem Modell (`ExercisesScreen`, nutzerdefinierte Übungen). | Gerätekampagne muss **mindestens** je Bewegungsart (Achse fest / frei / Kurzstange) eine Kalibrierung enthalten. |
| A-6 | **Fusions Kalibrierung ist gelenk- und maschinenbezogen**; für Flowtimer ist eine Kalibrierung **je Übung und Gerät** nötig, sonst zählt der Zähler systematisch falsch. | ABGELEITET aus `CalibrationProfile` (Achse + Bias + Template je Übung+Gerät) und `ActiveSetController.start(...)`. | Bedienungsaufwand der Kalibrierung im UI berücksichtigen (T-4.4). |

### B-Anpassung · Portierungs-IDs (B-1 bis B-28)

Diese IDs benennen die **Anpassung**, die beim Übernahmschritt nötig wird. Sie sind keine Blocker (das sind `B-Code-*`) und keine abgeleiteten Befunde (das sind `A-1` bis `A-6` in der Tabelle darüber), sondern die Liste der bewussten Eingriffe. Jede ID wird in `## Übernahmematrix` genau einmal aufgerufen.

| ID | Anpassung | Betrifft | Warum |
|---|---|---|---|
| B-1 | v1-Intra-Batch-Zeitbasis korrigieren (Grundlage: **A-1**) | `BleProtocolParser` | v1 liefert die vier Samples bursty, nicht im 20-ms-Raster (B-Code-1). |
| B-2 | Notify-Vorlauf ist HyperOS-spezifisch (Grundlage: **A-2**) | `BleSensorProvider`, `MtuNegotiator` | Die Voreinstellung ist eine Hersteller-Erfahrung, keine Protokollregel. |
| B-3 | Batch-Durchsatz 12,5 Hz statt 50 Hz einplanen (Grundlage: **A-3**) | `JitterBuffer`, `SampleRateEstimator` | Die v2-Firmware sendet 4 × 20 ms = 80 ms je Batch. |
| B-4 | Genauigkeit je Übung berichten (Grundlage: **A-4**) | gesamte Abnahme | Rows, Pulldowns, Curls, Presses sind die erwartbar schwachen Fälle. |
| B-5 | Kalibrierung je Bewegungsart (Grundlage: **A-5**) | Kalibrier-Wizard | Fusions Chips tragen eine feste Achse; Flowtimer trainiert frei. |
| B-6 | Kalibrierung je Übung **und** Gerät (Grundlage: **A-6**) | `CalibrationProfile` | Die Rotationsachse ist bewegungsabhängig, nicht geräteunabhängig. |
| B-7 | Binding von Hand statt per DI-Modul | `SwitchingSensorProvider`, `FakeSensorProvider` | Flowtimer hat kein Hilt. |
| B-8 | Typisierter Fehlervertrag statt `AppResult`/`AppError` | `BleErrorMapper`, `SensorErrorReason`, `SensorProvider` | Flowtimer hat keinen `AppResult`-Vertrag. |
| B-9 | Kein Hilt-Modul | `SensorDataModule` | Entfällt vollständig. |
| B-10 | BLE-Berechtigungen und FGS-Typ `connectedDevice` | `AndroidManifest.xml`, `TimerService` | Voraussetzung für Scan und Hintergrundverbindung. |
| B-11 | Room-Tabelle statt DataStore-Blob | `DataStoreCalibrationProfileRepository` | Revisionen, Promotionslogik und Fremdschlüssel brauchen eine Tabelle. |
| B-12 | Übungsschlüssel `Long → String` | `CalibrationProfile`, `CalibrationProfileRepository` | Flowtimer-Übungs-IDs sind UUIDs. |
| B-13 | `OrientationTracker` vorerst deaktiviert | `ExerciseEngineConfig` | Bleibt bis zur Gerätefreigabe aus (B-Code-6). |
| B-14 | Auslöser ist das Telefon, nicht ein Button | `ActiveSetController` | Flowtimers Set-Grenzen kommen vom Ablegen/Aufheben. |
| B-15 | Lernpfad an Profilrevision und Gerät binden | `SetTrace`, `CalibrationRefiner` | Ein gelerntes Profil gilt nur für dasselbe Gerät. |
| B-16 | Health-Felder in Flowtimer-Namen | `SensorHealth`, `BatchDedupTracker` | Durchgängige Benennung in der Ziel-App. |
| B-17 | Gerätetaste an den Flowtimer-Setablauf binden | `DeviceEvent` | Fusion löst „Satz beenden" aus; Flowtimers Satzgrenze kommt vom Telefon. |
| B-18 | Übungsschlüssel `Long → String` in der Kalibrierung | `CalibrationController` | Wie B-12, im Kalibrierpfad. |
| B-19 | Session-Orchestrierung und Aufzeichnung trennen | `TrainViewModel` | Flowtimer hat `SessionController` **und** `SessionRecorder` — Fusion nur ein ViewModel. |
| B-20 | Kein Undo eines geloggten Satzes | `SetLogController`, `TrainViewModel.logSet` | Flowtimer kennt diese Funktion nicht. |
| B-21 | **Fusion-Design für die neuen Zähler-Flächen übernehmen** | `SetEntryHero`, `CalibrationWizardScreen`, `SensorWaveform`, `FlowRepComponents`, `Buttons`, `ProgressRing`, `CountUpText` | Nutzerentscheidung: Das Fusion-Design bleibt maßgeblich. Die Chip-Flächen werden als geschlossene **Design-Insel** in Fusion-Optik realisiert (Poppins, Lime, Border-Karten, 16-dp-Radien, 24-dp-Padding); Flowtimers bestehende Bildschirme behalten das Nothing-Design. Details: `## Fusion-Design in Flowtimer: Übernahme der Oberflächensprache`. |
| B-22 | Herkunfts-Zustandsmaschine portieren | `RepSourceTracker`, `repsSourceOf` | Die Abriss-Regel („nur ein zuvor streamender Chip") bleibt unverändert gültig. |
| B-23 | Fehlertexte in **beiden** Sprachdateien | `SensorErrorText` | `ResourceParityTest` erzwingt die Parität. |
| B-24 | ViewModel- und Ereignis-Konvention anpassen | `CalibrationViewModel`, `TrainErrorEvent` | Flowtimer hat keine Snackbar im Stage-Kontext und kein Hilt. |
| B-25 | Rohdaten-Aufzeichnung nur in Debug-Builds | `ShadowSessionRecorder` | Datenschutzentscheidung (Fusion ADR-0023). |
| B-26 | Kein Zählsignal in der Pausen-Rückmeldung | `RestFeedback` | Das Pausensignal bleibt unverändert; die Rep-Bestätigung nutzt die vorhandene Haptik. |
| B-27 | BLE ist **kein** Rest-Trigger | `RestTrigger` | Unverändert; die Trennung der Steuerungswege. |
| B-28 | Harte Obergrenze für die Rep-Dauer; Hardware-Korpus neu aufbauen | `ExerciseEngineConfig`, Abnahme-Werkzeug | Begrenzt pathologische Reps; der Korpus muss in Flowtimer entstehen (B-Code-3). |

## Übernahmematrix`).
3. **Ehrlichkeit über den Evidenzstand.** Was auf synthetischen Signalen belegt ist, wird als solches gekennzeichnet; was auf echter Hardware unbestätigt ist, wird als offener Nachweis geführt (`## Blocker und offene Nachweise`).
4. **Schutz des Nutzer-Arbeitsstands.** Vorhandene schmutzige UI-Dateien sind Nutzerarbeit und bleiben unverändert. Der Umbau baut auf diesem Stand auf, er überschreibt ihn nicht.

---

## Quellenwurzeln und Evidenzstand

### Quellenwurzeln

<!-- source-ref: FLOWTIMER | settings.gradle.kts | 33-42 | include training-core -->
<!-- source-ref: FUSION | docs/design/2026-08-22-flowtimer-integration-design.md | 16-21 | Kontext beider Repos -->

* **Flowtimer-Wurzel:** `G:\AI Agentur\Flowtimer` — Gradle-Root mit `:app` und dem eingebundenen Kern `:training-core`.
* **Fusion-Wurzel:** `G:\AI Agentur\Fusion` — Gradle-Root mit 29 Modulen; die für diesen Auftrag relevanten sind `:domain:sensor`, `:data:sensor`, `:feature:workout`, `:core:common`, `:core:testing`.

### Ausgangsrevisionen und Arbeitsbaum

| Kennzahl | Wert |
|---|---|
| Flowtimer HEAD | `346b4fad7dc15803b166a089c8c2de0a11656719` |
| Flowtimer nachverfolgter Dateibestand | 1169 Dateien, Prüfsumme `b6a235c919e9545e3680b761c4038b67efac94e4c4d0db5478d32d78177cc118` |
| Flowtimer geänderte Dateien | 30 (davon **24 UI-/Ressourcen-Dateien** der Phase 17 sowie 6 Planungs- und Testdateien: `.planning/STATE.md`, `17-02-SUMMARY.md`, `17-03-SUMMARY.md`, `17-04-SUMMARY.md`, `17-UI-SPEC.md` und `app/src/test/…/ComponentGalleryUiTest.kt`). Der Bestand wurde **während** der Erstellung dieses Dokuments fortgeschrieben (Phase 17 lief parallel weiter); die Zeilenzahlen aller nachfolgend zitierten Flowtimer-Dateien wurden am Ende gegen den aktuellen Stand gegengeprüft und sind unverändert. |
| Fusion HEAD | `cf54db8162d2e92a6482d8c249e8d708dda75377` |
| Fusion unversionierte Dateien | ausschließlich `graphify-llm-*.log` (6 Stück, Werkzeuglogs) |

Der Flowtimer-Arbeitsbaum enthält eine **nicht abgeschlossene Phase-17-Arbeit** (Nothing-Dark-Contract-Umbau). Siehe `## Konflikt mit dem laufenden UI-Arbeitsstand`.

### Evidenzgrade

Jede Aussage in diesem Dokument trägt einen der folgenden Grade:

| Grad | Bedeutung |
|---|---|
| **BELEGT** | Im Quellcode nachgelesen und mit Datei/Linienbereich zitiert. |
| **BELEGT-DOK** | In einem Projekt-Dokument (ADR, Design-Doku, Testplan) nachgelesen und zitiert. |
| **ABGELEITET** | Logische Schlussfolgerung aus belegten Fakten; die Kette ist im Text offengelegt. |
| **VORGESCHLAGEN** | Entwurf dieses Plans; noch nicht implementiert, nicht getestet. |
| **OFFEN** | Erforderlicher Nachweis, der weder im Code noch in den Dokumenten vorliegt. |

### Was der Quellbestand bereits belegt (Kurzform)

* **BELEGT:** Flowtimer besitzt **keinen** BLE-Code. `BLUETOOTH_CONNECT` ist zwar im Manifest deklariert (`app/src/main/AndroidManifest.xml`), wird aber von keiner Codezeile angefordert oder geprüft; `BLUETOOTH_SCAN` fehlt vollständig.
  <!-- source-ref: FLOWTIMER | app/src/main/AndroidManifest.xml | 5-11 | uses-permission -->
* **BELEGT:** Fusions Zählpipeline ist ein reines JVM-Modul ohne Android-Typen (`domain/sensor/build.gradle.kts` deklariert nur `kotlinx.coroutines.core` als Abhängigkeit) und damit ohne Android-Abhängigkeit in Flowtimer portierbar.
* **BELEGT-DOK:** Fusions Zählpipeline zählt bereits live, obwohl die fünf Hardware-Freigabeszenarien (Gate 11b) nie gelaufen sind — formal dokumentiert in ADR-0014.
* **BELEGT-DOK:** Die drei für die Zählrobustheit eingeführten Schwellen (15 % Mindesttiefe, 0,5 × Rep-Dauer, 500 ms Lückeninterpolation) sind **Startwerte aus synthetischen Signalen**, keine Messung an echten Sätzen (ADR-0028).
* **BELEGT-DOK:** Fusions `accelEnabled` und `orientationTrackingEnabled` bleiben bis Gate 11b auf `false`; die Release-Gates (Precision ≥ 98 %, Recall ≥ 97 %) haben ohne echte Traces keine Datengrundlage (`docs/Kritische Befunde.md`).
* **BELEGT-DOK:** Fusions Protokollspezifikation liegt nur noch im Archiv (`docs/archive/flowrep-import/docs/reference/protocol.yaml`); der im Code-Kommentar genannte aktive Pfad `docs/reference/protocol.yaml` existiert im Fusion-Repository **nicht**.

### Verifikation dieses Dokuments

Siehe `## Dokumentationsvalidierung`.

---

## Quellen- und Funktionsinventar

Dieses Inventar ist die vollständige Aufnahme aller Dateien und Funktionen, die für die Übernahme der BLE-/IMU-Wiederholungszählung aus Fusion in Flowtimer **erforderlich** sind. Jede Zeile nennt Quelle, Verantwortung, Ein-/Ausgaben, Seiteneffekte, vorhandene Tests und die Übernahmeentscheidung.

Die Kennungen `F-…` (Fusion) und `T-…` (Flowtimer-Ziel) sind stabil und werden in `## Übernahmematrix`, `## Dateiänderungsmatrix und Implementierungswellen` und `## Testplan und Zuverlässigkeitsmessung` weiterverwendet.

### F-1 · BLE-Transport und Protokoll (Fusion `data:sensor`)

<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 20-131 | BleProtocolParser -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Seiteneffekte | Tests | Übernahme |
|---|---|---|---|---|---|---|
| F-1.1 | `data/sensor/.../BleProtocolParser.kt` · `BleProtocolParser` | Zerlegt BLE-Nutzdaten in `SensorSample`-Liste. v1 = 52 Byte (Gyro-Skala 0,01), v2 = 53 Byte (Versionsbyte 2, Gyro-Skala 0,02); 4 Samples je Batch, 12 Byte je Sample, Accel-Skala 0,001 g. | `parseBatch(ByteArray): List<SensorSample>`, `timestampOf(ByteArray): Int`, `encodeBatch(...)` | wirft `BleProtocolException` bei unbekannter Version/Größe | `BleProtocolParserTest` (96 Z.) | **anpassen** — s. B-1 (v1-Intra-Batch-Zeitbasis) |
| F-1.2 | `data/sensor/.../BleSensorProvider.kt` · `BleSensorProvider` | Vollständige BLE-Anbindung: Scan nach Advertise-Name, MTU-Verhandlung, Service-Discovery, Characteristic-Bindung, Notify-Transport mit Poll-Fallback, Batch-Verarbeitung, Device-Events, zentrales Cleanup, Health-Aktualisierung. | `SensorProvider`-Interface | GATT-Objekt, Coroutine-Scopes, JitterBuffer, Dedup-Tracker, Fan-out | `BleGattClientTest` (471 Z.) | **anpassen** — s. B-2, B-3 |
| F-1.3 | `data/sensor/.../GattTransport.kt` · `GattTransport`, `AndroidGattTransport`, `GattTransportListener` | Kapselt alle Android-BLE-Aufrufe hinter einem schmalen Port; SDK-Verzweigung (Tiramisu vs. Legacy) bleibt im Android-Teil. | `connect/close/getService/requestMtu/discoverServices/setCharacteristicNotification/writeDescriptor/readCharacteristic/writeCharacteristic` | hält das einzige `BluetoothGatt` | — | **anpassen** — s. B-4 |
| F-1.4 | `data/sensor/.../GattOperationQueue.kt` · `GattOperationQueue` | Serialisiert GATT-Operationen (Android erlaubt nur eine ausstehende Operation); Timeout je Operation, Typ-/ID-Guard gegen späte Callbacks. | `enqueue(type) { … }`, `opDone(type)`, `clear()` | Timer-Jobs, Zustand `opInFlight` | `BleGattClientTest` | **anpassen** — Logik identisch, Dispatcher-Wahl an Flowtimer |
| F-1.5 | `data/sensor/.../MtuNegotiator.kt` · `MtuNegotiator`, `MtuNegotiationSession` | Reiner Entscheidungskern der MTU-Verhandlung: Ziel-MTU 185 (HyperOS-517-Grenzfehler), Fallback 23, max. 2 Retries, Status 133 = Retry-Trigger. | `onMtuChanged(mtu, status, retriesUsed): Decision`, `onTimeout(retriesUsed): Decision` | keine | `MtuNegotiatorTest` | **anpassen** — s. B-5 (GATT-Status-Konstante) |
| F-1.6 | `data/sensor/.../BatchDedupTracker.kt` · `BatchDedupTracker` | Erkennt doppelt gelesene Batches (Byte-Identität über Wire-Timestamp), schätzt verlorene Batches aus Timestamp-Lücken, führt ein Gleitfenster für Paketverlustrate und größten Gap. | `shouldSkip(timestampMs): Boolean` | Zähler `duplicateSkips`, `estimatedMissedBatches`, `largestGapMs`, `recentPacketLossRate` | `BatchDedupTrackerTest` | **anpassen** — Kernlogik identisch |
| F-1.7 | `data/sensor/.../JitterBuffer.kt` · `JitterBuffer<T>` | Wandelt stoßweise BLE-Batches in einen ebenen 50-Hz-Strom (Tick alle 20 ms, Puffer 12 = 2 Batches + Reserve, Drop-oldest). | `add/addBatch`, `start/stop`, `dropRate`, `underrunRate` | Timer-Job, Ringpuffer | `JitterBufferTest` | **anpassen** — s. B-6 (Ablauf-Bereich) |
| F-1.8 | `data/sensor/.../SensorSampleFanout.kt` · `SensorSampleFanout` | Einziger Verteilpunkt für rohe Samples an alle Verbraucher (Zählpipeline, Wellenform, Kalibrierung); Backpressure `DROP_OLDEST` mit Zähler. | `samples: SharedFlow<SensorSample>`, `emit(sample)`, `droppedSamples` | eigener Ringpuffer + Drain-Coroutine | `SensorSampleFanoutTest` | **anpassen** — Kernlogik identisch |
| F-1.9 | `data/sensor/.../SwitchingSensorProvider.kt` · `SwitchingSensorProvider` | Schaltet zur Laufzeit zwischen echtem BLE-Provider und Fake um; `distinctUntilChanged()` verhindert, dass die Umschaltlücke Samples verliert. | `SensorProvider`-Implementierung | `flatMapLatest` über alle Flows | `SwitchingSensorProviderTest` | **anpassen** — s. B-7 (kein Hilt in Flowtimer) |
| F-1.10 | `data/sensor/.../FakeSensorProvider.kt` · `FakeSensorProvider` | Provider ohne Chip; liefert keine Samples, `SensorTransport.FAKE`. | `SensorProvider`-Implementierung | keine | — | **anpassen** — s. B-7 |
| F-1.11 | `data/sensor/.../BleErrorMapper.kt` · `BleErrorMapper` | Bildet BLE-Fehlerausnahmen auf typisierte `SensorErrorReason`-Werte ab; Textwahl erst in der UI-Schicht. | `classify(Throwable): SensorErrorReason`, `map/error(...)` | keine | `BleErrorMapperTest` | **anpassen** — `AppError` existiert in Flowtimer nicht, s. B-8 |
| F-1.12 | `data/sensor/.../InMemorySetDiagnosticsLog.kt` · `InMemorySetDiagnosticsLog` | Hält nur den **letzten** Diagnose-Snapshot im Speicher (kein Persistieren). | `record(diagnostics)`, `last: StateFlow<SetDiagnostics?>` | Speicher | — | **anpassen** |
| F-1.13 | `data/sensor/.../di/SensorDataModule.kt` · `SensorDataModule` | Hilt-Verdrahtung der Sensor-Schicht. | `@Provides` für `SensorProvider`, `CalibrationProfileRepository`, `SetDiagnosticsLog` | keine | — | **ersetzen** — Flowtimer hat kein Hilt, s. B-9 |
| F-1.14 | `data/sensor/src/main/AndroidManifest.xml` | BLE-Berechtigungen des Fusion-Moduls: `BLUETOOTH_SCAN` mit `neverForLocation`, `BLUETOOTH_CONNECT`, Legacy-`BLUETOOTH`/`BLUETOOTH_ADMIN` mit `maxSdkVersion=30`. | — | Manifest-Merge | — | **übernehmen** (Muster), s. B-10 |
| F-1.15 | `data/sensor/.../DataStoreCalibrationProfileRepository.kt` · `DataStoreCalibrationProfileRepository` | Persistiert Kalibrierprofile pro Übung+Gerät mit Revisionen, Schema-Versionierung (v4/v5/v6 lesbar), Kandidat/Promotion/Rollback. | `load/loadHistory/save/noteValidatedSet/rollback/delete` | DataStore `sensor_calibration` | `DataStoreCalibrationProfileRepositoryTest` (375 Z.) | **ersetzen** — s. B-11 (Room statt DataStore) |

### F-2 · Zählpipeline (Fusion `domain:sensor`)

<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 52-432 | RepCounter -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 158-674 | ExerciseEnginePipeline -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Seiteneffekte | Tests | Übernahme |
|---|---|---|---|---|---|---|
| F-2.1 | `domain/sensor/.../SensorModels.kt` · `SensorSample`, `ProcessedFrame`, `CalibrationProfile`, `RepEngineVersion`, `RepSignalKind`, `ProfileStatus` | Datenmodell des ganzen Stacks. `CalibrationProfile` trägt Rotationsachse, Gyro-Bias, Rep-Template, erwartete Prominenz, kalibrierte Schwelle, Rauschboden, erwartete Dauer, Revision/Kette/Status, Accel-Schwelle und drei B3-Schwellen. | — | — | indirekt über Pipeline-Tests | **anpassen** — s. B-12 (`exerciseId: Long → String`) |
| F-2.2 | `domain/sensor/.../SignalChain.kt` · `SignalChain`, `OneEuroFilter`, `EnvelopeDetector` | Rohgyro → Bias-Abzug → Projektion auf kalibrierte Achse → One-Euro → Hüllkurve; zweiter Zweig für Accel (Magnitudenabweichung von 1 g); `isSettled`-Freigabesperre; `updateCalibration` setzt Filter bei Achsenwechsel zurück. | `process(...) → ProcessedFrame` | Filterzustand | `SignalChainAccelTest`, `SignalChainOrientationTest` | **übernehmen** |
| F-2.3 | `domain/sensor/.../PeakDetector.kt` · `PeakDetector` | Adaptiver Peak-Detektor (Pan-Tompkins-Variante): Zustandsautomat IDLE→RISING→FALLING, kalibrierte Schwelle direkt, Refraktärzeit adaptiv (30 % der erwarteten Rep-Dauer, 100–2000 ms), Prominenz-Gate gegen das Profil-Peak-Level, Zeitmessung über Zeitstempel. | `process(frame) → PeakEvent?` | SPK/NPK-EMA | `PeakDetectorTest` | **übernehmen** |
| F-2.4 | `domain/sensor/.../TemplateMatcher.kt` · `TemplateMatcher` | Formvergleich des Rep-Fensters gegen einen Pool bestätigter Templates (DTW mit Sakoe-Chiba-Band 8 als Default, NCC verfügbar), Admission-Schwelle für neue Pool-Einträge. | `match(window) → MatchResult`, `setTemplate`, `addToPool` | Template-Pool | `TemplateMatcherTest` | **übernehmen** |
| F-2.5 | `domain/sensor/.../PhaseValidator.kt` · `PhaseValidator` | Verlangt auf dem signierten GP-Signal **beide** Halbwellen (konzentrisch + exzentrisch), Mindestphasenlänge und plausibles Verhältnis (0,15–0,85). | `validate(window) → PhaseResult` | keine | `PhaseValidatorTest` | **übernehmen** |
| F-2.6 | `domain/sensor/.../QualityScorer.kt` · `QualityScorer` | Gewichteter Qualitätsscore: Korrelation 40 %, ROM/Prominenz 25 %, Tempo 20 %, Symmetrie 15 %; einseitige Toleranzen (Ermüdung 1,45 / verdächtig 0,80). | `score(...) → QualityResult`, `updateExpectations(...)` | Erwartungswerte | `QualityScorerAsymmetryTest`, `QualityDurationSeedTest` | **übernehmen** |
| F-2.7 | `domain/sensor/.../RepCounter.kt` · `RepCounter` | Orchestriert `PeakDetector → TemplateMatcher → PhaseValidator → QualityScorer`; Pending-Fenster wird erst nach **vollständigem Zyklus** geschlossen (min. 15 % negative Tiefe, Rückkehr zum Ausgangsniveau), Dauer aus Zeitstempeln, Accel-Voting, adaptive Erwartungswerte (Median, Ausreißerfilter 2,0). | `process(frame) → RepResult` | Zählerstand, `recentDurationsMs` | `RepPipelineTest`, `RepCounterFatigueDriftTest`, `CountingRobustnessTest` | **übernehmen** |
| F-2.8 | `domain/sensor/.../ExerciseEnginePipeline.kt` · `ExerciseEnginePipeline`, `ExerciseEngineConfig`, `RepEvent` | Vollständige Pipeline inkl. ZUPT-Bias-Nachführung, Lückeninterpolation bis 500 ms, Abtastraten-Schätzung und -Durchreichung, Signal-Ringpuffer, Klassifizierung der Ablehnungsgründe, `checkPlausibility()`. | `processSample(...)`, `repCount: StateFlow<Int>`, `repEvents: SharedFlow<RepEvent>` | diverse Zähler | `ExerciseEnginePipelineIsolationTest`, `CountingRobustnessTest` | **übernehmen** |
| F-2.9 | `domain/sensor/.../ZuptDetector.kt` · `ZuptDetector` | Erkennt Ruhefenster (Gyro < 8 °/s, Accel-Abweichung < 0,06 g, ≥ 400 ms), misst therein den Gyro-Bias nach; verwirft einen offenen Pending-Rep erst nach `max(400 ms, 0,5 × erwartete Rep-Dauer)`. | `onSample(...) → Result` | Segmentzustand | `ZuptDetectorTest` | **übernehmen** |
| F-2.10 | `domain/sensor/.../OrientationTracker.kt` · `OrientationTracker` | Madgwick-IMU-Filter (6 DOF, kein Magnetometer) zur Online-Nachführung der kalibrierten Rotationsachse. | `update(ax,ay,az,gx,gy,gz)`, `rotateVector(...)` | Quaternion | `OrientationTrackerTest` | **übernehmen, aber vorerst deaktiviert** — s. B-13 |
| F-2.11 | `domain/sensor/.../SampleRateEstimator.kt` · `SampleRateEstimator` | Median-basierte Schätzung der tatsächlichen Abtastrate aus Timestamps; Lücken > 150 ms fließen nicht ein. | `onSample(timestampMs)`, `estimatedRateHz`, `isConfident` | Ringpuffer | `SampleRateEstimatorTest` | **übernehmen** |
| F-2.12 | `domain/sensor/.../RepCountPlausibility.kt` · `RepCountPlausibility` | Autokorrelations-Prüfung als **unabhängige** Zweitmeinung; Urteile `CONSISTENT/BORDERLINE/SUSPICIOUS/INCONCLUSIVE`. | `check(signal, sampleRateHz, countedReps, hasLargeGap) → Result` | keine | `RepCountPlausibilityTest` | **übernehmen** |
| F-2.13 | `domain/sensor/.../SetRecount.kt` · `SetRecount` | Nachzählung eines abgeschlossenen Satzes aus den Rohsamples (Nullphasen-Tiefpass, satzrelative Peak-Höhe, Autokorrelations-Periode); Ergebnis ist **Vorschlag**, nie stille Überschreibung. | `count(samples, axis, bias, liveCount, sampleRateHz) → Result?` | keine | `SetRecountTest` | **übernehmen** |
| F-2.14 | `domain/sensor/.../RecountSignal.kt` · `RecountSignal` | Signalaufbereitung der Nachzählung: Rasterung, Nullphasen-Tiefpass, Periodenschätzung, Peak-Auswahl, Kettenbildung. | diverse `internal` Funktionen | keine | — | **übernehmen** |
| F-2.15 | `domain/sensor/.../ActiveSetController.kt` · `ActiveSetController` | Lebenszyklus eines **live gezählten** Satzes: Countdown → Engine → Sample-Puffer → Rep-Events; `start/stop/abort/finishAndTakeTrace/close`; Puffer-Sperre gegen späte Collector; Plausibilität und Nachzählung beim Stopp. | `phase`, `countedReps`, `currentSignalQuality`, `lastPlausibility`, `lastRecount`, `lastDiagnostics`, `repEvents` | Jobs, Puffer | `ActiveSetControllerTest` (694 Z.), `ActiveSetControllerStopTest` | **anpassen** — s. B-14 (Auslöser: Telefon statt Button) |
| F-2.16 | `domain/sensor/.../ActiveSetPhase.kt` · `ActiveSetPhase`, `SetAbortReason` | Zustands- und Abbruchgründe des gezählten Satzes. | Enum-Werte | — | — | **anpassen** — s. B-14 |
| F-2.17 | `domain/sensor/.../SetDiagnostics.kt` · `SetDiagnostics` | Unveränderlicher Diagnose-Snapshot eines Satzes (Zähler, Gaps, ZUPT, gemessene Rate, Ablehnungsgründe, Plausibilität, Nachzählung). | Datenklasse | — | — | **übernehmen** |
| F-2.18 | `domain/sensor/.../SetTrace.kt` · `SetTrace` | Unveränderlicher Mitschnitt eines Satzes (Samples, Rep-Events, Profilrevision, Diagnose) — einzige Eingabe des Lernpfads. | Datenklasse | — | — | **anpassen** — s. B-15 (Profil pro Gerät) |
| F-2.19 | `domain/sensor/.../RepRejectionReason.kt` · `RepRejectionReason` | Klassifizierte Ablehnungsgründe: `ACCEL_VOTING`, `TEMPLATE_MATCH`, `PHASE_VALIDATION`, `QUALITY`. | Enum | — | — | **übernehmen** |
| F-2.20 | `domain/sensor/.../SensorHealth.kt` · `SensorHealth`, `SignalQuality`, `SensorTransport` | Transport-Gesundheit: empfangene/duplizierte/verlorene Batches, Parse-Fehler, Jitter-Verluste, größter Gap, Paketverlustrate, Transportweg, MTU; daraus `quality` (GOOD/DEGRADED/UNRELIABLE). | Datenklasse | — | `SensorHealthTest` | **anpassen** — s. B-16 (Fusion-Health-Felder umbenennen) |
| F-2.21 | `domain/sensor/.../SensorErrorReason.kt` · `SensorErrorReason` | Typisierte Fehlergründe: `PERMISSION_DENIED`, `BLUETOOTH_OFF`, `ADAPTER_UNAVAILABLE`, `NOT_FOUND`, `SERVICE_MISSING`, `TIMEOUT`, `PROTOCOL`, `DISCONNECTED`, `UNKNOWN`. | Enum + Token-Präfix | — | — | **anpassen** — s. B-8 |
| F-2.22 | `domain/sensor/.../SensorProvider.kt` · `SensorProvider`, `ExerciseEngine` | Vertrag zwischen Datenschicht und Verbrauchern. | `connectionState`, `samples`, `deviceEvents`, `connectedDeviceId`, `health`, `connect/disconnect/startStreaming/stopStreaming` | — | — | **anpassen** — s. B-7 |
| F-2.23 | `domain/sensor/.../DeviceEvent.kt` · `DeviceEventId`, `DeviceEvent` | Gerätetasten-Ereignisse (M5 BtnA → `COUNT_PRIMARY`). | `seq`, `id` | — | — | **anpassen** — s. B-17 (Zuordnung zum Flowtimer-Setablauf) |
| F-2.24 | `domain/sensor/.../SensorSampleMagnitudes.kt` | Erweiterungen `accelMagnitude`, `gyroMagnitude`. | — | — | — | **übernehmen** |
| F-2.25 | `domain/sensor/.../CalibrationProfileRepository.kt` · `CalibrationProfileRepository`, `PromotionResult` | Vertrag der Profilpersistenz (load/loadHistory/save/noteValidatedSet/rollback/delete). | — | — | — | **ersetzen** — s. B-11 |
| F-2.26 | `domain/sensor/.../SetDiagnosticsLog.kt` · `SetDiagnosticsLog` | Zugriff auf den letzten Diagnose-Snapshot über ViewModel-Grenzen. | `last`, `record(...)` | — | — | **übernehmen** |
| F-2.27 | `core/common/.../Clock.kt`, `DispatcherProvider.kt`, `AppError.kt`, `AppResult.kt` | Zeitquelle, Dispatcher-Vertrag, geschlossener Fehlervertrag. | — | — | `AppResultTest` | **anpassen** — Flowtimer hat keinen `AppResult`/`AppError`-Vertrag, s. B-8 |

### F-2b · Test- und Werkzeugbauenden der Zähldomäne (Fusion `domain/sensor/src/test`)

Diese Dateien sind **kein** Test der Zählung, sondern die **Werkzeuge**, mit denen die Zählung ohne Gerät geprüft und verbessert wird. Sie gehören deshalb zum Umfang: ohne sie gibt es kein Regressions-Gate und keine Parameter-Suche.

<!-- source-ref: FUSION | domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/SyntheticTrace.kt | 14-21 | SyntheticTrace -->

| ID | Datei / Symbol | Verantwortung | Übernahme |
|---|---|---|---|
| F-2b.1 | `SyntheticTrace.kt` · `SyntheticTrace`, `trace(seed, …)` | Deterministische synthetische Sätze (Sinus-Lappen, Rauschen, Tempo- und Amplitudenjitter, Ermüdung) mit eingebetteter Wahrheit. Ersetzt **keine** echten Aufnahmen. | **übernehmen** — Grundlage der Robustheitstests (TP-2.4). |
| F-2b.2 | `sweep/CorpusFiles.kt` · `CorpusSample`, `CorpusLiveRecord`, `CorpusWindow` | Lese-Schicht des JSONL-Korpusformats (das der `JsonlShadowSessionRecorder` schreibt): Sample-Zeilen, Satzfenster mit Profilfeldern, Live-Seite des Satzes. | **übernehmen** — gemeinsame Formatbasis für Recorder und Sweep. |
| F-2b.3 | `sweep/CorpusSweepHarness.kt` · `CorpusSweepHarness`, `ParameterSet`, `SweepRow` | Offline-Replay des Korpus gegen variierte Pipeline-Parameter; erzeugt eine Mess-CSV (Parametersatz, Szenario, Satz, erwartet, gezählt, Delta, Abstandsmetriken). Re-deridiert die Accel-Schwelle in zwei Stufen, weil der Korpus nur deren Ergebnis trägt. | **übernehmen** — das Werkzeug, mit dem die Schwellen aus B-Code-7 nachgeführt werden. |
| F-2b.4 | `sweep/SyntheticCorpus.kt` | Erzeugt den synthetischen Goldkorpus (JSONL) für das CI-Gate. | **übernehmen** — liefert das Regressions-Gate ohne Gerät. |
| F-2b.5 | `sweep/CorpusRegressionGateTest.kt` | CI-Gate: fixiert Replay-Count, Live-gegen-Replay-Delta und die Ablehnungs-/ZUPT-Diagnose je Satz. | **übernehmen** — das verbindliche Gate für jede Pipeline-Änderung. |
| F-2b.6 | `sweep/CorpusLiveComparisonTest.kt` | Stellt Live- gegen Replay-Diagnose gegenüber (Rate, Gaps, ZUPT, Filterframes, Ablehnungen). | **übernehmen** |
| F-2b.7 | `sweep/CorpusReplayDeterminismTest.kt` | Beweist, dass das Replay deterministisch ist (gleiches Ergebnis bei wiederholtem Lauf). | **übernehmen** — Voraussetzung für ein belastbares Gate. |
| F-2b.8 | `sweep/CorpusSweepHarnessTest.kt` | Prüft die Sweep-Mechanik selbst (ohne echten Korpus). | **übernehmen** |

### F-3 · Kalibrierung (Fusion `domain:sensor/calibration`)

<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 120-746 | CalibrationController -->

| ID | Datei / Symbol | Verantwortung | Ein-/Ausgabe | Tests | Übernahme |
|---|---|---|---|---|---|
| F-3.1 | `calibration/CalibrationController.kt` · `CalibrationController`, `Stage`, `CalibrationThresholds` | Geführte Kalibrierung 2.0: Stufen REST → SINGLE_REP → KNOWN_SET → SLOW_SET → REVIEW; Ruhe-Gate (≥ 2 s, Gyro-Mittel < 15 °/s, Accel-σ < 0,05 g); Achsen-PCA; Kandidatensignale; bekannte-Zahl-Sweep; robuste Schwelle (Median − k·MAD); Extraktion des Median-Templates; **gemessene** Accel-Schwelle; Review-Fakten. | `start/onSample/finishStage/finalize/repeatStage/redoFrom` | `CalibrationControllerWizardTest` | **anpassen** — s. B-18 (Übungsschlüssel `String`) |
| F-3.2 | `calibration/CalibrationSweep.kt` · `restStats`, `axisAnalysis`, `candidateSignals`, `signalMeta`, `knownCountSweep`, `medianMinusKMad`, `stufeC` | Reine Signalanalyse der Kalibrierung; Kandidatensignale werden mit **denselben** Filtern wie die Live-Kette gefiltert (sonst beschreibt die Schwelle ein Signal, das live nicht auftritt). | diverse `internal fun` | — | **übernehmen** |
| F-3.3 | `calibration/CalibrationCounting.kt` · `zaehleEdge` | Kantenzähler der Kalibrierung; bewusst getrennt von der Live-Zählung. | `zaehleEdge(signal, hz, theta, refractoryS, baseline, ...) → List<RepMark>` | — | **übernehmen** |
| F-3.4 | `calibration/CalibrationLiveEstimator.kt` · `CalibrationLiveEstimator` | Live-Schätzung „Reps erkannt: n" für die Wizard-Anzeige; führt denselben Zähler auf denselben Puffern aus. | `activityBursts`, `provisionalRepCount`, `gyroProjection` | — | **übernehmen** |
| F-3.5 | `calibration/CalibrationRefiner.kt` · `CalibrationRefiner` | Lernpfad: analysiert den gepufferten Satz gegen die bestätigte Rep-Zahl, erzeugt einen Kandidaten und **revidiert ihn durch die echte Live-Pipeline**; nur bei Reproduktion wird er gespeichert. | `refine(samples, correctedReps, profile) → CalibrationProfile?` | `CalibrationRefinerTest` | **anpassen** — s. B-15 |
| F-3.6 | `calibration/ProfileLearningPolicy.kt` · `ProfileLearningPolicy` | Promotionsregel (3 validierte Sätze) und Rollback-Regel (2 Sätze in Folge ≥ 3 Abweichung). | `shouldRollback(recentDiffs)`, `PROMOTION_SETS` | `ProfileLearningPolicyTest` | **übernehmen** |
| F-3.7 | `calibration/ProfileLearningEvent.kt` · `ProfileLearningEvent` | Ergebnis-Ereignisse des Lernpfads (`Refined`, `RolledBack`, `Skipped*`). |密封 Typ | — | **übernehmen** |
| F-3.8 | `calibration/CalibrationFailure.kt` · `CalibrationFailure` | Typisierte Kalibrierfehler mit Messwerten (kein Text in der Domäne). |密封 Typ | — | **übernehmen** |
| F-3.9 | `calibration/Pca.kt` · `principalAxis`, `jacobiEigen3` | Hauptrotationsachse per 3×3-PCA über das Kovarianzfenster; Jacobi-Eigenzerlegung. | `internal fun` | — | **übernehmen** |
| F-3.10 | `calibration/JacobiResult.kt` · `JacobiResult` | Ergebnis der Eigenzerlegung. | Datenklasse | — | **übernehmen** |

### F-4 · Feature-Integration (Fusion `feature:workout`)

<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 113-1554 | TrainViewModel -->

| ID | Datei / Symbol | Verantwortung | Übernahme |
|---|---|---|---|
| F-4.1 | `TrainViewModel.kt` · `TrainViewModel` | Bindeglied: hält `ActiveSetController`, lädt das Profil je Übung+Gerät (Kombination der Flows), startet/stoppt den Zählsatz, übernimmt die Nachzählung, fährt den Lernpfad, liefert Plausibilitäts-/Nachzählhinweise, Fehlerereignisse und Satz-Report. | **anpassen** — s. B-19 (Flowtimer trennt Session-Orchestrierung und Aufzeichnung) |
| F-4.2 | `TrainViewModel.kt` · `startCountedSet()` / `stopCountedSet()` | Startet bzw. stoppt den Zählsatz; die drei stillen `return`s wurden in Fusion bereits als getrennte Fehlerereignisse behoben. | **anpassen** — s. B-14 |
| F-4.3 | `TrainViewModel.kt` · `logSet()` / `undoLastSet()` | Satzloggen inklusive Lernpfad und Nachzählungs-Übernahme. | **anpassen** — Flowtimer hat keine Undo-Funktion (s. B-20) |
| F-4.4 | `TrainViewModel.kt` · `learnFromTrace(...)` | Lernpfad: Kandidat erzeugen, speichern, validiertes Set zählen, Rollback bei zwei schlechten Sätzen. | **anpassen** — s. B-15 |
| F-4.5 | `SetEntryHero.kt` · `SetEntryHero`, `RepHeroSection`, `LiveCountHero`, `LiveCountStartRow`, `RepSourceLine` | UI des Rep-Heros: große Zahl, Quellenzeile (`AUTO` / `MANUELL KORRIGIERT` / `MANUELL` / `SENSOR GETRENNT`), Start-/Stopp-Aktion, Begründungstexte, wenn keine Kalibrierung oder kein Chip vorhanden ist. | **anpassen** — s. B-21 (Struktur und Optik werden in Fusion-Design übernommen, s. FD-4.1) |
| F-4.6 | `SetEntryHero.kt` · `SensorHeaderRow` | Sensor-Kopfzeile: Verbindungszustand, Signalqualität, Fehlertext, Connect/Disconnect. | **anpassen** — s. B-21 |
| F-4.7 | `SetEntryHero.kt` · `RecountSuggestionRow`, `PlausibilityHintRow`, `CountedZeroHint` | Hinweise zu Nachzählvorschlag, Plausibilität und Null-Reps-Fall. | **anpassen** — s. B-21 |
| F-4.8 | `RepSourceTracker.kt` · `RepSourceTracker` | Zustandsmaschine der Rep-Quelle (gezählt / korrigiert / manuell / Sensor getrennt) inklusive der Regel, dass nur ein **zuvor wirklich streamender** Chip einen Abriss zählt. | **anpassen** — s. B-22 |
| F-4.9 | `WorkoutConsoleState.kt` · `RepsSource`, `repsSourceOf` | Ableitung der Rep-Quelle als reine Funktion (testbar). | **anpassen** — s. B-22 |
| F-4.10 | `PlausibilityHint.kt` · `PlausibilityHint`, `toHintOrNull` | Anzeigeform der Autokorrelations-Zweitmeinung; nur `SUSPICIOUS` wird gezeigt, `null` bedeutet „keine Aussage". | **anpassen** — s. B-21 |
| F-4.11 | `RecountSuggestion.kt` · `RecountSuggestion`, `toSuggestionOrNull` | Nachzählvorschlag mit konkreter Zahl; nur bei `Confidence.HIGH` **und** Abweichung. | **anpassen** — s. B-21 |
| F-4.12 | `SetReportText.kt` · `SetReportText` | Satz-Report-Text (voll fürs Diagnose-Panel, knapp für die Snackbar). | **anpassen** — s. B-21 |
| F-4.13 | `SensorErrorText.kt` · `SensorErrorReason.messageRes()` | Einzige Stelle, an der ein Sensorfehler zu Text wird. | **anpassen** — s. B-23 (deutsche `values-de/`-Texte) |
| F-4.14 | `SensorWaveform.kt` · `SensorWaveform` | Rollierende Wellenform der Beschleunigungsmagnitude mit Peak-Blitz, feste Skala (Ruhe sieht nicht aus wie Bewegung). | **anpassen** — s. B-21 |
| F-4.15 | `CalibrationViewModel.kt` · `CalibrationViewModel` | Wizard-Zustand: Stufe, Ruhe-Gate, gepufferte Samples, Live-Rep-Schätzung, Review-Fakten, Fehler, Speichern. | **anpassen** — s. B-24 (Flowtimer-ViewModel-Konvention) |
| F-4.16 | `CalibrationWizardScreen.kt` · `CalibrationWizardScreen` | Wizard-UI mit Stepper, Live-Signal, Review-Fakten, Stufenwiederholung und Rücksprung. | **anpassen** — s. B-21 |
| F-4.17 | `CalibrationUiError.kt` · `CalibrationUiError` | Typisierte UI-Fehler des Wizards. | **übernehmen** |
| F-4.18 | `TrainErrorEvent.kt` · `TrainErrorEvent` | Einmal-Ereignisse sichtbarer Fehler (u. a. „kein Profil / nicht streamend / kein Chip"). | **anpassen** — s. B-24 |
| F-4.19 | `SetLogController.kt` · `SetLogController` | Erfolgsweg des Satzloggings inkl. Haptik und Undo. | **anpassen** — s. B-20 (kein Undo in Flowtimer) |
| F-4.20 | `TrainScreen.kt` · `TrainScreen` | Bildschirm, der die Konsole rendert. | **nicht übernehmen** — Flowtimer hat eigene Bühne, s. B-21 |
| F-4.21 | `shadow/ShadowSessionRecorder.kt`, `shadow/JsonlShadowSessionRecorder.kt`, `shadow/di/ShadowRecorderModule.kt` | JSONL-Aufzeichnung von Sätzen, Rohsamples und Diagnose zum Zweck des Live-gegen-Replay-Vergleichs; Rohdaten **nur in debugbaren Builds** (ADR-0023). | **anpassen** — s. B-25 (Werkzeug für die Abnahme) |

### F-5 · Belege, Grenzen und Testprotokoll (Fusion-Dokumentation)

<!-- source-ref: FUSION | docs/HARDWARE_TESTPLAN.md | 46-89 | Teil A Gate 11b -->
<!-- source-ref: FUSION | docs/adr/0014-neue-pipeline-zaehlt-live-ohne-11b-hardwarefreigabe.md | 1-73 | ADR-0014 -->

| ID | Datei | Bedeutung für Flowtimer |
|---|---|---|
| F-5.1 | `docs/HARDWARE_TESTPLAN.md` | Vollständiger Geräte-Testplan (Teil A Rep-Zählung, Teil C Timer/Recovery, Teil D UI/Barrierefreiheit, Teil E Berechtigungen, Teil F instrumentierte Tests, Teil H nur am Gerät prüfbare Szenarien). Das Geräteabnahme-Protokoll ist **leer**. |
| F-5.2 | `docs/adr/0014-…md` | Live-Zählung ohne Gate-11b-Freigabe; `confirmedRepsEdited` als Sicherheitsnetz gegen stille Selbstbestätigung. |
| F-5.3 | `docs/adr/0016-…md` | Geltungsordnung: Flowtimer-Integration hebt vier Punkte des Fusionsdesigns auf; alles andere des Fusionsdesigns bleibt bindend. |
| F-5.4 | `docs/adr/0017-…md` | Accel-Voting aktiviert sich **per kalibrierter Schwelle**, nicht per Feature-Flag; `accelEnabled` ohne `accelThreshold > 0` ist ein Programmierfehler. |
| F-5.5 | `docs/adr/0023-…md` | Sensordaten-Aufzeichnung nur in debugbaren Builds (Datenschutz). |
| F-5.6 | `docs/adr/0028-…md` | Zählrobustheit und Nachzählung; die drei Schwellen sind synthetisch abgeleitete Startwerte; Sequenznummern im BLE-Protokoll bräuchten eine Firmware-Änderung, die **nicht in diesem Repository liegt**. |
| F-5.7 | `docs/archive/flowrep-import/docs/reference/protocol.yaml` | Kanonische Byte-Spezifikation des BLE-Protokolls (v1/v2, UUIDs, Zeitbasis, MTU-Bindung, Steuerbefehle, Geräteereignisse). |
| F-5.8 | `docs/research/2026-09-19-rep-counting-per-uebung.md` | Per-Übung-Parameter und -Güten aus der Literatur; Beleg, dass Rows, Pulldowns, Curls und Presses die **schwierigen** Fälle sind (Precision dort 0,40–0,59, also „zu viele Reps"). |
| F-5.9 | `docs/Kritische Befunde.md` | Historisches Review-Protokoll mit Korrekturtabelle; listet die weiterhin offenen Punkte (Ground-Truth-Traces, Gate 11b, Release-Gates). |
| F-5.10 | `docs/design/2026-08-22-flowtimer-integration-design.md` + `-CONTEXT.md` | Bestehende Flowtimer-Integrationsentscheidungen (gemeinsamer Kern, kein Datenimport, MotionDetector bleibt Flowtimer-exklusiv). **Für diesen Plan nur randständig relevant** — der Kern `training-core` bleibt unberührt. |
| F-5.11 | `docs/design/REP_ZAEHLUNG_UMBAUPLAN_2026-08-12.md` | Vollständiger Umbauplan der Zählpipeline (Punkte 1–9) mit Aufwands- und Risikoeinschätzung. |
| F-5.12 | `tools/golden_shadow_corpus/README.md` | Aufnahme- und Auswertungsprotokoll für die Hardware-Kampagne (Manifest-Schema, Szenarien, Abnahmekriterien). |

### T-1 · Flowtimer-Zielbestand (Ist)

<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 34-744 | TimerEngine -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 33-471 | MotionDetector -->

| ID | Datei / Symbol | Verantwortung | Bezug zur Zählung |
|---|---|---|---|
| T-1.1 | `service/MotionDetector.kt` · `MotionDetector` | Erkennt Ablegen/Aufheben des Handys (Trigger-Sensoren `TYPE_STATIONARY_DETECT` / `PICK_UP_GESTURE` (Typ 25), Accelerometer-Fallback, Gyro-Assist). `DetectionStats`, `SensorPipeline`. | **bleibt unverändert**; liefert weiterhin die Set-/Rest-Grenzen. |
| T-1.2 | `service/TimerEngine.kt` · `TimerEngine` | App-weite Engine: Countdown, `TimerState`, Bewegungs-Trigger, Vordergrunddienst-Verankerung, Aufzeichnungskanal (`sessionEventChannel`), Sensoreinstellungen, `RestTrigger`. | **Erweiterung** um die Zählpipeline (s. B-14, T-3.2). |
| T-1.3 | `service/TimerService.kt` · `TimerService` | Vordergrunddienst: Notification, Wake-Lock-Logik, Idle-Timeout. | **Erweiterung**: zusätzlicher FGS-Typ `connectedDevice`, damit die BLE-Verbindung im Hintergrund zuverlässig bleibt (s. B-10). |
| T-1.4 | `service/RestControl.kt` · `RestControl`, `TrainingListener` | Schmale Schnittstelle, an der die Session-Orchestrierung hängt; dadurch ist der Session-Zyklus ohne Gerät testbar. | **Erweiterung** um den Rep-Zählport (s. T-3.3). |
| T-1.5 | `service/TimerState.kt` · `TimerState`, `TimerPhase`, `SensorSignal` | Zustand der Engine. | **Erweiterung**: Felder für den Live-Zählstand (s. T-3.3). |
| T-1.6 | `service/RestFeedback.kt` · `RestFeedback` | Pausensignal (Vibration + Chime, Audio-Ducking, Kopfhörer-Erkennung). | unverändert; **kein** Zähl-Signal (s. B-26) |
| T-1.7 | `service/TimerNotificationBuilder.kt` · `TimerNotificationBuilder` | Notification mit Live-Update-Progress-Style. | unverändert |
| T-1.8 | `data/recording/SessionEvent.kt` · `SessionEvent` | Aufzeichnungsereignisse: `SessionStarted`, `SetCompleted`, `SessionEnded`, `TrainingDataWiped`; `TriggerSource { SENSOR, MANUAL }`. | **Erweiterung**: neues Feld für die Herkunft der Reps (s. T-5.2). |
| T-1.9 | `data/recording/SessionRecorder.kt` · `SessionRecorder` | Prozessweiter Einzel-Schreiber: Write-Ahead (`sessions`), `session_sets`, `set_logs`, Abschluss-Aggregate, Wiederherstellung offener Sätze. | **Erweiterung**: schreibt die Rep-Herkunft mit (s. T-5.2). |
| T-1.10 | `entity/Entities.kt` · `SessionSetEntity` | Satzzeile: Übung, Name, Satzindex, Gewicht, **Reps**, Ruhezeiten, `trigger`, `isPr`. | **Erweiterung**: Spalte `repSource` (s. T-5.1). |
| T-1.11 | `entity/Entities.kt` · `SetLogEntity` | Kanonischer flacher Satz-Log (Grundlage aller PRs und des e1RM). | unverändert (s. B-20) |
| T-1.12 | `data/db/SessionDb.kt` · `FlowtimerDatabase` | Room-Datenbank, Schema-Version 7, `exportSchema = true`, destruktive Migration nur von v1/v2. | **Erweiterung** auf Version 8 (s. T-5). |
| T-1.13 | `data/db/Migrations.kt` · `FLOWTIMER_MIGRATIONS` | Echte Migrationen ab v3 (Ziel/Training/Indizes/Muskel-Keys/Notiz). | **Erweiterung**: v7→v8 (s. T-5.3). |
| T-1.14 | `data/db/WorkoutSessionDao.kt`, `SetLogDao.kt`, `ExerciseDao.kt`, `TargetDao.kt` | DAO-Schicht. | unverändert bzw. eine neue DAO für Kalibrierprofile (s. T-5.1) |
| T-1.15 | `domain/SessionEngine.kt` · `SessionState`, `Phase`, `doneSet`, `advanceFromRest` | Reiner Sitzungs-Zustandsautomat (WORK/REST/DONE), Satzzählung, Volumen, PR-Erkennung. | unverändert; die Reps-Zahl wird **vor** `doneSet` gesetzt (s. T-3.4). |
| T-1.16 | `domain/RestTiming.kt` · `RestTiming` | Einzige Stelle der Ruhe-/Satz-Buchhaltung (Wanduhr persistiert, monotone Uhr für Deltas, Pausenzeit ausgeschlossen). | unverändert |
| T-1.17 | `domain/Pr.kt` · `bestFor`, `e1RM` | PR-Ableitung über `training-core`. | unverändert |
| T-1.18 | `data/RestTrigger.kt` · `RestTrigger` | `PICK_UP` / `PUT_DOWN` / `MANUAL`. | unverändert; die BLE-Zählung ist **kein** Rest-Trigger (s. B-27) |
| T-1.19 | `data/SessionPreferences.kt` · `SessionPreferences` | Schmale Präferenz-Schnittstelle der laufenden Session. | unverändert |
| T-1.20 | `data/TimerPreferences.kt` · `TimerPreferences` | DataStore-Präferenzen (Rest, Audio, Vibration, Dark Mode, Auto-Modus, Plan-Entwurf). | **Erweiterung** um BLE-relevante Schalter (s. T-4.6) |
| T-1.21 | `ui/session/SessionController.kt` · `SessionController` | Sitzungs-Orchestrator: hält `SessionState`, spricht mit `RestControl`, schreibt `SetCompleted`/`SessionStarted`/`SessionEnded`, steuert Pausenstart und -nudge. | **Erweiterung** um Reps-Übernahme aus dem Zähler (s. T-3.4). |
| T-1.22 | `ui/session/SessionViewModel.kt` · `SessionViewModel` | Besitzer des Controllers; überlebt Activity-Recreation. | unverändert, ggf. zusätzliche Abhängigkeit |
| T-1.23 | `ui/session/SessionScreen.kt` · `SessionScreen` | Die Bühne: WORK (Übung, Satz, Gewicht, Reps, PR, „Satz loggen", Trust-Zone), REST (Ring, Presets, Transport), DONE (Statistik, PRs). | **Erweiterung** um Live-Zählanzeige und Herkunft (s. T-4.1). |
| T-1.24 | `ui/ActiveSessionDock.kt` · `ActiveSessionDock` | Dock „Session läuft, Bühne zu". | **optionale Erweiterung** (s. T-4.5) |
| T-1.25 | `ui/AppTab.kt` · `AppRoot`, `SettingsOverlay` | App-Rahmen, Routen, Settings-Overlay, Quick-Settings-Tile-Einstieg. | unverändert bzw. minimale Erweiterung (s. T-4.6) |
| T-1.26 | `ui/components/SettingsScreen.kt` · `SettingsScreen` | Einstellungen: Bewegungserkennung, Training, Audio, Vibration, Darstellung, Daten. | **Erweiterung**: Block „Wiederholungszähler" (s. T-4.6). |
| T-1.27 | `ui/exercises/ExerciseDetailScreen.kt` · `ExerciseDetailScreen` | Übungsdetail: Muskelgruppe, Bestwert, Start, Ziel. | **Erweiterung**: Kalibriereinstieg je Übung (s. T-4.4). |
| T-1.28 | `ui/history/SessionDetailScreen.kt` · `SessionDetailScreen`, `SetRow` | Session-Detail mit Satzliste, PR-Historie, Notiz, Wiederholen. | **Erweiterung**: Herkunft der Reps anzeigen (s. T-4.3). |
| T-1.29 | `ui/theme/FlowtimerColors.kt` · `DarkFlowtimerColors`, `LightFlowtimerColors`, `SIGNAL_WHITE_ARGB` | Farbtokens: Schwarz `#000000`, Weiß als Signal, `#D71921` nur Alarm/Überzeit/Destruktiv. | unverändert; s. T-4.7 (Farbrollen für den Zählerstatus) |
| T-1.30 | `ui/theme/FlowtimerTypography.kt` · `Doto`, `Grotesk`, `Mono`, `FlowtimerTypography` | Doto (Timer-Hero ≥ 36 sp), Grotesk (UI), Mono (Zahlen/Labels). | unverändert; s. T-4.7 (Zahlrolle für den Zähler) |
| T-1.31 | `ui/theme/FlowtimerTheme.kt` · `FlowtimerTheme` | Theme-Wurzel; Material-Rollen auf Nothing-Rollen gebunden. | unverändert |
| T-1.32 | `ui/components/GlassSurface.kt` · `GlassSurface` | Glas-Optik (Kyant0-Backdrop) mit Fallback unter API 33. | unverändert; für den Zähler-Status zu verwenden (s. T-4.7) |
| T-1.33 | `app/src/main/AndroidManifest.xml` | Berechtigungen, `TimerService` (Typ `specialUse`), `FreeTrainingTileService`. | **Erweiterung**: BLE-Berechtigungen, FGS-Typ (s. T-5.5) |
| T-1.34 | `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml` | Build-Konfiguration (AGP 9.3.0, Kotlin 2.4.0, Compose BOM 2026.06.01, Room 3.0.1, minSdk 26, target/compileSdk 37, kein Hilt). | **Erweiterung** um Modul und ggf. Abhängigkeit (s. T-1.1) |
| T-1.35 | `FlowtimerApp.kt` · `FlowtimerApp` | Prozess-Singletons (`timerEngine`, `database`, `motionDetector`, `sessionRecorder`), Prozess-Lifecycle, Rest-Signal, Aufzeichnungs-Collector. | **Erweiterung**: BLE-Provider als Singleton (s. T-3.1) |
| T-1.36 | `MainActivity.kt` · `MainActivity` | Activity, Themestart, Notification-Berechtigung, externer Einstieg. | **Erweiterung**: BLE-Berechtigungsanfrage (s. T-4.6) |
| T-1.37 | `res/values/strings.xml` (405 Z.) + `res/values-de/strings.xml` (400 Z.) | Zweisprachige Texte (Default Englisch, Übersetzung Deutsch); Parität durch `ResourceParityTest` erzwungen. | **Erweiterung**: neue Texte in **beiden** Dateien (s. T-4.8) |
| T-1.38 | `app/src/test/.../SessionControllerTest.kt` | Acht Unit-Tests des Sitzungszyklus mit `FakeEngine`/`FakePreferences`. | **Erweiterung** um Zähl-Reps-Tests (s. T-6.2) |
| T-1.39 | `app/src/test/.../DaoTest.kt` | DAO-Tests (Robolectric, In-Memory-DB). | **Erweiterung** um Profil-/Migrationstests |
| T-1.40 | `app/src/androidTest/.../MigrationTest.kt` | Migrationskette v3→v7 mit Datenerhalt. | **Erweiterung**: v7→v8 (s. T-6.3) |
| T-1.41 | `app/src/test/.../ResourceParityTest.kt` | Erzwingt, dass jede Ressource in `values/` auch in `values-de/` existiert und dieselben Formatargumente trägt. | unverändert; new strings müssen beide Sprachdateien treffen |
| T-1.42 | `app/src/test/.../ComponentGalleryUiTest.kt` | Rendert die geteilten Komponenten in Dark/Light und 100 %/200 % Fontskala, prüft 48-dp-Ziele und Signal-Kontraste. | **Erweiterung** um die neuen Zähler-Komponenten (s. T-4.7) |
| T-1.43 | `ui/components/RollingNumber.kt` · `RollingText` | Odometer-Text: jede Ziffer rollt über, wenn sich der Wert ändert; der Zählerstand ist eine **Zahl**, die beim Zählen hochzählt. | **übernommen** als Darstellung des Live-Zählstands (s. T-4.7). |
| T-1.44 | `data/db/DebugDump.kt` · `DebugDump` | Ändert den Session-Store in Debug-Builds. Der Zählerstand ist Teil des Satzes und muss dort erscheinen. | **Erweiterung** um die Rep-Herkunft (s. T-4.3). |
| T-1.45 | `ui/history/HistoryScreen.kt` · `HistoryScreen` | Verlauf-Tab; öffnet das Session-Detail, in dem die Herkunft der Reps sichtbar wird. | unverändert |
| T-1.46 | `ui/AppAction.kt` · `AppAction` | Externe Einstiegspunkte (Launcher-Shortcut, Quick-Settings-Tile). | unverändert; die BLE-Berechtigungsanfrage gehört **nicht** hierher (s. T-4.6). |
| T-1.47 | `ui/onboarding/OnboardingScreen.kt` | Erstlauf. Erkennt nur das Ablegen/Aufheben des Handys. | unverändert; die BLE-Funktion wird **nicht** in den Erstlauf aufgenommen (sie wäre ein zweiter Sensor ohne Erklärungsraum). |
| T-1.48 | `domain/Formatters.kt`, `domain/Volume.kt`, `domain/WeekAgg.kt`, `domain/Streak.kt`, `domain/TargetMath.kt`, `domain/DateFormats.kt`, `domain/MuscleGroups.kt`, `ui/components/StatRow.kt`, `ui/components/WeekBars.kt`, `ui/components/WeekStrip.kt`, `ui/components/MuscleLabel.kt`, `data/SoundStore.kt`, `data/LaunchTheme.kt` | Formatierung, Aggregation, Kalender, UI-Bausteine ohne Bezug zur Wiederholungszählung. | unverändert — die Zählung darf diese Aggregate nicht beeinflussen; nur `session_sets.reps` ändert sich (und damit das Volumen, das aus dem **bestätigten** Reps-Wert berechnet wird). |
| T-1.49 | `app/src/test/.../` · 17 weitere Testdateien (`SessionEngineTest`, `PrTest`, `RestTimingTest`, `TimerPreferencesTest`, `RestMapTest`, `NotificationClockTest`, `VolumeTest`, `StreakTest`, `WeekAggTest`, `TargetMathTest`, `FormattersTest`, `DateFormatsTest`, `StatsTest`, `WeekBarsTest`, `PrHistoryTest`, `SessionRepeatTest`, `HomeUiStateTest`) | Bestehende Regressionstests des Kern-Loop und der Aggregate. | **unverändert** — alle müssen nach jedem Umbau-Schritt grün bleiben. `SessionEngineTest` ist dabei der wichtigste Einzeltest: er deckt den Sitzungsautomaten ab, den die Zählung **nicht** verändern darf. |

### T-2 · Abhängigkeitsmatrix (was Flowtimer bereits kann, was fehlt)

| Fähigkeit | Fusion | Flowtimer | Lücke |
|---|---|---|---|
| Reines JVM-Modul ohne Android für die Zähllogik | `:domain:sensor` | `:training-core` (Muster vorhanden) | **keine** — das Muster ist da |
| DI-Container | Hilt (`:data:sensor`, `:feature:workout`) | **keiner** (manuelle Singletons in `FlowtimerApp`) | **B-9** — Binding von Hand, kein Modul |
| Fehlervertrag | `AppResult` / `AppError` | **keiner** (Ergebnisse fließen direkt) | **B-8** — Sensorfehler als typisierter Enum-Wert plus optionaler `Result` |
| Persistenz der Kalibrierprofile | DataStore mit `;`-Codec, Schema v4–v6 | Room (Schema v7) | **B-11** — Table-Entwurf, Migration, FK/CASCADE |
| Übungsschlüssel | `Long` | `String` (UUID) | **B-12** — Typwechsel in Profil, Repository, Kalibrierung |
| Navigation | `navigation-compose` mit Routen | eigener `AppRoot`-Zustand (`AppTab`, Overlays) | **B-24** — Wizard als Overlay, keine Route |
| Undo eines geloggten Satzes | `SetLogController.undoLast()` | **nicht vorhanden** | **B-20** — kein Undo in dieser Ausbaustufe |
| BLE-Berechtigungen | `BLUETOOTH_SCAN` (neverForLocation), `BLUETOOTH_CONNECT`, Legacy-Paar | nur `BLUETOOTH_CONNECT` deklariert, **nie verwendet** | **B-10** — Berechtigungen + FGS-Typ + Laufzeitanfrage |
| Rohdaten-Aufzeichnung | JSONL, nur in debugbaren Builds (ADR-0023) | keine | **B-25** — Werkzeug, nur Debug-Builds |
| Hardware-Korpus | `tools/golden_shadow_corpus/` + Python-Harness | keiner | **B-28** — im Rahmen der Abnahme neu aufzubauen |

---

## Blocker und offene Nachweise

Dieser Abschnitt ist die ehrliche Bilanz: Was vor einer Freigabe zwingend nachgewiesen werden muss und was heute nicht vorliegt.

### B-Code · Harte Blocker (betrroffene Umsetzungsschritte können ohne sie nicht abgeschlossen werden)

| ID | Blocker | Beleg | Betroffene Funktion | Erforderliches Artefakt | Beschränkte Konsequenz, falls ungelöst |
|---|---|---|---|---|---|
| **B-Code-1** | Die **Firmware des M5StickC-Plus2 liegt nicht in beiden Repositories**. Das Protokoll v2 ist spezifiziert, aber laut `protocol.yaml` **nicht auf einem echten Gerät geflasht oder verifiziert** („kein physischer Zugriff verfügbar"). Offen sind laut Protokoll explizit: „Flash + ENG:/samples-Test auf echtem M5StickC Plus2" und die Prüfung, ob die gesunkene Batch-Rate praktisch spürbar ist. | `docs/archive/flowrep-import/docs/reference/protocol.yaml` (Versionen-Block v2, `status`, `open_before_merge`); `docs/adr/0028-…md` („die Firmware liegt nicht in diesem Repo") | Gesamtzählung, Nachzählung, Kalibrierung, Geräteabnahme | Physisches Gerät mit geflashter Sensor-Firmware **oder** das ausdrückliche Wissen, welche Firmware-Version auf den vorhandenen Sticks läuft (v1/v2) | Auf v1-Firmware sind **Intra-Batch-Zeitabstände** nicht 20 ms (bursty); die Zählung ist dann nur mit Korrektur der Zeitbasis belastbar (s. B-1). Ohne Gerät ist **keine** Genauigkeitsaussage möglich. |
| **B-Code-2** | Fusions **Gate 11b** (fünf Hardware-Freigabeszenarien) ist **nie gelaufen**. Das Abnahmeprotokoll in `docs/HARDWARE_TESTPLAN.md` ist leer. | `docs/HARDWARE_TESTPLAN.md` §10 (leeres Protokoll); `docs/Kritische Befunde.md` („Gate 11b: die fünf Hardware-Freigabeszenarien … stehen weiterhin aus") | Freigabe der Zählgenauigkeit | Durchlauf der fünf Szenarien über ≥ 3 unabhängige Sessions, je Übung berichtet | Die Zählung darf nur **als Vorschlag mit Korrekturmöglichkeit** ausgeliefert werden, nicht als verbindliche Reps-Zahl. |
| **B-Code-3** | **Keine Ground-Truth-Trace-Suite.** Der Verzeichnisplatz `domain/sensor/src/test/resources` existiert nicht; die Release-Gates (Precision ≥ 98 %, Recall ≥ 97 %) haben keine Datengrundlage. | `docs/Kritische Befunde.md` (Korrekturtabelle, Zeile „Ground-Truth-Suite fehlt weiterhin") | Regression und Release-Gate | Korpus mit Handzählungs-Wahrheit je Satz | Kein Release-Gate auf Basis von Accuracy-Zahlen. |
| **B-Code-4** | **Fusions Protokollspezifikation liegt nur im Archiv**; der im Code referenzierte aktive Pfad `docs/reference/protocol.yaml` existiert nicht. Das Protokoll-Dokument verlangt selbst, dass Parser und Spezifikation synchron bleiben. | `docs/archive/flowrep-import/docs/reference/protocol.yaml` (Kopfkommentar: „Diese Datei ist die EINZIGE Quelle für das Byte-Format") | Parser-Vertrag, Protokoll-Doku | Kopie der Spezifikation in Flowtimer (`docs/ble/protocol.yaml`) mit Verweis vom Parser | Jede spätere Änderung droht auseinanderzulaufen; das ist in Fusion selbst passiert. |
| **B-Code-5** | **Der BLE-Protokoll-Vertrag ist unvollständig für Flowtimers Zweck**: Das Protokoll kennt **keine Sequenznummern** je Sample. Verlorene Batches sind nur als Zeitlücke sichtbar und **nicht nachforderbar**; Fusion hat das bewusst so entschieden, weil eine Nachforderung eine Firmware-Änderung bräuchte. | `docs/adr/0028-…md` (Abschnitt „Verworfen") | Verlust-Diagnose, Rekonsistenz | Firmware-Änderung am M5Stick (nicht in diesem Plan) | Verlustbleibt eine Lücke; die Pipeline überbrückt bis 500 ms linear und verwirft danach. |
| **B-Code-6** | Fusions **`orientationTrackingEnabled` und `accelEnabled`** sind bewusst deaktiviert, bis Gate 11b grün ist; `accelEnabled` ist zusätzlich an eine **kalibrierte** Schwelle gekoppelt. | `docs/adr/0017-…md`; `docs/STATUS_FORTSCHRITT.md` (Feature-Flag-Notiz) | zweite Kanäle | Gate 11b | Der Zähler läuft mit **einem** Kanal (Gyro-Projektion). Das ist eine bewusste Reduktion, kein Versehen. |
| **B-Code-7** | Fusions **Härtungsschwellen** (15 % Mindesttiefe, 0,5 × Rep-Dauer, 500 ms Lücke) sind **synthetisch abgeleitete Startwerte**, nicht an echten Sätzen gemessen. | `docs/adr/0028-…md` („Konsequenzen") | Zählrobustheit | Kalibrierung gegen echte Traces | Die Werte sind Startwerte und in der ersten echten Kampagne **nachzuführen**. |
| **B-Code-8** | **Flowtimer hat keinen BLE-Code und keine nutzbare Berechtigungsbasis.** `BLUETOOTH_CONNECT` ist deklariert, wird aber nie angefordert oder geprüft; `BLUETOOTH_SCAN` fehlt; es gibt keine FGS-Grundlage für eine Hintergrundverbindung. | `app/src/main/AndroidManifest.xml` (Zeile 9) + Suche im App-Modul: keine Bluetooth-Imports | gesamte BLE-Schicht | Manifest-Erweiterung, Berechtigungsflow, FGS-Typ | Die erste Welle kann ohne Hardware-Vorbereitung umgesetzt werden; **Ablauf und Genauigkeit** bleiben bis zur Kampagne offen. |

### B-Ableitung · Abgeleitete, nicht belegte Punkte (IDs B-1 bis B-6)

| ID | Aussage | Ableitung | Wo zu prüfen |
|---|---|---|---|
| B-1 | **v1-Firmware bricht die Intra-Batch-Zeitbasis.** `BleProtocolParser` stempelt alle vier Samples eines Batches mit `timestampMs + i * 20 ms` — unabhängig von der Protokollversion. `protocol.yaml` beschreibt für v1 aber ausdrücklich „4 Samples faktisch back-to-back erfasst, dann delay(20) EINMAL pro Batch" und reserviert die 20-ms-Garantie **ab v2**. | ABGELEITET aus `BleProtocolParser.parseBatch` (Zeilen 43–92, gemeinsamer `SAMPLE_INTERVAL_MS`-Pfad) und `protocol.yaml` (`versions[1].summary`, `timing.guarantee`). | Gerätekampagne: Zeitstempelspalte der CSV-/JSONL-Aufnahme muss je Protokollversion 20-ms-Schritte (v2) bzw. Burst (v1) zeigen. **Bis dahin ist die Port-Regel in B-1 umzusetzen.** |
| B-2 | Fusions **Notify-Vorlauf** ist HyperOS-spezifisch motiviert; Flowtimer-Zielgeräte sind unbekannt. | ABGELEITET aus den Kommentaren in `BleSensorProvider.startStreamingTransport` (P2-Fix #23) und `MtuNegotiator` (185 statt 512). | Gerätekampagne auf dem Zielgerät; die Logik bleibt portabel, nur die *Voreinstellung* ist zu prüfen. |
| B-3 | Der **BLE-Batch-Durchsatz** der v2-Firmware liegt bei 12,5 Hz (4 × 20 ms = 80 ms je Batch). Für Flowtimers Zählung ist das die **tatsächliche** Nachrichtenrate, nicht 50 Hz. | ABGELEITET aus `protocol.yaml` (`timing`) und `JitterBuffer` (Tick 20 ms). | Gerätekampagne: gemessene Ankunftsrate gegen `SampleRateEstimator` prüfen. |
| B-4 | Die **Genauigkeit ist je Übung stark verschieden**: Rows/Pulldowns/Curls/Presses sind in der Literatur die schwachen Fälle (Precision 0,40–0,59, also „zu viele Reps"). Flowtimers Nutzer trainieren frei, nicht nur an Maschinen. | ABGELEITET aus `docs/research/2026-09-19-rep-counting-per-uebung.md` (Tabellen 1 und 2, Befund 2). | Gerätekampagne **je Übung** berichten, nie aggregiert. Erwartungshaltung: Abweichungen dort sind erwartbar, nicht überraschend. |
| B-5 | **Anker- und Achsen-Bindung:** Fusion trägt die Chips am Handgelenk an Maschinen mit fester Achse. Flowtimers Nutzer legen das Handy frei ab und tragen ggf. **Kurzhantel** oder **Maschine**. | ABGELEITET aus `docs/research/2026-09-19-rep-counting-per-uebung.md` (Abschnitt „Werkzeug-Transparenz", Punkt 7) und aus Flowtimers frei trainierendem Modell (`ExercisesScreen`, nutzerdefinierte Übungen). | Gerätekampagne muss **mindestens** je Bewegungsart (Achse fest / frei / Kurzstange) eine Kalibrierung enthalten. |
| B-6 | **Fusions Kalibrierung ist gelenk- und maschinenbezogen**; für Flowtimer ist eine Kalibrierung **je Übung und Gerät** nötig, sonst zählt der Zähler systematisch falsch. | ABGELEITET aus `CalibrationProfile` (Achse + Bias + Template je Übung+Gerät) und `ActiveSetController.start(...)`. | Bedienungsaufwand der Kalibrierung im UI berücksichtigen (T-4.4). |

### B-Anpassung · Portierungs-IDs (B-1 bis B-28)

Diese IDs benennen die **Anpassung**, die beim Übernahmschritt nötig wird. Sie sind keine Blocker (das sind `B-Code-*`) und keine abgeleiteten Befunde (das sind `B-1` bis `B-6` in der Tabelle darüber), sondern die Liste der bewussten Eingriffe. Jede ID wird in `## Übernahmematrix` genau einmal aufgerufen.

| ID | Anpassung | Betrifft | Warum |
|---|---|---|---|
| B-1 | v1-Intra-Batch-Zeitbasis korrigieren | `BleProtocolParser` | v1 liefert die vier Samples bursty, nicht im 20-ms-Raster (B-Code-1, B-Ableitung). |
| B-2 | Notify-Vorlauf ist HyperOS-spezifisch | `BleSensorProvider`, `MtuNegotiator` | Die Voreinstellung ist eine Hersteller-Erfahrung, keine Protokollregel. |
| B-3 | Batch-Durchsatz 12,5 Hz statt 50 Hz einplanen | `JitterBuffer`, `SampleRateEstimator` | Die v2-Firmware sendet 4 × 20 ms = 80 ms je Batch. |
| B-4 | Genauigkeit je Übung berichten | gesamte Abnahme | Rows, Pulldowns, Curls, Presses sind die erwartbar schwachen Fälle. |
| B-5 | Kalibrierung je Bewegungsart | Kalibrier-Wizard | Fusions Chips tragen eine feste Achse; Flowtimer trainiert frei. |
| B-6 | Kalibrierung je Übung **und** Gerät | `CalibrationProfile` | Die Rotationsachse ist bewegungsabhängig, nicht geräteunabhängig. |
| B-7 | Binding von Hand statt per DI-Modul | `SwitchingSensorProvider`, `FakeSensorProvider` | Flowtimer hat kein Hilt. |
| B-8 | Typisierter Fehlervertrag statt `AppResult`/`AppError` | `BleErrorMapper`, `SensorErrorReason`, `SensorProvider` | Flowtimer hat keinen `AppResult`-Vertrag. |
| B-9 | Kein Hilt-Modul | `SensorDataModule` | Entfällt vollständig. |
| B-10 | BLE-Berechtigungen und FGS-Typ `connectedDevice` | `AndroidManifest.xml`, `TimerService` | Voraussetzung für Scan und Hintergrundverbindung. |
| B-11 | Room-Tabelle statt DataStore-Blob | `DataStoreCalibrationProfileRepository` | Revisionen, Promotionslogik und Fremdschlüssel brauchen eine Tabelle. |
| B-12 | Übungsschlüssel `Long → String` | `CalibrationProfile`, `CalibrationProfileRepository` | Flowtimer-Übungs-IDs sind UUIDs. |
| B-13 | `OrientationTracker` vorerst deaktiviert | `ExerciseEngineConfig` | Bleibt bis zur Gerätefreigabe aus (B-Code-6). |
| B-14 | Auslöser ist das Telefon, nicht ein Button | `ActiveSetController` | Flowtimers Set-Grenzen kommen vom Ablegen/Aufheben. |
| B-15 | Lernpfad an Profilrevision und Gerät binden | `SetTrace`, `CalibrationRefiner` | Ein gelerntes Profil gilt nur für dasselbe Gerät. |
| B-16 | Health-Felder in Flowtimer-Namen | `SensorHealth`, `BatchDedupTracker` | Durchgängige Benennung in der Ziel-App. |
| B-17 | Gerätetaste an den Flowtimer-Setablauf binden | `DeviceEvent` | Fusion löst „Satz beenden" aus; Flowtimers Satzgrenze kommt vom Telefon. |
| B-18 | Übungsschlüssel `Long → String` in der Kalibrierung | `CalibrationController` | Wie B-12, im Kalibrierpfad. |
| B-19 | Session-Orchestrierung und Aufzeichnung trennen | `TrainViewModel` | Flowtimer hat `SessionController` **und** `SessionRecorder` — Fusion nur ein ViewModel. |
| B-20 | Kein Undo eines geloggten Satzes | `SetLogController`, `TrainViewModel.logSet` | Flowtimer kennt diese Funktion nicht. |
| B-21 | **Fusion-Design für die neuen Zähler-Flächen übernehmen** | `SetEntryHero`, `CalibrationWizardScreen`, `SensorWaveform`, `FlowRepComponents`, `Buttons`, `ProgressRing`, `CountUpText` | Nutzerentscheidung: Das Fusion-Design bleibt maßgeblich. Die Chip-Flächen werden als geschlossene **Design-Insel** in Fusion-Optik realisiert (Poppins, Lime, Border-Karten, 16-dp-Radien, 24-dp-Padding); Flowtimers bestehende Bildschirme behalten das Nothing-Design. Details: `## Fusion-Design in Flowtimer: Übernahme der Oberflächensprache`. |
| B-22 | Herkunfts-Zustandsmaschine portieren | `RepSourceTracker`, `repsSourceOf` | Die Abriss-Regel („nur ein zuvor streamender Chip") bleibt unverändert gültig. |
| B-23 | Fehlertexte in **beiden** Sprachdateien | `SensorErrorText` | `ResourceParityTest` erzwingt die Parität. |
| B-24 | ViewModel- und Ereignis-Konvention anpassen | `CalibrationViewModel`, `TrainErrorEvent` | Flowtimer hat keine Snackbar im Stage-Kontext und kein Hilt. |
| B-25 | Rohdaten-Aufzeichnung nur in Debug-Builds | `ShadowSessionRecorder` | Datenschutzentscheidung (Fusion ADR-0023). |
| B-26 | Kein Zählsignal in der Pausen-Rückmeldung | `RestFeedback` | Das Pausensignal bleibt unverändert; die Rep-Bestätigung nutzt die vorhandene Haptik. |
| B-27 | BLE ist **kein** Rest-Trigger | `RestTrigger` | Unverändert; die Trennung der Steuerungswege. |
| B-28 | Harte Obergrenze für die Rep-Dauer; Hardware-Korpus neu aufbauen | `ExerciseEngineConfig`, Abnahme-Werkzeug | Begrenzt pathologische Reps; der Korpus muss in Flowtimer entstehen (B-Code-3). |

### B-Evidenz · Offene Nachweise, die dieser Plan **nicht** liefern kann

1. **Zählgenauigkeit auf echtem Gerät** — nur per Hardware-Kampagne (B-Code-1/2).
2. **Verhalten der v1-Firmware in der Zeitbasis** — nur per Gerätemessung (B-1).
3. **Robustheit gegen HyperOS-/Samsung-/Hersteller-spezifische Bluetooth-Sperren** — nur per Gerät.
4. **Akkuverbrauch** der BLE-Verbindung über eine 45–60-Minuten-Einheit — nur per Gerät.
5. **Berechtigungs- und FGS-Verhalten auf dem Zielgerät mit targetSdk 37** — nur per Gerät.
6. **Barrierefreiheit der neuen Oberfläche** (TalkBack, 200 % Font, Kontrast) — im Emulator/Robolectric automatisiert prüfbar, die *endgültige* Abnahme bleibt Gerätesache.
7. **Rechtliche Bewertung** der Speicherung von Geräte-Identifikatoren (BLE-MAC) im lokalen Profil — siehe `## Datenschutz und lokale Diagnose`.

---

## Übernahmematrix

Jede übernommene Fusion-Funktion ist genau einer Entscheidung zugeordnet. Die Spalte „Übernahmeentscheidung“ nennt den Zielpfad in Flowtimer; die Spalte „Test-ID“ verweist auf `## Testplan und Zuverlässigkeitsmessung`.

### Ü-1 · BLE-Transport und Protokoll

| Quell-ID | Übernahmeentscheidung | Zielpfad / Symbol in Flowtimer | Anpassung | Test-ID |
|---|---|---|---|---|
| F-1.1 | **anpassen** | `com.flowtimer.app.sensor.ble.BleProtocolParser` | `exerciseId`-Typwechsel betrifft dieses Symbol nicht; **B-1**: Zeitbasis-Fallunterscheidung v1/v2 einführen (Intra-Batch-Stempel aus gemessener Rate statt fixer 20 ms, wenn v1 erkannt wurde). `BleProtocolException` wird zu `SensorProtocolException` im Flowtimer-Paket. | TP-1.1, TP-6.4 |
| F-1.2 | **anpassen** | `com.flowtimer.app.sensor.ble.BleSensorProvider` | Übernahme der gesamten Logik. Änderungen: (a) **kein Hilt** — `Context` wird über den `FlowtimerApp`-Singleton konstruiert; (b) `AppResult`/`AppError` entfallen, Fehler werden über `SensorErrorReason` und einen `Result`-Typ mit typisiertem Fehler geführt; (c) `Clock`/`DispatcherProvider` werden durch direkte `SystemClock`/`Dispatchers`-Nutzung ersetzt; (d) das `DeviceEvent`-Routing wird an Flowtimers Set-Ablauf angepasst (B-17). | TP-1.2, TP-6.1, TP-6.4 |
| F-1.3 | **anpassen** | `com.flowtimer.app.sensor.ble.GattTransport` (+ `AndroidGattTransport`) | Logik identisch. Nur die Tiramisu-/Legacy-Verzweigung nutzt `Build.VERSION.SDK_INT` — in Flowtimer unverändert gültig (minSdk 26, compileSdk 37). | TP-6.1 |
| F-1.4 | **anpassen** | `com.flowtimer.app.sensor.ble.GattOperationQueue` | Logik identisch; Timeout-Konstante und Dispatcher bleiben. | TP-6.1 |
| F-1.5 | **anpassen** | `com.flowtimer.app.sensor.ble.MtuNegotiator` | Logik identisch. Die GATT-Statuskonstante 133 wird als `BluetoothStatusCodes.GATT_ERROR` bzw. Magic Number mit Begründung übernommen — zu prüfen, ob der API-Constant in compileSdk 37 verfügbar ist. | TP-6.1 |
| F-1.6 | **anpassen** | `com.flowtimer.app.sensor.ble.BatchDedupTracker` | Logik identisch; Feldnamen werden an Flowtimers Benennung angepasst (B-16). | TP-1.3 |
| F-1.7 | **anpassen** | `com.flowtimer.app.sensor.ble.JitterBuffer` | Logik identisch. Der Ablauf-Bereich wandert von `Dispatchers.Default` (Fusion) in den **App-Scope** von Flowtimer (`FlowtimerApp`), damit der Puffer die Session überlebt. | TP-1.3, TP-6.2 |
| F-1.8 | **anpassen** | `com.flowtimer.app.sensor.ble.SensorSampleFanout` | Logik identisch. | TP-6.1 |
| F-1.9 | **anpassen** | `com.flowtimer.app.sensor.ble.SwitchingSensorProvider` | Logik identisch; Bindung erfolgt von Hand im `FlowtimerApp` (B-9). | TP-6.2 |
| F-1.10 | **anpassen** | `com.flowtimer.app.sensor.ble.FakeSensorProvider` | Logik identisch. Für Tests in Flowtimer wird zusätzlich ein **programmierbarer** Fake gebraucht (Sample-Erzeugung, Verbindungszustand) — siehe TP-6.2. | TP-6.2 |
| F-1.11 | **anpassen** | `com.flowtimer.app.sensor.ble.SensorErrorMapper` | `AppError` entfällt: `classify(Throwable): SensorErrorReason` bleibt, `map/error(...)` werden zu `SensorFailure`-Werten (`PermissionDenied`, `Reason(reason)`). | TP-6.1 |
| F-1.12 | **anpassen** | `com.flowtimer.app.sensor.ble.InMemorySetDiagnosticsLog` | Logik identisch. | TP-6.5 |
| F-1.13 | **ersetzen** | — | **Entfällt.** Flowtimer verdrahtet von Hand in `FlowtimerApp` (B-9). Kein Hilt. | — |
| F-1.14 | **übernehmen (Muster)** | `app/src/main/AndroidManifest.xml` | Vier Berechtigungen werden in Flowtimers Manifest übernommen: `BLUETOOTH_SCAN` (`neverForLocation`, `tools:targetApi="s"`), `BLUETOOTH_CONNECT`, `BLUETOOTH` und `BLUETOOTH_ADMIN` mit `maxSdkVersion="30"`. Dazu `FOREGROUND_SERVICE_CONNECTED_DEVICE` und `android:foregroundServiceType="connectedDevice"` am `TimerService` (B-10). | TP-6.1 |
| F-1.15 | **ersetzen** | `com.flowtimer.app.sensor.data.RoomCalibrationProfileRepository` | **B-11**: Fusion speichert Profile in einem DataStore-Blob mit `;`-Codec. Flowtimer nutzt Room für Fachdaten; die Profile werden eine eigene Tabelle mit Revisionen (mehrere Zeilen pro Übung+Gerät), Status, Elternbezug und Zählung validierter Sätze. Der Codec (Feldreihenfolge, Schema-Versionierung v4→v5→v6) wird als Kompatibilitätsschicht **beibehalten**, damit ein aus Fusion exportiertes Profil in Flowtimer lesbar bleibt — der Codec wird in den Kotlin-Tests festgeschrieben. | TP-5.1, TP-6.6, TP-6.7 |

### Ü-2 · Zählpipeline

| Quell-ID | Übernahmeentscheidung | Zielpfad / Symbol in Flowtimer | Anpassung | Test-ID |
|---|---|---|---|---|
| F-2.1 | **anpassen** | `com.flowtimer.app.sensor.domain.SensorModels` | **B-12**: `CalibrationProfile.exerciseId: Long → String` (Flowtimer-Übungs-IDs sind UUIDs). Zusätzlich: `deviceId` bleibt die BLE-Adresse, wird aber **nicht** angezeigt (B-8/Datenschutz, s. `## Datenschutz und lokale Diagnose`). | TP-2.1, TP-6.6 |
| F-2.2 | **übernehmen** | `com.flowtimer.app.sensor.domain.SignalChain` (+ `OneEuroFilter`, `EnvelopeDetector`) | unverändert übernehmen. | TP-2.1 |
| F-2.3 | **übernehmen** | `com.flowtimer.app.sensor.domain.PeakDetector` | unverändert übernehmen. | TP-2.2 |
| F-2.4 | **übernehmen** | `com.flowtimer.app.sensor.domain.TemplateMatcher` | unverändert übernehmen. | TP-2.2 |
| F-2.5 | **übernehmen** | `com.flowtimer.app.sensor.domain.PhaseValidator` | unverändert übernehmen. | TP-2.2 |
| F-2.6 | **übernehmen** | `com.flowtimer.app.sensor.domain.QualityScorer` | unverändert übernehmen. | TP-2.2 |
| F-2.7 | **übernehmen** | `com.flowtimer.app.sensor.domain.RepCounter` | unverändert übernehmen. | TP-2.3, TP-2.4 |
| F-2.8 | **übernehmen** | `com.flowtimer.app.sensor.domain.ExerciseEnginePipeline` | unverändert übernehmen. `ExerciseEngineConfig` erhält zusätzlich `maxRepDurationMs` als **harte Obergrenze** (B-28), damit ein pathologisches Signal keine extrem langen Reps erzeugt; Standardwert aus dem Kalibrierprofil. | TP-2.3, TP-2.4, TP-2.5 |
| F-2.9 | **übernehmen** | `com.flowtimer.app.sensor.domain.ZuptDetector` | unverändert übernehmen. | TP-2.5 |
| F-2.10 | **übernehmen, deaktiviert** | `com.flowtimer.app.sensor.domain.OrientationTracker` | Code wird übernommen, die **Aktivierung** bleibt abgeschaltet (B-Code-6). Fusion hat denselben Zustand. Der Schalter wird sichtbar als „inaktiviert bis Gerätefreigabe" ausgewiesen. | TP-2.6 |
| F-2.11 | **übernehmen** | `com.flowtimer.app.sensor.domain.SampleRateEstimator` | unverändert übernehmen. | TP-2.5 |
| F-2.12 | **übernehmen** | `com.flowtimer.app.sensor.domain.RepCountPlausibility` | unverändert übernehmen. | TP-2.6 |
| F-2.13 | **übernehmen** | `com.flowtimer.app.sensor.domain.SetRecount` | unverändert übernehmen. | TP-2.7 |
| F-2.14 | **übernehmen** | `com.flowtimer.app.sensor.domain.RecountSignal` | unverändert übernehmen. | TP-2.7 |
| F-2.15 | **anpassen** | `com.flowtimer.app.sensor.domain.ActiveSetController` | **B-14**: In Fusion startet und stoppt der Nutzer den Zählsatz per Button. In Flowtimer sind die Grenzen **Set-Grenzen**: Der Zählsatz wird **beim Ablegen des Handys** gestartet (bzw. beim Beginn eines WORK-Blocks) und **beim Aufheben** beendet. Die Zähler-Engine selbst bleibt unangetastet; nur die Auslöser wechseln. Zusätzlich braucht der Controller in Flowtimer **keinen** eigenen Countdown (die Set-Grenze kommt vom Telefon), der 3-Sekunden-Countdown aus Fusion entfällt. | TP-3.1, TP-3.2 |
| F-2.16 | **anpassen** | `com.flowtimer.app.sensor.domain.ActiveSetPhase` | Phasen auf Flowtimers Set-Semantik umgestellt: `IDLE`, `ARMED` (Set läuft, Chip verbunden, Profil vorhanden), `COUNTING`, `STOPPED`. Abbruchgründe bleiben, `CALIBRATION_CHANGED` wird ergänzt (Profilwechsel mitten im Satz). | TP-3.1 |
| F-2.17 | **übernehmen** | `com.flowtimer.app.sensor.domain.SetDiagnostics` | unverändert übernehmen. | TP-6.5 |
| F-2.18 | **anpassen** | `com.flowtimer.app.sensor.domain.SetTrace` | unverändert bis auf die Profilbindung (Übung `String`). | TP-2.8 |
| F-2.19 | **übernehmen** | `com.flowtimer.app.sensor.domain.RepRejectionReason` | unverändert übernehmen. | TP-2.3 |
| F-2.20 | **anpassen** | `com.flowtimer.app.sensor.domain.SensorHealth` | **B-16**: Fusion-Felder `receivedBatches`/`missedBatches`/`duplicateBatches` werden in Flowtimer-Sprachgebung überführt (`batchesReceived`, `batchesMissed`, `batchesDuplicated`); die Qualitätsschwellen (20 % / 5 % Verlust, 500 ms / 200 ms Gap) bleiben. | TP-1.3, TP-6.5 |
| F-2.21 | **anpassen** | `com.flowtimer.app.sensor.domain.SensorErrorReason` | unverändert übernehmen. `from(AppError)`-Konstrukt entfällt (kein `AppError` in Flowtimer); `fromToken` bleibt für die Diagnoseausgabe. | TP-6.1 |
| F-2.22 | **anpassen** | `com.flowtimer.app.sensor.domain.SensorProvider` | unverändert übernehmen. | TP-6.1, TP-6.2 |
| F-2.23 | **anpassen** | `com.flowtimer.app.sensor.domain.DeviceEvent` | **B-17**: In Fusion löst `COUNT_PRIMARY` abwechselnd „Zählen starten" und „Satz beenden" aus. In Flowtimer ist die Set-Grenze bereits durch das Telefon definiert; die Gerätetaste wird als **zusätzlicher Auslöser** behandelt: `COUNT_PRIMARY` startet den Zählsatz, wenn keiner läuft, und beendet ihn, wenn einer läuft — **ohne** die Set-Grenze zu verschieben und **ohne** einen Satz zu loggen. | TP-3.1, TP-3.5 |
| F-2.24 | **übernehmen** | `com.flowtimer.app.sensor.domain.SensorSampleMagnitudes` | unverändert übernehmen. | TP-2.1 |
| F-2.25 | **ersetzen** | `com.flowtimer.app.sensor.domain.CalibrationProfileRepository` | Signatur bleibt, Schlüsseltyp `String` (B-12), Rückgabetyp wird `Result<CalibrationProfile?>` mit typisiertem Fehler. | TP-6.6 |
| F-2.26 | **übernehmen** | `com.flowtimer.app.sensor.domain.SetDiagnosticsLog` | unverändert übernehmen. | TP-6.5 |
| F-2.27 | **anpassen** | `com.flowtimer.app.sensor.domain.SensorClock` / `SensorDispatchers` | **B-8**: `Clock` und `DispatcherProvider` aus `:core:common` existieren in Flowtimer nicht. Flowtimer hat bereits eine eigene Zeit-/Dispatcher-Konvention (`RestTiming` injiziert `wallClockMs`/`elapsedMs` als Lambdas). Es wird **dieselbe** Konvention übernommen: `SensorClock` als zwei Lambda-Parameter, Dispatcher als Konstruktorparameter mit Default `Dispatchers.Default`. `AppResult`/`AppError` entfallen; es bleibt `Result<T>` mit einem密封 Fehlertyp `SensorFailure`. | TP-2.1 |

### Ü-2b · Test- und Werkzeugbauenden (F-2b)

| Quell-ID | Übernahmeentscheidung | Zielpfad / Symbol in Flowtimer | Anpassung | Test-ID |
|---|---|---|---|---|
| F-2b.1 | **übernehmen** | `sensor-core/src/test/…/SyntheticTrace.kt` | unverändert | TP-2.4 |
| F-2b.2 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusFiles.kt` | unverändert; das JSONL-Format bleibt mit Fusions Recorder kompatibel | TP-6.10 |
| F-2b.3 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusSweepHarness.kt` | unverändert; Ausgabe bleibt eine Mess-CSV | TP-6.10 |
| F-2b.4 | **übernehmen** | `sensor-core/src/test/…/sweep/SyntheticCorpus.kt` | unverändert | TP-6.10 |
| F-2b.5 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusRegressionGateTest.kt` | unverändert; das Gate wird die verbindliche Regression | TP-6.10 |
| F-2b.6 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusLiveComparisonTest.kt` | unverändert | TP-6.10 |
| F-2b.7 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusReplayDeterminismTest.kt` | unverändert | TP-6.10 |
| F-2b.8 | **übernehmen** | `sensor-core/src/test/…/sweep/CorpusSweepHarnessTest.kt` | unverändert | TP-6.10 |

### Ü-3 · Kalibrierung

| Quell-ID | Übernahmeentscheidung | Zielpfad / Symbol in Flowtimer | Anpassung | Test-ID |
|---|---|---|---|---|
| F-3.1 | **anpassen** | `com.flowtimer.app.sensor.calibration.CalibrationController` | **B-18**: `exerciseId: Long → String`; `Stage` bleibt (REST/SINGLE_REP/KNOWN_SET/SLOW_SET/REVIEW). Alle Messwerte und Schwellen bleiben identisch — sie sind **keine** Flowtimer-Spezifika. | TP-4.1, TP-6.6 |
| F-3.2 | **übernehmen** | `com.flowtimer.app.sensor.calibration.CalibrationSweep` | unverändert übernehmen (inkl. der bewussten Filter-Identität zur Live-Kette). | TP-4.1 |
| F-3.3 | **übernehmen** | `com.flowtimer.app.sensor.calibration.CalibrationCounting` | unverändert übernehmen. | TP-4.1 |
| F-3.4 | **übernehmen** | `com.flowtimer.app.sensor.calibration.CalibrationLiveEstimator` | unverändert übernehmen. | TP-4.1 |
| F-3.5 | **anpassen** | `com.flowtimer.app.sensor.calibration.CalibrationRefiner` | unverändert bis auf den Übungsschlüssel. **Achtung:** Der Lernpfad ist in Fusion an die Fusion-Logik des `TrainViewModel` gebunden; in Flowtimer hängt er an `SessionRecorder`/`SessionController` (s. T-3.4). | TP-4.2, TP-4.3 |
| F-3.6 | **übernehmen** | `com.flowtimer.app.sensor.calibration.ProfileLearningPolicy` | unverändert übernehmen. | TP-4.2 |
| F-3.7 | **übernehmen** | `com.flowtimer.app.sensor.calibration.ProfileLearningEvent` | unverändert übernehmen. | TP-4.2 |
| F-3.8 | **übernehmen** | `com.flowtimer.app.sensor.calibration.CalibrationFailure` | unverändert übernehmen. | TP-4.1 |
| F-3.9 | **übernehmen** | `com.flowtimer.app.sensor.calibration.Pca` | unvernehmen übernehmen. | TP-4.1 |
| F-3.10 | **übernehmen** | `com.flowtimer.app.sensor.calibration.JacobiResult` | unvernehmen übernehmen. | TP-4.1 |

### Ü-4 · Feature-Integration

| Quell-ID | Übernahmeentscheidung | Zielpfad / Symbol in Flowtimer | Anpassung | Test-ID |
|---|---|---|---|---|
| F-4.1 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCountViewModel` bzw. Verdrahtung in `FlowtimerApp` | Fusion bündelt Zählung, Kalibrierung, Satzloggen und Lernpfad in **einem** ViewModel. Flowtimer trennt: `SessionController` (Sitzung) bleibt der Eigentümer der Set-Semantik, die Zählung bekommt einen eigenen, an den App-Scope gebundenen Besitzer `RepCounterController`. Dadurch überlebt die Zählung das Verlassen der Bühne — genau wie in Fusion, aber ohne die ViewModel-Kopplung. | TP-3.1, TP-3.3 |
| F-4.2 | **anpassen** | `com.flowtimer.app.sensor.domain.ActiveSetController.start/stop` | **B-14**: Auslöser sind die Telefonereignisse, nicht Buttons. Die drei Fehlerfälle aus Fusion (kein Profil / nicht streamend / kein Chip) bleiben als **getrennte, sichtbare** Zustände erhalten — Flowtimer hat dafür kein `TrainErrorEvent`, sondern eine eigene Fehlerfläche. | TP-3.1, TP-4.4 |
| F-4.3 | **anpassen** | `SessionController.logSet(...)` | **B-20**: Flowtimer kennt kein Undo. Der Lernpfad und die Nachzählungs-Übernahme werden in die bestehende `logSet`-Kette eingehängt. | TP-3.4, TP-4.2 |
| F-4.4 | **anpassen** | `com.flowtimer.app.sensor.calibration.ProfileLearner` | Der Lernpfad wird aus dem ViewModel in eine eigene Klasse verschoben, weil er in Flowtimer **nach** dem Schreiben des Satzes läuft (Write-Ahead-Reihenfolge) und nicht davor. Er bekommt den geschriebenen Satz + den Trace. | TP-4.2, TP-4.3 |
| F-4.5 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCounterPanel` (neue Komponente, Fusion-Optik) | **B-21**: Fusions Rep-Hero wird **in Struktur und Optik übernommen** (s. FD-4.1): große Zahl in Poppins Bold 48 sp, Lime, tabellarisch, zählend; Wellenform darunter; Herkunftszeile darunter; Lime-Primäraktion. Umgesetzt als Komponente der Fusion-Design-Insel. | TP-4.1, TP-6.8 |
| F-4.6 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCounterHeader` | **B-21**: Fusions Kopfzeile wird in der Insel übernommen, aber **umbenannt**: das Wort Sensor bleibt in Flowtimer dem Handy-Sensor vorbehalten, der Chip heißt Zähler (s. FD-4.2). | TP-4.1, TP-6.8 |
| F-4.7 | **anpassen** | `com.flowtimer.app.ui.sensor.RecountHint`, `PlausibilityHintRow`, `CountedZeroHint` | **B-21**: Inhalt identisch, Darstellung in der Insel (Fusion-Optik); die `liveRegion`-Semantik wird unverändert übernommen (Assertive, weil die Hinweise nur bis zum Loggen gelten). | TP-4.1, TP-6.8 |
| F-4.8 | **anpassen** | `com.flowtimer.app.ui.sensor.RepSourceTracker` | **B-22**: Wörtlich portieren, inklusive der Regel „nur ein zuvor wirklich streamender Chip zählt einen Abriss". | TP-3.6, TP-6.2 |
| F-4.9 | **anpassen** | `com.flowtimer.app.ui.sensor.repsSourceOf(...)` | **B-22**: reine Funktion, portieren; wird in Flowtimer ohne `SensorConnectionState` aus Fusion, sondern mit dem Flowtimer-Zustand gespeist. | TP-3.6 |
| F-4.10 | **anpassen** | `com.flowtimer.app.ui.sensor.toHintOrNull()` | **B-21**: unverändert portieren (nur `SUSPICIOUS` sichtbar, `null` = keine Aussage); Darstellung in der Insel. | TP-4.1 |
| F-4.11 | **anpassen** | `com.flowtimer.app.ui.sensor.toSuggestionOrNull()` | **B-21**: unverändert portieren; Darstellung in der Insel. | TP-4.1 |
| F-4.12 | **anpassen** | `com.flowtimer.app.ui.sensor.SetReportText` | **B-21**: Volltext für das Diagnose-Panel, knapper Text für einen Hinweisbalken. Flowtimer hat keine Snackbar-Infrastruktur im Stage-Kontext → der Satz-Report wird als **Zeile unter dem Zähler** in der Insel angezeigt. | TP-4.1, TP-6.5 |
| F-4.13 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorErrorText` | **B-23**: `when`-Zuordnung bleibt, aber die Ziele sind `R.string.*` aus **beiden** Sprachdateien (Default Englisch, `values-de/` Deutsch). `ResourceParityTest` erzwingt die Parität. | TP-6.9 |
| F-4.14 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorIslandWaveform` | **B-21**: **1:1 in Fusion-Optik übernommen** (feste Skala 3 g, `drawWithCache`, `FloatArray`-Snapshot, Lime-Kurve) — s. FD-4.6. | TP-4.1, TP-6.8 |
| F-4.15 | **anpassen** | `com.flowtimer.app.ui.sensor.CalibrationViewModel` | **B-24**: Flowtimer-Konvention: ViewModel ohne Hilt, `viewModelScope`, Zustände als `StateFlow`. Der Controller wird mit dem **gemessenen** Parameter `sampleRateHz` erzeugt und während des Laufs nachgeführt (Fusion tut das). | TP-4.2 |
| F-4.16 | **anpassen** | `com.flowtimer.app.ui.sensor.CalibrationWizardScreen` (Fusion-Optik) | **B-21**: Wizard wird **als Ganzes in Fusion-Optik übernommen** (Stepper, Live-Signal, Review-Fakten, Stufenwiederholung, Rücksprung) — s. FD-4.3. | TP-4.2, TP-6.8 |
| F-4.17 | **übernehmen** | `com.flowtimer.app.ui.sensor.CalibrationUiError` | unverändert übernehmen. | TP-4.2 |
| F-4.18 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorUiEvent` | **B-24**: Fusion nutzt `Channel(BUFFERED)` + Snackbar. Flowtimer hat im Stage-Kontext keinen Snackbar-Host; die Ereignisse werden als **Zustandszeile** im Zählerblock dargestellt (mit `liveRegion`). | TP-4.1, TP-6.8 |
| F-4.19 | **anpassen** | `com.flowtimer.app.ui.sensor.SetLogOutcome` | **B-20**: Loggen + Haptik ja, Undo nein. Haptik nutzt die bestehende `StageHaptics` (Auswahl/Bestätigung/Meilenstein) statt Fusions `SetLogHaptics`. | TP-3.4 |
| F-4.20 | **nicht übernehmen** | — | Fusions Train-Bildschirm entfällt (Flowtimer-Bühne). | — |
| F-4.21 | **anpassen** | `com.flowtimer.app.sensor.diag.SensorTraceRecorder` | **B-25**: JSONL-Aufzeichnung von Sätzen, Rohsamples und Diagnose, **nur in debugbaren Builds** (gleiche Entscheidung wie Fusion ADR-0023). Zweck in Flowtimer: Nachweis der Abnahme-Kampagne. Format so nah wie möglich an Fusion, damit `tools/shadow_harness.py` weiter verwendbar bleibt. | TP-6.10, TP-7 |

### Ü-5 · Belegdokumente (F-5) — gelesen, nicht portiert

Die Fusion-Dokumente werden **nicht** in den Code übernommen. Sie sind die Evidenzgrundlage für die Übernahmeentscheidungen und die Abnahme. Jedes wird deshalb in Flowtimer an der Stelle **zitiert**, an der es eine Aussage stützt.

| Quell-ID | Übernahmeentscheidung | Ziel im Flowtimer | Wirkung |
|---|---|---|---|
| F-5.1 | **nicht portieren — Beleg** | `docs/ble/hardware-testplan.md` (Szenarien A1–A9, H1–H4) | Grundlage der Geräteabnahme (Welle 7). |
| F-5.2 | **nicht portieren — Beleg** | `docs/ble/adr/0014-live-zahlung-ohne-hardwarefreigabe.md` | Begründet, warum die Live-Zählung ohne Gate-11b-Freigabe eingeführt wird und welches Sicherheitsnetz gilt. |
| F-5.3 | **nicht portieren — Beleg** | `docs/ble/adr/0016-geltungsordnung.md` | Regelt, welche Punkte des Fusionsdesigns für Flowtimer nicht bindend sind. |
| F-5.4 | **nicht portieren — Beleg** | `docs/ble/adr/0017-accel-voting-nur-mit-kalibrierter-schwelle.md` | Grundlage der Kopplung `accelEnabled ↔ accelThreshold` (B-Code-6). |
| F-5.5 | **nicht portieren — Beleg** | `docs/ble/adr/0023-rohdaten-nur-in-debug-builds.md` | Grundlage der Datenschutzregel B-25. |
| F-5.6 | **nicht portieren — Beleg** | `docs/ble/adr/0028-zaehlrobustheit-und-nachzaehlung.md` | Grundlage der Schwellenherkunft und der Nachzählung (B-Code-7). |
| F-5.7 | **portieren als Spezifikation** | `docs/ble/protocol.yaml` | Byte-Spezifikation des Protokolls; B-Code-4 fordert die Kopie. |
| F-5.8 | **nicht portieren — Beleg** | `docs/ble/recherche-rep-zahlung-pro-uebung.md` | Grundlage der Erwartungshaltung je Übung (A-4). |
| F-5.9 | **nicht portieren — Beleg** | `docs/ble/kritische-befunde.md` | Historisches Review; belegt den Stand der offenen Punkte. |
| F-5.10 | **nicht portieren — Beleg** | — | Frühere Flowtimer-Integrationsentscheidungen; für diesen Umbau nur randständig relevant. |
| F-5.11 | **nicht portieren — Beleg** | — | Fusions eigener Umbauplan; Grundlage der Herkunft der portierten Entscheidungen. |
| F-5.12 | **portieren als Betriebsanleitung** | `docs/ble/golden-corpus-README.md` | Aufnahme- und Auswertungsprotokoll für die Abnahme-Kampagne. |

### Ü-5 · Bewusste Weglassungen (mit Begründung)

| Weggelassen | Begründung |
|---|---|
| Fusions `TrainScreen`, `RestConsole`, `ExerciseLibraryScreen` | Gehören zu Fusions Oberfläche, nicht zur Zählfunktion. Flowtimer hat eigene Bildschirme. |
| Fusions `DropSync`-/Musik-/Audio-Bausteine | Kein Bezug zur Zählung. |
| Fusions `health`-Bausteine (Health Connect, Puls) | Kein Bezug zur Zählung. |
| Fusions `flat_sets`-Datenmodell und `FlatSetRepository` | Flowtimer hat mit `session_sets` + `set_logs` ein anderes, bereits funktionierendes Modell. Kein Datenimport (so auch die bestehende Flowtimer-Integrationsentscheidung). |
| Fusion-`Undo` des geloggten Satzes | Flowtimer kennt kein Undo (B-20). Der Lernpfad nutzt die bestätigte Zahl, nicht eine Rücknahme. |
| Fusions `ShadowSessionRecorder` **als Produktfunktion** | Bleibt Werkzeug (B-25), nicht Teil des Nutzerflusses. |
| Fusions `core/common`-Infrastruktur (`AppResult`, `AppError`, `Clock`, `DispatcherProvider`) | Flowtimer hat keine Entsprechung; es wird die Flowtimer-Konvention verwendet (B-8). |
| Fusions `core/common/MonotonicDeadline.kt`, `core/common/datastore/ResilientDataStore.kt` | Hören nicht zur Zählung: die erste ist eine Timer-Deadline-Hilfe, die zweite eine DataStore-Robustheitshülle für die Musikbibliothek. |
| Fusions `feature/workout/ExerciseLibraryViewModel.kt` | Gehört zur Übungsbibliothek (Anlegen/Löschen von Übungen), nicht zur Zählung. Flowtimer hat eine eigene, schlankere Bibliothek. |

---

## Zielarchitektur und Verträge

### Architekturentscheidung B-1 · Modulstruktur

**Entscheidung (VORGESCHLAGEN):** Die portierte Zähllogik wird **nicht** in `:app` gelegt, sondern in ein **neues, reines JVM-Modul `:sensor-core`** — analog zu `:training-core`, das bereits als reines JVM-Subprojekt eingebunden ist.

*Begründung:*

* **BELEGT:** Fusions Zählpipeline ist ein reines JVM-Modul ohne Android-Typen (`domain/sensor/build.gradle.kts` listet nur `kotlinx.coroutines.core` plus die Kern-Module). Genau diese Trennung macht den Großteil der Fusion-Tests zu reinen JVM-Tests ohne Robolectric — der Grund, warum die Pipeline ohne Gerät überhaupt prüfbar ist.
* **BELEGT:** Flowtimer besetzt mit `:training-core` bereits das Muster „reines JVM-Subprojekt, von der App kompiliert". `settings.gradle.kts` zeigt die Einbindung in zwei Zeilen.
* **ABGELEITET:** `:app` enthält derzeit **keine** Architektur-Regelprüfung; Fusion hat mit `ModuleDependencyRulesTest` eine. Ohne Modulgrenze bliebe die Reinheit von `:sensor-core` in Flowtimer eine Konvention statt einer Struktur.

*Ausführung:*

```
settings.gradle.kts:
    include(":sensor-core")
    project(":sensor-core").projectDir = file("sensor-core")

sensor-core/build.gradle.kts:
    plugins { alias(libs.plugins.kotlin.jvm) }
    java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlin { compilerOptions { jvmTarget = JVM_17 } }
    dependencies { implementation(libs.kotlinx.coroutines.core); testImplementation(libs.junit); testImplementation(libs.truth); testImplementation(libs.kotlinx.coroutines.test) }
```

*Alternativ (wenn kein zusätzliches Modul gewünscht):* Paket `com.flowtimer.app.sensor.domain` **innerhalb** von `:app`. Funktional gleichwertig, aber ohne strukturelle Absicherung. Diese Variante ist der Rückweg, falls die Modulgrenze in der Umsetzung zu aufwendig wird; sie ändert nichts an der Architektur der Fachlogik.

### Architekturentscheidung B-2 · Paketstruktur in Flowtimer

```
app/src/main/java/com/flowtimer/app/
├── sensor/
│   ├── domain/            ← reines Kotlin, keine Android-Imports (Test: :sensor-core oder :app-unit)
│   │   ├── SensorModels.kt            (F-2.1)
│   │   ├── SensorProvider.kt          (F-2.22)
│   │   ├── SensorHealth.kt            (F-2.20)
│   │   ├── SensorErrorReason.kt       (F-2.21)
│   │   ├── SensorSampleMagnitudes.kt  (F-2.24)
│   │   ├── DeviceEvent.kt             (F-2.23)
│   │   ├── SignalChain.kt             (F-2.2)
│   │   ├── PeakDetector.kt            (F-2.3)
│   │   ├── TemplateMatcher.kt         (F-2.4)
│   │   ├── PhaseValidator.kt          (F-2.5)
│   │   ├── QualityScorer.kt           (F-2.6)
│   │   ├── RepCounter.kt              (F-2.7)
│   │   ├── ExerciseEnginePipeline.kt  (F-2.8)
│   │   ├── ZuptDetector.kt            (F-2.9)
│   │   ├── OrientationTracker.kt      (F-2.10)
│   │   ├── SampleRateEstimator.kt     (F-2.11)
│   │   ├── RepCountPlausibility.kt    (F-2.12)
│   │   ├── SetRecount.kt              (F-2.13)
│   │   ├── RecountSignal.kt           (F-2.14)
│   │   ├── SetDiagnostics.kt          (F-2.17)
│   │   ├── SetTrace.kt                (F-2.18)
│   │   ├── RepRejectionReason.kt      (F-2.19)
│   │   ├── ActiveSetController.kt     (F-2.15)
│   │   ├── ActiveSetPhase.kt          (F-2.16)
│   │   ├── CalibrationProfile.kt      (Teil aus F-2.1)
│   │   ├── CalibrationProfileRepository.kt (F-2.25)
│   │   ├── SetDiagnosticsLog.kt       (F-2.26)
│   │   └── calibration/
│   │       ├── CalibrationController.kt   (F-3.1)
│   │       ├── CalibrationSweep.kt       (F-3.2)
│   │       ├── CalibrationCounting.kt    (F-3.3)
│   │       ├── CalibrationLiveEstimator.kt (F-3.4)
│   │       ├── CalibrationRefiner.kt     (F-3.5)
│   │       ├── ProfileLearningPolicy.kt  (F-3.6)
│   │       ├── ProfileLearningEvent.kt   (F-3.7)
│   │       ├── CalibrationFailure.kt     (F-3.8)
│   │       ├── Pca.kt                   (F-3.9)
│   │       └── JacobiResult.kt          (F-3.10)
│   ├── ble/               ← Android (BLE-Stack)
│   │   ├── BleProtocolParser.kt        (F-1.1)
│   │   ├── BleSensorProvider.kt        (F-1.2)
│   │   ├── GattTransport.kt             (F-1.3)
│   │   ├── GattOperationQueue.kt        (F-1.4)
│   │   ├── MtuNegotiator.kt            (F-1.5)
│   │   ├── BatchDedupTracker.kt        (F-1.6)
│   │   ├── JitterBuffer.kt             (F-1.7)
│   │   ├── SensorSampleFanout.kt       (F-1.8)
│   │   ├── SwitchingSensorProvider.kt  (F-1.9)
│   │   ├── FakeSensorProvider.kt        (F-1.10)
│   │   ├── SensorErrorMapper.kt        (F-1.11)
│   │   └── InMemorySetDiagnosticsLog.kt (F-1.12)
│   ├── data/              ← Persistenz
│   │   ├── CalibrationProfileEntity.kt  (neu, B-11)
│   │   ├── CalibrationProfileDao.kt     (neu, B-11)
│   │   └── RoomCalibrationProfileRepository.kt (F-1.15 / F-2.25)
│   └── diag/              ← Werkzeug, nur Debug-Builds
│       └── SensorTraceRecorder.kt       (F-4.21)
└── ui/sensor/            ← Compose
    ├── RepCounterPanel.kt        (F-4.5)
    ├── SensorStatusRow.kt        (F-4.6)
    ├── SensorWaveform.kt         (F-4.14)
    ├── RepSourceTracker.kt       (F-4.8)
    ├── RepsSource.kt             (F-4.9)
    ├── PlausibilityHint.kt       (F-4.10)
    ├── RecountSuggestion.kt      (F-4.11)
    ├── SetReportText.kt          (F-4.12)
    ├── SensorErrorText.kt        (F-4.13)
    ├── SensorUiEvent.kt          (F-4.18)
    ├── CalibrationViewModel.kt   (F-4.15)
    ├── CalibrationWizardScreen.kt (F-4.16)
    └── CalibrationUiError.kt     (F-4.17)
```

### Vertrag V-1 · `SensorProvider` (Datenschicht → Verbraucher)

Der Fusion-Vertrag wird unverändert übernommen, mit zwei Anpassungen:

```kotlin
interface SensorProvider {
    val connectionState: StateFlow<SensorConnectionState>
    val samples: Flow<SensorSample>
    val deviceEvents: Flow<DeviceEvent>
    val connectedDeviceId: StateFlow<String?>
    val health: Flow<SensorHealth>

    suspend fun connect(deviceId: String?): Result<Unit>
    suspend fun disconnect()
    suspend fun startStreaming()
    suspend fun stopStreaming()
}
```

* **Vertrag:** `connect(null)` = Scan nach Advertise-Name („FlowRep", Legacy „GymTracker"); `connect(id)` = Direktverbindung. `Result<Unit>` mit `SensorFailure` statt `AppResult`.
* **Einheiten/Zeitstempel:** `SensorSample.timestampMs` ist die **Gerätezeit** in Millisekunden seit Firmware-Boot, nicht die Uhrzeit des Handys. Alle Zeitdauern im Zähler sind Geräte-Zeit; Flowtimer-Uhrzeiten (Ruhezeiten, Session-Dauer) bleiben Wanduhr/monoton wie bisher.
* **Abtastrate:** nominal 50 Hz (20 ms je Sample, v2-Garantie). Die *tatsächliche* Rate wird von `SampleRateEstimator` gemessen und an die Filter durchgereicht; die Filter dürfen **nie** auf 50 Hz festverdrahtet sein (Befund 5.1/5.3 in Fusion).

### Vertrag V-2 · `RepCounterController` (Zählung → Engine/Sitzung)

Dies ist der **einzige** neue Vertrag, den Flowtimers bestehende Schichten sehen:

```kotlin
interface RepCounterController {
    /** Zustand des Zählers: IDLE / ARMED / COUNTING / STOPPED. */
    val phase: StateFlow<ActiveSetPhase>
    /** Live gezählte Reps des laufenden Satzes. */
    val countedReps: StateFlow<Int>
    /** Signalqualität des laufenden Satzes. */
    val signalQuality: StateFlow<SignalQuality>
    /** Ergebnis des zuletzt beendeten Satzes (Herkunft, Plausibilität, Nachzählung, Diagnose). */
    val lastResult: StateFlow<RepCountResult?>

    /** Wird beim Beginn eines Satzes (Set-Grenze) aufgerufen. */
    fun onSetStarted(exerciseId: String)
    /** Wird beim Ende eines Satzes aufgerufen; liefert den Zählstand. */
    fun onSetFinished(): RepCountResult?
    /** Übungswechsel, Profilwechsel, Abbruch. */
    fun abort(reason: SetAbortReason)
}
```

* **Thread-Ownership:** `RepCounterController` lebt im **App-Scope** (`FlowtimerApp`), nicht im ViewModel-Scope. Grund: die Zählung muss weiterlaufen, wenn die Bühne verlassen oder minimiert wird (Dock), genau wie der Vordergrunddienst. Die Sample-Verarbeitung läuft **nicht** auf `Dispatchers.Main` (Fusion-RC-1); `ActiveSetController` bekommt einen `workerDispatcher` (Default `Dispatchers.Default`).
* **Zustands-Ownership:** Der Zähler besitzt **keinen** Satz-Semantik-Zustand. Er kennt `Phase`, `countedReps`, `signalQuality` und das letzte Ergebnis. Wann ein Satz beginnt und endet, entscheidet Flowtimer (`SessionController`), nicht er.
* **Idempotenz:** `onSetStarted` bei bereits laufendem Set ist ein No-op. `onSetFinished` ohne laufendes Set liefert `null`. `abort` ist idempotent.

### Vertrag V-3 · Erweiterung von `RestControl` und `TimerState`

`RestControl` ist die schmale Schnittstelle, an der `SessionController` hängt. Sie wird erweitert, **nicht** ersetzt:

```kotlin
interface RestControl {
    // … bestehende Member unverändert …

    /** Zählerstatus der laufenden Sitzung (für Anzeige und Set-Abschluss). */
    val repCounter: RepCounterView
}

interface RepCounterView {
    val phase: StateFlow<ActiveSetPhase>
    val countedReps: StateFlow<Int>
    val signalQuality: StateFlow<SignalQuality>
    val lastResult: StateFlow<RepCountResult?>
}
```

* **Warum über `RestControl` und nicht direkt über `TimerEngine`:** `SessionController` kennt heute nur `RestControl`; genau deshalb ist sein Zyklus ohne Gerät testbar. Eine zweite, schmalere Schnittstelle (`RepCounterView`) hält diese Testbarkeit auch für die Zählung.
* **`TimerState`-Erweiterung:** Flowtimers `TimerState` bleibt der Zustand der **Ruhe**; der Zählzustand kommt über `RepCounterView`. Damit bleibt `TimerState` bei seiner Bedeutung (Countdown, Satz-Zähler, Ruhe-Label) und die Trennung der Steuerungswege bleibt im Typ sichtbar.

### Vertrag V-4 · Erweiterung des Aufzeichnungsereignisses

```kotlin
data class SetCompleted(
    // … bestehende Felder …
    val reps: Int,                       // bestätigte Reps (Wert, der geloggt wird)
    val repSource: RepSource = RepSource.MANUAL,   // Herkunft der Reps
    val sensorReps: Int? = null,         // Roh-Stand des Sensors (falls vorhanden)
) : SessionEvent

enum class RepSource { MANUAL, SENSOR, SENSOR_CORRECTED, SENSOR_UNUSABLE }
```

* `MANUAL` — vom Nutzer eingetragen.
* `SENSOR` — vom Sensor gezählt und unverändert übernommen.
* `SENSOR_CORRECTED` — vom Sensor gezählt und vom Nutzer korrigiert (Ground-Truth-Regel: **nur** diese und `MANUAL` gelten als unabhängige Wahrheit).
* `SENSOR_UNUSABLE` — der Sensor lieferte 0 oder unbrauchbare Werte; **die geplanten Reps wurden geloggt** und der Zählerstand ist nicht belastbar. Dieser Fall wird nie still verschwiegen.

### Vertrag V-5 · Zeit- und Einheitenkonventionen

| Größe | Einheit | Quelle | Bemerkung |
|---|---|---|---|
| Sample-Zeitstempel | ms seit Geräte-Boot | Gerät | nicht mit der Handyuhr verrechnen |
| Accel | g | Gerät | Skala 0,001 |
| Gyro | °/s | Gerät | Skala 0,01 (v1) bzw. 0,02 (v2) |
| Rotationsachse | Einheitsvektor (3) | Kalibrierung | PCA, vorzeichenkonvention: größte Auslenkung positiv |
| Gyro-Bias | °/s (3) | Kalibrierung / ZUPT | im Ruhezustand gemessen |
| Prominenz | °/s | Pipeline | relativ zum erwarteten Peak-Level des Profils |
| Rep-Dauer | ms | Pipeline | **aus Zeitstempeln**, nie aus Sample-Anzahl |
| Schwellwert θ | °/s | Kalibrierung | direkt persistiert, keine SPK/NPK-Rekonstruktion |
| Template | 64 Normalwerte | Kalibrierung | Median über Rep-Fenster |
| Satzdauer / Ruhezeit | s (Wanduhr) | Flowtimer | unverändert (`RestTiming`) |

### Vertrag V-6 · Coroutine- und Thread-Eigenverantwortung

| Ort | Dispatcher | Begründung |
|---|---|---|
| BLE-Transport (GATT, Jitter-Tick) | App-Scope, `Dispatchers.Default` | Fusion nutzt `Dispatchers.Default`; der Jitter-Tick darf die UI nicht blockieren. |
| Sample-Pipeline (Filter, Peak, DTW, Qualität) | `workerDispatcher` des `ActiveSetController`, Default `Dispatchers.Default` | Fusion-RC-1: „CPU-lastige Verarbeitung läuft nicht auf dem Main-Thread". |
| Kalibrier-Sweep (Brute-Force) | `Dispatchers.Default` | Fusion: der Sweep rechnet sonst im `viewModelScope` auf `Main.immediate`. |
| UI-Zustandsaktualisierung | `Dispatchers.Main` | Compose-Zustände. |
| Persistenz (Room) | Room-eigener Executor | unverändert. |

---

## Getrennte Telefon- und BLE-Zustandsflüsse

Dieser Abschnitt ist die zentrale Zusicherung des Auftrags. Er zeigt, dass die beiden Erfassungspfade **getrennt** bleiben und nur an genau einer Stelle zusammentreffen.

### TF-1 · Zwei Erfassungspfade, zwei Zustände

```
                    ┌──────────────────────────────────────────────┐
                    │  PFAD A — Telefon (bestehend, unverändert)   │
   Handy abgelegt → │  MotionDetector.handlePutDown                │
                    │    → TimerEngine.onSetStarted()              │
   Handy aufgehoben→│  MotionDetector.handlePickUp                │
                    │    → TimerEngine.onSetFinished()             │
                    │    → TrainingListener.onSetCompleted(SENSOR)  │
                    │    → SessionController.logSet(SENSOR)        │
                    │    → TimerEngine.startRest(...)  ← Ruhe läuft │
                    └──────────────────────────────────────────────┘

                    ┌──────────────────────────────────────────────┐
                    │  PFAD B — BLE-Sensor (neu)                    │
   Chip streamt   → │  BleSensorProvider → JitterBuffer → Fanout   │
                    │    → ActiveSetController.onSample()          │
                    │    → ExerciseEnginePipeline.processSample()  │
                    │    → RepCounter → repCount / RepEvent         │
                    │    → countedReps (nur Anzeige + Vorschlag)   │
                    └──────────────────────────────────────────────┘
```

### TF-2 · Die einzige Berührungsstelle

PFAD A und PFAD B treffen **ausschließlich** an einer Stelle: der Reps-Zahl des zu loggenden Satzes.

```
  PFAD A liefert:  „Set ist zu Ende“  ─────────────────────┐
                                                       ├─→  SessionController.logSet(...)
  PFAD B liefert:  „11 Reps gezählt“  ────────────────────┘
```

Und dort gilt die Reihenfolge:

1. `SessionController` fragt den Zähler nach dem Stand des beendeten Satzes ab.
2. Ist ein brauchbarer Stand vorhanden (`countedReps > 0`, `signalQuality != UNRELIABLE`, Profil für Übung und Gerät vorhanden), wird er **als Vorschlag** in das Reps-Feld übernommen — sichtbar mit Herkunftszeile.
3. Der Nutzer kann den Wert **vor** dem Loggen korrigieren (dann `SENSOR_CORRECTED`).
4. Beim Loggen wird **der bestätigte Wert** geschrieben — nie der Rohstand.

### TF-3 · Invarianten (prüfbar)

| ID | Invariante | Prüfung |
|---|---|---|
| INV-1 | Kein BLE-Ereignis startet, stoppt, pausiert oder überspringt eine Ruhepause. | Kein Aufruf von `TimerEngine.startRest/pause/resume/reset` aus `sensor/`. Architekturprüfung (grepbar). |
| INV-2 | Kein BLE-Ereignis loggt einen Satz. | Einziger Aufrufer von `emitTrainingEvent(SetCompleted(...))` bleibt `SessionController`. |
| INV-3 | Kein BLE-Ereignis verändert `TimerState.phase`, `remainingSeconds`, `currentSet` oder `restTargetSeconds`. | `TimerState` bekommt keine Zählfelder; der Zählzustand lebt in `RepCounterView`. |
| INV-4 | Der Auto-Modus-Schalter (`TimerPreferences.autoMode`) wirkt **nicht** auf die BLE-Zählung und umgekehrt. | Getrennte Preference-Schlüssel; Test TP-3.7. |
| INV-5 | `RestTrigger.MANUAL` schaltet die Telefon-Sensoren ab, **nicht** den BLE-Chip. | Der BLE-Provider wird vom `RestTrigger` nicht gesteuert; Test TP-3.7. |
| INV-6 | Ohne Chip bleibt Flowtimer **vollständig bedienbar**: manuelle Sätze, alle Auswertungen, alle Einstellungen. | Test TP-3.8 (Port von Fusions `SensorOptionalBetriebTest`). |
| INV-7 | Ein Sensorabriss verwirft **nicht** den begonnenen Satz und **nicht** die Ruhe. | Abbruch des Zählers (`abort(DISCONNECT)`), Fortsetzung des Telefonpfads. Test TP-3.9. |
| INV-8 | Ein Profilwechsel mitten im Satz bricht **nur** die Zählung ab, nicht die Sitzung. | `abort(CALIBRATION_CHANGED)`; Test TP-3.10. |
| INV-9 | Fehlt die Berechtigung, ist Bluetooth aus oder der Chip nicht erreichbar, bleibt der Timer-Loop unbeeinflusst. | Test TP-3.8, TP-6.1. |

### TF-4 · Zustandsübergänge des Zählers

```
        ┌──────┐   Chip streamt + Profil vorhanden + Set beginnt
        │ IDLE │ ───────────────────────────────────────────────┐
        └──────┘                                                 ▼
                                    ┌────────┐  Set beginnt    ┌──────────┐
                                    │ ARMED  │ ───────────────▶ │ COUNTING │
                                    └────────┘                 └──────────┘
                                        │  ▲                       │  │
                          Set endet     │  │  Chip streamt nicht    │  │ Set endet
                                        ▼  │                       ▼  ▼
                                    ┌────────┐                ┌──────────┐
                                    │ STOPPED│                │  STOPPED │
                                    └────────┘                └──────────┘
                                        │                          │
                                        └──────── Set endet ────────┘
                                                    │
                                                    ▼
                                                 IDLE
```

* `ARMED` = Set läuft, Chip ist verbunden, Profil passt — aber der Chip liefert noch keine verwertbaren Daten (z. B. Filter-Einschwingzeit).
* `COUNTING` = Der Zähler liefert Reps.
* `STOPPED` = Der Satz ist beendet; das Ergebnis (Zahl, Plausibilität, Nachzählung, Diagnose) liegt in `lastResult` und wird beim nächsten `onSetStarted` gelöscht.
* Jeder Übergang außer `STOPPED → IDLE` kann auch über `abort(reason)` erfolgen; das Ergebnis wird dann **verworfen** (kein halber Zählstand).

### TF-5 · Fehler- und Abbruchmatrix

| Ereignis | Telefonpfad | BLE-Pfad | Satzloggen | Satz-Reps |
|---|---|---|---|---|
| Bluetooth aus | unberührt | `SensorErrorReason.BLUETOOTH_OFF` sichtbar | wie gewohnt (manuell oder Sensor) | geplante Reps (`SENSOR_UNUSABLE` bei aktivem Zähler) |
| Berechtigung verweigert | unberührt | `PERMISSION_DENIED` sichtbar, Chip unbenutzt | wie gewohnt | geplante Reps |
| Chip nicht gefunden | unberührt | `NOT_FOUND` | wie gewohnt | geplante Reps |
| Service/Characteristic fehlt (falsche Firmware) | unberührt | `SERVICE_MISSING` | wie gewohnt | geplante Reps |
| Verbindung bricht mitten im Satz | unberührt | `abort(DISCONNECT)`, `lastResult = null` | wie gewohnt | geplante Reps |
| Protokollfehler (falsche Version) | unberührt | `PROTOCOL` | wie gewohnt | geplante Reps |
| Lücke > 500 ms im Signal | unberührt | Zähler verwirft offenen Rep, zählt weiter, `largeGapCount++` | wie gewohnt | Zählstand mit vermerkter Lücke |
| Abweichung Plausibilität | unberührt | Hinweis „Zahl wirkt unplausibel" | wie gewohnt | Zählstand, **korrigierbar** |
| Nachzählvorschlag | unberührt | Vorschlag mit konkreter Zahl | wie gewohnt | Zählstand, **übernehmbar** |
| Gerätetaste `COUNT_PRIMARY` | unberührt | startet/stoppt **nur** den Zähler | wie gewohnt | wie oben |
| Rotation/Recreation | Sitzung läuft weiter (`SessionViewModel` überlebt die Recreation) | Zähler läuft weiter (App-Scope) | wie gewohnt | wie geschrieben |
| Activity endet / Prozess getötet | Sitzung geht in `RECOVERED` (Write-Ahead-Recovery) | Zähler weg, Chip getrennt, keine halbe Zählung | Satz wie vorher geschrieben | wie geschrieben |
| Sperrbildschirm während des Satzes | unberührt (Countdown und Sensor laufen im Vordergrunddienst) | Zählung läuft nur weiter, wenn die BLE-Verbindung und der Vordergrunddienst vom Typ `connectedDevice` halten (B-10, TP-7.15) | wie gewohnt | Zählstand, aber Signalqualität kann `DEGRADED` sein |
| Datenlücke im BLE-Stream (> 500 ms) | unberührt | Zähler verwirft den offenen Rep, zählt weiter, `largeGapCount++` | wie gewohnt | Zählstand mit vermerkter Lücke |
| Chip wird während des Satzes ausgeschaltet | unberührt | `abort(DISCONNECT)`, Ergebnis verworfen | wie gewohnt | geplante Reps (`SENSOR_UNUSABLE`) |

---

---

## Verbesserung des automatischen Zählens

Dieses Kapitel beantwortet die Frage, **was an der übernommenen Zähllogik verbessert werden kann**, damit Flowtimer Wiederholungen zuverlässiger zählt. Jeder Punkt ist am Fusion-Code verifiziert, mit Datei, Symbol und Zeilenbereich belegt, und nennt die konkrete Änderung, die in Flowtimer umzusetzen wäre.

Die Reihenfolge ist nach Wirkung sortiert, nicht nach Aufwand. Der wichtigste Punkt steht nicht zuerst, weil er zuerst Daten braucht, die noch nicht existieren.

### Grundannahme: Die Zählung ist so gut wie ihre Zeitbasis und ihre Achse

Bevor einzelne Stufen verbessert werden, muss klar sein, wo die Fehler herkommen. Die Fusion-Pipeline verarbeitet einen eindimensionalen Gyro-Signalzug:

```
Rohsamples → Bias-Abzug → Projektion auf EINE Rotationsachse
          → One-Euro-Filter → Hüllkurve → Peak-Erkennung
          → Template-Vergleich → Phasen-Prüfung → Qualitäts-Score
```

Jede Stufe sieht nur das, was die vorherigen übrig lassen. Das hat zwei Konsequenzen:

* **Ein Fehler in der Achse wirkt auf alle nachfolgenden Stufen.** Die Achse ist keine Vorstufe, sie ist der Filter, der das gesamte Signal prägt.
* **Ein Fehler in der Zeitbasis wirkt auf alle Fenster.** Refraktärzeit, Pending-Deckel, Template-Länge und Dauerberechnung sind alle aus Samplezahlen abgeleitet, die nur bei einer bekannten Rate stimmen.

Die Verbesserungen sind deshalb nach ihrem Eingriffsort sortiert: erst Achse, dann Zeit, dann die Auswertung der Stufen.

### VZ-1 · Die Rotationsachse aus dem 5er-Satz statt aus der Einzel-Rep

**Befund (BELEGT).** `CalibrationSweep.axisAnalysis` (`domain/sensor/.../calibration/CalibrationSweep.kt:118-141`) bestimmt die Rotationsachse per 3×3-PCA. Das dafür verwendete Fenster ist das **Aktivitätsfenster der Einzel-Rep** aus Stufe A:

```
126|  val schwelle = max(CalibrationThresholds.MIN_ACTIVITY_GYRO_DEG_PER_SEC, 4.0 * rest.sigmaGyro)
127|  val aktiv = gyroMag.indices.filter { gyroMag[it] > schwelle }
131|  val fenster = gyroZ.subList(i0, i1 + 1)
133|  val (axis, varianceShare) = principalAxis(fenster) ?: return null
```

`principalAxis` (`domain/sensor/.../calibration/Pca.kt:52-96`) bildet die Kovarianzmatrix dieses Fensters und nimmt den größten Eigenvektor. Eine PCA über **eine** Umdrehung liefert die Achse, in der diese *eine* Bewegung die meiste Varianz hatte. Das ist die Achse der Bewegung — nicht die Achse der *Übung*. Bei einer Übung, die im Handgelenk in wechselnden Ebenen rotiert (Schrägzug, Seilzug, Bizeps-Curls mit Neutralgriff), ist das eine Mischachse.

**Warum das alles danach verzerrt.** Die gewonnene Achse ist die Projektionsachse für die gesamte Live-Pipeline (`SignalChain.process`, `domain/sensor/.../SignalChain.kt:97`):

```
 97|  val rawGp = dx * axis[0] + dy * axis[1] + dz * axis[2]
```

Ist die Achse flach (die Bewegung hat nur 30 % ihrer Varianz in der PCA-Achse), ist die projizierte Spur flach. Dann findet `PeakDetector` (`PeakDetector.kt:186-210`) schwache Peaks, `TemplateMatcher` (`TemplateMatcher.kt:113-125`) matcht sie schlecht, und `QualityScorer` (`QualityScorer.kt:61-92`) bestraft zusätzlich die niedrige Prominenz über den ROM-Score (25 % Gewicht). **Ein Achsenfehler erzeugt damit vier unabhängige Ablehnungsgründe** — und die Diagnose zeigt `QUALITY`, nicht „Achse falsch".

**Die Verbesserung.** Die Achse über **alle** Reps des 5er-Satzes (Stufe B) bestimmen, nicht über die Einzel-Rep der Stufe A. Der 5er-Satz enthält die Variationsbreite der Übung; die PCA über alle Reps liefert die Achse, die die *Übung* dominiert, nicht die Achse eines einzelnen Durchschlags.

* **Ort:** `CalibrationSweep.axisAnalysis` — die Achse wird aus `bufB` (dem bekannten 5er-Satz) statt aus `bufA` (der Einzel-Rep) gewonnen. Die Stufenreihenfolge ändert sich dadurch nicht (Stufe A liefert weiter die Einzel-Rep-Fakten), nur die Datenquelle der Achse.
* **Voraussetzung:** Stufe B braucht bisher **keine** Achse, sondern nur `t0` (die Dauer der Einzel-Rep) als Startwert für den Sweep. Wenn die Achse erst in Stufe B gewonnen wird, braucht Stufe B einen **Anfangswert**: entweder die Achse aus Stufe A als Startwert (Sweep über beide Achsen) oder eine achsenunabhängige Vorspannung (z. B. Gyro-Magnitude) für die Peak-Positionen in Stufe B.
* **Zusatznutzen:** `axisAnalysis` berechnet bereits `varianceShare` (`CalibrationSweep.kt:139`) — den Anteil der Varianz in der PCA-Achse. Dieser Wert wird **nirgends ausgewertet**. Er ist der natürliche Qualitätsindikator der Achse: unter ~0,4 ist die Achse für diese Übung unbrauchbar, und das sollte als **sichtbarer Zustand** gemeldet werden („Achse nicht eindeutig — Kalibrierung mit anderer Bewegung"), statt still eine schlechte Achse zu liefern.

**Risiko.** Die Umstellung ändert das Verhalten der Schwelle. Deshalb gehört sie **nach** dem ersten echten Korpus (TP-7.1 ff.) und muss gegen die alte Achse verglichen werden, nicht gegen die Handzählung allein. Der Vergleich ist billig: derselbe Korpus, zwei Achsen, gleiche Zählstände.

**Aufwand.** Klein (die PCA-Funktion existiert; der Datenfluss ändert sich). Wirkung: hoch, **aber nur messbar mit Korpus**.

### VZ-2 · Die Nachzählung ohne Profilachse rechnen — echte Zweitmeinung

**Befund (BELEGT).** `SetRecount` ist im KDoc (`domain/sensor/.../SetRecount.kt:8`) als „Unabhaengige Zweitmeinung zur Live-Zaehlung" dokumentiert, und Z. 16-17 nennt vier Gründe: Nullphasen-Filter, Lückenüberbrückung, **relative** Peak-Höhe, Autokorrelations-Periode.

Der Code (`ActiveSetController.kt:371-378`) ruft aber:

```
371|  val samples = synchronized(bufferLock) { bufferedSamples.toList() }
376|  val liveCount = _countedReps.value
378|  SetRecount.count(samples, recountAxis, recountBias, liveCount, rateHz)
```

mit (`ActiveSetController.kt:214-215`):

```
214|  recountAxis = profile.rotationAxis
215|  recountBias = profile.gyroBias
```

Die Nachzählung benutzt also **dieselbe Achse und denselben Bias** wie der Live-Zähler, dessen Ergebnis sie unabhängig bestätigen soll. Die KDoc-Behauptung „unempfindlich gegen ein veraltetes Profil" (`SetRecount.kt:17`) gilt nur für die **Peak-Höhe** (die wird gegen den Median der Peaks *dieses Satzes* bewertet, nicht gegen die Kalibrierung) — die **Achse**, also das, was den Peak überhaupt erst sichtbar macht, ist weiterhin die kalibrierte.

**Die Folge.** Bei flacher Achse (VZ-1) ist die Live-Zählung blind **und** die Nachzählung blind. Beide zählen dasselbe schwache Signal mit derselben Projektion. Die Nachzählung bestätigt dann einen Fehler — und weil sie `Confidence.HIGH` melden kann (`SetRecount.kt:230-242`), kann sie sogar einen **falschen Korrekturvorschlag** erzeugen, den der Nutzer übernimmt. Das ist der teuerste denkbare Fehler: die App korrigiert sich selbst in die falsche Richtung.

**Die Verbesserung.** Die Nachzählung **achsenunabhängig** rechnen. Zwei tragfähige Wege:

| Weg | Vorgehen | Aufwand | Aussagekraft |
|---|---|---|---|
| **A · Gyro-Magnitude** | Betrag des bias-korrigierten Gyro-Vektors statt der Projektion. Verliert die Vorzeicheninformation (konzentrisch/exzentrisch), behält aber die **Periodizität** und die **Relativhöhe**. | klein | gut für die *Zahl* |
| **B · Richtung aus der Magnitude ableiten** | Aus der Magnituden-Periode und der Reihenfolge der Halbwellen die Achse **rekonstruieren** und damit sogar die Profilachse korrigieren. | mittel | gut für Zahl **und** Achse |

Weg A ist die einfache Variante: Er liefert eine unabhängige Schätzung der **Zahl**, die nicht auf derselben Achse beruht. Weg B ist die vollständige: Er macht die Nachzählung zur echten Zweitmeinung **und** liefert einen Korrekturvorschlag für die Achse selbst — das wäre die konsequente Antwort auf VZ-1, weil der Nutzer dann sieht „Analyse: 11, live: 9, Achse korrigieren?".

**Beide Wege sind im Bestand bereits angelegt:** `RecountSignal.resample` (`RecountSignal.kt:48-80`) arbeitet bereits auf einem `value: (SensorSample) -> Double`-Lambda, und `SetRecount.count` (`SetRecount.kt:57-76`) nimmt die Projektion als Parameter. Der Umbau auf eine magnitude-basierte Projektion ist damit **eine Parameteränderung, kein Neubau**. Auch `RecountSignal.estimatePeriod` (`RecountSignal.kt:109-137`) und `acceptedPeaks` (`RecountSignal.kt:148-171`) arbeiten auf einem Array und sind projektionsneutral.

**Risiko.** Gering. Die Änderung betrifft nur die Auswertung, nicht die Live-Pipeline. Und sie ist **ohne Hardware** an den synthetischen Korpus prüfbar: dort, wo die Live-Achse absichtlich verbogen wird, muss die magnitude-basierte Nachzählung den richtigen Count liefern.

**Aufwand.** Klein bis mittel. Wirkung: **hoch**, weil es die Aussagekraft des gesamten Vertrauens-Mechanismus (Plausibilitätshinweis, Nachzählvorschlag, Lernpfad-Gate) hebt.

### VZ-3 · `noTemplate` nicht als volle Korrelation bewerten

**Befund (BELEGT).** `TemplateMatcher.match` (`TemplateMatcher.kt:113-125`):

```
113|  fun match(window: List<Double>): MatchResult {
114|      if (templates.isEmpty()) return MatchResult(0.0, accepted = true, noTemplate = true)
```

Ein Satz **ohne** Template wird also als **angenommen** markiert — korrekt, es gibt keine Form, gegen die geprüft werden könnte. Der Fehler liegt in der Qualitätsbewertung. `RepCounter.decide` (`RepCounter.kt:204-232`) reicht an den Scorer:

```
227|              correlation = if (matchResult.noTemplate) 1.0 else matchResult.correlation,
```

Der Scorer rechnet daraus (`QualityScorer.kt:67`):

```
 67|      val corrScore = ((correlation + 1.0) / 2.0).coerceIn(0.0, 1.0)
```

`correlation = 1.0` → `corrScore = 1.0` → **voller Korrelations-Score (40 % des Gesamtgewichts)** für einen Satz, dessen Form **überhaupt nicht geprüft wurde**. Der Zähler belohnt eine Prüfung, die nicht stattgefunden hat.

**Warum das schadet.** Der Score entscheidet über Annahme oder Ablehnung (`QualityScorer.kt:87`, `accepted = total >= minScore` mit `minScore = 0.55`). Ein unkalibrierter Satz bekommt 40 % Punkte geschenkt und landet damit **leicht über** der Schwelle, obwohl die eigentliche Formprüfung fehlt. Die Folge ist nicht nur eine zu optimistische Zahl, sondern eine **falsche Sicherheit**: Der Satz erscheint so gut belegt wie ein kalibrierter.

**Die Verbesserung.** Bei `noTemplate` die Korrelation als **0** in die Bewertung geben (nicht als 1.0). Dann verliert der Satz 40 % und landet bei ~0,60 × Restgewicht — also **unter** der 0,55-Schwelle, sofern die anderen drei Anteile (ROM, Tempo, Symmetrie) nicht zusammen über 0,875 liegen. Praktisch: Ein unkalibrierter Satz wird als „nicht belastbar" markiert, statt mit einem Bonus durchzugehen.

* **Ort:** `RepCounter.kt:227` — eine Zeile.
* **Alternative (weicher):** Die Gewichte umverteilen (z. B. Korrelation nur gewichten, wenn ein Template existiert, und die frei werdenden 40 % auf ROM/Tempo/Symmetrie legen). Das erhält die Zählung unkalibrierter Sätze, macht sie aber ehrlich.

**Zusatznutzen.** Der Zustand „unbekannt" wird unterscheidbar von „schlecht". Das ist die Grundlage für die in T-4.5b beschriebenen Leerzustände: „kalibriert, aber schlecht" und „gar nicht kalibriert" sind zwei verschiedene Aussagen.

**Risiko.** Ändert das Verhalten unkalibrierter Sätze — also genau der Szenarien A1 der Abnahme. A1 erwartet in Fusion Rep-Diff = 0 **ohne** Profil. Mit VZ-3 würden unkalibrierte Sätze öfter abgelehnt. Das ist die **richtige** Konsequenz (die Form ist unbekannt), aber es ist eine bewusste Abweichung von Fusions A1-Erwartung und muss in der Flowtimer-Abnahme als solche festgehalten werden: A1 misst dann „Sätze mit unbekannter Form", nicht „Sätze mit korrekter Zahl".

**Aufwand.** Sehr klein (eine Zeile plus Test). Wirkung: mittel — nicht auf die *Zahl*, aber auf die *Aussagekraft* der Zahl. In einer App, die „Vorschlag mit Korrekturmöglichkeit" verspricht, ist das wesentlich.

### VZ-4 · Erwartete Symmetrie je Übung ins Profil

**Befund (BELEGT).** `PhaseValidator` (`PhaseValidator.kt:61-70`) berechnet `durationRatio = positiveCount / (positiveCount + negativeCount)` und verlangt `ratio ∈ [0,15; 0,85]`. Der Symmetrie-Anteil des Qualitätsscores (`QualityScorer.kt:78`) belohnt `ratio ≈ 0,5`:

```
 78|      val symmetryScore = (1.0 - kotlin.math.abs(durationRatio - 0.5) * 2.0).coerceIn(0.0, 1.0)
```

Damit ist **50/50 konzentrisch/exzentrisch** der implizite Sollwert — für **jede** Übung.

**Warum das für viele Übungen falsch ist.** Das Verhältnis ist eine Übungseigenschaft, kein Universalwert:

| Bewegungsbild | typisches Verhältnis | Folge bei Sollwert 0,5 |
|---|---|---|
| Pause-Rep (1 s Halte oben) | stark zugunsten konzentrisch | Symmetrie-Score ~0,3 → 4,5 % Punktabzug |
| Tempo-Training (3 s exzentrisch) | deutlich zugunsten exzentrisch | wie oben |
| Bizeps-Curls (kurz hoch, lang runter) | ~0,3–0,4 | wie oben |
| Rudern / Lat-Pulldown (Zugbewegung) | fast nur konzentrisch, kaum Rücklauf | `PhaseValidator` lehnt **ganz ab** (keine negative Phase) |

Die letzte Zeile ist der harte Fall: `PhaseValidator.kt:50-59` verlangt **beide** Halbwellen, und eine reine Zugbewegung hat keine negative Phase in der Bewegungsachse. Solche Übungen sind mit dieser Pipeline **grundsätzlich** nicht zählbar — nicht „ungünstig", sondern strukturell ausgeschlossen. Fusions eigene Recherche (`docs/research/2026-09-19-rep-counting-per-uebung.md`, Tabelle 2) weist genau dieselben Übungen als die schwierigsten aus: Barbell Row F1 0,61, Lat Pull-Down 0,63, Barbell Curl 0,66, Overhead Press 0,59 — mit der Bemerkung, dort werde **zu viel** gezählt (Precision 0,40–0,59).

**Die Verbesserung.** Die erwartete Symmetrie wird eine **Profilskala** (wie `expectedDurationMs` und `expectedProminence`):

* `CalibrationProfile` bekommt `expectedConcentricRatio: Double` (Default 0,5 für Rückwärtskompatibilität).
* Der Symmetrie-Score wird `1 - |ratio − expected| / max(expected, 1 − expected)`, also relativ zur erwarteten Verteilung statt absolut um 0,5.
* `PhaseValidator` bekommt die zulässige **Bandbreite** um den Sollwert (`ratioTolerance`, Default 0,35) statt der festen [0,15; 0,85].
* Der Lernpfad (`CalibrationRefiner`) lernt den Wert mit, indem er das beobachtete Verhältnis der bestätigten Reps als Kandidat nutzt — die Daten sind da, es fehlt nur die Verdrahtung.
* **Für reine Zugbewegungen** (keine exzentrische Phase) braucht es einen anderen Mechanismus: entweder eine Toleranz, die eine fehlende Gegenphase zulässt, **oder** die Erkennung, dass diese Übung mit diesem Chip nicht zählbar ist. Beides ist ehrlicher als der jetzige Weg (die Rep wird als „Negative Phase zu kurz" abgelehnt, ohne zu sagen, dass die Übung prinzipiell nicht zählbar ist).

**Risiko.** Mittel, weil `PhaseValidator` die Annahme der Rep trägt. Die Änderung muss gegen den Korpus validiert werden, und die A-Szenarien der Abnahme brauchen eine **Übungsauswahl**, die die schwierigen Fälle einschließt (VZ-8).

**Aufwand.** Mittel. Wirkung: hoch für genau die Übungen, an denen Fusion laut eigener Recherche scheitert.

### VZ-5 · Zeitfenster aus der gemessenen Rate statt aus einem 50-Hz-Default

**Befund (BELEGT).** `ExerciseEngineConfig.sampleRateHz` (`ExerciseEnginePipeline.kt:12`) steht auf `50.0`. `SampleRateEstimator` (`SampleRateEstimator.kt:22-112`) misst die **tatsächliche** Rate robust über den Median der Timestamps, und `ExerciseEnginePipeline.trackSampleRate` (`ExerciseEnginePipeline.kt:433-441`) reicht sie an Filter und Detektoren weiter:

```
437|      if (kotlin.math.abs(estimated - appliedSampleRateHz) < SAMPLE_RATE_UPDATE_TOLERANCE_HZ) return
439|      signalChain.updateSampleRate(estimated)
440|      repCounter.updateSampleRate(estimated)
```

**Was damit behoben ist und was nicht.** `SignalChain.updateSampleRate` (`SignalChain.kt:57-65`) reicht die Rate an die **zeitbasierten** Konstanten weiter (One-Euro-Alpha, Envelope-Decay, Madgwick-dt). Das ist richtig. Aber **nicht** an die **samplezahl-basierten** Fenster:

* `TemplateMatcher.TEMPLATE_LENGTH = 64` (`TemplateMatcher.kt:139`) — feste **Samplezahl**, kommentiert als „64 samples = 1.28 s at 50 Hz". Bei real 30 Hz sind das 2,13 s.
* `PeakDetector.refractoryMillis` (`PeakDetector.kt:69`) — wird zwar als **Zeit** geführt, aber der Auslöser ist `inRefractory` (`PeakDetector.kt:212-215`) — zeitbasiert, korrekt.
* `RepCounter.maxExtraPhaseMs` (`RepCounter.kt:174`) — zeitbasiert, korrekt.
* `CalibrationController` Stufen — Fusion hat das bereits behoben (`CalibrationController.kt:150-156`): „bei real 30 Hz sind **alle** Zeit- und Fenstergrößen um den Faktor 30/50 = 0,6 zu klein".

**Die Lücke.** `TEMPLATE_LENGTH` ist die eine verbliebene **samplezahl-basierte** Größe in der Kette, und sie ist genau die, die den Formvergleich bestimmt. Bei 30 Hz wird jedes Rep-Fenster auf 2,13 s statt 1,28 s gestreckt — und der DTW-Vergleich (`TemplateMatcher.kt:207-248`) gegen ein ebenfalls auf 64 Samples resampeltes Template toleriert eine Zeitverzerrung nur bis `DTW_BAND = 8` (≈ 12 %). Bei 60 % Streckung ist der **gesamte** Formvergleich verloren, und jede Rep fällt durch `TemplateMatcher.match` (bei aktiviertem Template) oder wird ohne Formprüfung akzeptiert (VZ-3).

**Die Verbesserung.** `TEMPLATE_LENGTH` wird zur **Zeitangabe** (`templateDurationMs`, Default 1,28 s) und zur Laufzeit in Samples umgerechnet: `length = (templateDurationMs * rateHz / 1000).roundToInt()`. Das Template wird dann auf diese Länge resampelt. Damit ist der Formvergleich ratenunabhängig.

* **Ort:** `TemplateMatcher` (Konstruktor-Parameter `templateLengthSamples` statt der Konstanten `TEMPLATE_LENGTH`), plus die Aufrufstelle in `ExerciseEnginePipeline.kt:194-201`.
* **Achtung:** `RepCounter` reicht bereits `updateSampleRate` an `peakDetector` und `accelPeakDetector` (`RepCounter.kt:395-398`), **nicht** an `templateMatcher`. Für VZ-5 muss der Template-Matcher die neue Länge kennen — entweder über `TemplateMatcher` selbst (analog zu `updateSampleRate`) oder indem `ExerciseEnginePipeline` bei jeder Ratenänderung die Templates neu resampelt.

**Risiko.** Mittel — `TemplateMatcher` wird von mehreren Stellen benutzt (`ExerciseEnginePipeline`, `CalibrationController` über `CalibrationSweep`). Ein Test muss absichern, dass bei 30 Hz und bei 50 Hz **dasselbe** Rep erkannt wird.

**Aufwand.** Klein bis mittel. Wirkung: mittel bis hoch, **nur auf Geräten mit abweichender Rate** — und genau dort schlägt die Zählung sonst am stärksten fehl.

### VZ-6 · Die Achse im Lernpfad mitlernen

**Befund (BELEGT).** `CalibrationRefiner.refine` (`CalibrationRefiner.kt:75-91`) erzeugt den Kandidaten aus genau drei gelernten Größen:

```
 77|              expectedProminence = blend(profile.expectedProminence, newProminence),
 80|                      blend(profile.expectedDurationMs, newDurationMs),
 84|                repTemplate = newTemplate ?: profile.repTemplate,
```

Gelernt werden also Prominenz, Dauer und Template. **Nicht** gelernt werden: `rotationAxis` und `detectionThreshold`.

**Warum das ein Loch ist.** Die Achse ist der Filter, der alles Weitere bestimmt (VZ-1). Wenn sie flach ist, liefert der Zähler zu wenige oder zu viele Reps, der Nutzer korrigiert, und der Lernpfad verbessert Prominenz und Dauer — an einem Signal, das auf der **falschen Achse** projiziert wird. Die Korrektur des Nutzers verbessert die Symptome, nicht die Ursache. Und `detectionThreshold` (θ) wird ebenfalls nie nachgeführt, obwohl es der Wert ist, der die Empfindlichkeit bestimmt.

**Die Verbesserung.** Der Lernpfad lernt zusätzlich:

* **`rotationAxis`:** Die Reps des bestätigten Satzes sind per Nutzerkorrektur *richtig*. Der Refiner findet diese Reps bereits (`CalibrationRefiner.detectPeaks`, Z. 194 ff.) über die **aktuelle** Achse. Für die korrigierte Achse braucht er die Rep-Positionen ohne Achsenannahme — also über den Magnitudenweg wie in VZ-2. Dann: PCA über die gyro-Vektoren an den bestätigten Rep-Positionen → neue Achse.
* **`detectionThreshold`:** Aus der Verteilung der Peak-Höhen der bestätigten Reps lässt sich eine Schwelle ableiten, die **unter** allen echten Reps liegt (z. B. `min(peakHöhe) * 0,6`) — also eine Schwelle, die diese Reps sicher erkennt, ohne so niedrig zu sein, dass Rauschen durchkommt.

**Voraussetzung.** Beides setzt VZ-2 voraus (achsenunabhängige Rep-Positionen). Die Reihenfolge ist damit: VZ-2 → VZ-6.

**Reihenfolgebegründung im Refiner (Z. 60-98).** Der Refiner prüft bereits, dass der Kandidat den bestätigten Count durch die **echte Live-Pipeline** reproduziert (`revalidates`, Z. 98 → Z. 119-159). Ein Kandidat mit neuer Achse durchläuft diese Prüfung also automatisch mit. Das Sicherheitsnetz existiert bereits — es muss nur mehr Kandidaten zulassen.

**Risiko.** Mittel bis hoch, weil die Achse das Profil insgesamt bestimmt. Absicherung: der bestehende Revalidierungs-Mechanismus plus die Revisions-Kette (`parentRevision`, Rollback bei zwei schlechten Sätzen, `ProfileLearningPolicy.ROLLBACK_STREAK = 2`).

**Aufwand.** Mittel. Wirkung: hoch, **aber erst nach VZ-1 und VZ-2**.

### VZ-7 · Accel-Schwelle aus derselben Quelle wie θ

**Befund (BELEGT).** Fusion hat den Accel-Zweikanal vollständig implementiert (`SignalChain.kt:27-29` Accel-Zweig, `RepCounter.kt:133-136` Voting, `ExerciseEngineConfig.accelEnabled`/`accelThreshold` in `ExerciseEnginePipeline.kt:51-59`) — er ist nur **aus**, weil ADR-0017 die geratene Schwelle 0,1625 als Ursache benennt. ADR-0017 hat die **richtige** Lösung definiert: die Schwelle wird in der Kalibrierung **gemessen**.

**Der Messpunkt stimmt aber nicht mit der übrigen Kalibrierung überein.** `CalibrationController.calibrateAccelThreshold` (`CalibrationController.kt:506-528`) rechnet aus `bufB` — dem **rohen** 5er-Satz:

```
511|      val deviation = accelDeviation(bufB)
513|      val half = max(1, (sampleRateHz * ACCEL_PEAK_WINDOW_S).toInt())
515|          marks.mapNotNull { mark -> … deviation.copyOfRange(start, end).max() … }
522|      val candidate = ACCEL_PEAK_FRACTION * median(peaks)
```

Die `marks` stammen zwar aus dem bekannten Satz, aber θ (`thetaFinal`) kommt aus dem **gefilterten** Sweep über `sigB` (`CalibrationSweep.kt:229-247`) — also aus einer *anderen* Signalform als die Accel-Ableitung. Zwei Parameter desselben Profils werden an zwei verschiedenen Orten und aus zwei verschiedenen Signalen bestimmt.

**Die Verbesserung.** Die Accel-Schwelle aus **denselben** `marks` und demselben Sweep-Ergebnis ableiten, aus dem auch θ kommt. Konkret: `calibrateAccelThreshold` wird nach dem Sweep aufgerufen und bekommt die `marks` des Sweeps (nicht die rohen Rep-Positionen) plus den dort gefilterten Accel-Zug. Damit gelten beide Schwellen für **dasselbe** Signal und sind konsistent.

**Wirkung.** Zwei Effekte:

1. Das Voting wird **sofort** scharf, ohne Gate 11b — die Kopplung `accelEnabled ⟺ accelThreshold > 0` (`ExerciseEnginePipeline.kt:126-128`, `require`) ist dann erfüllt, weil die Schwelle belastbar gemessen ist.
2. Die Fehlerklasse „Gyro-Peak ohne Accel-Peak" (`RepRejectionReason.ACCEL_VOTING`) verschwindet — sie entsteht bisher nur, weil der Kanal gar nicht lief.

**Risiko.** Niedrig bis mittel. Das Voting **kann** auch echte Reps verwerfen, wenn die Accel-Schwelle zu hoch liegt — genau das ist der Grund für die `require`-Kopplung. Deshalb muss die Ableitung die Trennschärfe prüfen (Fusion tut das bereits: `ACCEL_NOISE_MARGIN = 4.0`, `CalibrationController.kt:523-527`).

**Aufwand.** Klein. Wirkung: mittel, **sofort** wirksam (ohne Hardware-Abnahme, weil die Messung in der Kalibrierung passiert).

### VZ-8 · Die Abnahme um die schwierigen Übungen erweitern

**Befund (BELEGT-DOK).** Fusions eigener Hardware-Testplan (`docs/HARDWARE_TESTPLAN.md:64-76`) nutzt fünf Übungen: Bizeps-Curl, Iso-Lateral Front Lat Pulldown, Iso-Lateral Incline Press, Plate Loaded Iso-Lateral Row, Scott/Preacher Curls. Das sind **Maschinenübungen mit fester Achse**.

Fusions Recherche (`docs/research/2026-09-19-rep-counting-per-uebung.md:45-60`) nennt aber gerade die problematischen Fälle: Barbell Row (F1 0,61), Lat Pull-Down (0,63), Barbell Curl (0,66), Overhead Press (0,59) — mit Precision 0,40–0,59, also **zu viel gezählt**. Und die Lim-&-Lee-Tabelle (Z. 23-36) zeigt, dass das optimale Analysefenster je Übung zwischen 50 und 150 Samples schwankt — es gibt **keinen** globalen Wert.

**Die Verbesserung.** Zwei Dinge an der Abnahme:

1. **Die Übungsauswahl der Abnahme erweitern** um mindestens je eine Übung aus den drei Bewegungsarten: Achse fest (Maschine), Achse frei (Kurzhantel-Lat-Pulldown), Achse schnell wechselnd (Schrägzug / Seilzug). Sonst wird ein System freigegeben, das nur die Fälle kann, die Fusion bereits beherrscht.
2. **Je Übung berichten, nie aggregieren** — Fusions eigener Befund 2 (`2026-09-19-rep-counting-per-uebung.md:65`): „Ein Gesamt-Exact-Match von 100 % kann 5/5 verdecken, obwohl zwei Übungen nur 3/5 schaffen." Das ist im Testplan (TP-8) bereits festgehalten und muss in der Flowtimer-Abnahme **verbindlich** gelten, nicht nur als Empfehlung.

**Erwartungshaltung.** Die Abweichungen bei Rows, Curls, Presses sind **erwartbar**, nicht überraschend. Die Kampagne soll sie dokumentieren, nicht als Fehler behandeln. Wer das umkehrt, hält die Zählung für kaputt, obwohl sie im Rahmen der Literatur arbeitet.

**Aufwand.** Kein Code. Wirkung: entscheidend für die **Aussagekraft** der Abnahme.

### VZ-9 · Was ausdrücklich nicht geändert werden sollte

| Kandidat | Warum nicht |
|---|---|
| Gewichte im `QualityScorer` (`QualityScorer.kt:35-39`: Korrelation 40 %, ROM 25 %, Tempo 20 %, Symmetrie 15 %) ändern | Die Gewichte sind plausibel, aber **synthetisch**. Jede Änderung ohne Korpus ist blind. Erst nach dem ersten echten Korpus (VZ-10). |
| `accelEnabled` per Feature-Flag aktivieren | ADR-0017 zeigt, warum das ein Irrweg ist: die Schwelle muss gemessen sein. Erst VZ-7, dann das Gate. |
| Template-Pool vergrößern (`poolSize = 5`, `ExerciseEnginePipeline.kt:61`) | Der Pool wächst nur mit **akzeptierten** Reps. Bei falscher Zählung vergiftet er sich selbst (jeder Fehlpeak wird zum Template). Die Poolgröße ist nicht das Problem, die Zählqualität ist es. |
| `orientationTrackingEnabled = true` (Madgwick, `OrientationTracker.kt`) | Braucht Gate 11b und kostet Rechenzeit in der Echtzeit-Pipeline. Fusion hat es bewusst aus. |
| Einen KI-/Modell-Zähler einbauen | Lim & Lees eigenes Few-Shot-Neuronalverfahren liegt bei F1 **0,55–0,89** je Übung — schlechter als die kalibrierte klassische Pipeline — und bräuchte Trainingsdaten je Übung. |
| Die Zählung zur festen Größe machen (z. B. immer 8 Reps) | Widerspricht dem Auftrag und dem ehrlichen Produktversprechen. |

### VZ-10 · Die Reihenfolge der Umsetzung

**Welle A — ohne Hardware, rein analytisch. Jede Änderung ist einzeln messbar am synthetischen Korpus.**

| Nr. | Maßnahme | Ort | Wirkung | Test-ID |
|---|---|---|---|---|
| A1 | Nachzählung achsenunabhängig rechnen (VZ-2) | `SetRecount.kt`, `RecountSignal.kt` | hoch | TP-2.7, TP-6.11 |
| A2 | `noTemplate` korrekt bewerten (VZ-3) | `RepCounter.kt:227` | mittel | TP-2.9 |
| A3 | Achse aus dem 5er-Satz (VZ-1) | `CalibrationSweep.kt:118` | hoch | TP-2.10, TP-4.5 |
| A4 | `varianceShare` als Achs-Güte auswerten | `CalibrationSweep.kt:139` | mittel | TP-4.6 |

**Welle B — nach dem ersten echten Korpus (Welle 7 der Hauptplanung).**

| Nr. | Maßnahme | Ort | Wirkung | Test-ID |
|---|---|---|---|---|
| B1 | Zeitfenster aus der gemessenen Rate (VZ-5) | `TemplateMatcher.kt` | mittel–hoch | TP-2.11 |
| B2 | Symmetrie-Erwartung je Übung (VZ-4) | `PhaseValidator.kt`, `QualityScorer.kt` | hoch | TP-2.12, TP-4.7 |
| B3 | Achse und θ im Lernpfad lernen (VZ-6) | `CalibrationRefiner.kt` | hoch | TP-4.3, TP-4.8 |
| B4 | Accel-Schwelle aus derselben Quelle (VZ-7) | `CalibrationController.kt:506` | mittel | TP-4.9 |
| B5 | Abnahme-Übungen erweitern (VZ-8) | Testplan | entscheidend | TP-7.19–TP-7.22 |

**Welle C — erst mit abgesichertem Korpus:** Gewichte des `QualityScorer` gegen reale Fehlerverteilungen nachjustieren.

**Zur Reihenfolge von A1 und A3.** A1 (achsenunabhängige Nachzählung) kommt vor A3 (Achse aus dem 5er-Satz), weil A1 die Voraussetzung dafür ist, A3 überhaupt **zu bewerten**: Solange die Nachzählung dieselbe Achse benutzt, bestätigt sie einen Fehler und liefert keine unabhängige Vergleichsgröße. Mit A1 hat man einen unabhängigen Maßstab, mit dem sich A3 messen lässt, ohne jedes Mal die Handzählung zu brauchen.

**Zur Reihenfolge von A2 und dem Rest.** A2 (ehrliche Bewertung ohne Template) ist die kleinste Änderung mit der größten Wirkung auf die **Aussagekraft**: Sie verhindert, dass die App eine ungeprüfte Zahl als geprüfte darstellt. Sie kommt zuerst, weil sie unabhängig von allem anderen ist.

### VZ-11 · Was diese Verbesserungen nicht leisten

Ehrliche Grenzen, die in der Abnahme berücksichtigt werden müssen:

* **Keine Verbesserung ersetzt die Datenqualität.** Eine sauberere Schwelle auf verrauschten Daten zählt die Rauschen-Peaks mit. Die Paketverlustrate im Raum (5 % → `DEGRADED`, 20 % → `UNRELIABLE`, `SensorHealth.kt:78-85`) ist eine harte Obergrenze der Zählgüte.
* **Keine Verbesserung ersetzt die Firmware.** Die reale Batchrate (12,5 Hz bei v2, `protocol.yaml` `timing`) und die Frage v1-vs-v2-Zeitbasis (B-1) bestimmen, ob die Pipeline überhaupt das sieht, was sie zählen soll.
* **Keine Verbesserung macht aus einem Vorschlag eine Wahrheit.** Die Grundarchitektur bleibt: Die App zählt **vorschlagend**, der Nutzer bestätigt. Das ist der Grund, warum die Zählung ein Vorschlag und keine Tatsache ist — und warum `confirmedReps` die einzige unabhängige Wahrheit bleibt (D3-Regel, ADR-0014).


---

## Fusion-Design in Flowtimer: Übernahme der Oberflächensprache

**Nutzerentscheidung:** Das Fusion-Design bleibt für die neuen Funktionen maßgeblich. Dieser Abschnitt legt fest, **wie** die Fusion-Oberfläche in Flowtimer übernommen wird, ohne die beiden bestehenden Designsysteme zu vermischen.

### FD-0 · Die Lage: zwei Designsysteme, eine App

| | Fusion (`:core:designsystem`) | Flowtimer (`app/.../ui/theme`) |
|---|---|---|
| **Schrift** | Poppins (OFL, gebündelt, 400/500/700) — **eine** Familie für alles | Doto (nur Timer-Hero ≥ 36 sp) · Space Grotesk (UI) · Space Mono (Zahlen/Labels) |
| **Farbe Dark** | Grund `#141414`, Lime `#DFFF2F` (Aktion), Violett `#756FFA` (Ziele), Weiß `#F7FBFF` | OLED-Schwarz `#000000`, Weiß `#FFFFFF` (Signal), Rot `#D71921` (nur Alarm/Überzeit/Destruktiv) |
| **Farbe Light** | Weiß `#F7FBFF`, Lime-Text `#667500`, Violett-Text `#5A54D6`, Lightilac `#E7E6FB` | Paper `#F5F5F5` (Interim), `TextDisplay`/`Black` beide `#0D0E10` (Phase-17-Problem) |
| **Radien** | 12 / 16 / 20 / 28 dp | 4 (technisch) / 8 (compact) / 16 (card) / 999 (pill) |
| **Abstände** | 4/8/12/16/24/32/48/64/80/96/120 | 2/4/8/16/24/32/48/64/96 |
| **Flächen** | `FlowRepSurface` (Radius 16, `surfaceContainerLow`, 1-dp-Border 58 %) | `GlassSurface` (Backdrop-Blur, `surfaceAlpha` 0,10–0,42) + `FlowtimerCard` |
| **Aktion** | `BrandButtonPrimary` (Lime-Pille, 56 dp), `BrandButtonGhost` (Hairline) | `PrimaryButton` (weiße Pille, 56 dp), `GhostButton` (Surface-Pille, 56 dp) |
| **Bewegung** | Feder (Spring) überall, Press-Scale 0,97, `snap()` bei Reduced Motion | `FlowtimerMotion`: press/snap/smooth/expressive/theatrical |
| **Zahlendarstellung** | `CountUpText` (zählt hoch, tabellarisch) | `RollingText` (Ziffer rollt vertikal) + `AnimatedCountUp` |
| **Adaptive Größe** | `WindowWidthSizeClass.isWide` (Compact/Medium/Expanded) | `rememberIsWideLayout()` (≥ 600 dp) |
| **Reduced Motion** | `LocalReducedMotion` (CompositionLocal, App-Start) | `rememberReducedMotion()` (ContentObserver, **reaktiv**) |

Die beiden Systeme sind **beides** vollständig, **beides** getestet und **beides** in Gebrauch. Sie sind sich in der Farbsemantik sogar **gegenläufig**: Fusion reserviert Lime für die *eine primäre Aktion*; Flowtimer reserviert Weiß für das *normale Signal* und Rot für *Alarm/Überzeit/Destruktiv*.

### FD-1 · Die Designentscheidung

**Entscheidung (VORGESCHLAGEN):** Das Fusion-Design wird für die **neuen Zähler-Flächen** als **eigenständige, in sich geschlossene Design-Insel** übernommen — nicht als Umbau der bestehenden Flowtimer-Oberfläche.

Begründung:

* **Der Kern-Loop bleibt unberührt.** Fusions Visualsprache (Lime, Poppins, Karten mit 1-dp-Border) steht im Widerspruch zu Flowtimers Nothing-Contract (Weiß als Signal, Rot reserviert, Glas-Optik, Doto-Hero). Ein flächendeckender Wechsel würde den **laufenden** Phase-17-Meilenstein (v3.0) entweder umkehren oder einen Bruch erzeugen.
* **Die neuen Flächen sind genau die, für die Fusion bereits eine erprobte Lösung hat.** Fusions `SetEntryHero` (Rep-Zahl als großer Hero, Wellenform darunter, Quellenzeile, Start-/Stopp-Aktion) löst **dasselbe Problem**, das Flowtimers Zählerblock bekommt — inklusive der gefundenen Fehler (Befund 12.3: Wellenform gehört **nur** während der Zählung auf die Bühne).
* **Die Insel ist technisch sauber abgrenzbar.** Alle Fusion-Design-Bausteine, die der Zähler braucht, liegen in `:core:designsystem` und sind **frei von Feature-Kopplung** (das ist der ausdrückliche Zweck dieses Moduls: „Shared surface contract for FlowRep screens; feature modules do not set colors directly", `FlowRepComponents.kt:37`).

**Was damit ausdrücklich nicht gesagt ist:** Flowtimers bestehende Bildschirme (Bühne, Home, Verlauf, Einstellungen) behalten das Nothing-Design. Der Zählerblock ist eine Insel, die als **Gast** in der Bühne sitzt.

### FD-2 · Die Insel: eigenes Theme statt Fremd-Theme

**Problem (BELEGT).** Fusion bringt ein **komplettes Material-3-Theme** mit (`Theme.kt:176-199`): `FlowRepTheme` setzt `MaterialTheme` komplett — Farbschema, Shapes, Typografie. Das kann Flowtimer nicht übernehmen, ohne sein eigenes `FlowtimerTheme` (`FlowtimerTheme.kt:126-134`) zu verdrängen, das seinerseits `MaterialTheme` setzt. Zwei verschachtelte `MaterialTheme`-Aufrufe sind in Compose nicht vorgesehen; der innere gewinnt.

**Lösung (VORGESCHLAGEN):** Die Insel bekommt **eigenes Theme-Objekt**, das **nur** die für die Zähler-Flächen nötigen Rollen liefert — und **kein** `MaterialTheme` setzt.

```kotlin
// app/.../ui/sensor/SensorTheme.kt  (neu)
/** Rollen der Zähler-Insel. Werte entsprechen Fusion 1:1 (BELEGT: Theme.kt:21-47). */
@Immutable
data class SensorIslandColors(
    val ground: Color,        // #141414  (Fusion BrandGround)
    val surface: Color,       // #151515  (Fusion DarkSurfaceLow)
    val outline: Color,       // #353535  (Fusion DarkOutline, 58 %)
    val textPrimary: Color,   // #F7FBFF  (Fusion BrandWhite)
    val textSecondary: Color, // #B7B7B7  (Fusion DarkTextGray)
    val accent: Color,        // #DFFF2F  (Fusion BrandLime) — die eine primäre Aktion
    val onAccent: Color,      // #101010  (Fusion BrandBlack)
    val warning: Color,       // #FF6B6B  (Fusion error)
    val track: Color,         // #1D1D1D  (Fusion DarkSurfaceVariant) — Ring-Track
)
```

**Warum kein `MaterialTheme`:** Flowtimers Theme bleibt die Quelle der Wahrheit für `MaterialTheme.colorScheme` (seine M3-Rollen sind bereits an Nothing gebunden, `FlowtimerTheme.kt:54-70`). Die Insel liest **ihre** Tokens über ein `CompositionLocal` (`LocalSensorIslandColors`) und benutzt für M3-Rollen (Button, Surface, Text) **explizit** die Insel-Farben, nicht `MaterialTheme.colorScheme`.

**Konsequenz:** Die Fusions-Komponenten (`BrandButtonPrimary` etc.) können nicht **1:1** mitgenommen werden, weil sie `MaterialTheme.colorScheme` lesen. Sie werden in Flowtimer **nachgebaut** — nicht neu entworfen, sondern mit denselben Werten (Höhe 56 dp, Pill-Radius 999, Hairline-Border 1 dp, Press-Scale 0,97) und den Insel-Tokens. Das ist ein/mehrere bekanntes Muster (die Insel-Buttons sind die Fusion-Buttons mit umgeleiteten Tokens).

**Alternativ (schlechter):** `MaterialTheme` in der Insel verschachteln. Abgelehnt, weil der innere Aufruf die M3-Rollen der **restlichen** App mit Fusion-Farben versorgt, sobald ein Fusion-Theme den Scope verlässt — Compose-Themes sind nicht scopbar.

### FD-3 · Die übernommenen Bausteine

| Fusion-Baustein | Fusion-Stelle | Flowtimer-Ziel | Werte |
|---|---|---|---|
| `FlowRepSurface` | `FlowRepComponents.kt:39-56` | `SensorIslandSurface` (neu) | Radius **16 dp** (Fusion `radiusMedium`), Innenabstand **24 dp**, Fläche `surface`, 1-dp-Border `outline` @ 58 %, kein Schatten |
| `BrandButtonPrimary` | `Buttons.kt:51-75` | `SensorIslandPrimaryButton` (neu) | Lime-Fläche, schwarzer Text, **56 dp**, Pill, Press-Scale 0,97, `snap()` bei Reduced Motion |
| `BrandButtonGhost` | `Buttons.kt:79-100` | `SensorIslandGhostButton` (neu) | Keine Füllung, 1-dp-Hairline, 56 dp, Pill |
| `ProgressRing` | `ProgressRing.kt:37-110` | `SensorIslandProgressRing` (neu) | Lime-Bogen auf `track`, Ring 220 dp / 12 dp, **federanimiert** (`Spring.DampingRatioNoBouncy`, `StiffnessLow`), Excess-Bogen in `secondary` (Violett) |
| `CountUpText` | `CountUpText.kt:21-35` | `SensorIslandCountUpText` (neu) | `animateIntAsState`, 600 ms, tabellarische Ziffern, `snap()` bei Reduced Motion |
| `FlowRepTopBar` | `FlowRepComponents.kt:118-157` | `SensorIslandTopBar` (neu) | 48-dp-Zurück-Button, Titel `titleLarge`, `statusBarsPadding` |
| `FlowRepEmptyState` | `FlowRepComponents.kt:165-180` | `SensorIslandEmptyState` (neu) | Zentriert, `bodyLarge`, `textSecondary` |
| `FlowRepErrorState` | `FlowRepComponents.kt:188-213` | `SensorIslandErrorState` (neu) | Fehlerfarbe, optionale Wiederholen-Aktion, **kein** Dialog |
| `BrandIcons` | `BrandIcons.kt:12+` | `app/src/main/res/drawable/ic_sensor_*.xml` (neu) | Play, Stop, Waveform, Plus, Minus, Back, Settings |
| `BrandFontFamily` | `Type.kt:19-25` | `res/font/poppins_*.ttf` (neu, **OFL**) | Poppins 400/500/700 |
| `Spacing` | `Spacing.kt:13-25` | `SensorIslandSpacing` (neu) | 4/8/12/16/24/32/48/64 |
| `BrandShapes` | `Theme.kt:137-142` | in `SensorIslandSpacing` | small 12 / medium 20 / large 32 |
| `CategoryTints` | `BrandTokens.kt:12-25` | **entfällt** | Nur für die Musikbibliothek, nicht für den Zähler |

**Lizenzhinweis (BELEGT).** Poppins ist OFL-1.1 und laut Fusions `THIRD_PARTY_NOTICES.md` als „FREIGEGEBEN" geführt. Die Übernahme der TTF-Dateien in Flowtimer ist damit rechtlich unproblematisch, verlangt aber einen Eintrag in Flowtimers eigenem Lizenzinventar — das existiert noch nicht (Flowtimer hat keine `THIRD_PARTY_NOTICES.md`). **Das ist eine offene Pflichtaufgabe**, keine Formalie.

**Alternativ zu Poppins:** Flowtimers Space Grotesk statt Poppins verwenden. Das spart drei Font-Dateien und die Lizenzpflege, bricht aber den „Fusion-Design bleibt"-Anspruch. **Empfehlung: Poppins übernehmen** — der Auftrag sagt „Fusion Design soll beibehalten werden", und Poppins *ist* das Fusion-Design.

### FD-4 · Die Zähler-Insel: Bildschirm für Bildschirm

#### FD-4.1 · Die Bühne (WORK)

Flowtimers Bühne (`SessionScreen.kt:298-481`, `WorkView`) ist eine **dunkle OLED-Bühne** mit Übungsname, Satzzähler, `SetDots`, Gewichtskarte, Reps-Karte, PR-Abzeichen, „Satz loggen" und einer gepinnten Trust-Zone. Die Insel sitzt **zwischen** Satzzähler und Gewichtskarte.

```
┌─────────────────────────────────────────────┐
│ ←  BRUST                                    │  Flowtimer (bestehend)
│                                             │
│ Bankdrücken                                 │
│ SATZ 2 / 3            ● ● ○                │
├─────────────────────────────────────────────┤
│ ╔═════════════════════════════════════════╗ │  ← FUSION-INZEL
│ ║  ▣ SENSOR · STREAMING                   ║ │
│ ║                                         ║ │
│ ║            1 2                          ║ │  ← Live-Zahl, Poppins Bold
│ ║         (groß, 48 sp, Lime)              ║ │     tabellarisch, zählt hoch
│ ║                                         ║ │
│ ║  ▁▂▃▅▃▂▅▃▂▅▂▃▅▃▂▃▂▃▂▃▂▃▂▃▂▂▃▂▂▃▂▃▂  │ │  ← Wellenform (nur beim Zählen)
│ ║                                         ║ │
│ ║  AUTO · SENSOR KALIBRIERT                ║ │  ← Quellenzeile
│ ║                                         ║ │
│ ║  [          STOPP          ]             ║ │  ← Lime-Primäraktion
│ ╚═════════════════════════════════════════╝ │
├─────────────────────────────────────────────┤
│  GEWICHT                          kg         │  Flowtimer (bestehend)
│  REPS                          REPS        │
│  [ PR 92,5 kg ]                            │
│                                             │
│  [        SATZ LOGGEN        ]             │  Flowtimer (bestehend)
└─────────────────────────────────────────────┘
```

**Fusions Original als Vergleich** (`SetEntryHero.kt:459-617`): `FlowRepSurface` als Rahmen, darin Übungsname, Gewichtseingabe, dann der Rep-Hero (`RepHeroSection`, Z. 626-695) mit der großen Zahl, der Wellenform darunter (Z. 546-549), den Hinweisen (Z. 557-569) und der Primäraktion (Z. 573-579). Fusions `LiveCountHero` (Z. 703-727) zeigt die Zahl in `displayMedium` (36 sp) mit `liveRegion = Polite`.

**Übernommene Struktur, angepasste Werte:**

| Element | Fusion | Flowtimer-Insel | Begründung |
|---|---|---|---|
| Rahmen | `FlowRepSurface` | `SensorIslandSurface` (Radius 16, Padding 24) | Fusion-Muster |
| Statuszeile | `SensorHeaderRow` (`SetEntryHero.kt:332-423`) | Teil der Insel: Chip-Zustand, Signalqualität, Fehler | Fusion-Muster, aber kompakter (Flowtimer-Bühne ist schmal) |
| Live-Zahl | `LiveCountHero`, 36 sp Bold | **48 sp** (Fusion `displayLarge`) | Auf der Flowtimer-Bühne ist Platz; 48 sp = Fusions Hero-Niveau |
| Zahlstil | Poppins Bold, tabellarisch | Poppins Bold, tabellarisch, **Lime** | Fusion |
| Wellenform | `SensorWaveform` (`SensorWaveform.kt:43-108`), feste Skala 3 g | identisch | Fusion; **nur während `COUNTING`** (Fusion-Befund 12.3) |
| Herkunftszeile | `RepSourceLine` (`SetEntryHero.kt:798-844`) | identisch, deutsche Fassung | Fusion; Wortlaut siehe T-4.2 |
| Hinweise | `PlausibilityHintRow` (Z. 179-196), `RecountSuggestionRow` (Z. 204-228), `CountedZeroHint` (Z. 312-323) | identisch | Fusion; `liveRegion = Assertive` |
| Aktion | `BrandButtonPrimary` „Stopp" | `SensorIslandPrimaryButton` | Fusion |
| Start-Aktion | `LiveCountStartRow` (Z. 746-790) | Grundzustand der Insel | Fusion: **immer sichtbar**, auch ohne Chip (mit Grund) |
| Geräte-Zustand | Fusion `SensorHeaderRow` | Flowtimer-Umbenennung | „SENSOR" ist in Fusion der Chip; in Flowtimer ist „Sensor" bereits der **Handy**-Sensor |

#### FD-4.2 · Der entscheidende Konflikt: „Sensor" heißt in beiden Apps etwas anderes

**Befund (BELEGT).** Flowtimers Einstellungen haben bereits einen Block „Bewegungserkennung" mit der Zeile „Sensor diagnostics" (`SettingsScreen.kt:233-272`) — das ist der **Handy**-Sensor. In Fusion ist „Sensor" ausschließlich der **Chip** (`SensorHeaderRow`, `SensorErrorReason`, `calibration`).

**Folge:** „SENSOR GETRENNT" wäre in Flowtimer mehrdeutig — meint es das Handy (Ablegen/Aufheben) oder den Chip? Das ist keine Kosmetik: Der Nutzer muss beim Training **beide** im Blick haben, weil sie **verschiedene** Dinge bedeuten.

**Lösung (VORGESCHLAGEN):** Die Chip-Terminologie wird durchgängig umbenannt, sodass keine Verwechslung möglich ist:

| Fusion | Flowtimer-Insel | Deutsch | Englisch (Default) |
|---|---|---|---|
| `SensorHeaderRow` | `RepCounterHeader` | `WIEDERHOLUNGSZÄHLER` | `REP COUNTER` |
| `SensorErrorReason` | `RepCounterErrorReason` | `Zähler` | `Counter` |
| `sensor_connect` | `rep_counter_connect` | `Zähler verbinden` | `Connect counter` |
| `sensor_status_streaming` | `rep_counter_streaming` | `Zähler läuft` | `Counter streaming` |
| `live_count_start` | `rep_counter_start` | `Zählen starten` | `Start counting` |
| `live_count_stop` | `rep_counter_stop` | `Zählen stoppen` | `Stop counting` |
| `reps_source_auto` | `rep_source_auto` | `AUTO` | `AUTO` |
| `reps_source_corrected` | `rep_source_corrected` | `MANUELL KORRIGIERT` | `MANUAL CORRECTED` |
| `reps_source_manual` | `rep_source_manual` | `MANUELL` | `MANUAL` |
| `reps_source_disconnected` | `rep_source_disconnected` | `ZÄHLER GETRENNT — REPS PER +/- WEITER` | `COUNTER DISCONNECTED — KEEP USING +/-` |
| `calibration_title` | `rep_calibration_title` | `Zähler kalibrieren` | `Calibrate counter` |

**Grundsatz:** Das Wort „Sensor" bleibt in Flowtimer **dem Handy-Sensor** vorbehalten. Für den Chip gilt durchgängig „Zähler" bzw. „Wiederholungszähler". Das ist die einzige Stelle, an der Fusions Benennung bewusst **nicht** übernommen wird — und sie wird deshalb im Code als Umbenennung geführt, nicht als stille Anpassung.

#### FD-4.3 · Der Kalibrier-Wizard

Fusion hat einen vollständigen 5-Stufen-Wizard (`CalibrationWizardScreen.kt:70-195`): Stepper, Live-Signal, Review-Fakten, Stufenwiederholung, Rücksprung. Er ist in Fusions Visualsprache gebaut.

**Übernahme:** Der Wizard wird **als Ganzes** in der Insel realisiert — er ist ein **eigener Bildschirm**, kein Bestandteil der Bühne, und sein Layout enthält keine Flowtimer-Elemente. Das ist der Fall, in dem die Fusion-Übernahme am wenigsten Konflikt erzeugt.

| Element | Fusion | Flowtimer-Insel |
|---|---|---|
| TopBar | `FlowRepTopBar` | `SensorIslandTopBar` (48-dp-Back, Titel `titleLarge`) |
| Stepper | `WizardStepper` (Z. 225-297), 5 Stufen mit Häkchen | identisch, deutsche Stufenbezeichnungen |
| Karten-Container | M3 `Card` + `surfaceVariant` | `SensorIslandSurface` |
| Live-Signal | `SensorWaveform` | identisch (feste Skala) |
| Review-Fakten | `ReviewStageBody` (Z. 387-497) | identisch |
| Aktionen | `WizardControls` (Z. 502-585) | `SensorIslandPrimaryButton` + `SensorIslandGhostButton` |
| Fehler | `calibrationErrorText` (Z. 611) | `SensorIslandErrorState` (kein Dialog) |

**Die fünf Stufen** (Fusion `CalibrationController.Stage`, `CalibrationController.kt:159`): `REST` → `SINGLE_REP` → `KNOWN_SET` → `SLOW_SET` → `REVIEW`. Deutsche Bezeichnungen: `RUHE` → `1 WIEDERHOLUNG` → `5 WIEDERHOLUNGEN` → `3 LANGSAME WIEDERHOLUNGEN` → `ÜBERPRÜFEN`.

**Ein Detail, das übernommen werden muss.** Fusion erlaubt im Review den **Rücksprung** auf eine frühere Stufe (`redoFrom`, `CalibrationController.kt:280-280`, `CalibrationViewModel.kt:255-259`). Das ist kein Luxus: Wenn der 5er-Satz misslingt, muss der Nutzer nicht die Ruhe- und Einzel-Rep-Phase wiederholen. In Flowtimer wird das übernommen.

#### FD-4.4 · Die Einstellungen

Flowtimers Einstellungen (`SettingsScreen.kt:76-567`) sind **Nothing-Design**: `SettingsCard` (Surface), `SettingsSectionLabel` (bodyStrong + `heading()`-Semantik), `SettingsToggle`, `SettingsActionButton` (Segmented-Optik), `SensitivitySelector`, `MinSetDurationSelector`.

**Entscheidung (VORGESCHLAGEN):** Der Chip-Bereich wird **im Flowtimer-Stil** belassen (nicht in der Insel), und zwar aus zwei Gründen:

1. Die Einstellungen sind ein **durchgehender Bildschirm** mit sieben Blöcken. Ein Style-Bruch mitten darin (Lime-Button, Poppins) wäre ein Bruch **im Bildschirm**, nicht zwischen Bildschirmen.
2. Fusions Einstellungen (`SettingsScreen.kt` in `:feature:settings`) enthalten **keine** chip-spezifischen Blöcke außer dem Diagnose-Panel — es gibt also **nichts** zu übernehmen, was der Fusion-Stil verlangen würde.

**Was übernommen wird, ist die Information, nicht die Optik:**

| Zeile | Inhalt | Fusion-Quelle |
|---|---|---|
| „Wiederholungszähler" (Block-Überschrift) | — | neu |
| Status | Geräte-Kürzel, Zustand, Signalqualität | `SensorHeaderRow` (Z. 332-423) |
| „Verbinden" / „Trennen" | `PrimaryButton` / `GhostButton` | `SensorHeaderRow` |
| „Berechtigung erteilen" | erscheint nur bei fehlender `BLUETOOTH_SCAN` | neu (Fusion fragt nicht aktiv) |
| „Kalibrierungen verwalten" | Liste Übung → Status; Rücksprung auf Vorversion | `CalibrationProfileRepository.rollback` |
| „Diagnose" | letzter Satz-Report | `SetReportText.format` (Z. 32-54) |

**Der Diagnose-Report** ist der eine Ort, an dem Fusions **Text** (nicht Optik) übernommen wird: `SetReportText.format` erzeugt „12 erkannt · Rate 51,3 Hz · 2 Aussetzer · 4 ZuPT · 3 abgelehnt (Beschleunigung 2, Template 1)". Fusion hat daneben `formatConcise` (Z. 91-97), das nur die Aussetzer nennt — mit der Begründung, dass die übrigen Angaben für den Trainierenden **keine** handlungsrelevante Information sind. **Für Flowtimer gilt dieselbe Entscheidung:** In der Bühne erscheint nur die knappe Form („2 Aussetzer"), im Einstellungs-Diagnosepanel die volle.

#### FD-4.5 · Der Verlauf

Fusion hat **keine** eigene Rep-Herkunftsdarstellung im Verlauf — die Herkunft ist eine Eigenschaft des Live-Heros, nicht der Historie.

**Für Flowtimer ist das eine offene Designfrage.** Zwei Ansätze:

| Ansatz | Darstellung | Für | Gegen |
|---|---|---|---|
| **A · Herkunft im Satz-Report** | Jede Satzzeile im Session-Detail bekommt ein kleines Label (`AUTO` / `KORRIGIERT`) neben dem Trigger (`SENSOR`/`MANUAL`) | Sichtbarkeit ohne zusätzliche Aggregate | Jede Zeile bekommt zwei Labels — visuell dicht |
| **B · nur im Detail-Dialog** | Die Satzzeile bleibt unverändert; die Herkunft erscheint erst, wenn die Zeile geöffnet wird | Ruhe in der Liste | Der Nutzer bemerkt falsche Zahlen erst zu spät |

**Empfehlung: A, aber sparsam.** Das Label erscheint **nur** bei `SENSOR` und `SENSOR_CORRECTED` — nie bei `MANUAL` (der Normalfall). Damit bekommt die Mehrheit der Sätze (manuell) **kein** zusätzliches Label, und die Ausnahme fällt auf. Genau diese Logik hatte das Dokument in T-4.3 bereits für den Nothing-Entwurf festgehalten; sie bleibt unter Fusion-Optik gültig.

**Zur Farbe:** Das Herkunftslabel ist **kein** Signal und **kein** Alarm. Es bekommt `textSecondary`, nicht Lime und nicht Rot. Lime bleibt der primären Aktion vorbehalten, Rot dem Alarm — beides nach Fusion **und** nach Flowtimers Nothing-Vertrag.

#### FD-4.6 · Der Sensor-Wellenform-Component

Fusions `SensorWaveform` (`SensorWaveform.kt:43-108`) ist ein 108-Zeilen-Component mit drei Eigenschaften, die **übertragen werden müssen**:

1. **Feste Skala** (0–3 g, `WAVEFORM_MAX_G`): Ohne feste Skala sieht Ruhe genauso groß aus wie eine Wiederholung. Fusions eigener Kommentar nennt das „visuell irreführend".
2. **`drawWithCache`**: Der Pfad wird nur bei neuen Samples neu gebaut, nicht je Frame.
3. **`FloatArray`-Snapshot** statt einer Liste: Bei 50 Hz wären 50 Boxed-Floats pro Sekunde sonst eine Dauerkostenquelle (Fusion-Befund P1-Fix, `TrainViewModel.kt:1055-1093`).

**Übernahme als `SensorIslandWaveform`** mit identischen Werten. **Woher die Daten kommen:** Flowtimer braucht denselben Ringpuffer-Mechanismus wie Fusion (`TrainViewModel.pushWaveformSample`, Z. 1079-1093): `FloatArray` als Ring, Snapshot im Frame-Takt (`WAVEFORM_PUBLISH_INTERVAL_MS = 33`, ~30 Bilder/s). Fusions 200-Values-Fenster entsprechen 4 s bei 50 Hz.

### FD-5 · Was **nicht** übernommen wird und warum

| Fusion-Element | Grund |
|---|---|
| `FlowRepTopBar` imitiert den **Statusleisten-Padding** | Flowtimers Bühne hat keine Statusleiste (Vollbild, `statusBarsPadding` entfällt dort) — Fusion-TopBar wird für den Wizard gebraucht, dort ist es korrekt |
| `AccentColor` (Lime \| Blau, `Theme.kt:56-68`) | Flowtimer hat **keine** wählbare Akzentfarbe; der Nothing-Contract hat **eine** Signalfarbe (Weiß). Ein zweites Akzent-Farbsystem neben der Insel wäre eine dritte Farblogik. Die Insel nutzt **fest** Lime. |
| `CategoryTints` (12 Farben, `BrandTokens.kt:12-25`) | Musikbibliothek, nicht Zähler |
| `MaterialExpressiveTheme` | Fusion merkt selbst an: „MaterialExpressiveTheme ist öffentlich erst ab material3 1.5.0 stabil verfügbar" (`Theme.kt:167-173`). Flowtimer nutzt **stabile** Material-Versionen (Projektregel) — also **kein** Expressive. Die Insel nutzt Fusions **Feder**-Sprache direkt (`spring`, `snap`), nicht die M3-Expressive-API. |
| `CoverArt*`, `MiniPlayer`, Bento-Dashboard | Musikbereich |
| Fusions `App`-Shell (4 Tabs, MiniPlayer) | Flowtimer hat eine eigene Shell (`AppTab.kt:87-372`) |
| Fusions Navigation | Flowtimer navigiert über `AppTab`-Zustand, nicht `navigation-compose` |

### FD-6 · Barrierefreiheit der Insel

Fusions Accessibility-Prüfungen werden **übernommen**, weil sie bereits die richtigen Fragen stellen:

| Regel | Fusion-Beleg | Umsetzung in der Insel |
|---|---|---|
| Touch-Ziele 48 dp | `Spacing.touchTarget = 48` (`Spacing.kt:24`) | Alle Aktionen ≥ 48 dp; `primaryControlHeight = 56` (`Spacing.kt:25`) |
| `contentDescription` an Icon-Buttons | `FlowRepIconButton` (Z. 60-78), `FlowRepTopBar` (Z. 133-141) | identisch |
| Live-Region für die Zählzahl | `LiveCountHero` (Z. 717-724), `liveRegion = Polite` | identisch — jede Rep wird angesagt, ohne den Fokus zu klauen |
| Assertive Live-Region für Hinweise | `PlausibilityHintRow` (Z. 191-195), `RecountSuggestionRow` (Z. 218-223) | identisch, mit Begründung: die Hinweise gelten nur bis zum Loggen |
| Ganzer Satz statt Zahlenkolonne | Fusion C5/T-8 (`RestConsole.kt:259-272`, Z. 276-278) | Die Zählzahl wird als „11 Wiederholungen" vorgelesen, nicht als „1 1" |
| `stateDescription` statt `contentDescription` bei der Zahl | `RestConsole.kt:288-292` | Für den Live-Zähler: `contentDescription` (der Wert ändert sich fortlaufend), `stateDescription` nur für feste Werte |
| Reduced Motion | `LocalReducedMotion` (`ReducedMotion.kt:20`) | **Flowtimers reaktive Variante** (`rememberReducedMotion`, `FlowtimerMotion.kt:77-102`) verwenden: Fusion liest den Wert einmal beim App-Start, Flowtimer beobachtet die Einstellung live. Das ist die **bessere** Variante und wird übernommen. |
| Kein Dialog für Fehler | `FlowRepErrorState` (Z. 188-213) | identisch |
| Tabellarische Ziffern | `Type.kt:30` (`tnum`), `CountUpText` | übernommen |

**Kontrastprüfung (Fusions eigene Vorgabe).** Fusion prüft seine Palette in `ThemeColorSnapshotTest`. Für die Insel in Flowtimer sind die relevanten Paare:

| Paar | Wert | Kontrast | Bewertung |
|---|---|---|---|
| Lime `#DFFF2F` auf `#141414` | — | ~14:1 | AAA — als Aktionsfläche mit schwarzem Text |
| Schwarz `#101010` auf Lime | — | ~14:1 | AAA — Primäraktions-Text |
| Weiß `#F7FBFF` auf `#141414` | — | ~18:1 | AAA — Haupttext |
| `#B7B7B7` auf `#141414` | — | ~8,5:1 | AAA — Sekundärtext |
| Lime als **Text** auf `#141414` | — | ~14:1 | AAA |
| Lime als Text auf Weiß (Light-Mode) | `#667500` (Fusion `BrandLimeTextLight`, `Theme.kt:31`) | ~5,2:1 | AA |
| Violett `#756FFA` auf `#141414` | — | ~4,6:1 | AA — nur für den Excess-Bogen des Rings, nie für Text |

**Der Light-Mode der Insel.** Fusion hat eine eigene helle Palette (`LightColors`, `Theme.kt:83-106`) mit Lime-Flächen und abgedunkelten Text-Tönen. Flowtimers Light-Mode ist Phase 21 (noch nicht final, `FlowtimerColors.kt:110-131` — aktuell **Interim-Werte**, und `TextDisplay`/`Black` sind dort beide `#0D0E10`). **Konsequenz:** Die Insel bekommt einen **eigenen Light-Mode** mit Fusions hellen Werten (Weiß `#F7FBFF` als Ground, Lime als Aktionsfläche, Lime-Text `#667500`), **unabhängig** von Flowtimers noch nicht finalisierter Light-Palette. Grund: Der Nothing-Light-Contract wird in Phase 21 festgelegt; die Insel darf darauf nicht warten, und sie soll in sich geschlossen stimmig sein.

Das ist eine bewusste Doppelung: Flowtimer hat dann **zwei** Light-Paletten. Sie ist vertretbar, weil (a) die Insel eigenständig ist, (b) Fusions hellen Werte bereits **kontrastgeprüft** sind (`BrandLimeTextLight` existiert genau dafür, `Theme.kt:26-31`), und (c) die Alternative — die Insel in Flowtimers Interim-Light zu setzen — **sichtbar kaputt** wäre (Lime auf `#F5F5F5` ohne abgedunkelten Text-Ton).

### FD-7 · Die Abhängigkeiten der Insel

| Abhängigkeit | Art | Wirkung |
|---|---|---|
| Poppins-TTF (3 Dateien, OFL) | neue Ressourcen | Lizenzinventar-Entry nötig |
| `ic_sensor_*.xml` (5–7 Drawables) | neue Ressourcen | Flowtimer hat `ic_zap`, `ic_timer` — evtl. wiederverwendbar |
| `SensorIslandColors` + `CompositionLocal` | neue Datei | keine Flowtimer-Änderung |
| `SensorIslandSpacing` | neue Datei | keine Flowtimer-Änderung |
| `LocalSensorIslandColors` | neue Datei | prozedural in `AppTab`/`SessionScreen` gesetzt |
| 3 UI-Buttons + Surface + Ring + CountUp + TopBar + Empty + Error + Waveform | neue Dateien in `ui/sensor/` | keine Flowtimer-Änderung |
| **Flowtimer-Änderungen:** `SessionScreen.kt` (Insel einhängen), `AppTab.kt` (Island-Provider), `SettingsScreen.kt` (Block), `ExerciseDetailScreen.kt` (Kalibriereinstieg), `HistoryScreen`/`SessionDetailScreen` (Herkunftslabel), `strings.xml` ×2 | **Add** | klein |
| **`Theme.kt`-Berührung:** keine | — | Flowtimers `FlowtimerTheme` bleibt unangetastet |

### FD-8 · Die Reihenfolge der UI-Arbeit

| Schritt | Inhalt | Abhängigkeit |
|---|---|---|
| **U1** | Insel-Theme + Spacing + Farben + `CompositionLocal` | keine |
| **U2** | Insel-Komponenten (Surface, Buttons, Ring, CountUp, TopBar, Empty, Error, Waveform) | U1 |
| **U3** | Poppins + Drawables ins Projekt | U1 |
| **U4** | Bühne: Insel als Block einhängen, Reps-Vorbelegung, Quellenzeile | U2, U3, + Backend (V-3, V-4) |
| **U5** | Kalibrier-Wizard als Overlay | U2, U3, + Backend (Welle 3) |
| **U6** | Einstellungen: Chip-Block (Flowtimer-Optik, Fusion-Inhalt) | U2 |
| **U7** | Übungsdetail: Kalibriereinstieg | U2 |
| **U8** | Verlauf: Herkunftslabel (Ansatz A) | Backend (Welle 4) |
| **U9** | Accessibility-Prüfung der Insel (TalkBack, 200 % Font, Kontraste, Reduced Motion) | U2–U8 |
| **U10** | Lizenzinventar-Entry für Poppins | U3 |

**Zu U4 (Reihenfolge innerhalb der Bühne).** Die Insel kommt **oberhalb** der Gewichtskarte, weil die Reihenfolge dem Arbeitsfluss folgt: erst zählen, dann Gewicht bestätigen, dann loggen. Die Fusions-Reihenfolge (Gewicht oben, Rep-Hero darunter) ist für Fusion richtig, weil dort **das Gewicht** vorab eingestellt wird; in Flowtimer wird das Gewicht **nach** dem Satz eingetragen (Prefill aus dem letzten Satz), der Rep-Zähler ist die **Live**-Information.

**Zu U9.** Die Accessibility-Prüfung ist **ein eigener Schritt**, nicht Teil von U4: Fusions `ComponentScreenshotsTest` und `ThemeColorSnapshotTest` haben die entsprechenden Prüfungen bereits. Flowtimer hat mit `ComponentGalleryUiTest` (`ComponentGalleryUiTest.kt:75-270`) bereits ein Gerüst für Dark/Light × 100 %/200 % Fontskala + 48-dp-Prüfung. Die Insel-Komponenten werden dort **als Galerie-Einträge** aufgenommen — das ist der bestehende Weg, keine neue Testinfrastruktur.

### FD-9 · Die ehrliche Grenze dieser Designentscheidung

Diese Insel-Lösung ist **eine** von drei möglichen Antworten auf „Fusion Design soll beibehalten werden":

| Option | Beschreibung | Bewertung |
|---|---|---|
| **I · Insel (empfohlen)** | Chip-Flächen in Fusion-Optik, Rest in Nothing-Optik | Zwei Designsysteme in einer App — sichtbar an der Grenze, aber jedes in sich stimmig. **Vom Nutzer so entschieden.** |
| **II · Fusion-Design für die ganze App** | Poppins/Lime/Border-Karten ersetzen Nothing komplett | Widerspricht dem laufenden Meilenstein v3.0 und dem Nothing-Contract (Doto-Timer, Weiß-Signal, Rot-Reservierung, Glas). Sehr großer Umbau, ~78 Dateien. |
| **III · Fusion-Optik ohne eigene Insel** | Fusions Bausteine in Flowtimers Theme einhängen, Farben auf Nothing umbiegen | Ergibt Fusion-*Struktur* mit Nothing-*Farben* — die „Fusions Optik" ist dann nur noch das Layout, nicht das Design. Widerspricht der Entscheidung. |

Die Empfehlung bleibt I, weil sie die Nutzerentscheidung („Fusion Design beibehalten") für **genau die Flächen** umsetzt, die neu entstehen, und den **fertigen** Nothing-Umbau (Phase 17, in Arbeit) nicht zerstört. Wenn Option II gewünscht ist, ist das eine **eigene, große Entscheidung** — sie gehört dann in die Roadmap, nicht in diesen Umbau.


## Integration in die aktuelle Nothing-UI

### T-4.1 · Bühne (WORK-Ansicht)

Die bestehende WORK-Ansicht der Bühne zeigt Übung, Satzzähler, Gewicht, Reps, PR-Abzeichen und „Satz loggen". Der Zählerblock wird **oberhalb** der Reps-Karte eingefügt, damit die Reps-Karte ihre Rolle als „Wert eingeben/bestätigen" behält.

**Aufbau (von oben nach unten):**

1. **Kopf:** Übungsname, Satzzähler, `SetDots` — unverändert.
2. **Zählerblock (neu, nur sichtbar, wenn ein Chip verbunden ist oder war):**
   * Zeile 1: Status (`LABEL`, Mono, `TextSecondary`): `SENSOR VERBUNDEN` / `SENSOR GETRENNT` / `KEIN SENSOR` / `KEINE KALIBRIERUNG`.
   * Zeile 2: Die **Live-Zahl** — groß, in der bestehenden Zahlrolle (siehe T-4.7), weiß. Steht auf `0`, solange nicht gezählt wird; in dem Fall wird stattdessen der geplante Wert in `TextSecondary` gezeigt, damit die Zahl nicht als „null Reps" missverstanden wird.
   * Zeile 3: **Herkunftszeile** (`LABEL`, Mono, `TextSecondary`): `AUTO` / `MANUELL KORRIGIERT` / `MANUELL` / `SENSOR GETRENNT` — wortgleich zu Fusions Semantik, neu formuliert für Deutsch.
   * Zeile 4: **Wellenform** — nur während `COUNTING` und nur wenn das Signal lebt (Fusion-Befund 12.3: eine bewegte Anzeige an der falschen Stelle zieht den Blick von der Eingabe weg).
   * Zeile 5: **Hinweise** (Plausibilität, Nachzählvorschlag, Null-Reps-Fall, Satz-Report) — je höchstens einer zur Zeit, Priorität: Nachzählvorschlag > Plausibilität > Null-Reps > Report.
3. **Gewichtskarte** — unverändert.
4. **Reps-Karte** — unverändert, **aber**: der Vorschlag aus dem Sensor wird als Vorbelegung eingesetzt, sichtbar über die Herkunftszeile.
5. **PR-Abzeichen, „Satz loggen", Trust-Zone** — unverändert.

**Regeln (Nothing-Vertrag):**

* Weiß (`TextDisplay`) ist das normale Signal. Der Zählerwert ist **weiß**, auch bei „Sensor getrennt" — ein Fehler ist **kein** Signal, sondern eine **Zustandsangabe**, und steht als solche in `TextSecondary`.
* `#D71921` (`InterruptRed`) bleibt **ausschließlich** für Alarm, Überzeit und destruktive Aktionen. Auch ein Zählerfehler bekommt **kein** Rot — das wäre eine Verletzung der Farbrollen.
* Der Zählerblock sitzt auf `FlowtimerColors.Black` (die Bühne bleibt OLED-Schwarz) und benutzt **keine** neue Fläche. Wo eine Fläche nötig ist (Statuszeile), wird `GlassSurface` mit der vorhandenen `surfaceAlpha = 0.10f` der Bühne verwendet.
* Keine Farbverläufe, keine Schatten, keine dekorativen Raster.

### T-4.2 · Herkunftszeile

Die Herkunft ist eine **Textzeile**, keine Farbe und kein Abzeichen. Wortlaut (Deutsch, `values-de/`; Default Englisch in `values/`):

| Zustand | Deutsch | Englisch (Default) |
|---|---|---|
| gezählt, unverändert | `AUTO` | `AUTO` |
| gezählt, korrigiert | `MANUELL KORRIGIERT` | `MANUAL CORRECTED` |
| von Hand eingetragen | `MANUELL` | `MANUAL` |
| Chip während des Satzes abgerissen | `SENSOR GETRENNT — REPS PER +/- WEITER` | `SENSOR DISCONNECTED — KEEP USING +/-` |

Die letzte Zeile nennt die **Handlung**, weil Fusion dort den teuersten Fehlermodus gefunden hat: der Nutzer hält 90 Sekunden lang eine Zahl korrekt fest, die er nie kontrollieren konnte.

### T-4.3 · Verlauf (Session-Detail)

Die Satzliste im Session-Detail (`SetRow`) erhält eine **zusätzliche, sparsame** Herkunftsangabe: ein kleines Label in `LABEL`-Rolle, nur wenn die Reps **nicht** von Hand kamen (`AUTO` / `KORRIGIERT`). Bei `MANUAL` (der Normalfall heute) bleibt die Zeile **unverändert** — die bestehende Historie sieht dadurch nicht anders aus.

### T-4.4 · Kalibrierung (Übungsdetail)

Der Einstieg in die Kalibrierung sitzt an der **Übungszeile** des Übungsdetails (`ExerciseDetailScreen`), nicht in den globalen Einstellungen: eine Kalibrierung ist immer **übungs- und gerätebezogen**.

* Zeile „Kalibrierung" unter dem Bestwert: entweder `KALIBRIERT` (mit Geräte-Kürzel), `NICHT KALIBRIERT` oder `GERÄT NICHT VERBUNDEN`.
* Aktion „Kalibrieren" öffnet den Wizard als **Overlay** über dem Übungsdetail (Flowtimer hat keine Route-Infrastruktur; der Wizard ist ein Zustand im `AppRoot`-Overlay-Muster wie `SettingsOverlay`).
* Der Wizard selbst folgt Fusions Stufen (Ruhe → 1 Rep → 5 Reps → 3 langsame Reps → Review), aber in Flowtimers Sprache.

### T-4.5 · Dock

Das Dock („Session läuft, Bühne zu") zeigt die aktuelle Statuszeile. **Optional** (spätere Welle) kann es während `COUNTING` den Live-Zählstand in der Zählzeile ergänzen. Diese Erweiterung ist **nicht** Teil der ersten funktionalen Welle, weil das Dock einen `sessionState`-Snapshot zeigt und der Zählstand eine **zweite** Zustandsquelle wäre — das ist genau die Art Doppel-Ownership, die in Flowtimers Historie schon zu Fehlern geführt hat.

### T-4.5b · Leerzustände des Zählerblocks

Der Zählerblock wird **nicht ausgeblendet**, wenn kein Chip da ist. Er zeigt den Grund und die nächste Handlung, weil ein verschwindender Button die Frage offen lässt, ob die Funktion überhaupt existiert:

| Zustand | Anzeige | Handlung |
|---|---|---|
| Kein Chip verbunden | `KEIN SENSOR` + Hinweis auf den Einstieg in den Einstellungen | Chip verbinden |
| Chip verbunden, keine Kalibrierung für die übung | `NICHT KALIBRIERT` + Hinweis auf den Kalibriereinstieg der übung | Kalibrieren |
| Chip verbunden, Kalibrierung vorhanden, nicht streamend | `SENSOR GETRENNT` + Hinweis | Verbinden |
| Kalibrierung vorhanden, streaming, Set läuft | Live-Zahl + Herkunft | — |
| Set läuft, Zähler zurückgesetzt (Sensorabriss) | `SENSOR GETRENNT — REPS PER +/- WEITER` | `+`/`−` |
| Zählung liefert 0 Reps | Hinweis mit Grund und Handlung (Fusions `CountedZeroHint`) | `+`/`−` oder Chip prüfen |

Diese Zustände sind **sichtbar statt still**: Fusion hat dort den teuersten Fehlermodus der ganzen App gefunden (der Nutzer hält 90 Sekunden lang eine Zahl fest, die er nie kontrollieren konnte).

### T-4.6 · Einstellungen

Neuer Block **„Wiederholungszähler"**, platziert **nach** dem Block „Bewegungserkennung" (beides sind Sensorfragen) und **vor** „Training":

| Zeile | Inhalt | Wirkung |
|---|---|---|
| Status | Chip-Name (gekürzt), Verbindungszustand, Signalqualität | Anzeige |
| „Verbinden" / „Trennen" | BLE-Verbindung herstellen/auflösen | `SensorProvider.connect/disconnect` |
| „Berechtigung erteilen" | erscheint nur, wenn `BLUETOOTH_SCAN` fehlt | Laufzeitanfrage |
| „Kalibrierungen verwalten" | Liste der Übungen mit Kalibrierprofil; Rücksprung auf die Vorversion je Profil | `RoomCalibrationProfileRepository.rollback` |
| „Diagnose" | letzter Satz-Report: gezählte Reps, Rate, Gaps, ZUPT, Ablehnungsgründe, Plausibilität, Nachzählung | `SetDiagnostics` |
| „Rohdaten aufzeichnen (nur Debug-Builds)" | wie Fusion ADR-0023; in Release **nicht vorhanden** | `SensorTraceRecorder` |

Der bestehende Block „Bewegungserkennung" mit der Zeile „Sensor diagnostics" bleibt **unverändert** — er beschreibt den **Telefon**-Sensor und hat mit dem Chip nichts zu tun. Die Beschriftung wird nicht wiederverwendet, damit die beiden nicht verwechselt werden.

### T-4.7 · Typografie, Farbe, Glas, Touch, Bewegung

| Aspekt | Regel | Bezug |
|---|---|---|
| Zahl des Zählers | Bestehende **Zahlrolle** verwenden. Flowtimer hat keine „drei Ziffern"-Rolle; die Zählerzahl ist eine **Zahl**, also gehört sie zu **Mono** (Vertragsregel: Zahlen und Labels → Mono, UI-Text → Grotesk, Doto nur für den Timer-Hero). Die vorhandene Rolle `caption`/`label` (12/11 sp) ist für einen sichtbaren Zählwert zu klein; es braucht eine **neue Rolle** `displayNum` (Mono, 40 sp, tabellarisch) — und eine **neue Rolle** in `FlowtimerTypography` mit Test. Doto wird **nicht** verwendet: Doto ist laut Vertrag dem Timer-Hero vorbehalten, und der Zähler konkurriert nicht mit dem Ring. | `FlowtimerTypography` |
| Zahlenrolle generell | Alle angezeigten Zahlen (Zählstand, Rate, Gaps) in **Mono**; Labels in **Mono CAPS**; Fließtext in **Grotesk**. | Nothing-Vertrag |
| Farbe des Zählerwerts | `TextDisplay` (weiß). | `FlowtimerColors` |
| Fehlerzustand | `TextSecondary` **plus** Klartext. **Kein** `InterruptRed` (Rot ist für Alarm/Überzeit/Destruktiv reserviert). | `FlowtimerColors` |
| Fläche | `GlassSurface` mit `surfaceAlpha` wie die Bühne (0.10f) bzw. `FlowtimerColors.Surface` außerhalb der Bühne. Keine neue Flächenfarbe. | `GlassSurface` |
| Touch-Ziele | Alle neuen bedienbaren Elemente ≥ 48 dp (`FlowtimerSize.touchTarget`). Stepper-Aktionen nutzen die vorhandenen Glas-Kreise (52/68 dp). | `FlowtimerSize` |
| Bewegung | `FlowtimerMotion.press()` für Druck, `.snap()` für Zustandswechsel, `.expressive()` für den Rep-Abschluss. `rememberReducedMotion()` respektieren: **keine** Endlos-Animation des Zählers. | `FlowtimerMotion` |
| Schriftgröße | Der Zählerwert skaliert mit, aber **gedeckelt** (wie `RING_FONT_SCALE_CAP` in der Bühne), damit 200 % Fontskala den Block nicht sprengt. | `SessionScreen` (Muster) |
| Kontrast | `TextDisplay` 21:1, `TextPrimary` 17,14:1, `TextSecondary` 7,37:1 auf Schwarz. Alle neuen Texte müssen einen der drei Werte nutzen. | `FlowtimerColors` |
| TalkBack | Zählstand als `liveRegion = Polite` (jede Rep wird angesagt, ohne den Fokus zu klauen). Herkunftszeile, Statuszeile und Hinweise mit `contentDescription`. Hinweise auf Plausibilität/Nachzählung: `liveRegion = Assertive`, weil sie nur bis zum Loggen gelten. | Fusions `LiveCountHero` / `PlausibilityHintRow` |
| Reduzierte Bewegung | Kein Pulsieren, kein Rollen, kein Blitz bei reduzierter Bewegung. | `rememberReducedMotion` |
| Adaptive Größe | ≥ 600 dp: Zählerblock und Reps-Karte nebeneinander statt untereinander (Muster `twoPane`). | `AdaptiveScaffold` |

### T-4.8 · Texte

Alle neuen Texte gehen **in beide** Sprachdateien (`values/` Default Englisch, `values-de/` Deutsch). `ResourceParityTest` schlägt fehl, wenn eine Seite fehlt, und prüft zusätzlich die Formatargumente. Vorgesehene neue Schlüssel:

`rep_counter_status_connected`, `rep_counter_status_disconnected`, `rep_counter_status_absent`, `rep_counter_status_uncalibrated`, `rep_counter_source_auto`, `rep_counter_source_corrected`, `rep_counter_source_manual`, `rep_counter_source_disconnected_hint`, `rep_counter_plausibility_hint`, `rep_counter_recount_suggestion`, `rep_counter_recount_adopt`, `rep_counter_zero_hint`, `rep_counter_report_gaps`, `rep_counter_calibrate`, `rep_counter_calibrated`, `rep_counter_not_calibrated`, `rep_counter_no_device`, `rep_counter_settings_title`, `rep_counter_permission_rationale`, `rep_counter_device_connected`, `rep_counter_device_disconnected`, `rep_counter_quality_good`, `rep_counter_quality_degraded`, `rep_counter_quality_unreliable`, `rep_counter_record_raw`, `rep_counter_history`, `rep_counter_rollback`, `rep_counter_legend_*` (fünf Stufen), `rep_counter_review_*`, `rep_counter_error_*` (je `SensorErrorReason`).

---

## Persistenz und Migration

### T-5.1 · Neue Tabelle für Kalibrierprofile (B-11)

**Entscheidung:** Die Kalibrierprofile gehen in **Room**, nicht in einen DataStore-Blob.

*Begründung:*

* **BELEGT:** Fusions `DataStoreCalibrationProfileRepository` legt Profile als `;`-verkettete Zeichenketten unter den Schlüsseln `cal_<ex>_<dev>_r<rev>`, `…_active`, `…_cand` ab. Das skaliert nicht: die Revisionen eines Profils wachsen, und ein Rollback braucht einen gezielten Zugriff.
* **BELEGT:** Flowtimer hält Fachdaten in Room (`exercises`, `set_logs`, `sessions`, `session_sets`, `targets`) und nur Präferenzen im DataStore. Ein Kalibrierprofil ist **Fachdatum** (es gehört zu einer Übung und ist versioniert), keine Präferenz.
* **BELEGT:** Flowtimer hat das „Waisen"-Problem bei `targets` bereits erlebt: `targets.exerciseId` hat **keinen** Fremdschlüssel, deshalb räumt `ExercisesViewModel.delete` die Ziele von Hand mit. Eine neue Tabelle mit **echtem** Fremdschlüssel auf `exercises.id` (CASCADE) vermeidet die Wiederholung.
* **BELEGT:** Fusion hat mit `profiles` im DataStore keine Fremdschlüssel-Integrität; der Wechsel auf Room ist die Gelegenheit, sie zu beheben.

**Entwurf (VORGESCHLAGEN):**

```kotlin
@Entity(
    tableName = "calibration_profiles",
    foreignKeys = [ForeignKey(
        entity = ExerciseEntity::class,
        parentColumns = ["id"],
        childColumns = ["exerciseId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [
        Index("exerciseId"),
        Index("deviceId"),
        Index(value = ["exerciseId", "deviceId", "revision"], unique = true),
    ],
)
data class CalibrationProfileEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val exerciseId: String,          // Flowtimer-UUID
    val deviceId: String,             // BLE-Adresse, technischer Schlüssel
    val revision: Int,
    val parentRevision: Int?,         // null = Erstkalibrierung
    val status: String,               // ACTIVE | CANDIDATE | RETIRED
    val validatedSetCount: Int,
    val schemaVersion: Int,
    val engineVersion: String,        // V1_CURRENT | V2_RELIABLE
    val signalKind: String,           // SIGNED_GYRO_PROJECTION | …
    val rotationAxis: String,         // "x,y,z"
    val gyroBias: String,             // "x,y,z"
    val repTemplate: String,          // "v,v,v,…" (64 Werte)
    val expectedProminence: Double,
    val qualityScore: Double,
    val detectionThreshold: Double,   // θ in °/s
    val noiseFloor: Double,
    val expectedDurationMs: Double,
    val accelThreshold: Double,      // 0.0 = nicht kalibriert
    val templateThreshold: Double,
    val minQualityScore: Double,
    val dtwBand: Int,
    val updatedAtMs: Long,
)
```

**Fremdschlüssel-Beziehung:** `deviceId` hat **keinen** Fremdschlüssel — ein Gerät ist kein Flowtimer-Objekt.(profile eines gelöschten Geräts bleiben als `RETIRED` stehen und werden in der Liste nicht angezeigt; `CalibrationProfileDao.deleteForDevice(deviceId)` räumt sie auf.)

**Codec-Kompatibilität:** Der Fusion-Codec (Feldreihenfolge, `;`-Trenner, Schema v4→v5→v6) wird in `CalibrationProfileCodec` **nachgebaut** und im Test festgeschrieben. Ein in Fusion exportiertes Profil (Schema v6) ist damit in Flowtimer lesbar. Das ist die Brücke, falls der Nutzer seine Fusion-Kalibrierungen übernehmen will.

### T-5.2 · Erweiterung von `session_sets`

```kotlin
// in SessionSetEntity, neu:
val repSource: String = "MANUAL",   // MANUAL | SENSOR | SENSOR_CORRECTED | SENSOR_UNUSABLE
val sensorReps: Int? = null,        // Roh-Stand des Sensors, falls vorhanden
```

* **Warum `session_sets` und nicht `set_logs`:** `set_logs` ist der **flache** PR-Log über alle Zeiten; er speichert nur die bestätigten Reps. Die Herkunft ist eine Eigenschaft **eines Satzes in einer Session** und gehört an `session_sets`. `set_logs` bleibt unverändert — damit bleiben PR, e1RM und Verlauf exakt wie heute.
* **Standardwert `MANUAL`:** Bestehende Zeilen bleiben gültig, ohne dass eine Nachrechnung nötig wäre. Das ist der Grund, die Spalte additiv mit Default zu ergänzen.
* **Folge für das Volumen:** `sessionVolumeKg` rechnet über `session_sets`; die Reps-Zahl selbst ändert sich nicht, nur ihre Herkunft. Das Volumen bleibt damit **konsistent** zur bestätigten Reps-Zahl.

### T-5.3 · Migration v7 → v8

```kotlin
val MIGRATION_7_8 = Migration(7, 8) { connection ->
    connection.execSQL(
        "CREATE TABLE IF NOT EXISTS `calibration_profiles` ( … )",
    )
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)")
    connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)")
    connection.execSQL("ALTER TABLE `session_sets` ADD COLUMN `repSource` TEXT NOT NULL DEFAULT 'MANUAL'")
    connection.execSQL("ALTER TABLE `session_sets` ADD COLUMN `sensorReps` INTEGER")
}
```

* Beide Änderungen sind **rein additiv** (neue Tabelle, neue Spalten mit Default). Kein Datenverlust, kein destruktiver Pfad.
* `fallbackToDestructiveMigrationFrom(true, 1, 2)` bleibt unverändert — v7→v8 ist eine echte Migration.
* `app/schemas/com.flowtimer.app.data.db.FlowtimerDatabase/8.json` wird erzeugt und **committet** (Room-Schema-Export ist eingeschaltet; die Migration muss zeichengenau zum generierten Schema passen, sonst schlägt der Migrationstest fehl).
* `MigrationTest` bekommt einen Fall `migrate7To8_addsProfilesAndRepSource` mit Datenerhalt: ein Satz mit Reps, ein bestehendes Ziel und eine Übung werden vor der Migration geschrieben und danach vollständig zurückgelesen; zusätzlich wird geprüft, dass `repSource` für Altzeilen `MANUAL` ist.

### T-5.4 · Room-Version und `MigrationTest`

* `FlowtimerDatabase.version` 7 → 8.
* `MigrationTest` (instrumentiert, `app/src/androidTest/…/MigrationTest.kt`) wird um den v7→v8-Fall ergänzt; die bestehende Kette v3→v7 bleibt unverändert gültig.
* Die JVM-Tests (`DaoTest`) bekommen Fälle für die neue Tabelle (Insert/Query/Revision/Promotion/Rollback/Löschung der Übung → Kaskade).

### T-5.5 · Manifest und Berechtigungen

```xml
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.BLUETOOTH"
    android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN"
    android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
```

und am bestehenden `TimerService`:

```xml
<service
    android:name=".service.TimerService"
    android:exported="false"
    android:foregroundServiceType="specialUse|connectedDevice">
```

* `neverForLocation`: Der Chip wird **nach Advertise-Name** gesucht, es wird **kein** Ort abgeleitet. Das ist dieselbe Begründung, die Fusion im Modul-Manifest dokumentiert hat.
* Legacy-Paar mit `maxSdkVersion="30"`, weil Flowtimer `minSdk 26` hat.
* `FOREGROUND_SERVICE_CONNECTED_DEVICE` + `connectedDevice`: Für eine BLE-Verbindung, die im Hintergrund zuverlässig weiterlaufen soll, verlangt Android 14+ einen Vordergrunddienst **mit** passendem Typ und passender Berechtigung; zusätzlich muss mindestens eine der Berechtigungen `BLUETOOTH_CONNECT` / `BLUETOOTH_SCAN` / `BLUETOOTH_ADVERTISE` / `UWB_RANGING` zur Laufzeit erteilt sein. **Die konkrete Kombination muss gegen die aktuelle Android-Dokumentation und das Zielgerät geprüft werden** — siehe TP-6.1 und B-10.
* **Vorgabe:** `connectedDevice` wird **nur** gesetzt, wenn auch wirklich eine BLE-Verbindung besteht. Der Typ wird **nicht** dauerhaft am Service hinterlegt bleiben, wenn der Chip nicht verbunden ist — das ist der zentrale Prüfpunkt des Gerätetests (Android 14 verschärft die FGS-Typ-Regeln).
* Der bestehende `specialUse`-Typ mit `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` bleibt unverändert.

### T-5.6 · Was **nicht** persistiert wird

* **Keine Rohsamples** in der Release-App. Der `SensorTraceRecorder` schreibt nur in debugbaren Builds (Fusion ADR-0023, in Flowtimer als `B-25` übernommen).
* **Keine BLE-Rohframes** in der `set_logs`-Tabelle.
* **Kein Gerätename/Standort** des Chips — nur die technische Adresse als Profilschlüssel.

---

## Dateiänderungsmatrix und Implementierungswellen

### T-6 · Dateiänderungsmatrix

Legende: **NEU** = neue Datei · **ÄNDERN** = bestehende Datei wird erweitert · **PORT** = Fusion-Datei wird (ggf. angepasst) übernommen · **UNVERÄNDERT** = bewusst nicht angefasst.

| # | Zieldatei | Art | Quelle | Änderung | Welle |
|---|---|---|---|---|---|
| 1 | `sensor-core/build.gradle.kts` | NEU | — | Reines JVM-Modul | 1 |
| 2 | `sensor-core/src/main/kotlin/…/domain/SignalChain.kt` | PORT | F-2.2 | unverändert | 1 |
| 3 | `sensor-core/…/domain/PeakDetector.kt` | PORT | F-2.3 | unverändert | 1 |
| 4 | `sensor-core/…/domain/TemplateMatcher.kt` | PORT | F-2.4 | unverändert | 1 |
| 5 | `sensor-core/…/domain/PhaseValidator.kt` | PORT | F-2.5 | unverändert | 1 |
| 6 | `sensor-core/…/domain/QualityScorer.kt` | PORT | F-2.6 | unverändert | 1 |
| 7 | `sensor-core/…/domain/RepCounter.kt` | PORT | F-2.7 | unverändert | 1 |
| 8 | `sensor-core/…/domain/ExerciseEnginePipeline.kt` | PORT | F-2.8 | + `maxRepDurationMs` (B-28) | 1 |
| 9 | `sensor-core/…/domain/ZuptDetector.kt` | PORT | F-2.9 | unverändert | 1 |
| 10 | `sensor-core/…/domain/OrientationTracker.kt` | PORT | F-2.10 | unverändert, Standard **aus** | 1 |
| 11 | `sensor-core/…/domain/SampleRateEstimator.kt` | PORT | F-2.11 | unverändert | 1 |
| 12 | `sensor-core/…/domain/RepCountPlausibility.kt` | PORT | F-2.12 | unverändert | 1 |
| 13 | `sensor-core/…/domain/SetRecount.kt` | PORT | F-2.13 | unverändert | 1 |
| 14 | `sensor-core/…/domain/RecountSignal.kt` | PORT | F-2.14 | unverändert | 1 |
| 15 | `sensor-core/…/domain/SetDiagnostics.kt` | PORT | F-2.17 | unverändert | 1 |
| 16 | `sensor-core/…/domain/SetTrace.kt` | PORT | F-2.18 | Übungsschlüssel `String` | 1 |
| 17 | `sensor-core/…/domain/RepRejectionReason.kt` | PORT | F-2.19 | unverändert | 1 |
| 18 | `sensor-core/…/domain/SensorModels.kt` | PORT | F-2.1 | `exerciseId: String` | 1 |
| 19 | `sensor-core/…/domain/SensorProvider.kt` | PORT | F-2.22 | `Result<Unit>` statt `AppResult` | 1 |
| 20 | `sensor-core/…/domain/SensorHealth.kt` | PORT | F-2.20 | Feldnamen (B-16) | 1 |
| 21 | `sensor-core/…/domain/SensorErrorReason.kt` | PORT | F-2.21 | ohne `from(AppError)` | 1 |
| 22 | `sensor-core/…/domain/DeviceEvent.kt` | PORT | F-2.23 | unverändert | 1 |
| 23 | `sensor-core/…/domain/SensorSampleMagnitudes.kt` | PORT | F-2.24 | unverändert | 1 |
| 24 | `sensor-core/…/domain/CalibrationProfileRepository.kt` | PORT | F-2.25 | `String`-Schlüssel, `Result` | 1 |
| 25 | `sensor-core/…/domain/SetDiagnosticsLog.kt` | PORT | F-2.26 | unverändert | 1 |
| 26 | `sensor-core/…/domain/ActiveSetController.kt` | PORT | F-2.15 | Auslöser = Telefon (B-14) | 1 |
| 27 | `sensor-core/…/domain/ActiveSetPhase.kt` | PORT | F-2.16 | Flowtimer-Phasen | 1 |
| 28 | `sensor-core/…/calibration/CalibrationController.kt` | PORT | F-3.1 | `String`-Schlüssel | 1 |
| 29 | `sensor-core/…/calibration/CalibrationSweep.kt` | PORT | F-3.2 | unverändert | 1 |
| 30 | `sensor-core/…/calibration/CalibrationCounting.kt` | PORT | F-3.3 | unverändert | 1 |
| 31 | `sensor-core/…/calibration/CalibrationLiveEstimator.kt` | PORT | F-3.4 | unverändert | 1 |
| 32 | `sensor-core/…/calibration/CalibrationRefiner.kt` | PORT | F-3.5 | `String`-Schlüssel | 1 |
| 33 | `sensor-core/…/calibration/ProfileLearningPolicy.kt` | PORT | F-3.6 | unverändert | 1 |
| 34 | `sensor-core/…/calibration/ProfileLearningEvent.kt` | PORT | F-3.7 | unverändert | 1 |
| 35 | `sensor-core/…/calibration/CalibrationFailure.kt` | PORT | F-3.8 | unverändert | 1 |
| 36 | `sensor-core/…/calibration/Pca.kt` | PORT | F-3.9 | unverändert | 1 |
| 37 | `sensor-core/…/calibration/JacobiResult.kt` | PORT | F-3.10 | unverändert | 1 |
| 38 | `sensor-core/src/test/…/*` (30 Dateien) | PORT | Fusion-Domain-Tests | 1:1 übernommen, Pakete angepasst | 1 |
| 38a | `sensor-core/src/test/…/sweep/CorpusSweepHarness.kt` | PORT | F-2b.3 | Offline-Parameter-Sweep | 6 |
| 38b | `sensor-core/src/test/…/sweep/CorpusFiles.kt` | PORT | F-2b.2 | Korpus-Formatleser | 6 |
| 38c | `sensor-core/src/test/…/sweep/SyntheticCorpus.kt` | PORT | F-2b.4 | synthetischer Goldkorpus | 6 |
| 38d | `sensor-core/src/test/…/sweep/CorpusRegressionGateTest.kt` | PORT | F-2b.5 | CI-Gate | 6 |
| 38e | `sensor-core/src/test/…/sweep/CorpusLiveComparisonTest.kt` | PORT | F-2b.6 | Live-gegen-Replay | 6 |
| 38f | `sensor-core/src/test/…/sweep/CorpusReplayDeterminismTest.kt` | PORT | F-2b.7 | Determinismus | 6 |
| 38g | `sensor-core/src/test/…/SyntheticTrace.kt` | PORT | F-2b.1 | synthetische Sätze | 1 |
| 39 | `app/…/sensor/domain/**` | ÄNDERN | — | Paket der portierten Domäne (bei Variante ohne eigenes Modul) | 1 |
| 40 | `app/…/sensor/ble/BleProtocolParser.kt` | PORT | F-1.1 | v1/v2-Zeitbasis (B-1) | 2 |
| 41 | `app/…/sensor/ble/BleSensorProvider.kt` | PORT | F-1.2 | ohne Hilt, ohne `AppResult` | 2 |
| 42 | `app/…/sensor/ble/GattTransport.kt` | PORT | F-1.3 | unverändert | 2 |
| 43 | `app/…/sensor/ble/GattOperationQueue.kt` | PORT | F-1.4 | unverändert | 2 |
| 44 | `app/…/sensor/ble/MtuNegotiator.kt` | PORT | F-1.5 | unverändert | 2 |
| 45 | `app/…/sensor/ble/BatchDedupTracker.kt` | PORT | F-1.6 | unverändert | 2 |
| 46 | `app/…/sensor/ble/JitterBuffer.kt` | PORT | F-1.7 | App-Scope | 2 |
| 47 | `app/…/sensor/ble/SensorSampleFanout.kt` | PORT | F-1.8 | unverändert | 2 |
| 48 | `app/…/sensor/ble/SwitchingSensorProvider.kt` | PORT | F-1.9 | Handbindung | 2 |
| 49 | `app/…/sensor/ble/FakeSensorProvider.kt` | PORT | F-1.10 | + programmierbarer Test-Fake | 2 |
| 50 | `app/…/sensor/ble/SensorErrorMapper.kt` | PORT | F-1.11 | `SensorFailure` | 2 |
| 51 | `app/…/sensor/ble/InMemorySetDiagnosticsLog.kt` | PORT | F-1.12 | unverändert | 2 |
| 52 | `app/…/sensor/data/CalibrationProfileEntity.kt` | NEU | — | Room-Entity (T-5.1) | 3 |
| 53 | `app/…/sensor/data/CalibrationProfileDao.kt` | NEU | — | DAO | 3 |
| 54 | `app/…/sensor/data/RoomCalibrationProfileRepository.kt` | PORT | F-1.15 / F-2.25 | Room-Implementierung + Fusion-Codec-Kompatibilität | 3 |
| 55 | `app/…/sensor/data/CalibrationProfileCodec.kt` | NEU | F-1.15 | Fusion-Feldreihenfolge v4→v6 | 3 |
| 56 | `app/…/ui/sensor/CalibrationViewModel.kt` | PORT | F-4.15 | Flowtimer-ViewModel-Konvention | 3 |
| 57 | `app/…/ui/sensor/CalibrationWizardScreen.kt` | PORT | F-4.16 | neu in Flowtimer-Sprache | 3 |
| 58 | `app/…/ui/sensor/CalibrationUiError.kt` | PORT | F-4.17 | unverändert | 3 |
| 59 | `app/…/entity/Entities.kt` | ÄNDERN | — | `SessionSetEntity.repSource`, `.sensorReps` | 4 |
| 60 | `app/…/data/db/SessionDb.kt` | ÄNDERN | — | `version = 8`, neue Entity | 4 |
| 61 | `app/…/data/db/Migrations.kt` | ÄNDERN | — | `MIGRATION_7_8` | 4 |
| 62 | `app/…/data/db/WorkoutSessionDao.kt` | ÄNDERN | — | Abfrage „Sätze mit Sensorherkunft" (Diagnose) | 4 |
| 63 | `app/…/data/recording/SessionEvent.kt` | ÄNDERN | — | `SetCompleted.repSource`, `.sensorReps`; `enum RepSource` | 4 |
| 64 | `app/…/data/recording/SessionRecorder.kt` | ÄNDERN | — | schreibt `repSource`/`sensorReps` | 4 |
| 65 | `app/…/service/TimerState.kt` | ÄNDERN | — | **keine** Zählfelder (bleibt bei der Ruhe) | 4 |
| 66 | `app/…/service/RestControl.kt` | ÄNDERN | — | `RepCounterView` | 4 |
| 67 | `app/…/service/TimerEngine.kt` | ÄNDERN | — | hält `RepCounterController`, ruft `onSetStarted/onSetFinished` | 4 |
| 68 | `app/…/ui/session/SessionController.kt` | ÄNDERN | — | Reps-Vorschlag übernehmen, Herkunft bestimmen | 4 |
| 69 | `app/…/FlowtimerApp.kt` | ÄNDERN | — | BLE-Provider + `RepCounterController` als Singleton | 4 |
| 70 | `app/…/ui/session/SessionScreen.kt` | ÄNDERN | F-4.5–F-4.7, F-4.14 | Zählerblock, Herkunftszeile, Hinweise, Wellenform | 5 |
| 71 | `app/…/ui/theme/FlowtimerTypography.kt` | ÄNDERN | — | neue Rolle `displayNum` (Mono) | 5 |
| 72 | `app/…/ui/exercises/ExerciseDetailScreen.kt` | ÄNDERN | F-4.15 | Kalibriereinstieg | 5 |
| 73 | `app/…/ui/components/SettingsScreen.kt` | ÄNDERN | F-4.12 | Block „Wiederholungszähler" | 5 |
| 74 | `app/…/ui/history/SessionDetailScreen.kt` | ÄNDERN | — | Herkunftslabel in `SetRow` | 5 |
| 75 | `app/…/ui/AppTab.kt` | ÄNDERN | — | Wizard-Overlay, BLE-Berechtigungsflow | 5 |
| 76 | `app/…/MainActivity.kt` | ÄNDERN | — | `BLUETOOTH_SCAN`-Anfrage | 5 |
| 77 | `app/…/data/TimerPreferences.kt` | ÄNDERN | — | BLE-Schalter (z. B. „Zähler bevorzugen") | 5 |
| 78 | `app/…/ui/sensor/**` (14 Dateien) | PORT | F-4.5–F-4.18 | neue UI-Dateien in Flowtimer-Sprache | 5 |
| 79 | `app/src/main/res/values/strings.xml` | ÄNDERN | — | neue englische Texte | 5 |
| 80 | `app/src/main/res/values-de/strings.xml` | ÄNDERN | — | neue deutsche Texte | 5 |
| 81 | `app/src/main/AndroidManifest.xml` | ÄNDERN | F-1.14 | BLE-Berechtigungen, FGS-Typ | 5 |
| 82 | `app/…/sensor/diag/SensorTraceRecorder.kt` | NEU | F-4.21 | nur Debug-Builds | 6 |
| 83 | `app/src/test/…/ui/session/SessionControllerTest.kt` | ÄNDERN | — | Zähl-Reps-Tests | 6 |
| 84 | `app/src/test/…/data/db/DaoTest.kt` | ÄNDERN | — | Profil-/RepSource-Tests | 6 |
| 85 | `app/src/androidTest/…/data/db/MigrationTest.kt` | ÄNDERN | — | v7→v8 | 6 |
| 86 | `app/src/test/…/ui/ComponentGalleryUiTest.kt` | ÄNDERN | — | neue Komponenten in Dark/Light/200 % | 6 |
| 87 | `app/src/test/…/ResourceParityTest.kt` | UNVERÄNDERT | — | besteht automatisch, wenn beide Sprachdateien gepflegt werden | 6 |
| 88 | `docs/ble/protocol.yaml` | NEU | F-5.7 | Kopie der Protokollspezifikation (B-Code-4) | 0 |
| 89 | `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml` | ÄNDERN | — | Modul + Abhängigkeit | 0 |
| 90 | `app/src/main/java/com/flowtimer/app/domain/**` | UNVERÄNDERT | — | Session-Automat, PR, Volumen bleiben | — |
| 91 | `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` | UNVERÄNDERT | — | Zero-Tap-Kern bleibt | — |
| 92 | `app/src/main/java/com/flowtimer/app/service/TimerService.kt` | ÄNDERN | — | FGS-Typ `connectedDevice` **nur** bei aktiver BLE-Verbindung | 5 |
| 93 | `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt` | UNVERÄNDERT | — | | — |
| 94 | `app/src/main/java/com/flowtimer/app/service/RestFeedback.kt` | UNVERÄNDERT | — | kein Zählsignal (B-26) | — |
| 95 | `app/src/main/java/com/flowtimer/app/ui/sensor/SensorIslandTheme.kt` | NEU | FD-2 | Insel-Theme: Farben, Spacing, `LocalSensorIslandColors` (Fusion-Werte 1:1) | 5 |
| 96 | `app/src/main/java/com/flowtimer/app/ui/sensor/SensorIslandComponents.kt` | NEU | FD-3 | Surface, Primary-/Ghost-Button, ProgressRing, CountUpText, TopBar, Empty-, Error-State (Fusion-Optik) | 5 |
| 97 | `app/src/main/java/com/flowtimer/app/ui/sensor/SensorIslandWaveform.kt` | PORT | F-4.14 | 1:1 Fusion-Optik, feste Skala, `drawWithCache` | 5 |
| 98 | `app/src/main/res/font/poppins_regular.ttf`, `poppins_medium.ttf`, `poppins_bold.ttf` | NEU | FD-3 | Poppins (OFL) aus Fusion `core/designsystem/src/main/res/font/` | 5 |
| 99 | `app/src/main/java/com/flowtimer/app/ui/sensor/RepCounterPanel.kt` | NEU | F-4.5, FD-4.1 | Der Zählerblock in der Bühne (Fusion-Optik) | 5 |
| 100 | `app/src/main/java/com/flowtimer/app/ui/sensor/RepCounterHeader.kt` | PORT | F-4.6, FD-4.2 | Statuszeile, umbenannt (Sensor -> Zähler) | 5 |
| 101 | `app/src/main/java/com/flowtimer/app/ui/sensor/CalibrationWizardScreen.kt` | PORT | F-4.16, FD-4.3 | Wizard in Fusion-Optik | 5 |
| 102 | `app/src/main/java/com/flowtimer/app/ui/sensor/SensorIslandSpacing.kt` | NEU | FD-3 | Fusion-`Spacing` als Insel-Token | 5 |
| 103 | `sensor-core/src/main/kotlin/.../domain/SetRecount.kt` | ÄNDERN | VZ-2 | Nachzählung achsenunabhängig (Magnitude statt Profilachse) | 6 |
| 104 | `sensor-core/src/main/kotlin/.../domain/RepCounter.kt` | ÄNDERN | VZ-3 | `noTemplate` mit `correlation = 0` bewerten | 6 |
| 105 | `sensor-core/src/main/kotlin/.../calibration/CalibrationSweep.kt` | ÄNDERN | VZ-1 | Achse aus dem 5er-Satz; `varianceShare` auswerten | 6 |
| 106 | `sensor-core/src/main/kotlin/.../domain/TemplateMatcher.kt` | ÄNDERN | VZ-5 | Template-Länge aus der gemessenen Rate statt 64 fix | 7 |
| 107 | `sensor-core/src/main/kotlin/.../domain/PhaseValidator.kt` | ÄNDERN | VZ-4 | Toleranzband um die erwartete Symmetrie | 7 |
| 108 | `sensor-core/src/main/kotlin/.../domain/QualityScorer.kt` | ÄNDERN | VZ-4 | Symmetrie relativ zur erwarteten Verteilung | 7 |
| 109 | `sensor-core/src/main/kotlin/.../calibration/CalibrationRefiner.kt` | ÄNDERN | VZ-6 | Achse und θ im Lernpfad mitlernen | 7 |
| 110 | `sensor-core/src/main/kotlin/.../calibration/CalibrationController.kt` | ÄNDERN | VZ-7 | Accel-Schwelle aus derselben Quelle wie θ | 7 |

### Wellen

#### Welle 0 · Vorbereitung (ohne Fachlogik)

* **Ziel:** Entscheidungen festschreiben, Spezifikation sichern, Bausteine bereitstellen.
* **Arbeit:** `docs/ble/protocol.yaml` anlegen (B-Code-4); Modulentscheidung B-1 umsetzen (`:sensor-core`); Manifest-Berechtigungen vorbereiten; Testdaten-Korpus vorbereiten.
* **Abnahme:** Protokollspezifikation liegt in Flowtimer und ist mit dem Port identisch; Modul baut; bestehende Tests bleiben grün.
* **Risiko:** keines (rein additiv).

#### Welle 1 · Reine Zähldomäne

* **Ziel:** Die gesamte Zähl- und Kalibrierlogik steht als reines JVM-Modul mit portierten Tests.
* **Arbeit:** Positionen 1–39 der Matrix.
* **Abnahme:** Alle 30 portierten Fusion-Domain-Tests sind grün, **ohne** Fusion-Logik zu ändern. Zusätzlich: ein Test, der beweist, dass kein Modul des Pakets `…sensor.domain` Android-Typen importiert (Kompilierungsprüfung genügt, da das Modul reines JVM ist).
* **Risiko:** mittel — der Übungsschlüssel-Typwechsel (B-12) berührt Profil, Repository, Kalibrierung und Lernpfad.

#### Welle 2 · BLE-Transport

* **Ziel:** Der Chip liefert verlässlich Samples, ohne die Fachlogik zu berühren.
* **Arbeit:** Positionen 40–51, plus Tests aus Fusion `data/sensor` (9 Testdateien).
* **Abnahme:** Portierte BLE-Tests grün; die v1/v2-Zeitbasis-Fallunterscheidung (B-1) ist getestet; ein Fake-Provider kann Zustände und Samples programmatisch vorgeben.
* **Risiko:** mittel — der BLE-Stack ist geräteabhängig; ohne Gerät bleibt nur die Logikprüfung.

#### Welle 3 · Kalibrierung und Profilpersistenz

* **Ziel:** Der Nutzer kann den Chip für eine Übung kalibrieren; das Profil überlebt Neustart und App-Update.
* **Arbeit:** Positionen 52–58, Migration `MIGRATION_7_8` (T-5.3), Schema-Export `8.json`, Migrationstest.
* **Abnahme:** Kalibrier-Wizard-Durchlauf mit synthetischem Signal (Port von `CalibrationControllerWizardTest`); Profil wird gespeichert, wieder geladen und ist **zeichengleich**; Rollback auf die Vorversion funktioniert; Übung löschen entfernt die Profile per Kaskade.
* **Risiko:** mittel — Datenmodelländerung am Schema; Migrationstest deckt ab.

#### Welle 4 · Anbindung an die Sitzung

* **Ziel:** Der Zähler liefert Reps, ohne den Kern-Loop anzufassen.
* **Arbeit:** Positionen 59–69.
* **Abnahme:** Die acht Invarianten INV-1…INV-9 sind je durch einen Test belegt (TP-3.x); die bestehenden acht `SessionControllerTest`-Fälle bleiben **unverändert grün** (das ist der Beweis, dass der Kern-Loop unberührt ist).
* **Risiko:** **hoch** — dies ist der Eingriff in die bestehende Sitzungslogik. Deshalb: kleinster denkbarer Eingriff, `RepCounterView` als eigene Schnittstelle, keine Änderung an `SessionState` und `domain/SessionEngine.kt`.

#### Welle 5 · Oberfläche

* **Ziel:** Der Nutzer sieht Zählerstand, Herkunft, Warnungen und Kalibrierung in Flowtimers Sprache.
* **Arbeit:** Positionen 70–81, 92 plus alle `ui/sensor/**`-Dateien, beide Sprachdateien, die neue Typografie-Rolle.
* **Abnahme:** `ComponentGalleryUiTest` rendert die neuen Komponenten in Dark/Light und 100 %/200 % Fontskala; alle Touch-Ziele ≥ 48 dp; `ResourceParityTest` grün; Kontrastprüfung der neuen Texte.
* **Risiko:** mittel — Berührung der schmutzen UI-Dateien (siehe `## Konflikt mit dem laufenden UI-Arbeitsstand`).

#### Welle 6 · Diagnose und Abnahme-Werkzeug

* **Ziel:** Die Zählung ist nachvollziehbar und messbar.
* **Arbeit:** Positionen 82–86, Corpus-Werkzeuge, Testausbau.
* **Abnahme:** `SensorTraceRecorder` schreibt in einem Debug-Build eine JSONL mit Sätzen, Rohsamples und Diagnose; das Format ist mit Fusions `tools/shadow_harness.py` lesbar; ein synthetischer Korpus liefert reproduzierbare Zählstände.
* **Risiko:** niedrig.

#### Wellen A und B · Zählverbesserungen (VZ-1 bis VZ-8)

Diese Wellen liegen **quer** zu den Wellen 0–7: Sie ändern die Zählogik, nicht die Anbindung. Sie können nach Welle 1 (Zähdomäne steht) umgesetzt und nach Welle 7 (Korpus liegt) ausgewertet werden. Die Reihenfolge und die Messpunkte stehen in `## Verbesserung des automatischen Zählens` (VZ-10).

| Welle | Inhalt | Dateien | Abhängigkeit |
|---|---|---|---|
| **A** | VZ-2 (Nachzählung achsenunabhängig), VZ-3 (`noTemplate`), VZ-1 (Achse aus dem 5er-Satz), `varianceShare` auswerten | Positionen 103–105 | Welle 1; messbar am synthetischen Korpus |
| **B** | VZ-5 (Rate), VZ-4 (Symmetrie), VZ-6 (Achse im Lernpfad), VZ-7 (Accel-Schwelle), VZ-8 (Abnahme-Übungen) | Positionen 106–110 | Welle 7 (echter Korpus) |

#### Welle C · Design-Insel (Fusion-Optik)

| Welle | Inhalt | Positionen | Abhängigkeit |
|---|---|---|---|
| **C1** | Insel-Theme, Spacing, Farben, `CompositionLocal` | 95, 102 | keine |
| **C2** | Insel-Komponenten (Surface, Buttons, Ring, CountUp, TopBar, Empty, Error) | 96 | C1 |
| **C3** | Poppins und Drawables ins Projekt, Lizenzinventar-Entry | 98 | C1 |
| **C4** | Bühne: Insel einhängen, Reps-Vorbelegung, Herkunftszeile | 99, 100 | C2, C3, Welle 4 |
| **C5** | Kalibrier-Wizard als Overlay | 101 | C2, C3, Welle 3 |
| **C6** | Einstellungen und Übungsdetail: Chip-Block und Kalibriereinstieg | (T-1.26, T-1.27) | C2, Wellen 3–4 |
| **C7** | Verlauf: Herkunftslabel | (T-1.28) | Welle 4 |
| **C8** | Accessibility-Prüfung der Insel (Talksück, 200 % Font, Kontraste, Reduced Motion) | alle | C2–C7 |

#### Welle 7 · Geräteabnahme

* **Ziel:** Die eigentliche Freigabe — nur auf Gerät.
* **Arbeit:** Kampagne nach `docs/HARDWARE_TESTPLAN.md` Teil A (Szenarien A1–A5) plus A6–A9, über mindestens drei unabhängige Sessions, **je Übung** berichtet.
* **Abnahme:** Die Kriterien aus `## Abnahme und Freigabegrenzen`.
* **Risiko:** der ganze Plan scheitert, wenn die Firmware nicht verfügbar ist (B-Code-1) — dieser Blocker liegt **außerhalb** der Code-Umsetzung.

### Konflikt mit dem laufenden UI-Arbeitsstand

**BELEGT:** Im Flowtimer-Arbeitsbaum sind 30 Dateien geändert, davon **24 UI-/Ressourcen-Dateien** (Phase 17 „Nothing-Dark-Contract“) und 6 Planungs-/Testdateien. Der Stand wurde während der Erstellung dieses Dokuments fortgeschrieben; die nachfolgend genannten Zeilenzahlen beziehen sich auf den **aktuellen** Stand. Betroffen von diesem Umbau sind:

`ui/session/SessionScreen.kt`, `ui/ActiveSessionDock.kt`, `ui/AppTab.kt`, `ui/AdaptiveScaffold.kt`, `ui/components/SettingsScreen.kt`, `ui/exercises/ExerciseDetailScreen.kt`, `ui/exercises/ExercisesScreen.kt`, `ui/history/SessionDetailScreen.kt`, `ui/history/HistoryScreen.kt`, `ui/home/HomeScreen.kt`, `ui/builder/BuilderScreen.kt`, `ui/onboarding/OnboardingScreen.kt`, `ui/dashboard/DashboardSection.kt`, `ui/theme/FlowtimerTheme.kt`, `ui/theme/FlowtimerColors.kt`, `ui/theme/FlowtimerTypography.kt`, `ui/components/CountdownRing.kt`, `ui/components/GlassSurface.kt`, `ui/components/GhostButton.kt`, `ui/components/PrimaryButton.kt`, `ui/components/SensitivitySelector.kt`, `ui/components/MinSetDurationSelector.kt`, `ui/components/WeekStrip.kt`, `res/font/doto_family.xml`, `app/src/test/…/ComponentGalleryUiTest.kt`.

**Regel für die Umsetzung:**

1. Vorhandene schmutzige UI-Dateien sind Nutzerarbeit und bleiben unverändert. Dieser Plan **überschreibt** sie nicht; er beschreibt **additive** Erweiterungen.
2. Vor Beginn der Wellen 4 und 5 ist der Phase-17-Stand **abzuschließen und zu committen** (der Nutzer entscheidet). Erst danach wird auf diesem Stand aufgebaut. Sonst entstehen Konflikte in genau den Dateien, in denen die Phase-17-Korrekturen liegen (der Review nennt `SessionScreen.kt`, `SettingsScreen.kt`, `BuilderScreen.kt`, `AppTab.kt` als Konfliktdateien).
3. Jede Änderung an einer schmutzigen Datei wird **minimal** gehalten: neue Composables in **neue** Dateien (`ui/sensor/**`), in der Bestandsdatei nur der Aufruf und die Parameter. Kein Umbau, kein Umformatieren, keine Umbenennung.
4. Jede Wellen-Abnahme prüft, dass die 24 geänderten UI-/Ressourcen-Dateien **inhaltlich** nur die geplanten Ergänzungen tragen (Diff gegen den Phase-17-Commit).

---

## Testplan und Zuverlässigkeitsmessung

### TP-0 · Teststrategie

| Ebene | Werkzeug | Umfang |
|---|---|---|
| Reine Zähllogik | JUnit 4 auf JVM (Modul `:sensor-core`) | 30 portierte Fusion-Domain-Tests + neue Flowtimer-Tests |
| BLE-Logik | JUnit 4 auf JVM, Robolectric wo Android nötig | 9 portierte Fusion-`data/sensor`-Tests |
| Sitzungsanbindung | JUnit 4 + Robolectric (bestehende `SessionControllerTest`-Struktur) | neue Fälle TP-3.x |
| Persistenz | JUnit 4 + Robolectric (`DaoTest`), instrumentiert (`MigrationTest`) | neue Fälle TP-5.x, TP-6.x |
| Oberfläche | Robolectric + Compose-Test (`ComponentGalleryUiTest`-Muster) | neue Fälle TP-6.x |
| Hardware | Gerät + M5StickC | Welle 7, `docs/HARDWARE_TESTPLAN.md` |
| Smoke (Start/Ende) | Instrumentierter Test auf dem Zielgerät | Ablauf: Chip verbinden → kalibrieren → ein Satz → App schließen → wieder öffnen → Historie zeigt den Satz. |
| E2E-Set (gerät) | Manueller Durchlauf auf dem Zielgerät | Deckt die Abnahme-Szenarien A1–A5 ab; Ergebnis wird im Freigabe-Protokoll festgehalten. |
| Sicherheit | Statische Prüfung + Manifest-Test | Keine neue Berechtigung ohne Notwendigkeit; keine `INTERNET`-Berechtigung; Rohdaten nur in Debug-Builds (B-25); `allowBackup` bleibt `false`. |
| Performance | Messung auf dem Zielgerät | CPU-Last der Zählpipeline (off-main), Akkuverbrauch über 45–60 min, BLE-Akkulaufzeit. |
| Speicher | Prüfung auf dem Zielgerät | Kalibrierprofile je übung und Gerät; Wachstum über 50 Kalibrierungen messen. |

### TP-1 · Portierte BLE-Tests

| ID | Test | Herkunft | Prüft |
|---|---|---|---|
| TP-1.1 | Protokoll v1/v2, Byte-Längen, Version-Byte, Skalen, Zeitstempel | `BleProtocolParserTest` | Parser-Vertrag; **zusätzlich** der B-1-Fall (v1-Burst vs. v2-20-ms) |
| TP-1.2 | Scan/Connect/Service-Discovery/MTU/Notify/Fehlerpfade | `BleGattClientTest` (471 Z.) | GATT-Serialisierung, Timeouts, Cleanup |
| TP-1.3 | Deduplizierung, Lückenschätzung, Verlustfenster, Jitter-Verhalten | `BatchDedupTrackerTest`, `JitterBufferTest` | Datenqualität vor der Zählung |

### TP-2 · Portierte Domain-Tests der Zählpipeline

| ID | Test | Herkunft | Prüft |
|---|---|---|---|
| TP-2.1 | SignalChain (Basis + Accel-Zweig), Orientierung | `SignalChainAccelTest`, `SignalChainOrientationTest`, `OrientationTrackerTest` | Filter, Achsennachführung |
| TP-2.2 | Peak-Erkennung, Template, Phasen, Qualität | `PeakDetectorTest`, `TemplateMatcherTest`, `PhaseValidatorTest`, `QualityScorerAsymmetryTest`, `QualityDurationSeedTest` | Einzelstufen |
| TP-2.3 | Gesamtpipeline, Ablehnungsgründe, Ermüdungsdrift | `RepPipelineTest`, `RepCounterFatigueDriftTest` | Zusammenspiel, Zählerstand |
| TP-2.4 | **Zählrobustheit**: langsame Reps, Pause-Reps mit Haltephase, Lücken 300–480 ms, keine Rep-Erzeugung in der Ruhe | `CountingRobustnessTest` (160 Z.) | genau die drei in Fusion behobenen Fehlerklassen |
| TP-2.5 | Abtastrate, ZUPT, Bias-Nachführung | `SampleRateEstimatorTest`, `ZuptDetectorTest` | Zeitbasis, Ruheerkennung |
| TP-2.6 | Plausibilitätsprüfung | `RepCountPlausibilityTest` | Zweitmeinung, `INCONCLUSIVE`-Semantik |
| TP-2.7 | Nachzählung | `SetRecountTest` | Vorschlagslogik, Konfidenz |
| TP-2.8 | Trace, Lernpfad, Profilrevisionen | `CalibrationRefinerTest`, `ProfileLearningPolicyTest`, `CalibrationControllerWizardTest` | Lernen ohne Selbstbestätigung |
| TP-2.9 | Ein Satz **ohne** Template bekommt keinen vollen Korrelations-Score und liegt unter der Annahmeschwelle | `noTemplate` wird ehrlich bewertet (VZ-3) |
| TP-2.10 | Die Achse aus dem 5er-Satz zählt den 5er-Satz besser als die Achse aus der Einzel-Rep | Die Achse wird aus dem ganzen Satz gelernt (VZ-1) |
| TP-2.11 | Derselbe Rep wird bei 30 Hz und bei 50 Hz gleich erkannt | Die Template-Länge folgt der gemessenen Rate (VZ-5) |
| TP-2.12 | Ein asymmetrischer Satz (Verhältnis 0,3) wird bei passender erwarteter Symmetrie angenommen, bei unpassender abgelehnt | Die erwartete Symmetrie ist eine Profilskala (VZ-4) |

### TP-3 · Neue Tests der Sitzungsanbindung (der Kern des Auftrags)

| ID | Test | Prüft | Invariante |
|---|---|---|---|
| TP-3.1 | Ein Chip, ein Profil, Set beginnt → Zähler läuft; Set endet → Ergebnis liegt vor | Grundfluss | — |
| TP-3.2 | Ohne Chip → `phase = IDLE`, kein Fehler, kein Absturz | Grundfluss ohne Sensor | INV-6 |
| TP-3.3 | `SessionController.logSet` übernimmt den Zählstand **nur**, wenn er brauchbar ist | Vorschlag-Übernahme | — |
| TP-3.4 | `SetCompleted` trägt `repSource` und `sensorReps` | Ereignisvertrag | — |
| TP-3.5 | Gerätetaste startet/stoppt **nur** den Zähler, loggt **nichts** | Gerätetaste | INV-2 |
| TP-3.6 | Herkunftsableitung: gezählt / korrigiert / manuell / getrennt | `repsSourceOf` | — |
| TP-3.7 | Auto-Modus und `RestTrigger` beeinflussen die BLE-Zählung **nicht** | Trennung | INV-4, INV-5 |
| TP-3.8 | **Der Kern-Loop funktioniert ohne Chip unverändert**: alle acht bestehenden `SessionControllerTest`-Fälle bleiben unverändert grün **und** ein neuer Fall prüft das Setzen ohne Sensor | Regression | INV-6 |
| TP-3.9 | Chip bricht mitten im Satz ab → Zähler verwirft, Sitzung läuft weiter | Abbruch | INV-7 |
| TP-3.10 | Profilwechsel mitten im Satz → nur Zähler bricht ab | Abbruch | INV-8 |
| TP-3.11 | `SENSOR_UNUSABLE` schreibt die **geplanten** Reps, nie 0 | Ehrlichkeit | — |
| TP-3.12 | Sensor liefert 0 Reps → Null-Reps-Hinweis, Reps bleiben die geplanten | Nutzerführung | — |
| TP-3.13 | BLE-Aktivität ruft **keine** Methode der `RestControl` außer der Zähler-Erweiterung auf | statische Prüfung (Architekturtest) | INV-1, INV-2, INV-3 |

### TP-4 · Kalibrierungs- und UI-Tests

| ID | Test | Prüft |
|---|---|---|
| TP-4.1 | Wizard-Durchlauf REST→REVIEW mit synthetischem Signal; Profilwerte plausibel | Kalibrierung |
| TP-4.2 | Promotion nach 3 validierten Sätzen; Rollback nach 2 schlechten | Lernpfad |
| TP-4.3 | Kandidat wird nur gespeichert, wenn er die bestätigte Zahl reproduziert | keine stille Selbstbestätigung |
| TP-4.4 | Start ohne Profil / ohne streamenden Chip / ohne Gerät → **drei unterschiedliche**, sichtbare Zustände | ehrliche Fehler |
| TP-4.5 | Die Achse wird aus dem 5er-Satz gelernt, nicht aus der Einzel-Rep | Achsenherkunft (VZ-1) |
| TP-4.6 | Das Review zeigt die Achsqualität (`varianceShare`) an | Die Achsqualität ist für den Nutzer sichtbar (VZ-1) |
| TP-4.7 | Ein asymmetrischer Satz wird bei gelernter erwarteter Symmetrie angenommen | gelernte Symmetrie (VZ-4) |
| TP-4.8 | Der Lernpfad ändert die Achse mit | Achse ist Teil des gelernten Profils (VZ-6) |
| TP-4.9 | Die Accel-Schwelle wird aus derselben Quelle abgeleitet wie θ | konsistente Schwellen (VZ-7) |
| TP-4.5 | Wellenform nur während `COUNTING`; feste Skala; kein Blitz bei reduzierter Bewegung | UI-Regeln |
| TP-4.6 | Herkunftszeile zeigt nach Korrektur `MANUELL KORRIGIERT` | UI-Zustand |

### TP-5 · Persistenztests

| ID | Test | Prüft |
|---|---|---|
| TP-5.1 | Profil anlegen → Revision 1 ACTIVE; Kandidat anlegen → ACTIVE bleibt unberührt | Revisionen |
| TP-5.2 | `noteValidatedSet` dreimal → Kandidat wird ACTIVE, alte Revision RETIRED | Promotion |
| TP-5.3 | Rollback → Elternrevision wieder ACTIVE | Rollback |
| TP-5.4 | Übung löschen → Profile per Kaskade weg | Fremdschlüssel |
| TP-5.5 | Fusion-Profil (Schema v6, `;`-Codec) einlesen → identische Werte | Codec-Kompatibilität |
| TP-5.6 | Alter Schema-Stand (v4/v5) wird lesend hochgezogen | Schema-Aufwärtskompatibilität |
| TP-5.7 | `session_sets` mit `repSource`/`sensorReps` schreiben und lesen | neue Spalten |
| TP-5.8 | `set_logs` bleibt unverändert; PR und e1RM vor/nach der Migration identisch | keine Regression in der PR-Wahrheit |

### TP-6 · Weitere automatische Tests

| ID | Test | Prüft |
|---|---|---|
| TP-6.1 | BLE-Fehlerklassifikation: `SecurityException` → `PERMISSION_DENIED`, `BleProtocolException` → `PROTOCOL`, Text-Zuordnung für alle neun Gründe | Fehlerpfade (B-23) |
| TP-6.2 | `SwitchingSensorProvider` wechselt ohne Sampleverlust; `FakeSensorProvider` liefert programmatisch Samples | Provider-Wechsel |
| TP-6.3 | Migration v7→v8 mit Datenerhalt; `repSource` = `MANUAL` für Altzeilen | Migration |
| TP-6.4 | Zeitbasis-Fallunterscheidung v1/v2 (B-1) | Protokolltreue |
| TP-6.5 | Diagnose-Snapshot enthält Zähler, Gaps, ZUPT, Rate, Ablehnungsgründe, Plausibilität, Nachzählung | Diagnose |
| TP-6.6 | Profil mit `exerciseId` = UUID-String: Speichern/Laden/Ersetzen | Typwechsel (B-12) |
| TP-6.7 | `ResourceParityTest`: alle neuen Texte in beiden Sprachdateien, gleiche Formatargumente | i18n |
| TP-6.8 | Neue Komponenten in Dark/Light, 100 %/200 % Fontskala, alle Touch-Ziele ≥ 48 dp, Signal-Kontrast | UI-Vertrag |
| TP-6.9 | `SensorErrorReason` → je genau ein Text in beiden Sprachdateien | Fehlertexte |
| TP-6.10 | `SensorTraceRecorder`: schreibt in Debug-Builds, in Release **nicht**; JSONL ist mit Fusions Harness lesbar | Datenschutz (B-25) |
| TP-6.11 | Die Nachzählung zählt bei absichtlich verbogener Profilachse den **richtigen** Count, während die Live-Zählung danebenliegt | Die Nachzählung ist achsenunabhängig (nicht dieselbe Achse wie live) | VZ-2 | A |
| TP-6.12 | Ein Satz **ohne** Template bekommt keinen vollen Korrelations-Score; sein Score liegt unter der Annahmeschwelle | `noTemplate` wird mit `correlation = 0` bewertet | VZ-3 | A |
| TP-6.13 | Die Achse aus dem 5er-Satz weicht von der Achse aus der Einzel-Rep ab **und** zählt den 5er-Satz besser | Achse aus dem ganzen Satz statt aus einer Bewegung | VZ-1 | A |
| TP-6.14 | `varianceShare` wird als Achs-Güte ausgewertet und erscheint im Review des Kalibrier-Wizards | Die berechnete Achsqualität ist sichtbar, nicht nur intern | VZ-1 | A |
| TP-6.15 | Derselbe Rep wird bei 30 Hz und bei 50 Hz gleich erkannt | Die Template-Länge folgt der gemessenen Rate | VZ-5 | B |
| TP-6.16 | Ein Satz mit dem Verhältnis 0,3 (Pause-Rep) wird bei Sollwert 0,5 und bei Sollwert 0,3 unterschiedlich bewertet | Die erwartete Symmetrie ist eine Profilskala | VZ-4 | B |
| TP-6.17 | Der Lernpfad ändert bei einer Korrektur auch die Achse, nicht nur Prominenz, Dauer und Template | Achse ist Teil des gelernten Profils | VZ-6 | B |
| TP-6.18 | Die Accel-Schwelle wird aus **denselben** Rep-Positionen abgeleitet wie θ; ein Kandidat mit beiden Werten reproduziert den bestätigten Count | Beide Schwellen gelten für dasselbe Signal | VZ-7 | B |

### TP-7 · Geräteabnahme (nicht automatisierbar)

| ID | Szenario | Erwartung | Herkunft |
|---|---|---|---|
| TP-7.1 | **A1** Fünf Übungen ohne Kalibrierprofil | Rep-Diff = 0 je Satz | `HARDWARE_TESTPLAN` A1 |
| TP-7.2 | **A2** Dieselben Übungen nach echter Kalibrierung | Rep-Diff = 0 je Satz; Template wirkt | A2 |
| TP-7.3 | **A3** Langsame Wiederholungen (3–4 s exzentrisch) | keine vorzeitige Ablehnung, Diff = 0 | A3 |
| TP-7.4 | **A4** Reconnect mitten in der Session | ab dem Satz nach Reconnect Diff = 0; App zeigt wieder STREAMING | A4 |
| TP-7.5 | **A5** Übungswechsel mit verschiedenen Profilen | Diff = 0 je Satz, kein Template-Übersprechen | A5 |
| TP-7.6 | **A6** Falsche Rep-Zahl korrigieren | Korrektur wird als `SENSOR_CORRECTED` protokolliert; Lernpfad nutzt nur bestätigte Werte | A6 |
| TP-7.7 | **A7** Verbindungsabbruch ohne Reconnect | kein Absturz, klarer Zustand, manuelle Eingabe weiter möglich | A7 |
| TP-7.8 | **A8** Akkulaufzeit 45–60 min | keine Verbindungsabbrüche; App-Akkuverbrauch notiert | A8 |
| TP-7.9 | **A9** Reichweite 1–2 m, Handy in der Tasche | keine Aussetzer in normaler Trainingsdistanz | A9 |
| TP-7.10 | **H1** Pause-Reps mit Haltephase | Zählung = Handzählung; `zuptAbortedPending = 0` | H1 |
| TP-7.11 | **H2** Langsames Tempo | keine Ablehnung `PHASE_VALIDATION` | H2 |
| TP-7.12 | **H3** Kurze BLE-Aussetzer (0,3–0,5 s) | `largeGapCount > 0`, aber Diff = 0 | H3 |
| TP-7.13 | **H4** Nachzählung am Satzende | Vorschlag nur bei Abweichung; Übernahme setzt die Zahl; **keine** falsche Korrektur | H4 |
| TP-7.14 | Kern-Loop unter BLE-Betrieb: Zero-Tap-Session ohne Chip, mit Chip, mit Chip-Abriss | Rest startet und endet in allen drei Fällen unverändert | INV-1…INV-9 |
| TP-7.15 | Hintergrund: Bildschirm aus, Handy in der Tasche, Chip am Arm | Zählung läuft weiter; FGS vom Typ `connectedDevice` wird **nicht** abgelehnt | Android-14-Regel |
| TP-7.16 | Berechtigungs-Widerruf zur Laufzeit | App bleibt bedienbar, Zähler meldet `PERMISSION_DENIED` | INV-9 |
| TP-7.17 | Barrierefreiheit: TalkBack, 200 % Font, Kontrast | Zählerzahl wird vorgelesen, Hinweise assertive, keine abgeschnittenen Texte | `HARDWARE_TESTPLAN` D5/D6 |
| TP-7.18 | **Bewegungsart A** — Kurzhantel-Lat-Pulldown (freie Achse) | Rep-Diff je Satz dokumentiert; Abweichungen sind **erwartbar** und werden protokolliert, nicht als Fehler behandelt | VZ-8, `2026-09-19-rep-counting-per-uebung.md` Befund 2 |
| TP-7.19 | **Bewegungsart B** — Schrägzug / Seilzug (wechselnde Achse) | dito; zusätzlich: meldet die Kalibrierung eine schlechte Achse (`varianceShare` unter der Schwelle)? | VZ-8, VZ-1 |
| TP-7.20 | **Bewegungsart C** — Bizeps-Curls (Kurzhantel, stark asymmetrisch) | dito; zusätzlich: entspricht die Rep-Zahl der Szenario-A1-Erwartung? | VZ-8, VZ-4 |
| TP-7.21 | Auswertung **je Übung**, nie aggregiert | Der Bericht enthält eine Zeile je Übung; ein Gesamt-Exact-Match von 100 % darf keine Teilänfälle verdecken | VZ-8 |
| TP-7.22 | Der Bericht nennt **je Übung** die Zahl der Sätze, den Exact-Match-Anteil, den MAE und die Abweichungsrichtung | Keine Aggregation über Übungen hinweg (VZ-8) |

### TP-8 · Zuverlässigkeitsmessung — was gemessen wird und wie

| Metrik | Definition | Ziel | Quelle |
|---|---|---|---|
| Rep-Diff je Satz | `gezählt − bestätigt` je Satz | **0** in den Szenarien A1–A5 | Handzählung (Wahrheit) |
| Exact-Match-Rate | Anteil Sätze mit Diff 0 | 100 % **je Übung**, nie aggregiert | Manifest + Harness |
| MAE | mittlere absolute Abweichung je Übung | 0 für A1–A5 | Harness |
| Abweichungsrichtung | „zu viele" vs. „zu wenige" Reps | **je Übung** berichtet | Ablehnungsdiagnose |
| Ablehnungsgründe | Verteilung `ACCEL_VOTING` / `TEMPLATE_MATCH` / `PHASE_VALIDATION` / `QUALITY` | Grundlage für Parameterarbeit | `SetDiagnostics` |
| Lücken | `largeGapCount`, `interpolatedSamples` je Satz | Kennzahl der Funkstrecke | `SetDiagnostics` |
| ZUPT-Verwurf | `zuptAbortedPending` je Satz | 0 bei normalen Sätzen | `SetDiagnostics` |
| Rate | gemessene Abtastrate je Satz | 40–55 Hz nominal | `SetDiagnostics` |
| Plausibilitätsquote | Anteil Sätze mit `SUSPICIOUS` | Hinweis auf Schwellendrift | `SetDiagnostics` |
| Nachzählquote | Anteil Sätze mit Vorschlag; Anteil **falscher** Korrekturen | **0 falsche Korrekturen** | `SetDiagnostics` |
| Herkunftsverteilung | Anteil `MANUAL` / `SENSOR` / `SENSOR_CORRECTED` | Anteil korrigierter Sätze als Qualitätsmaß | `session_sets` |
| Akku | Verbrauch über 45–60 min | notiert, ohne Zielwert (keine Vergleichsbasis) | Gerät |

**Auswertungsregel (aus Fusions Recherche-Befund 2 übernommen):** Je Übung berichten, **nie aggregieren**. Ein Gesamt-Exact-Match von 100 % kann fünf von fünf Übungen verdecken, von denen zwei nur 3/5 schaffen. Rows, Pulldowns, Curls und Presses sind die erwartbar schwachen Fälle.

---

## Abnahme und Freigabegrenzen

### Freigabekriterien pro Welle

| Welle | Kriterien |
|---|---|
| 0 | Protokollspezifikation in Flowtimer vorhanden und mit dem Port identisch; Modul baut; bestehende Tests grün. |
| 1 | Alle 30 portierten Domain-Tests grün **ohne** Änderung der portierten Logik; kein Android-Import im Domänenmodul. |
| 2 | Alle 9 portierten BLE-Tests grün; B-1-Fall getestet; FGS-/Berechtigungskombination auf dem Zielgerät bestätigt. |
| 3 | Kalibrier-Wizard-Durchlauf grün; Profilpersistenz und -rollback grün; Migration v7→v8 mit Datenerhalt grün; Kaskade bei Übungslöschung grün. |
| 4 | INV-1…INV-9 je durch einen Test belegt; **alle acht bestehenden `SessionControllerTest`-Fälle unverändert grün**. |
| 5 | Neue Komponenten in Dark/Light und 100 %/200 % Fontskala geprüft; Touch-Ziele ≥ 48 dp; `ResourceParityTest` grün; Kontrast geprüft. |
| 6 | `SensorTraceRecorder` schreibt nur im Debug-Build; Korpus liefert reproduzierbare Zählstände; Harness-Report erzeugbar. |
| 7 | Szenarien A1–A5 über ≥ 3 unabhängige Sessions, **je Übung** Diff = 0; A6–A9 und H1–H4 bestanden; Kern-Loop unter allen drei Chip-Zuständen unverändert. |

### Was nach Welle 7 **nicht** behauptet werden darf

* **Keine hardwareperfekte Erkennung zugesichert.** Ein Exact-Match von 100 % in einer Kampagne über wenige Übungen und Geräte ist **kein** Beweis für beliebige Übungen, Geräte oder Nutzer. Die belegte Aussage ist: „In den Szenarien A1–A5, über drei Sessions, mit den Geräten X und Y, lag der Rep-Diff je Satz bei 0."
* **Keine Freigabe der Release-Gates Precision ≥ 98 % / Recall ≥ 97 %.** Diese Gates stammen aus Fusions Planung und haben dort **keine** Datengrundlage; Flowtimer übernimmt sie **nicht** automatisch.
* **Keine Aktivierung von `accelEnabled` oder `orientationTrackingEnabled`.** Beide bleiben zu, bis die Gerätekampagne es erlaubt (B-Code-6).
* **Keine Verallgemeinerung der synthetisch abgeleiteten Schwellen.** Die Werte aus ADR-0028 sind Startwerte; die erste echte Kampagne weist nach, ob sie tragen.
* **Keine Aussage über Akkuverbrauch ohne Vergleichsbasis.**

### Produkt-Aussage, die nach Welle 7 tragen muss

Der Zähler ist ein **Vorschlag mit Korrekturmöglichkeit**, kein Zwang. Die ehrliche Formulierung gegenüber Nutzern:

* Die App **zählt mit**, wenn ein Chip verbunden und kalibriert ist.
* Die Zahl ist ein **Vorschlag**; sie steht sichtbar mit ihrer Herkunft da und ist vor dem Speichern korrigierbar.
* Fehlt der Chip, ändert sich **nichts**: die manuelle Eingabe und der Zero-Tap-Loop funktionieren unverändert.
* Der Zähler **steuert nichts**: weder Set-Grenzen noch Pausen.

### Datenschutz und lokale Diagnose

| Aspekt | Regelung |
|---|---|
| Rohsamples | Nur in **debugbaren Builds** geschrieben (B-25, gleiche Entscheidung wie Fusion ADR-0023). In der Release-App existiert **kein** Schreibpfad für Sensordaten. |
| Datenabfluss | Flowtimer hat **keine** `INTERNET`-Berechtigung. Chipdaten können die App nicht verlassen. `allowBackup="false"` verhindert zusätzlich ein Cloud-Backup der lokalen Daten. |
| Geräteidentifikator | Die BLE-Adresse ist der technische Profilschlüssel, wird **nirgends angezeigt** und nicht exportiert. In der Oberfläche erscheint nur ein vom Nutzer vergebener oder aus der Adresse abgeleiteter **Kurzanzeigename** (Muster: Fusions `shortDeviceLabel`). |
| Rechte der Nutzerdaten | Die bestehende Aktion „Alle Daten löschen" muss auch die **Kalibrierprofile** löschen. Die bestehende Reihenfolge (Engine beenden → `TrainingDataWiped` → Recorder räumt auf) wird um die Profiltabelle erweitert. |
| Aufbewahrung | Diagnose-Snapshots nur im Speicher (letzter Satz), so wie heute der Fusion-Stand. |

---

## Dokumentationsvalidierung

### Prüfumfang

Dieses Dokument wurde gegen **beide** Repositories geprüft. Grundlage sind ausschließlich gelesene Quellen, keine Projektgraphen und keine Annahmen über nicht gelesene Dateien.

| Prüfgegenstand | Umfang | Ergebnis |
|---|---|---|
| Fusion-Quellbestand | `domain/sensor` (36 Code- + 30 Test-Dateien), `data/sensor` (14 Code- + 9 Test-Dateien + 1 Manifest), `feature/workout` (21 Code- + 24 Test-Dateien), `core/common` (6 Dateien), `docs/` (12 Belege), `tools/` (2 Dateien) | vollständig inventarisiert; jede Datei ist namentlich genannt (maschinell gegengeprüft) |
| Fusion-Tests | 30 Dateien in `domain/sensor/src/test` (davon 8 Werkzeug-/Harness-Dateien), 9 in `data/sensor/src/test`, 24 in `feature/workout/src/test` | im Testplan referenziert; alle 63 sind namentlich im Belegregister geführt |
| Flowtimer-Quellbestand | alle 78 Dateien unter `app/src/main/java`, 23 Testdateien unter `app/src/test` und `app/src/androidTest`, `training-core`, Manifest, Build-Dateien, Ressourcen | inventarisiert (T-1.1–T-1.49); jede Datei ist namentlich genannt |
| Build-Zustand | `.\gradlew.bat --offline :app:testDebugUnitTest :app:lintDebug` | **BUILD SUCCESSFUL** (2 min 39 s, 42 Aufgaben; Lint-Report erzeugt, Unit-Tests waren UP-TO-DATE und wurden in diesem Lauf **nicht** neu ausgeführt). Der Lauf betraf den Bestand **vor** der Phase-17-Fortschreibung; er ist ein Ausgangsnachweis, kein Nachweis des Endstands. |
| Arbeitsbaum | `git status` Flowtimer und Fusion | 30 geänderte Flowtimer-Dateien (24 UI-/Ressourcen, 6 Planung/Test) zum Zeitpunkt der Prüfung; 6 unversionierte Fusion-Logdateien. **Vergleichsbasis für den Endstand: SHA-256 `b6a235c919e9545e3680b761c4038b67efac94e4c4d0db5478d32d78177cc118` über 1169 versionierte Dateien.** |
| Android-Plattformregeln | FGS-Typ `connectedDevice`, `BLUETOOTH_SCAN`, `neverForLocation` | über Sekundärquellen recherchiert; **als Prüfpunkt markiert** (B-10, TP-6.1, TP-7.16). Die Primärquelle (`developer.android.com/develop/background-work/services/fgs/service-types`) war nicht extrahierbar und ist vor der Umsetzung am Zielgerät zu verifizieren. |

### Quellenabdeckung

* **Jede** in `## Quellen- und Funktionsinventar` gelistete Fusion-Funktion hat in `## Übernahmematrix` genau eine Entscheidung und genau eine Zielreferenz.
* **Jede** Übernahmeentscheidung verweist auf einen Zielpfad, der entweder in `## Dateiänderungsmatrix` oder als NEU-Datei benannt ist.
* **Jede** Welle verweist auf Positionen der Dateiänderungsmatrix.
* **Jeder** Test in `## Testplan` verweist auf mindestens eine Inventar-ID.
* **Jeder** Blocker aus `## Blocker und offene Nachweise` nennt die betroffenen Funktionen und das erforderliche Artefakt.

### Interne Konsistenz

* Die Invarianten INV-1…INV-9 aus `## Getrennte Telefon- und BLE-Zustandsflüsse` haben je mindestens einen Test in TP-3.
* Die Pflichtaussagen sind im Text gesetzt: die Trennung der Steuerungswege, der Schutz des Nutzer-Arbeitsstands, der Verzicht auf eine Zusage hardwareperfekter Erkennung und die Trennung von Dokumentationsvalidierung und Funktionsnachweis.
* Widersprüche wurden aufgelöst: der Widerspruch zwischen „Fusion zählt live" (ADR-0014) und „Gate 11b fehlt" ist als **Abweichung mit Nachweisbedarf** geführt, nicht als Freigabe.

### Offene Punkte dieses Dokuments

| # | Offener Punkt | Warum hier nicht abschließend | Wer entscheidet |
|---|---|---|---|
| 1 | Genaues Auslöseschema „Set beginnt / Set endet" inklusive Sonderfall „erstes Set ohne vorheriges Ablegen" | Hängt davon ab, ob der Chip schon beim Set-Start streamen muss oder erst nach dem Ablegen; das ist eine Bedienungsentscheidung | Nutzer |
| 2 | Modulgrenze `:sensor-core` oder Paket in `:app` | Beides funktional gleichwertig; B-1 empfiehlt das Modul | Nutzer |
| 3 | Standardverhalten bei Abweichung Zählstand ≠ geplante Reps (automatisch übernehmen vs. Hinweis + Bestätigung) | Weicht vom Zero-Tap-Versprechen ab und ist eine Produktentscheidung | Nutzer |
| 4 | Rolle der Gerätetaste am Chip in Flowtimer | Fusion bindet sie an Zählen/Satz-Ende; Flowtimers Set-Grenze kommt vom Telefon | Nutzer |
| 5 | Umfang des Lernpfads (automatische Profilverbesserung) in der ersten Ausbaustufe | Er braucht bestätigte Zahlen und damit Kampagnendaten | nach Welle 7 |
| 6 | Neue Typografie-Rolle für den Zählerwert (Mono-Rolle statt Doto) | Setzt den Nothing-Vertrag für Nicht-Timer-Zahlen fest | Nutzer/Design |

### Abgrenzung zur späteren Funktionsprüfung

Dies ist Dokumentationsvalidierung, keine Funktions- oder Hardwareverifikation. Konkret heißt das:

* Die portierten Algorithmen sind **nicht** implementiert; die portierten Tests sind **nicht** ausgeführt.
* Die Genauigkeit der Zählung ist **nicht** gemessen.
* Die BLE-Verbindung ist **nicht** gegen ein Gerät getestet.
* Der Android-14+-FGS-Pfad ist **nicht** auf dem Zielgerät bestätigt.
* Der Build-Lauf, der oben zitiert wird, betraf den **unveränderten** Bestand vor diesem Umbau.

Erst die Wellen 1–6 mit ihren Abnahmekriterien und danach die Geräteabnahme (Welle 7) liefern den Nachweis. Vorher gilt: **Keine hardwareperfekte Erkennung zugesichert.**

---

## Anhang A · Vollständige Dateiliste der übernommenen Fusion-Dateien

*(Kurzform der Inventartabelle; Zeilenzahlen siehe `## Quellen- und Funktionsinventar`.)*

**`domain/sensor` (Fusion, 38 Dateien):** `ActiveSetController.kt`, `ActiveSetPhase.kt`, `CalibrationProfileRepository.kt`, `DeviceEvent.kt`, `ExerciseEnginePipeline.kt`, `OrientationTracker.kt`, `PeakDetector.kt`, `PhaseValidator.kt`, `QualityScorer.kt`, `RecountSignal.kt`, `RepCountPlausibility.kt`, `RepCounter.kt`, `RepRejectionReason.kt`, `SampleRateEstimator.kt`, `SensorErrorReason.kt`, `SensorHealth.kt`, `SensorModels.kt`, `SensorProvider.kt`, `SensorSampleMagnitudes.kt`, `SetDiagnostics.kt`, `SetDiagnosticsLog.kt`, `SetRecount.kt`, `SetTrace.kt`, `SignalChain.kt`, `TemplateMatcher.kt`, `ZuptDetector.kt`, `calibration/CalibrationController.kt`, `calibration/CalibrationCounting.kt`, `calibration/CalibrationFailure.kt`, `calibration/CalibrationLiveEstimator.kt`, `calibration/CalibrationRefiner.kt`, `calibration/CalibrationSweep.kt`, `calibration/JacobiResult.kt`, `calibration/Pca.kt`, `calibration/ProfileLearningEvent.kt`, `calibration/ProfileLearningPolicy.kt` sowie 31 Testdateien.

**`data/sensor` (Fusion, 15 Dateien):** `BatchDedupTracker.kt`, `BleErrorMapper.kt`, `BleProtocolParser.kt`, `BleSensorProvider.kt`, `DataStoreCalibrationProfileRepository.kt`, `FakeSensorProvider.kt`, `GattOperationQueue.kt`, `GattTransport.kt`, `InMemorySetDiagnosticsLog.kt`, `JitterBuffer.kt`, `MtuNegotiator.kt`, `SensorSampleFanout.kt`, `SwitchingSensorProvider.kt`, `di/SensorDataModule.kt`, `src/main/AndroidManifest.xml` sowie 9 Testdateien.

**`feature/workout` (Fusion, 18 relevante Dateien):** `CalibrationUiError.kt`, `CalibrationViewModel.kt`, `CalibrationWizardScreen.kt`, `PlausibilityHint.kt`, `RecountSuggestion.kt`, `RepSourceTracker.kt`, `SensorErrorText.kt`, `SensorWaveform.kt`, `SetEntryHero.kt`, `SetLogController.kt`, `SetReportText.kt`, `TrainErrorEvent.kt`, `TrainScreen.kt`, `TrainViewModel.kt`, `WorkoutConsoleState.kt`, `shadow/JsonlShadowSessionRecorder.kt`, `shadow/ShadowSessionRecorder.kt`, `shadow/di/ShadowRecorderModule.kt` sowie 24 Testdateien.

**`core/common` (Fusion, 4 Dateien, nur als Vorbild):** `AppError.kt`, `AppResult.kt`, `Clock.kt`, `DispatcherProvider.kt`.

**Fusion-Dokumentation (12 Dateien):** siehe F-5.1 bis F-5.12.

## Anhang B · Quellenbeleg-Register (maschinenlesbar)

Jede Zeile ist ein belegter Fundort: Repository, relativer Pfad, Zeilenbereich, Symbol. Die Zeilenbereiche wurden gegen den gelesenen Arbeitsstand geprüft (Datei vorhanden, Bereich innerhalb der Datei).

### Fusion · Zählpipeline (domain/sensor) — 68 Belege

- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 18-30 · SignalChain -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 18-30 | SignalChain --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 68-80 · SignalChain.process -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 68-80 | SignalChain.process --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 132-144 · SignalChain.updateCalibration -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 132-144 | SignalChain.updateCalibration --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 198-210 · SignalChain.resetCountingReadiness -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 198-210 | SignalChain.resetCountingReadiness --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 216-228 · OneEuroFilter -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 216-228 | OneEuroFilter --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt` · 268-280 · EnvelopeDetector -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SignalChain.kt | 268-280 | EnvelopeDetector --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt` · 32-44 · PeakDetector -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt | 32-44 | PeakDetector --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt` · 136-148 · PeakDetector.process -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt | 136-148 | PeakDetector.process --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt` · 186-198 · PeakDetector.evaluatePeak -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PeakDetector.kt | 186-198 | PeakDetector.evaluatePeak --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt` · 49-61 · TemplateMatcher -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt | 49-61 | TemplateMatcher --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt` · 94-106 · TemplateMatcher.addToPool -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt | 94-106 | TemplateMatcher.addToPool --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt` · 113-125 · TemplateMatcher.match -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt | 113-125 | TemplateMatcher.match --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt` · 207-219 · TemplateMatcher.dtwSimilarity -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/TemplateMatcher.kt | 207-219 | TemplateMatcher.dtwSimilarity --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PhaseValidator.kt` · 22-34 · PhaseValidator -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PhaseValidator.kt | 22-34 | PhaseValidator --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PhaseValidator.kt` · 27-39 · PhaseValidator.validate -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/PhaseValidator.kt | 27-39 | PhaseValidator.validate --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt` · 32-44 · QualityScorer -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt | 32-44 | QualityScorer --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt` · 61-73 · QualityScorer.score -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt | 61-73 | QualityScorer.score --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt` · 112-119 · QualityScorer.updateExpectations -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/QualityScorer.kt | 112-119 | QualityScorer.updateExpectations --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 52-64 · RepCounter -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 52-64 | RepCounter --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 93-105 · RepCounter.process -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 93-105 | RepCounter.process --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 149-161 · RepCounter.pendingComplete -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 149-161 | RepCounter.pendingComplete --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 185-197 · RepCounter.decide -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 185-197 | RepCounter.decide --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 273-285 · RepCounter.windowDurationMs -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 273-285 | RepCounter.windowDurationMs --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 284-296 · RepCounter.trackForAdaptation -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 284-296 | RepCounter.trackForAdaptation --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt` · 345-357 · RepCounter.abortPending -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCounter.kt | 345-357 | RepCounter.abortPending --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 11-23 · ExerciseEngineConfig -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 11-23 | ExerciseEngineConfig --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 133-145 · RepEvent -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 133-145 | RepEvent --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 158-170 · ExerciseEnginePipeline -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 158-170 | ExerciseEnginePipeline --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 322-334 · ExerciseEnginePipeline.processSample -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 322-334 | ExerciseEnginePipeline.processSample --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 358-370 · ExerciseEnginePipeline.interpolateGap -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 358-370 | ExerciseEnginePipeline.interpolateGap --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 478-490 · ExerciseEnginePipeline.applyZupt -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 478-490 | ExerciseEnginePipeline.applyZupt --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 532-544 · ExerciseEnginePipeline.checkPlausibility -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 532-544 | ExerciseEnginePipeline.checkPlausibility --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt` · 558-570 · ExerciseEnginePipeline.onLargeGap -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ExerciseEnginePipeline.kt | 558-570 | ExerciseEnginePipeline.onLargeGap --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt` · 38-50 · ActiveSetController -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt | 38-50 | ActiveSetController --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt` · 166-178 · ActiveSetController.start -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt | 166-178 | ActiveSetController.start --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt` · 355-367 · ActiveSetController.stop -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt | 355-367 | ActiveSetController.stop --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt` · 434-446 · ActiveSetController.abort -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt | 434-446 | ActiveSetController.abort --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt` · 476-488 · ActiveSetController.finishAndTakeTrace -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetController.kt | 476-488 | ActiveSetController.finishAndTakeTrace --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetPhase.kt` · 8-20 · ActiveSetPhase -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetPhase.kt | 8-20 | ActiveSetPhase --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetPhase.kt` · 18-24 · SetAbortReason -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ActiveSetPhase.kt | 18-24 | SetAbortReason --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ZuptDetector.kt` · 38-50 · ZuptDetector -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ZuptDetector.kt | 38-50 | ZuptDetector --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ZuptDetector.kt` · 124-136 · ZuptDetector.onSample -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/ZuptDetector.kt | 124-136 | ZuptDetector.onSample --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/OrientationTracker.kt` · 22-34 · OrientationTracker -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/OrientationTracker.kt | 22-34 | OrientationTracker --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/OrientationTracker.kt` · 50-62 · OrientationTracker.update -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/OrientationTracker.kt | 50-62 | OrientationTracker.update --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SampleRateEstimator.kt` · 22-34 · SampleRateEstimator -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SampleRateEstimator.kt | 22-34 | SampleRateEstimator --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SampleRateEstimator.kt` · 61-73 · SampleRateEstimator.onSample -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SampleRateEstimator.kt | 61-73 | SampleRateEstimator.onSample --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCountPlausibility.kt` · 28-40 · RepCountPlausibility -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCountPlausibility.kt | 28-40 | RepCountPlausibility --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCountPlausibility.kt` · 73-85 · RepCountPlausibility.check -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepCountPlausibility.kt | 73-85 | RepCountPlausibility.check --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetRecount.kt` · 28-40 · SetRecount -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetRecount.kt | 28-40 | SetRecount --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetRecount.kt` · 57-69 · SetRecount.count -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetRecount.kt | 57-69 | SetRecount.count --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RecountSignal.kt` · 13-25 · RecountSignal -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RecountSignal.kt | 13-25 | RecountSignal --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetDiagnostics.kt` · 12-24 · SetDiagnostics -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetDiagnostics.kt | 12-24 | SetDiagnostics --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetTrace.kt` · 9-21 · SetTrace -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetTrace.kt | 9-21 | SetTrace --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepRejectionReason.kt` · 15-27 · RepRejectionReason -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/RepRejectionReason.kt | 15-27 | RepRejectionReason --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt` · 8-20 · SignalQuality -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt | 8-20 | SignalQuality --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt` · 19-31 · SensorTransport -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt | 19-31 | SensorTransport --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt` · 37-49 · SensorHealth -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorHealth.kt | 37-49 | SensorHealth --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorErrorReason.kt` · 24-36 · SensorErrorReason -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorErrorReason.kt | 24-36 | SensorErrorReason --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt` · 7-19 · SensorSample -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt | 7-19 | SensorSample --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt` · 21-33 · ProcessedFrame -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt | 21-33 | ProcessedFrame --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt` · 78-90 · CalibrationProfile -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorModels.kt | 78-90 | CalibrationProfile --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorProvider.kt` · 11-23 · SensorProvider -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorProvider.kt | 11-23 | SensorProvider --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorProvider.kt` · 47-53 · ExerciseEngine -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorProvider.kt | 47-53 | ExerciseEngine --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/DeviceEvent.kt` · 8-20 · DeviceEventId -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/DeviceEvent.kt | 8-20 | DeviceEventId --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/DeviceEvent.kt` · 23-27 · DeviceEvent -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/DeviceEvent.kt | 23-27 | DeviceEvent --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorSampleMagnitudes.kt` · 10-15 · SensorSample.accelMagnitude -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SensorSampleMagnitudes.kt | 10-15 | SensorSample.accelMagnitude --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/CalibrationProfileRepository.kt` · 16-28 · CalibrationProfileRepository -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/CalibrationProfileRepository.kt | 16-28 | CalibrationProfileRepository --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetDiagnosticsLog.kt` · 11-17 · SetDiagnosticsLog -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/SetDiagnosticsLog.kt | 11-17 | SetDiagnosticsLog --> -->

### Fusion · Kalibrierung (domain/sensor/calibration) — 19 Belege

- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt` · 120-132 · CalibrationController -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 120-132 | CalibrationController --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt` · 321-333 · CalibrationController.start -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 321-333 | CalibrationController.start --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt` · 360-372 · CalibrationController.finishStage -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 360-372 | CalibrationController.finishStage --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt` · 413-425 · CalibrationController.finalize -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 413-425 | CalibrationController.finalize --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt` · 506-518 · CalibrationController.calibrateAccelThreshold -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationController.kt | 506-518 | CalibrationController.calibrateAccelThreshold --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt` · 64-76 · restStats -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt | 64-76 | restStats --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt` · 118-130 · axisAnalysis -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt | 118-130 | axisAnalysis --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt` · 172-184 · candidateSignals -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt | 172-184 | candidateSignals --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt` · 229-241 · knownCountSweep -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationSweep.kt | 229-241 | knownCountSweep --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationCounting.kt` · 18-30 · zaehleEdge -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationCounting.kt | 18-30 | zaehleEdge --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationLiveEstimator.kt` · 19-31 · CalibrationLiveEstimator -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationLiveEstimator.kt | 19-31 | CalibrationLiveEstimator --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationRefiner.kt` · 30-42 · CalibrationRefiner -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationRefiner.kt | 30-42 | CalibrationRefiner --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationRefiner.kt` · 45-57 · CalibrationRefiner.refine -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationRefiner.kt | 45-57 | CalibrationRefiner.refine --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/ProfileLearningPolicy.kt` · 8-20 · ProfileLearningPolicy -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/ProfileLearningPolicy.kt | 8-20 | ProfileLearningPolicy --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/ProfileLearningEvent.kt` · 11-23 · ProfileLearningEvent -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/ProfileLearningEvent.kt | 11-23 | ProfileLearningEvent --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationFailure.kt` · 16-28 · CalibrationFailure -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/CalibrationFailure.kt | 16-28 | CalibrationFailure --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/Pca.kt` · 6-18 · jacobiEigen3 -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/Pca.kt | 6-18 | jacobiEigen3 --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/Pca.kt` · 52-64 · principalAxis -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/Pca.kt | 52-64 | principalAxis --> -->
- `FUSION` · `domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/JacobiResult.kt` · 12-15 · JacobiResult -->
<!-- source-ref: FUSION | domain/sensor/src/main/kotlin/com/dropsync/domain/sensor/calibration/JacobiResult.kt | 12-15 | JacobiResult --> -->

### Fusion · BLE-Transport (data/sensor) — 34 Belege

- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt` · 8-20 · BleProtocolException -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 8-20 | BleProtocolException --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt` · 20-32 · BleProtocolParser -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 20-32 | BleProtocolParser --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt` · 43-55 · BleProtocolParser.parseBatch -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 43-55 | BleProtocolParser.parseBatch --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt` · 95-107 · BleProtocolParser.timestampOf -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 95-107 | BleProtocolParser.timestampOf --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt` · 101-113 · BleProtocolParser.encodeBatch -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleProtocolParser.kt | 101-113 | BleProtocolParser.encodeBatch --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 88-100 · BleSensorProvider -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 88-100 | BleSensorProvider --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 179-191 · BleSensorProvider.connect -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 179-191 | BleSensorProvider.connect --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 416-428 · BleSensorProvider.startStreamingTransport -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 416-428 | BleSensorProvider.startStreamingTransport --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 479-491 · BleSensorProvider.handleSensorBatch -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 479-491 | BleSensorProvider.handleSensorBatch --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 619-631 · BleSensorProvider.cleanupConnection -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 619-631 | BleSensorProvider.cleanupConnection --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 646-658 · BleSensorProvider.updateHealth -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 646-658 | BleSensorProvider.updateHealth --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 674-686 · BleSensorProvider.hasBlePermissions -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 674-686 | BleSensorProvider.hasBlePermissions --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 741-753 · GattEvent -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 741-753 | GattEvent --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt` · 790-802 · BleGattClient -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleSensorProvider.kt | 790-802 | BleGattClient --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt` · 22-34 · GattTransportListener -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt | 22-34 | GattTransportListener --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt` · 56-68 · GattTransport -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt | 56-68 | GattTransport --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt` · 101-113 · AndroidGattTransport -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattTransport.kt | 101-113 | AndroidGattTransport --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattOperationQueue.kt` · 30-42 · GattOperationQueue -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/GattOperationQueue.kt | 30-42 | GattOperationQueue --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/MtuNegotiator.kt` · 17-29 · MtuNegotiator -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/MtuNegotiator.kt | 17-29 | MtuNegotiator --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/MtuNegotiator.kt` · 98-110 · MtuNegotiationSession -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/MtuNegotiator.kt | 98-110 | MtuNegotiationSession --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BatchDedupTracker.kt` · 16-28 · BatchDedupTracker -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BatchDedupTracker.kt | 16-28 | BatchDedupTracker --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BatchDedupTracker.kt` · 68-80 · BatchDedupTracker.shouldSkip -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BatchDedupTracker.kt | 68-80 | BatchDedupTracker.shouldSkip --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/JitterBuffer.kt` · 26-38 · JitterBuffer -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/JitterBuffer.kt | 26-38 | JitterBuffer --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/SensorSampleFanout.kt` · 32-44 · SensorSampleFanout -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/SensorSampleFanout.kt | 32-44 | SensorSampleFanout --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/SwitchingSensorProvider.kt` · 26-38 · SwitchingSensorProvider -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/SwitchingSensorProvider.kt | 26-38 | SwitchingSensorProvider --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/FakeSensorProvider.kt` · 23-35 · FakeSensorProvider -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/FakeSensorProvider.kt | 23-35 | FakeSensorProvider --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleErrorMapper.kt` · 23-35 · BleErrorMapper -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleErrorMapper.kt | 23-35 | BleErrorMapper --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleErrorMapper.kt` · 43-55 · BleErrorMapper.classify -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/BleErrorMapper.kt | 43-55 | BleErrorMapper.classify --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/InMemorySetDiagnosticsLog.kt` · 17-26 · InMemorySetDiagnosticsLog -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/InMemorySetDiagnosticsLog.kt | 17-26 | InMemorySetDiagnosticsLog --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt` · 55-67 · DataStoreCalibrationProfileRepository -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt | 55-67 | DataStoreCalibrationProfileRepository --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt` · 294-306 · DataStoreCalibrationProfileRepository.encode -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt | 294-306 | DataStoreCalibrationProfileRepository.encode --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt` · 345-357 · DataStoreCalibrationProfileRepository.decode -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt | 345-357 | DataStoreCalibrationProfileRepository.decode --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt` · 448-460 · DataStoreCalibrationProfileRepository.decodeLegacy -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/DataStoreCalibrationProfileRepository.kt | 448-460 | DataStoreCalibrationProfileRepository.decodeLegacy --> -->
- `FUSION` · `data/sensor/src/main/kotlin/com/dropsync/data/sensor/di/SensorDataModule.kt` · 29-41 · SensorDataModule -->
<!-- source-ref: FUSION | data/sensor/src/main/kotlin/com/dropsync/data/sensor/di/SensorDataModule.kt | 29-41 | SensorDataModule --> -->

### Fusion · Sonstiges — 2 Belege

- `FUSION` · `data/sensor/src/main/AndroidManifest.xml` · 10-22 · uses-permission BLE -->
<!-- source-ref: FUSION | data/sensor/src/main/AndroidManifest.xml | 10-22 | uses-permission BLE --> -->
- `FUSION` · `feature/workout/src/test/kotlin/com/dropsync/feature/workout/SensorOptionalBetriebTest.kt` · 44-56 · SensorOptionalBetriebTest -->
<!-- source-ref: FUSION | feature/workout/src/test/kotlin/com/dropsync/feature/workout/SensorOptionalBetriebTest.kt | 44-56 | SensorOptionalBetriebTest --> -->

### Fusion · Build-Konfiguration — 2 Belege

- `FUSION` · `data/sensor/build.gradle.kts` · 37-49 · data-sensor dependencies -->
<!-- source-ref: FUSION | data/sensor/build.gradle.kts | 37-49 | data-sensor dependencies --> -->
- `FUSION` · `domain/sensor/build.gradle.kts` · 20-28 · domain-sensor dependencies -->
<!-- source-ref: FUSION | domain/sensor/build.gradle.kts | 20-28 | domain-sensor dependencies --> -->

### Fusion · Feature-Integration (feature/workout) — 36 Belege

- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt` · 113-125 · TrainViewModel -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 113-125 | TrainViewModel --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt` · 538-550 · TrainViewModel.logSet -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 538-550 | TrainViewModel.logSet --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt` · 730-742 · TrainViewModel.learnFromTrace -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 730-742 | TrainViewModel.learnFromTrace --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt` · 1283-1295 · TrainViewModel.startCountedSet -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 1283-1295 | TrainViewModel.startCountedSet --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt` · 1321-1333 · TrainViewModel.stopCountedSet -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainViewModel.kt | 1321-1333 | TrainViewModel.stopCountedSet --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 179-191 · PlausibilityHintRow -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 179-191 | PlausibilityHintRow --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 204-216 · RecountSuggestionRow -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 204-216 | RecountSuggestionRow --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 312-324 · CountedZeroHint -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 312-324 | CountedZeroHint --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 332-344 · SensorHeaderRow -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 332-344 | SensorHeaderRow --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 459-471 · SetEntryHero -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 459-471 | SetEntryHero --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 703-715 · LiveCountHero -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 703-715 | LiveCountHero --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 746-758 · LiveCountStartRow -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 746-758 | LiveCountStartRow --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt` · 798-810 · RepSourceLine -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetEntryHero.kt | 798-810 | RepSourceLine --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/RepSourceTracker.kt` · 17-29 · RepSourceTracker -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/RepSourceTracker.kt | 17-29 | RepSourceTracker --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/WorkoutConsoleState.kt` · 31-43 · RepsSource -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/WorkoutConsoleState.kt | 31-43 | RepsSource --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/WorkoutConsoleState.kt` · 77-88 · repsSourceOf -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/WorkoutConsoleState.kt | 77-88 | repsSourceOf --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/PlausibilityHint.kt` · 20-32 · PlausibilityHint -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/PlausibilityHint.kt | 20-32 | PlausibilityHint --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/PlausibilityHint.kt` · 42-46 · toHintOrNull -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/PlausibilityHint.kt | 42-46 | toHintOrNull --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/RecountSuggestion.kt` · 14-20 · RecountSuggestion -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/RecountSuggestion.kt | 14-20 | RecountSuggestion --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/RecountSuggestion.kt` · 19-20 · toSuggestionOrNull -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/RecountSuggestion.kt | 19-20 | toSuggestionOrNull --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetReportText.kt` · 12-24 · SetReportText -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetReportText.kt | 12-24 | SetReportText --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SensorErrorText.kt` · 18-29 · SensorErrorReason.messageRes -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SensorErrorText.kt | 18-29 | SensorErrorReason.messageRes --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SensorWaveform.kt` · 43-55 · SensorWaveform -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SensorWaveform.kt | 43-55 | SensorWaveform --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt` · 45-57 · CalibrationViewModel -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt | 45-57 | CalibrationViewModel --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt` · 174-186 · CalibrationViewModel.start -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt | 174-186 | CalibrationViewModel.start --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt` · 283-295 · CalibrationViewModel.finishStage -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt | 283-295 | CalibrationViewModel.finishStage --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt` · 303-315 · CalibrationViewModel.confirmAndSave -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationViewModel.kt | 303-315 | CalibrationViewModel.confirmAndSave --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationWizardScreen.kt` · 70-82 · CalibrationWizardScreen -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationWizardScreen.kt | 70-82 | CalibrationWizardScreen --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationUiError.kt` · 13-21 · CalibrationUiError -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/CalibrationUiError.kt | 13-21 | CalibrationUiError --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainErrorEvent.kt` · 13-25 · TrainErrorEvent -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/TrainErrorEvent.kt | 13-25 | TrainErrorEvent --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetLogController.kt` · 48-60 · SetLogController -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/SetLogController.kt | 48-60 | SetLogController --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt` · 22-34 · ShadowSessionRecorder -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt | 22-34 | ShadowSessionRecorder --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt` · 58-70 · SampleWindow -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt | 58-70 | SampleWindow --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt` · 93-105 · ShadowDiffEvent -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/ShadowSessionRecorder.kt | 93-105 | ShadowDiffEvent --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/JsonlShadowSessionRecorder.kt` · 30-42 · JsonlShadowSessionRecorder -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/JsonlShadowSessionRecorder.kt | 30-42 | JsonlShadowSessionRecorder --> -->
- `FUSION` · `feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/di/ShadowRecorderModule.kt` · 28-40 · ShadowRecorderModule -->
<!-- source-ref: FUSION | feature/workout/src/main/kotlin/com/dropsync/feature/workout/shadow/di/ShadowRecorderModule.kt | 28-40 | ShadowRecorderModule --> -->

### Fusion · Kernverträge (core/common) — 4 Belege

- `FUSION` · `core/common/src/main/kotlin/com/dropsync/core/common/Clock.kt` · 15-19 · Clock -->
<!-- source-ref: FUSION | core/common/src/main/kotlin/com/dropsync/core/common/Clock.kt | 15-19 | Clock --> -->
- `FUSION` · `core/common/src/main/kotlin/com/dropsync/core/common/DispatcherProvider.kt` · 11-20 · DispatcherProvider -->
<!-- source-ref: FUSION | core/common/src/main/kotlin/com/dropsync/core/common/DispatcherProvider.kt | 11-20 | DispatcherProvider --> -->
- `FUSION` · `core/common/src/main/kotlin/com/dropsync/core/common/AppError.kt` · 9-21 · AppError -->
<!-- source-ref: FUSION | core/common/src/main/kotlin/com/dropsync/core/common/AppError.kt | 9-21 | AppError --> -->
- `FUSION` · `core/common/src/main/kotlin/com/dropsync/core/common/AppResult.kt` · 9-21 · AppResult -->
<!-- source-ref: FUSION | core/common/src/main/kotlin/com/dropsync/core/common/AppResult.kt | 9-21 | AppResult --> -->

### Fusion · ADR — 5 Belege

- `FUSION` · `docs/adr/0014-neue-pipeline-zaehlt-live-ohne-11b-hardwarefreigabe.md` · 40-52 · ADR-0014 Entscheidung -->
<!-- source-ref: FUSION | docs/adr/0014-neue-pipeline-zaehlt-live-ohne-11b-hardwarefreigabe.md | 40-52 | ADR-0014 Entscheidung --> -->
- `FUSION` · `docs/adr/0016-flowtimer-integration-hebt-fusionsdesign-punkte-auf.md` · 52-64 · ADR-0016 Entscheidung -->
<!-- source-ref: FUSION | docs/adr/0016-flowtimer-integration-hebt-fusionsdesign-punkte-auf.md | 52-64 | ADR-0016 Entscheidung --> -->
- `FUSION` · `docs/adr/0017-accel-voting-aktiviert-sich-per-kalibrierter-schwelle.md` · 47-59 · ADR-0017 Entscheidung -->
<!-- source-ref: FUSION | docs/adr/0017-accel-voting-aktiviert-sich-per-kalibrierter-schwelle.md | 47-59 | ADR-0017 Entscheidung --> -->
- `FUSION` · `docs/adr/0023-sensordaten-nur-in-debug-builds.md` · 28-40 · ADR-0023 Entscheidung -->
<!-- source-ref: FUSION | docs/adr/0023-sensordaten-nur-in-debug-builds.md | 28-40 | ADR-0023 Entscheidung --> -->
- `FUSION` · `docs/adr/0028-zaehlrobustheit-und-nachzaehlung.md` · 19-31 · ADR-0028 Entscheidung -->
<!-- source-ref: FUSION | docs/adr/0028-zaehlrobustheit-und-nachzaehlung.md | 19-31 | ADR-0028 Entscheidung --> -->

### Fusion · Dokumentation und Protokoll — 13 Belege

- `FUSION` · `docs/HARDWARE_TESTPLAN.md` · 46-58 · HARDWARE_TESTPLAN Teil A -->
<!-- source-ref: FUSION | docs/HARDWARE_TESTPLAN.md | 46-58 | HARDWARE_TESTPLAN Teil A --> -->
- `FUSION` · `docs/HARDWARE_TESTPLAN.md` · 62-74 · HARDWARE_TESTPLAN Szenarien A1-A5 -->
<!-- source-ref: FUSION | docs/HARDWARE_TESTPLAN.md | 62-74 | HARDWARE_TESTPLAN Szenarien A1-A5 --> -->
- `FUSION` · `docs/HARDWARE_TESTPLAN.md` · 379-389 · HARDWARE_TESTPLAN Freigabe-Protokoll -->
<!-- source-ref: FUSION | docs/HARDWARE_TESTPLAN.md | 379-389 | HARDWARE_TESTPLAN Freigabe-Protokoll --> -->
- `FUSION` · `docs/research/2026-09-19-rep-counting-per-uebung.md` · 23-35 · Recherche Tabelle 1 -->
<!-- source-ref: FUSION | docs/research/2026-09-19-rep-counting-per-uebung.md | 23-35 | Recherche Tabelle 1 --> -->
- `FUSION` · `docs/research/2026-09-19-rep-counting-per-uebung.md` · 45-57 · Recherche Tabelle 2 -->
<!-- source-ref: FUSION | docs/research/2026-09-19-rep-counting-per-uebung.md | 45-57 | Recherche Tabelle 2 --> -->
- `FUSION` · `docs/Kritische Befunde.md` · 27-39 · Kritische Befunde Korrekturtabelle -->
<!-- source-ref: FUSION | docs/Kritische Befunde.md | 27-39 | Kritische Befunde Korrekturtabelle --> -->
- `FUSION` · `docs/archive/flowrep-import/docs/reference/protocol.yaml` · 15-27 · protocol.yaml protocol_version -->
<!-- source-ref: FUSION | docs/archive/flowrep-import/docs/reference/protocol.yaml | 15-27 | protocol.yaml protocol_version --> -->
- `FUSION` · `docs/archive/flowrep-import/docs/reference/protocol.yaml` · 17-29 · protocol.yaml service -->
<!-- source-ref: FUSION | docs/archive/flowrep-import/docs/reference/protocol.yaml | 17-29 | protocol.yaml service --> -->
- `FUSION` · `docs/archive/flowrep-import/docs/reference/protocol.yaml` · 170-182 · protocol.yaml timing -->
<!-- source-ref: FUSION | docs/archive/flowrep-import/docs/reference/protocol.yaml | 170-182 | protocol.yaml timing --> -->
- `FUSION` · `docs/archive/flowrep-import/docs/reference/protocol.yaml` · 190-202 · protocol.yaml constraints -->
<!-- source-ref: FUSION | docs/archive/flowrep-import/docs/reference/protocol.yaml | 190-202 | protocol.yaml constraints --> -->
- `FUSION` · `docs/archive/flowrep-import/docs/reference/protocol.yaml` · 237-249 · protocol.yaml versions -->
<!-- source-ref: FUSION | docs/archive/flowrep-import/docs/reference/protocol.yaml | 237-249 | protocol.yaml versions --> -->
- `FUSION` · `docs/design/2026-08-22-flowtimer-integration-design.md` · 37-49 · Flowtimer-Integration Entscheidungen -->
<!-- source-ref: FUSION | docs/design/2026-08-22-flowtimer-integration-design.md | 37-49 | Flowtimer-Integration Entscheidungen --> -->
- `FUSION` · `docs/design/2026-08-22-flowtimer-integration-CONTEXT.md` · 1-13 · Flowtimer-Integration CONTEXT -->
<!-- source-ref: FUSION | docs/design/2026-08-22-flowtimer-integration-CONTEXT.md | 1-13 | Flowtimer-Integration CONTEXT --> -->

### Fusion · Werkzeuge — 2 Belege

- `FUSION` · `tools/golden_shadow_corpus/README.md` · 81-93 · Golden Shadow Corpus Szenarien -->
<!-- source-ref: FUSION | tools/golden_shadow_corpus/README.md | 81-93 | Golden Shadow Corpus Szenarien --> -->
- `FUSION` · `tools/golden_shadow_corpus/README.md` · 91-103 · Golden Shadow Corpus Aufnahme-Anleitung -->
<!-- source-ref: FUSION | tools/golden_shadow_corpus/README.md | 91-103 | Golden Shadow Corpus Aufnahme-Anleitung --> -->

### Fusion · Domain-Tests — 2 Belege

- `FUSION` · `domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/CountingRobustnessTest.kt` · 24-36 · CountingRobustnessTest -->
<!-- source-ref: FUSION | domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/CountingRobustnessTest.kt | 24-36 | CountingRobustnessTest --> -->
- `FUSION` · `domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/sweep/CorpusRegressionGateTest.kt` · 24-36 · CorpusRegressionGateTest -->
<!-- source-ref: FUSION | domain/sensor/src/test/kotlin/com/dropsync/domain/sensor/sweep/CorpusRegressionGateTest.kt | 24-36 | CorpusRegressionGateTest --> -->

### Fusion · BLE-Tests — 2 Belege

- `FUSION` · `data/sensor/src/test/kotlin/com/dropsync/data/sensor/BleProtocolParserTest.kt` · 1-13 · BleProtocolParserTest -->
<!-- source-ref: FUSION | data/sensor/src/test/kotlin/com/dropsync/data/sensor/BleProtocolParserTest.kt | 1-13 | BleProtocolParserTest --> -->
- `FUSION` · `data/sensor/src/test/kotlin/com/dropsync/data/sensor/BleGattClientTest.kt` · 1-13 · BleGattClientTest -->
<!-- source-ref: FUSION | data/sensor/src/test/kotlin/com/dropsync/data/sensor/BleGattClientTest.kt | 1-13 | BleGattClientTest --> -->

### Flowtimer · Service und Sensorik — 19 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` · 33-45 · MotionDetector -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 33-45 | MotionDetector --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` · 281-293 · MotionDetector.start -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 281-293 | MotionDetector.start --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` · 324-336 · MotionDetector.stop -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 324-336 | MotionDetector.stop --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` · 354-366 · MotionDetector.handlePutDown -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 354-366 | MotionDetector.handlePutDown --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/MotionDetector.kt` · 363-375 · MotionDetector.handlePickUp -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/MotionDetector.kt | 363-375 | MotionDetector.handlePickUp --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 34-46 · TimerEngine -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 34-46 | TimerEngine --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 471-483 · TimerEngine.onSetStarted -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 471-483 | TimerEngine.onSetStarted --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 483-495 · TimerEngine.onSetFinished -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 483-495 | TimerEngine.onSetFinished --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 502-514 · TimerEngine.onPutDown -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 502-514 | TimerEngine.onPutDown --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 520-532 · TimerEngine.onPickUp -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 520-532 | TimerEngine.onPickUp --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 535-547 · TimerEngine.startSession -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 535-547 | TimerEngine.startSession --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerEngine.kt` · 644-656 · TimerEngine.startRest -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerEngine.kt | 644-656 | TimerEngine.startRest --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerService.kt` · 19-31 · TimerService -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerService.kt | 19-31 | TimerService --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerService.kt` · 143-155 · TimerService.handleWakeLock -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerService.kt | 143-155 | TimerService.handleWakeLock --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerService.kt` · 165-177 · TimerService.handleIdleTimeout -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerService.kt | 165-177 | TimerService.handleIdleTimeout --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/RestControl.kt` · 17-29 · RestControl -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/RestControl.kt | 17-29 | RestControl --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerState.kt` · 16-28 · TimerState -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerState.kt | 16-28 | TimerState --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/RestFeedback.kt` · 19-31 · RestFeedback -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/RestFeedback.kt | 19-31 | RestFeedback --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt` · 40-52 · TimerNotificationBuilder -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt | 40-52 | TimerNotificationBuilder --> -->

### Flowtimer · Daten und Aufzeichnung — 16 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt` · 16-28 · SessionEvent -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt | 16-28 | SessionEvent --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt` · 35-47 · SetCompleted -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/recording/SessionEvent.kt | 35-47 | SetCompleted --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt` · 34-46 · SessionRecorder -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt | 34-46 | SessionRecorder --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt` · 83-95 · SessionRecorder.handle -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt | 83-95 | SessionRecorder.handle --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt` · 175-187 · SessionRecorder.finalize -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/recording/SessionRecorder.kt | 175-187 | SessionRecorder.finalize --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt` · 26-38 · FlowtimerDatabase -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/SessionDb.kt | 26-38 | FlowtimerDatabase --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/Migrations.kt` · 27-39 · MIGRATION_3_4 -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/Migrations.kt | 27-39 | MIGRATION_3_4 --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/Migrations.kt` · 89-99 · MIGRATION_6_7 -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/Migrations.kt | 89-99 | MIGRATION_6_7 --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/Migrations.kt` · 99-99 · FLOWTIMER_MIGRATIONS -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/Migrations.kt | 99-99 | FLOWTIMER_MIGRATIONS --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/WorkoutSessionDao.kt` · 20-32 · WorkoutSessionDao -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/WorkoutSessionDao.kt | 20-32 | WorkoutSessionDao --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/SetLogDao.kt` · 21-33 · SetLogDao -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/SetLogDao.kt | 21-33 | SetLogDao --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/ExerciseDao.kt` · 11-23 · ExerciseDao -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/ExerciseDao.kt | 11-23 | ExerciseDao --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/db/TargetDao.kt` · 11-23 · TargetDao -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/db/TargetDao.kt | 11-23 | TargetDao --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/RestTrigger.kt` · 15-19 · RestTrigger -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/RestTrigger.kt | 15-19 | RestTrigger --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/SessionPreferences.kt` · 17-27 · SessionPreferences -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/SessionPreferences.kt | 17-27 | SessionPreferences --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt` · 17-29 · TimerPreferences -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt | 17-29 | TimerPreferences --> -->

### Flowtimer · Datenmodell — 2 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/entity/Entities.kt` · 43-55 · WorkoutSessionEntity -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/entity/Entities.kt | 43-55 | WorkoutSessionEntity --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/entity/Entities.kt` · 87-99 · SessionSetEntity -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/entity/Entities.kt | 87-99 | SessionSetEntity --> -->

### Flowtimer · Fachlogik — 5 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt` · 36-48 · Phase -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt | 36-48 | Phase --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt` · 38-50 · SessionState -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt | 38-50 | SessionState --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt` · 97-109 · doneSet -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/domain/SessionEngine.kt | 97-109 | doneSet --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/domain/RestTiming.kt` · 26-38 · RestTiming -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/domain/RestTiming.kt | 26-38 | RestTiming --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/domain/Pr.kt` · 17-29 · bestFor -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/domain/Pr.kt | 17-29 | bestFor --> -->

### Flowtimer · Bildschirme — 18 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt` · 56-68 · SessionController -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt | 56-68 | SessionController --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt` · 241-253 · SessionController.logSet -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt | 241-253 | SessionController.logSet --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt` · 296-308 · SessionController.advanceToNext -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionController.kt | 296-308 | SessionController.advanceToNext --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionViewModel.kt` · 36-48 · SessionViewModel -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionViewModel.kt | 36-48 | SessionViewModel --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt` · 153-165 · SessionScreen -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt | 153-165 | SessionScreen --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt` · 298-310 · WorkView -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt | 298-310 | WorkView --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt` · 754-766 · RestView -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt | 754-766 | RestView --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt` · 1061-1073 · SummaryView -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/session/SessionScreen.kt | 1061-1073 | SummaryView --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/ActiveSessionDock.kt` · 62-74 · ActiveSessionDock -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/ActiveSessionDock.kt | 62-74 | ActiveSessionDock --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/AppTab.kt` · 87-99 · AppRoot -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/AppTab.kt | 87-99 | AppRoot --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/AppTab.kt` · 376-388 · SettingsOverlay -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/AppTab.kt | 376-388 | SettingsOverlay --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/AdaptiveScaffold.kt` · 54-66 · rememberIsWideLayout -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/AdaptiveScaffold.kt | 54-66 | rememberIsWideLayout --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/exercises/ExerciseDetailScreen.kt` · 71-83 · ExerciseDetailScreen -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/exercises/ExerciseDetailScreen.kt | 71-83 | ExerciseDetailScreen --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/exercises/ExercisesViewModel.kt` · 38-50 · ExercisesViewModel -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/exercises/ExercisesViewModel.kt | 38-50 | ExercisesViewModel --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/history/SessionDetailScreen.kt` · 77-89 · SessionDetailScreen -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/history/SessionDetailScreen.kt | 77-89 | SessionDetailScreen --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/history/HistoryViewModel.kt` · 81-93 · HistoryViewModel -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/history/HistoryViewModel.kt | 81-93 | HistoryViewModel --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/home/HomeViewModel.kt` · 62-74 · deriveHomeUiState -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/home/HomeViewModel.kt | 62-74 | deriveHomeUiState --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/builder/BuilderViewModel.kt` · 33-45 · BuilderViewModel -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/builder/BuilderViewModel.kt | 33-45 | BuilderViewModel --> -->

### Flowtimer · UI-Komponenten — 10 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt` · 76-88 · SettingsScreen -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt | 76-88 | SettingsScreen --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/GlassSurface.kt` · 41-53 · GlassSurface -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/GlassSurface.kt | 41-53 | GlassSurface --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/SetDots.kt` · 36-48 · SetDots -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/SetDots.kt | 36-48 | SetDots --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt` · 23-35 · PrimaryButton -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/PrimaryButton.kt | 23-35 | PrimaryButton --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/GlassIconButton.kt` · 27-39 · GlassIconButton -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/GlassIconButton.kt | 27-39 | GlassIconButton --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/FlowtimerCard.kt` · 35-47 · FlowtimerCard -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/FlowtimerCard.kt | 35-47 | FlowtimerCard --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/Haptics.kt` · 16-28 · StageHaptics -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/Haptics.kt | 16-28 | StageHaptics --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/WeightText.kt` · 22-34 · weightRepsText -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/WeightText.kt | 22-34 | weightRepsText --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt` · 21-33 · CountdownRing -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt | 21-33 | CountdownRing --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/components/Pressable.kt` · 18-30 · pressScale -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/components/Pressable.kt | 18-30 | pressScale --> -->

### Flowtimer · Design-System — 10 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` · 39-51 · SIGNAL_WHITE_ARGB -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt | 39-51 | SIGNAL_WHITE_ARGB --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` · 81-93 · DarkFlowtimerColors -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt | 81-93 | DarkFlowtimerColors --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt` · 110-122 · LightFlowtimerColors -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerColors.kt | 110-122 | LightFlowtimerColors --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt` · 22-34 · Doto -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt | 22-34 | Doto --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt` · 46-58 · FlowtimerTypography -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTypography.kt | 46-58 | FlowtimerTypography --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt` · 126-134 · FlowtimerTheme -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerTheme.kt | 126-134 | FlowtimerTheme --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerSize.kt` · 14-26 · FlowtimerSize -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerSize.kt | 14-26 | FlowtimerSize --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerMotion.kt` · 25-37 · FlowtimerMotion -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerMotion.kt | 25-37 | FlowtimerMotion --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerMotion.kt` · 77-89 · rememberReducedMotion -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerMotion.kt | 77-89 | rememberReducedMotion --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/ui/theme/AmbientBackground.kt` · 19-29 · AmbientBackground -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/ui/theme/AmbientBackground.kt | 19-29 | AmbientBackground --> -->

### Flowtimer · App-Gerüst — 2 Belege

- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/FlowtimerApp.kt` · 26-38 · FlowtimerApp -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/FlowtimerApp.kt | 26-38 | FlowtimerApp --> -->
- `FLOWTIMER` · `app/src/main/java/com/flowtimer/app/MainActivity.kt` · 26-38 · MainActivity -->
<!-- source-ref: FLOWTIMER | app/src/main/java/com/flowtimer/app/MainActivity.kt | 26-38 | MainActivity --> -->

### Flowtimer · Build und Manifest — 5 Belege

- `FLOWTIMER` · `app/src/main/AndroidManifest.xml` · 5-17 · uses-permission -->
<!-- source-ref: FLOWTIMER | app/src/main/AndroidManifest.xml | 5-17 | uses-permission --> -->
- `FLOWTIMER` · `app/src/main/AndroidManifest.xml` · 63-75 · TimerService -->
<!-- source-ref: FLOWTIMER | app/src/main/AndroidManifest.xml | 63-75 | TimerService --> -->
- `FLOWTIMER` · `app/build.gradle.kts` · 109-121 · app dependencies -->
<!-- source-ref: FLOWTIMER | app/build.gradle.kts | 109-121 | app dependencies --> -->
- `FLOWTIMER` · `gradle/libs.versions.toml` · 1-13 · versions -->
<!-- source-ref: FLOWTIMER | gradle/libs.versions.toml | 1-13 | versions --> -->
- `FLOWTIMER` · `settings.gradle.kts` · 33-42 · rootProject include -->
<!-- source-ref: FLOWTIMER | settings.gradle.kts | 33-42 | rootProject include --> -->

### Flowtimer · Ressourcen — 2 Belege

- `FLOWTIMER` · `app/src/main/res/values/strings.xml` · 239-251 · session strings (en) -->
<!-- source-ref: FLOWTIMER | app/src/main/res/values/strings.xml | 239-251 | session strings (en) --> -->
- `FLOWTIMER` · `app/src/main/res/values-de/strings.xml` · 1-13 · strings (de) -->
<!-- source-ref: FLOWTIMER | app/src/main/res/values-de/strings.xml | 1-13 | strings (de) --> -->

### Flowtimer · Tests — 4 Belege

- `FLOWTIMER` · `app/src/test/java/com/flowtimer/app/ui/session/SessionControllerTest.kt` · 55-67 · SessionControllerTest -->
<!-- source-ref: FLOWTIMER | app/src/test/java/com/flowtimer/app/ui/session/SessionControllerTest.kt | 55-67 | SessionControllerTest --> -->
- `FLOWTIMER` · `app/src/test/java/com/flowtimer/app/data/db/DaoTest.kt` · 33-45 · DaoTest -->
<!-- source-ref: FLOWTIMER | app/src/test/java/com/flowtimer/app/data/db/DaoTest.kt | 33-45 | DaoTest --> -->
- `FLOWTIMER` · `app/src/test/java/com/flowtimer/app/ResourceParityTest.kt` · 22-34 · ResourceParityTest -->
<!-- source-ref: FLOWTIMER | app/src/test/java/com/flowtimer/app/ResourceParityTest.kt | 22-34 | ResourceParityTest --> -->
- `FLOWTIMER` · `app/src/test/java/com/flowtimer/app/ui/ComponentGalleryUiTest.kt` · 75-87 · ComponentGalleryUiTest -->
<!-- source-ref: FLOWTIMER | app/src/test/java/com/flowtimer/app/ui/ComponentGalleryUiTest.kt | 75-87 | ComponentGalleryUiTest --> -->

### Flowtimer · Instrumentierte Tests — 1 Belege

- `FLOWTIMER` · `app/src/androidTest/java/com/flowtimer/app/data/db/MigrationTest.kt` · 22-34 · MigrationTest -->
<!-- source-ref: FLOWTIMER | app/src/androidTest/java/com/flowtimer/app/data/db/MigrationTest.kt | 22-34 | MigrationTest --> -->

### Flowtimer · Gemeinsamer Kern — 1 Belege

- `FLOWTIMER` · `training-core/src/main/kotlin/com/training/core/PrCalculator.kt` · 15-27 · PrCalculator -->
<!-- source-ref: FLOWTIMER | training-core/src/main/kotlin/com/training/core/PrCalculator.kt | 15-27 | PrCalculator --> -->

## Anhang C · Was ausdrücklich nicht behauptet wird

1. Dass Fusion die Wiederholungszählung auf echter Hardware verifiziert hat — das ist **nicht** der Fall (Gate 11b offen, Abnahmeprotokoll leer).
2. Dass die Firmware des Chips in den Repositories vorliegt — sie liegt **nicht** vor.
3. Dass die portierten Algorithmen in Flowtimer bereits existieren — sie existieren **nicht**; dieser Plan beschreibt sie.
4. Dass die Nothing-UI mit den neuen Komponenten bereits verifiziert wäre — sie ist es **nicht**.
5. Dass die Zählung beliebige Übungen gleich gut zählen würde — die Literature und Fusions eigene Recherche zeigen das Gegenteil für Rows, Pulldowns, Curls und Presses.
6. Dass dieser Plan eine rechtliche Bewertung der Verarbeitung von Bewegungsdaten ersetzt — er tut es nicht.
