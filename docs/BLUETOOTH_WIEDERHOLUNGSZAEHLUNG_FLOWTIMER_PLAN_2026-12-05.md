# Bluetooth-Wiederholungszählung in Flowtimer — extrem detaillierter Umsetzungsplan

**Datum:** 2026-12-05  
**Status:** Normativer Zielplan (ersetzt die widersprüchlichen Teile des älteren Umbauplans)  
**Ziel-App:** Flowtimer  
**Quell-Artefakte:** Fusion `domain:sensor`, `data:sensor`, `feature:workout` nur als Logik-/Vertragsreferenz  
**Arbeitsstand bei Planerstellung:** Branch `feat/sensor-ble-umbau`, HEAD `366de45`; DB-Version 11

> **Verbindlichkeit:** Dieses Dokument ist die allein maßgebliche Bauanleitung für die weitere Umsetzung. Wo der ältere Plan `docs/UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md` oder der Quick-Plan 261026 davon abweichen, gilt dieser Plan. Insbesondere gilt: **Flowtimer-Design bleibt vollständig erhalten. Es gibt keine Fusion-Design-Insel.**

---

## 0. Dokumentkontrolle und Arbeitsregeln

### 0.1 Zweck dieses Plans

Dieser Plan beschreibt vollständig, was noch zu tun ist, damit Flowtimer eine benutzbare, sichere und ehrliche Bluetooth-Wiederholungszählung erhält. Er umfasst:

1. die fachlichen Entscheidungen zu Bestätigung, Kalibrierung und Lernen,
2. die Zielarchitektur und alle Verträge,
3. das vollständige Flowtimer-UI-Verhalten aller neuen und geänderten Flächen,
4. BLE-Transport, Berechtigungen und Vordergrunddienst,
5. Zählalgorithmus und Verbesserungen der Zählqualität,
6. Persistenz, Migrationsregeln und Reparatur der bestehenden Arbeit,
7. Lernpfad, Diagnose und Trace-Aufzeichnung,
8. eine ausführbare Wellenfolge mit Dateiänderungen,
9. Testfälle, Abnahmekriterien und Hardware-Gates.

### 0.2 Nicht verhandelbare Leitplanken

1. **Telefon steuert die Sitzung.** Handy ablegen, Handy aufheben und manuelle Buttons bleiben die einzigen Set-/Rest-Grenzen.
2. **BLE steuert niemals den Timer.** Verbindungszustand, Samples, Gerätetaste, Health und Kalibrierung dürfen weder `SetCompleted` noch Ruhezeit, Pause, Skip oder Sitzungsphasen auslösen.
3. **`SessionRecorder` bleibt einziger Schreiber.** Sensor-, ViewModel- und UI-Code schreiben niemals direkt in `sessions`, `session_sets` oder `set_logs`.
4. **`confirmedReps` ist die einzige Trainingswahrheit.** PR, Volumen, Verlauf und Aggregation lesen ausschließlich bestätigte Reps.
5. **Ohne Chip ändert sich nichts.** Der bestehende Zero-Tap-Loop und der manuelle Loop bleiben ohne aktivierten Zähler bytegenau im Verhalten erhalten.
6. **Kein Designwechsel.** Alle neuen Flächen verwenden das bestehende Flowtimer-Nothing-Design. Es werden keine Lime-Farben, keine Poppins-Schrift und keine Fusion-Theme-Komponenten in die App eingeführt.
7. **Keine falsche Freigabe.** Softwaretests belegen kein Hardware-, Firmware-, OEM- oder Genauigkeitsverhalten. Diese Nachweise bleiben eigene Gates.
8. **Kein Scope-Mix.** Unverwandte Arbeitsstände, insbesondere Rest-Musik, werden nicht still mitgeändert, mitgestaged oder umformatiert. Vor jeder Welle wird `git status` geprüft.

### 0.3 Begriffe

| Begriff | Bedeutung in Flowtimer |
|---|---|
| **Handy-Sensor** | Bewegungssensoren des Telefons; steuern Ablegen/Aufheben und Rest-Timer. |
| **Zähler** | Externer BLE-IMU-Chip, z. B. M5StickC Plus2. |
| **Wiederholungszähler** | Gesamtsystem aus Zähler, App-Anbindung, Kalibrierung und Bestätigungs-UI. |
| **Engaged counter** | Der Zähler wurde für einen konkreten Satz erfolgreich gestartet. |
| **Pending proposal** | Eingefrorener, noch nicht gespeicherter Satz mit Machine-Vorschlag und Nutzerbestätigung ausstehend. |
| **Confirmed reps** | Vom Nutzer bestätigte Rep-Zahl; einzige Grundlage für Persistenz, PR und Volumen. |
| **Blind manual truth** | Rep-Zahl, die der Nutzer eingetragen hat, ohne den Maschinenvorschlag zuvor gesehen zu haben. |
| **Assisted correction** | Rep-Zahl, die der Nutzer nach sichtbarem Live-Wert oder Maschinenvorschlag geändert hat. |
| **Shadow learning** | Lernpfad berechnet und bewertet Kandidaten, verändert aber kein aktives Profil. |

Das Wort **„Sensor“ ist in allen Nutzertexten dem Handy vorbehalten**. Für den Chip wird immer „Zähler“ oder „Wiederholungszähler“ verwendet.

### 0.4 Ausgangslage zum Zeitpunkt dieses Plans

| Bereich | Ist-Stand | Plan-Konsequenz |
|---|---|---|
| `:sensor-core` | Reines JVM-Modul mit portierter Pipeline und 173 bestehenden Tests | Beibehalten und gezielt verbessern; keine Neuimplementierung |
| BLE in `:app` | Provider, Parser, JitterBuffer, Dedup und GATT-Queue vorhanden | Härtung, Tests und Zeitbasis-Korrektur erforderlich |
| Zähler-Lebenszyklus | Serialisierte, keyed, cancellable App-Steuerung vorhanden | Beibehalten; Provenance und Diagnose-Feeds ergänzen |
| Sitzungsbestätigung | `PendingRepProposal` und Confirm-API vorhanden | UI in REST/DONE/Dock vollständig verdrahten |
| Recording | Atomare Doppel-Schreibung und Post-Commit-Sink vorhanden | Sink entkoppeln und Learner als Shadow-Queue ergänzen |
| Profile | Room v9/v11 mit FK, Transaktionen, Codec v4–v6 | Härten; keine Schemaänderung für V1 |
| Kalibrierkern | `CalibrationController`, Sweep, Refiner vorhanden | Achsenherkunft und Review-Fakten verbessern, dann UI bauen |
| UI | Nur ungenutzte Insel-Bausteine und wenige Strings | Insel entfernen; Flowtimer-Flächen vollständig neu verdrahten |
| FGS/Berechtigungen | Manifest enthält Union der Typen; Runtime-Policy fehlt | Typisierte Policy und Permission-Host umsetzen |
| Branch | Enthält Sensor- und Rest-Musik-Commits | Scope einfrieren und vor jeder Welle Arbeitsbaum prüfen |

---

## 1. Entscheidungen (bindend)

### 1.1 Designentscheidung: Flowtimer-Design bleibt

**Entscheidung:** Sämtliche neuen und geänderten Flächen folgen ausschließlich dem bestehenden Flowtimer-Designsystem.

Das bedeutet konkret:

- `FlowtimerColors` / `LocalFlowtimerColors` statt Fusion-Farben,
- `FlowtimerTypography` statt Poppins,
- `FlowtimerSpacing`, `FlowtimerSize`, `FlowtimerRadius`, `FlowtimerMotion`,
- `GlassSurface` auf der Session-Bühne,
- `FlowtimerCard` außerhalb der Bühne,
- `SettingsCard` in den Einstellungen,
- `PrimaryButton` und `GhostButton` statt Insel-Buttons,
- `RollingText` für stabile Zahlen,
- bestehende Haptik- und Reduced-Motion-Konventionen,
- keine Lime-Akzente, keine Violett-Akzente, keine Schatten, keine Gradienten.

Die bisher angelegten Dateien `SensorIslandColors.kt`, `SensorIslandComponents.kt`, die Poppins-FontFamily und die Poppins-TTFs werden im Rahmen von Welle 0 entfernt, sofern nach der Entfernung keine Referenzen mehr existieren. Sie waren nie verdrahtet und dürfen nicht als heimliche zweite Designlinie weiterleben.

### 1.2 Frage 2 — Bestätigung der Rep-Zahl

**Frage:** Soll eine Sensorzahl automatisch übernommen werden, wenn Live-Zählung, Nachzählung und geplante Reps übereinstimmen, oder ist immer eine ausdrückliche Nutzerbestätigung nötig?

**Bindende Antwort:**  
**Wenn der Zähler für einen Satz erfolgreich gestartet wurde, ist immer eine ausdrückliche Nutzerbestätigung erforderlich. Es gibt in V1 keine Auto-Akzeptanz.**

Diese Entscheidung gilt auch dann, wenn:

- Live-Zahl und Nachzählung übereinstimmen,
- alle drei Werte gleich sind,
- die Signalqualität gut ist,
- die Restzeit bereits abgelaufen ist.

Der Unterschied ist nur die Darstellung:

| Fall | Darstellung | Pflichtaktion |
|---|---|---|
| Alle Werte gleich | Eine ruhige Zeile: „Zähler: 10 · Deine Eingabe: 10“ | Ein Tap auf „Satz speichern“ |
| Live und Nachzählung verschieden | Zwei klar beschriftete Auswahlzeilen | Auswahl oder Eingabe, dann „Satz speichern“ |
| Zähler unbrauchbar | Fehlerzeile und geplante Reps als Startwert | Eingabe prüfen, dann „Satz speichern“ |
| Nutzer hat bereits editiert | Editierte Zahl bleibt Startwert | „Satz speichern“ |

#### Begründung

1. Live-Zählung und Nachzählung verarbeiten dieselben Rohdaten desselben Geräts. Übereinstimmung ist kein unabhängiger Beweis.
2. Geplante Reps sind ein Zielwert, kein Messwert.
3. Eine falsch übernommene Zahl verändert PR, Volumen, Verlauf und spätere Trainingsentscheidungen.
4. Der Nutzer hält das Handy bei der physischen Satzgrenze bereits in der Hand oder hat den Log-Button gedrückt. Eine Bestätigung ist dort ein Tap, kein zusätzlicher Workflow.
5. Auto-Akzeptanz würde aus einem Vorschlag stillschweigend Trainingswahrheit machen und jeden Lernpfad verfälschen.

#### Ausdrücklich nicht Teil von V1

Eine spätere Option „Hochkonfidente Zählung automatisch übernehmen“ wird **nicht** gebaut. Sie darf erst diskutiert werden, wenn Hardware- und Daten-Gates existieren und der Nutzer diese Option ausdrücklich pro Übung oder global aktivieren kann. Bis dahin ist sie kein offener Implementierungspunkt.

#### Wann keine Pending-Bestätigung entsteht

Keine Bestätigung ist nötig, wenn der Zähler nie erfolgreich gestartet wurde, etwa weil:

- die Funktion deaktiviert ist,
- kein Chip verbunden oder streamend ist,
- kein passendes Profil existiert,
- die Berechtigung fehlt,
- der Start vor dem ersten Sample verworfen wurde.

In diesen Fällen bleibt der bestehende manuelle bzw. Handy-Sensor-Pfad unverändert sofort speichernd.

### 1.3 Frage 3 — Kalibrierung

**Frage:** Ist ein verkürzter Quick-Check ausreichend, oder ist der vollständige geführte Wizard Pflicht?

**Bindende Antwort:**  
**Für ein aktives Profil ist der vollständige geführte Wizard Pflicht: Ruhe → Einzel-Rep → bekannter 5er-Satz → 3 langsame Reps → Review.**

Es gibt kein verkürztes „Quick-Profil“ und keine Möglichkeit, aus nur einer Rep ein aktives Profil zu speichern.

Der Wizard darf und muss jedoch folgende Komfortmechanismen haben:

- aktuelle Stufe wiederholen,
- von Review auf eine frühere Sammelstufe zurückspringen (`redoFrom`),
- tatsächliche Anzahl im bekannten Satz und im Langsam-Satz korrigieren,
- bei Fehlern die Ursache und den nächsten sinnvollen Schritt zeigen,
- Entwürfe über Rotation und Fensterwechsel erhalten,
- Abbrechen erst nach ausdrücklicher Verwerfungsbestätigung.

#### Begründung

1. Die Einzel-Rep allein liefert keine belastbare Übungsachse.
2. Der bekannte 5er-Satz liefert Achse, Tempo und Wiederholbarkeit.
3. Der Langsam-Satz schützt vor Profilen, die nur bei einer zufälligen Geschwindigkeit funktionieren.
4. Die Review-Fläche macht Achsenqualität, Schwellenabstand zum Rauschen und erkannte vs. erwartete Reps überprüfbar.
5. Ein schwaches Kurzprofil würde Fehler erst im Training zeigen, wenn der Nutzer unter Last korrigieren muss.

Kann eine Stufe für eine Übung nicht ausgeführt werden, bleibt die Übung ehrlich **nicht kalibriert**. Die App darf dafür kein Pseudo-Profil speichern.

### 1.4 Frage 4 — Lernpfad

**Frage:** Soll der Lernpfad in V1 automatisch Kandidaten speichern und aktivieren, oder nur im Hintergrund auswerten?

**Bindende Antwort:**  
**V1 läuft im Shadow-Modus. Es werden keine Kandidaten automatisch aktiviert. In V1 werden Kandidaten auch nicht als aktive Profilrevision in Room geschrieben.**

Der Lernpfad darf in V1:

- bestätigte Sätze nach dem Commit auswerten,
- Kandidatenparameter berechnen,
- Replay-Ergebnisse und Ablehnungsgründe liefern,
- eine kompakte Diagnose für Einstellungen und Debug-Traces bereitstellen.

Der Lernpfad darf in V1 nicht:

- eine aktive Profilrevision ersetzen,
- einen Kandidaten ohne menschliche Aktion dauerhaft als nächsten Aktivierungskandidaten installieren,
- Counts aus Live- oder Nachzählakzeptanz als Wahrheit verwenden,
- bei jedem korrigierten Satz Parameter still nachführen.

Erst nach bestandenen Hardware- und Daten-Gates (siehe Abschnitt 15) darf eine spätere Ausbaustufe L2 Kandidaten persistent speichern und nach strengen Regeln promoten.

#### Begründung

1. Nutzerkorrekturen nach sichtbarem Zählerwert sind assistiert und nicht blind.
2. Dieselbe Signalspur für Zählung und Lernen erzeugt Selbstbestätigung.
3. Falsche Kandidaten vergiften Folge-Sätze und Template-Pools.
4. Ein manueller Rollback existiert bereits als Rettungsanker; automatisches Promoten ohne echte Korpus-Daten würde ihn unnötig herausfordern.
5. Shadow-Lernen liefert Messwerte, ohne Trainingsdaten oder Profile zu gefährden.

### 1.5 Weitere bindende Entscheidungen

| Thema | Entscheidung |
|---|---|
| Feature-Schalter | Zählerfunktion standardmäßig aus. Aktivierung ist ein bewusster Schritt in Einstellungen oder WORK-Panel. |
| Startzeitpunkt | Phone-Set-Start startet den Zähler sofort mit Countdown 0. |
| Gerätetaste | Darf nur den Zähler starten/stoppen. Niemals Satz oder Rest auslösen. |
| Nachzählung | Set-eigene Achse statt Profilachse; Live-Zahl ist nur Vergleich, nie Prior. |
| `noTemplate` | Explizites Evidence-Modell; unbekannte Template-Evidenz wird nicht als perfekte Korrelation gewertet. |
| Achsenherkunft | Endachse aus dem bekannten 5er-Satz; Einzel-Rep nur provisorisch. |
| Accel-Kanal | Schwelle wird gemessen und gespeichert, Voting bleibt produktiv aus, bis das Hardware-Gate es freigibt. |
| Orientation Tracking | Bleibt aus. |
| Profile | Pro Flowtimer-Übungs-UUID und Geräte-ID, revisioniert. |
| Schema | Für V1 keine neue DB-Version; aktueller Stand ist DB v11. |
| Roh-Traces | Nur Debug, opt-in, lokal, begrenzt und ohne volle BLE-Adresse in Exporten. |
| Release-Text | „Der Zähler schlägt Wiederholungen vor. Du bestätigst sie vor dem Speichern.“ |

---

## 2. Zielarchitektur

### 2.1 Modul- und Paketstruktur

```text
:sensor-core                         reines Kotlin/JVM, keine Android-Typen
└── com.flowtimer.sensor.domain
    ├── SensorSample, SensorProvider, SensorHealth, SensorResult
    ├── SignalChain, PeakDetector, TemplateMatcher, PhaseValidator, QualityScorer
    ├── RepCounter, ExerciseEnginePipeline
    ├── ActiveSetController, SetRecount, RecountSignal
    ├── SetDiagnostics, SetTrace, RepCountPlausibility
    └── calibration/
        ├── CalibrationController, CalibrationSweep, CalibrationCounting
        ├── CalibrationRefiner, ProfileLearningPolicy, ProfileLearningEvent
        └── Pca, JacobiResult

:app
├── com.flowtimer.app.sensor
│   ├── RepCounterContract.kt        View + Commands, keyed results
│   ├── RepCounterController.kt      serialisierte App-Lebenszyklus-Steuerung
│   ├── RepSource.kt                 MANUAL/SENSOR/SENSOR_CORRECTED/SENSOR_UNUSABLE
│   ├── RepSourceTracker.kt          Provenance- und TruthQuality-Erfassung
│   ├── ConfirmedSetLearning.kt      Post-Commit-Payload und Eligibility
│   ├── SensorDispatchers.kt
│   ├── BlePermissionPolicy.kt       reine SDK-/Permission-Abbildung
│   ├── SensorForegroundPolicy.kt    reine FGS-Maskenberechnung
│   ├── ble/                         Android-BLE-Transport
│   ├── data/                        Room-Profilpersistenz und Codec
│   └── diag/                        Debug-Trace-Recorder, Release-No-op
├── com.flowtimer.app.ui.sensor      Flowtimer-Design, keine Insel
│   ├── RepCounterSettingsViewModel.kt
│   ├── RepCounterPermissionHost.kt
│   ├── CalibrationViewModel.kt
│   ├── CalibrationWizardScreen.kt
│   ├── CalibrationProfilesScreen.kt
│   └── RepCounterText.kt            lokalisierte Fehler-/Diagnose-Texte
└── com.flowtimer.app.ui.session
    ├── SessionController.kt         einzige Satzgrenze und Pending-Owner
    ├── PendingRepProposal.kt
    ├── SessionScreen.kt             WORK/REST/DONE-Integration
    └── RepCounterPanel.kt           Flowtimer-Zählerkarte in WORK
```

### 2.2 Strukturelle Regeln

1. `:sensor-core` darf keine Android-Imports enthalten. Dies wird durch einen Architekturtest abgesichert, der Produktionsimports in `sensor-core/src/main` prüft.
2. `sensor-core` exponiert `StateFlow`, `Flow` und `CoroutineDispatcher` in öffentlichen Signaturen. Die Coroutines-Abhängigkeit wird deshalb als `api` deklariert.
3. Android-spezifischer BLE-Code bleibt in `:app`. Der Core kennt keine `BluetoothAdapter`-, `Context`- oder `Manifest.permission`-Typen.
4. Persistenz bleibt in `:app`. Der Core definiert nur den Profil- und Repository-Vertrag.
5. UI-Code erhält ausschließlich `RepCounterView`, `PendingRepProposal` und explizite Commands. UI-Code darf keinen `ActiveSetController`, keine DAO und keinen BLE-Provider direkt steuern.
6. `TimerEngine` erhält nur die Read-View. Timer-Mutationen bleiben allein über `RestControl`/bestehende Engine-Aktionen möglich.
7. `SessionController` ist der einzige Code, der nach einer Nutzerbestätigung ein guidiertes `SetCompleted` emittiert.
8. `SessionRecorder` bleibt einziger Konsument des Session-Events und einziger Schreiber in Trainings-Tabellen.

### 2.3 Datenflüsse

#### 2.3.1 Ohne Zähler (unverändert)

```text
Handy ablegen → SessionController.onSetStarted → RestTiming.onSetStarted
Handy aufheben → SessionController.logSet → doneSet → SetCompleted
Manueller Button → SessionController.logSet → doneSet → SetCompleted
```

#### 2.3.2 Mit aktiviertem, erfolgreich gestartetem Zähler

```text
Physische Satzgrenze (Handy/manuel)
  → SessionController friert Übung, Gewicht, geplante Reps, RestSnapshot und Trigger ein
  → vorhandene Rest-Logik startet sofort, falls nicht final
  → RepCounterCommands.finish(key) läuft asynchron
  → ActiveSetController.stop() friert Live-Zahl, Qualität, Plausibilität, Nachzählung, Diagnose ein
  → SetTrace wird kopiert und der Core danach freigegeben
  → PendingRepProposal wird ready
  → Nutzer wählt/editiert und bestätigt
  → SessionController.commitPending()
  → doneSet(confirmedReps)
  → genau ein SetCompleted
  → SessionRecorder schreibt session_sets + set_logs atomar
  → erst danach wird die (Shadow-)Lernpayload eingereiht
```

#### 2.3.3 Kalibrierung

```text
Gerät streamt
  → CalibrationViewModel sammelt Samples
  → SampleRateEstimator misst die Rate
  → CalibrationController.onSample() je Stufe
  → finishStage() / repeatStage() / redoFrom() / userCorrectCount()
  → GuidedCalibrationResult nur in REVIEW
  → Mapper erzeugt CalibrationProfile(schemaVersion=6, SIGNED_GYRO_PROJECTION)
  → RoomCalibrationProfileRepository.saveNewRevision(expectedActiveRevision)
  → Profilerneuerung invalidiert nur den Zähler, niemals die Sitzung
```

### 2.4 Verträge

#### 2.4.1 `SensorProvider` (Core)

Der bestehende Vertrag bleibt:

```kotlin
interface SensorProvider {
    val connectionState: StateFlow<SensorConnectionState>
    val samples: Flow<SensorSample>
    val deviceEvents: Flow<DeviceEvent>
    val connectedDeviceId: StateFlow<String?>
    val health: Flow<SensorHealth>

    suspend fun connect(deviceId: String?): SensorResult<Unit>
    suspend fun disconnect()
    suspend fun startStreaming()
    suspend fun stopStreaming()
    fun close() = Unit
}
```

Ergänzungen:

- `close()` wird als Default-Methode ergänzt, damit der App-Provider kontrolliert Jobs, GATT und Fanout freigeben kann.
- `connect(null)` bedeutet Scan; `connect(id)` bedeutet Direktverbindung.
- Alle BLE-Fehler werden als `SensorResult.Failure` mit `SensorErrorReason` oder `SensorFailure.PermissionDenied` zurückgegeben.
- `SensorSample.timestampMs` bleibt Gerätezeit in Millisekunden seit Boot, wird aber um Timing-Metadaten ergänzt (siehe Abschnitt 5.4).

#### 2.4.2 `RepCounterView` und `RepCounterCommands` (App)

Der bestehende Vertrag in `RepCounterContract.kt` bleibt die einzige Schnittstelle zwischen UI/Session und Zähler:

- Read: `phase`, `countedReps`, `signalQuality`, `lastResult`, `waveform`, `availability`.
- Zusätzlich Read: `lastDiagnostics` (trace-frei, überlebt `consume()` für Einstellungen).
- Commands: `start(key)`, `finish(key)`, `stopCounting(key)`, `abort(reason)`, `abortSet(key, reason)`, `consume(key)`, `close()`.
- `finish(key)` bedeutet physisches Satzende; `stopCounting(key)` stoppt nur den Zähler und lässt WORK offen.
- Jede Operation ist an `CounterSetKey(sessionToken, setToken, exerciseId)` gebunden.
- Späte Ergebnisse mit abweichendem Device, Profilrevision oder Generation werden verworfen.

#### 2.4.3 `RestControl`

`RestControl` erhält ausschließlich eine Read-View:

```kotlin
val repCounterView: RepCounterView
```

Keine Zählfelder werden in `TimerState` aufgenommen. `TimerState` bleibt der Ruhe-/Timerzustand. Mutationen laufen über die separat injizierten `RepCounterCommands` in `SessionController`, niemals über `TimerEngine`-Timer-Aktionen.

#### 2.4.4 `SetCompleted`

`SetCompleted` trägt weiterhin:

- bestätigte `reps`,
- `repSource` als String (`MANUAL`, `SENSOR`, `SENSOR_CORRECTED`, `SENSOR_UNUSABLE`),
- `sensorReps` als rohe Live-Zahl nur für `session_sets`,
- stabile interne `sessionToken`/`setToken` zur Deduplizierung.

`sensorReps` darf niemals in `set_logs`, PR- oder Volumenberechnungen einfließen.

### 2.5 Zustandsmaschinen

#### 2.5.1 Geräteverbindung

```text
DISCONNECTED
  → CONNECTING
  → CONNECTED        (GATT/Dienste bereit, noch keine gültigen Samples)
  → STREAMING        (erster gültiger Batch im JitterBuffer/Fanout)
  → DISCONNECTED     (Cleanup mit Grund)
```

Wichtig: `STREAMING` darf erst gesetzt werden, wenn der Provider einen gültigen Batch verarbeitet hat. Ein bloß gestarteter Notify-Probe-Prozess ist nicht „streaming“.

#### 2.5.2 Zähler je Satz

```text
IDLE
  → COUNTING         (Profil + Stream + erfolgreicher Core-Start)
  → STOPPED          (counter-only stop; WORK bleibt offen)
  → COUNTING         (erneuter Start im selben WORK-Satz erlaubt)
  → STOPPED_RESULT   (finish; Trace/Result keyed bereit)
  → IDLE             (consume, discard, expiry oder Abort)
```

Interne Core-Abbrüche werden als unbrauchbares, trace-freies Ergebnis mit `abortReason` publiziert, niemals als stiller Teilzähler.

#### 2.5.3 Pending-Bestätigung

```text
(no proposal)
  → PREPARING        (physische Grenze eingefroren, finish/recount läuft)
  → READY            (Nutzer kann wählen/editieren/bestätigen)
  → COMMITTING       (genau einmal, synchron im Controller)
  → (no proposal + exactly one SetCompleted)
```

Während `PREPARING` oder `READY` gilt:

- Restende wird als `advanceDeferred = true` markiert.
- Skip wird gleichfalls zu genau einer aufgeschobenen Advance.
- Ein weiterer Satz darf nicht beginnen.
- Gewicht kann nicht mehr geändert werden; Rep-Eingaben wirken nur auf die Pending-Zahl.
- Schließen der Sitzung erfordert Bestätigung oder ausdrückliches Verwerfen.

### 2.6 Zeit- und Einheitenregeln

| Größe | Einheit | Quelle |
|---|---|---|
| BLE-Sample-Zeit | ms seit Geräte-Boot, unwrapped | Gerät |
| Sample-Abstand | ms, **nie** aus Sample-Anzahl abgeleitet | Zeitstempel |
| Accel | g | Gerät |
| Gyro | °/s | Gerät |
| Rotationsachse | Einheitsvektor, 3 Komponenten | Kalibrierung |
| Gyro-Bias | °/s, 3 Komponenten | Ruhephase |
| Rep-Dauer | ms aus Zeitstempeln | Pipeline |
| Schwelle θ | °/s auf dem gefilterten Live-Signal | Sweep |
| Template | 64 normalisierte Form-Bins | Medianfenster |
| Sitzungs-/Restzeit | bestehende Flowtimer-Zeitquellen | `RestTiming` |

**Verbot:** Keine Pipeline, Kalibrierung oder Nachzählung darf 50 Hz oder 20 ms als Tatsache annehmen, wenn Zeitstempel oder gemessene Rate vorliegen. Ausnahmen sind ausschließlich explizit markierte v2-Garantien oder synthetische Tests.

---

## 3. Designsystem: Flowtimer Nothing bleibt allein maßgeblich

### 3.1 Token-Verwendung

Alle neuen Flächen verwenden ausschließlich die bestehenden Tokens:

| Rolle | Token | Verwendung |
|---|---|---|
| Bildschirmgrund Stage | `FlowtimerColors.Black` | WORK/REST/DONE wie bisher |
| Screen-Grund außerhalb Stage | `FlowtimerColors.Background` / `ScaffoldBackground` | Settings, Übungsdetail, Wizard-Route |
| Karte Stage | `GlassSurface(shape=FlowtimerRadius.card, surfaceAlpha=0.10f)` | Zählerkarte und Pending-Karte auf der Bühne |
| Karte außerhalb Stage | `FlowtimerCard` / bestehende `SettingsCard` | Übungsdetail, Profilverwaltung |
| Trennung | `Border` / `BorderVisible`, 1 dp | Karten, Zeilen, Fortschrittsspuren |
| Primärtext | `TextDisplay` | große Zahl, aktiver Wert |
| Normaltext | `TextPrimary` | Titel, Werte |
| Sekundärtext | `TextSecondary` | Labels, Hinweise, Herkunft |
| Deaktiviert | `TextDisabled` | nur echte Disabled-Zustände |
| Fehler/Alarm | `InterruptRed` | nur Fehlerwert, Überzeit oder destruktive Aktion |
| Degradiert | `Warning` | nur der betroffene Wert |
| Gut | `TextPrimary` | „gut“ wird nicht grün dekoriert; allenfalls ein 8-dp-Punkt |

Verboten sind:

- Lime- oder Violettwerte,
- Poppins oder neue Schriftfamilien,
- neue Gradienten oder Schatten,
- farbige Hintergründe für Status,
- rote Flächen für normale Fehlertexte,
- weiße Pill-Buttons mit anderem Textstil als `FlowtimerTypography.action`.

### 3.2 Typografie

| Element | Stil |
|---|---|
| Seitentitel | `FlowtimerTypography.heading` (Grotesk 24) |
| Karten-/Abschnittstitel | `FlowtimerTypography.subheading` (Grotesk 18) |
| Fließtext | `body` / `bodySm` (Grotesk 16/14) |
| Metadaten | `caption` (Mono 12) |
| Labels und Aktionen | `label` / `action` (Mono 11/13 Bold, caller-seitig UPPERCASE) |
| Live-Rep-Zahl | neuer Stil `counterValue`: Mono Bold, 40 sp, Zeilenhöhe 44 sp |
| Bestätigte Rep-Zahl | `counterValue` |
| Wizard-Zähler | `heading` oder `counterValue`, je nach verfügbarem Platz |
| Rest-Timer | unverändert Doto `displayXl` |

`counterValue` wird in `FlowtimerTypography` ergänzt. Es nutzt Space Mono und ist tabellarisch. Doto wird für die Rep-Zahl **nicht** neu verwendet, weil Doto im Nothing-Vertrag für Timer-Heroes reserviert ist und die Punktmatrix bei kleineren oder mittleren Größen schlechter lesbar ist als Mono.

### 3.3 Abstände, Radien und Touch-Ziele

- Seitenpadding: `FlowtimerSpacing.lg` (24 dp) wie in den bestehenden Screens.
- Kartenabstand: `FlowtimerSpacing.md` (16 dp).
- Karteninnenabstand auf der Bühne: `FlowtimerSpacing.md`, bei dichter Pending-Karte `sm` zwischen Zeilen.
- Radien: Karten `FlowtimerRadius.card` (16 dp), Pills `FlowtimerRadius.pill`, technische Elemente `technical` (4 dp).
- Primäraktionen: `PrimaryButton`/`GhostButton` mit 56 dp Höhe.
- Sekundäraktionen und Stepper: mindestens 48 dp Touch-Ziel.
- Keine interaktive Fläche kleiner als 48 dp; visuell kleinere Pills erhalten `minimumInteractiveComponentSize()` wie bestehende Rest-Presets.

### 3.4 Bewegung und Haptik

- Karten-Erscheinen: Fade 180 ms und gegebenenfalls `FlowtimerMotion.smooth()`; bei Reduced Motion sofort sichtbar.
- Phasenwechsel WORK → REST → DONE bleiben unverändert durch die bestehende `AnimatedContent`-Logik.
- Live-Rep-Zahl nutzt `RollingText`, damit die Breite nicht springt.
- Keine expressive Overshoot-Animation für Maschinenzahlen. Die Zahl ist ein Vorschlag, kein gefeiertes Ereignis.
- Haptik nur an expliziten Nutzeraktionen: Stepper (`select`), Bestätigen (`confirm`), destruktiv nur über die bestehende Dialog-Konvention.
- Keine BLE-Haptik im Rest-Timer. Das Pausensignal bleibt unverändert.

### 3.5 Accessibility

1. Die Live-Zahl ist **eine** Semantics-Zelle mit vollständigem Satz, z. B. „10 Wiederholungen gezählt“.
2. TalkBack-Ansagen werden gebatcht: höchstens eine Ansage je Zahländerung und keine Ansage für Wellenform-Samples.
3. Hinweise zu Plausibilität, Nachzählung und Fehler sind `liveRegion = Assertive`, ohne Fokus zu stehlen.
4. Fehler sind nicht nur Farbe: Sie erhalten Text, Icon-unabhängiges Label und gegebenenfalls Rahmen.
5. `InterruptRed` wird für kleinen Text nicht allein eingesetzt; bei < 18 sp wird roter Wert plus `TextPrimary`, bei großen Werten darf Rot allein stehen.
6. Alle Steuerelemente haben einen deutschen und englischen `contentDescription`-Text.
7. Bei 200 % Font-Skala dürfen Karten wachsen; die Bestätigungsaktion muss per Scroll erreichbar bleiben und darf nicht hinter der gepinnten Trust-Zone verschwinden.
8. Reduced Motion deaktiviert Rolling-, Breathing- und Stagger-Animationen über die bestehende `rememberReducedMotion()`-Konvention.

## 4. Screen-Spezifikation

### 4.1 Einstellungen

#### Platzierung

Neuer Block **„Wiederholungszähler“** in `SettingsScreen` nach dem Trainings-Block und vor dem Sound-Block. Er nutzt die bestehende `SettingsCard`. Keine eigene Farbe, keine Insel.

#### Inhalt

1. **Funktions-Schalter**  
   `SettingsToggle` „Wiederholungszähler verwenden“. Standard aus.  
   Aus = kein Panel in WORK, kein Counter-Start, keine BLE-Verbindung wird aufgebaut.  
   An ohne Chip = Panel zeigt ruhigen Verbindungszustand; manueller Trainingsablauf bleibt voll nutzbar.

2. **Berechtigung**  
   Zeile mit Wert: „Erteilt“ oder „Fehlt“.  
   Button „Berechtigung erteilen“, wenn Scan/Connect nicht möglich ist.  
   Bei dauerhafter Ablehnung: Button „In App-Einstellungen öffnen“.

3. **Bluetooth**  
   Zeile mit Wert: „Ein“, „Aus“ oder „Nicht verfügbar“.  
   Button „Bluetooth einschalten“, wenn der Adapter aus ist.

4. **Zähler**  
   Zeile mit Kurzlabel und Zustand: „Verbunden“, „Streamt“, „Getrennt“ oder „Kein Zähler“.  
   Die volle BLE-Adresse wird nie angezeigt. Kurzlabel: letzte vier Hex-Zeichen der Adresse, z. B. „Zähler ••A1B2“.

5. **Aktionen**  
   - `PrimaryButton`: „Zähler verbinden“, wenn keine Verbindung besteht. Während Scan/Connect: disabled mit Status „Suche…“ / „Verbinde…“.
   - `GhostButton`: „Trennen“, wenn verbunden.
   - `GhostButton`: „Kalibrierungen verwalten“.

6. **Übungsstatus kompakt**  
   Eine Zeile: „Kalibriert: 3 Übungen“ oder „Keine Übung kalibriert“. Die vollständige Liste liegt in der Profilverwaltung.

7. **Letzter Satz (Diagnose)**  
   Aufklappbare `SettingsCard`-Zeile mit knapper Diagnose des letzten gestoppten Satzes: gezählt, Rate, Lücken, Ablehnungsgründe. Keine Roh-Traces in der Release-App.

#### Verhalten

- Beim ersten Einschalten zeigt der Block einen einmaligen Hinweis: „Der Zähler schlägt Wiederholungen vor. Du bestätigst sie vor dem Speichern.“ Danach bleibt der Schalter dauerhaft aus oder an, bis der Nutzer ihn ändert.
- Schalter aus während eines laufenden Satzes: Zähler wird abgebrochen, Sitzung und Rest laufen unverändert weiter.
- Trennen während eines Satzes: nur Zähler bricht ab; ein bereits eingefrorener Pending-Vorschlag bleibt mit `SENSOR_UNUSABLE` bestätigbar.
- „Alle Daten löschen“ löscht weiterhin über `TrainingDataWiped` alle Trainings- und Profildaten. Zusätzlich bricht der Löschpfad den Zähler und die Shadow-Lernqueue ab, bevor der Recorder löscht.

### 4.2 Übungsdetail

#### Platzierung

Neue Zählerkarte in `ExerciseDetailScreen` zwischen `BestCard` und dem primären „Training starten“-Button.

#### Inhalt

- Titel: „Wiederholungszähler“ (`FlowtimerTypography.subheading`).
- Statuszeile (`bodySm`, `TextSecondary`):
  - „Nicht kalibriert“
  - „Kalibriert · Revision 3“
  - „Neukalibrierung nötig“ bei korruptem Profil
  - „Kandidat wird geprüft“ nur, wenn später L2 aktiv ist; in V1 nicht anzeigen.
- Detailzeile: Gerät-Kurzlabel und letzte Aktualisierung, sofern vorhanden.
- Aktion:
  - ohne Profil: `GhostButton` „Kalibrieren“,
  - mit Profil: `GhostButton` „Neu kalibrieren“,
  - optionaler Text-Button „Verwalten“, wenn Historie/Rollback gebraucht wird.

Die Trainingsaktion bleibt der einzige `PrimaryButton` auf diesem Screen. Die Kalibrieraktion konkurriert nicht optisch mit dem Trainingsstart.

#### Daten

Die Karte beobachtet `RoomCalibrationProfileRepository.observeState(exerciseId, deviceId)` für das aktuell bekannte Gerät. Ist kein Gerät bekannt, zeigt sie den gespeicherten Profilzustand des zuletzt verwendeten Geräts, sofern vorhanden; andernfalls „Kein Zähler“. Ein Profilwechsel invalidiert den Zähler, niemals die Sitzung.

### 4.3 WORK — Zählerkarte

#### Platzierung

In `WorkView` nach Übungsname/Set-Zähler und vor der bestehenden AnimatedContent-Zone mit Gewicht/Reps. Die Karte ist eine `GlassSurface` mit `FlowtimerRadius.card` und `surfaceAlpha = 0.10f`.

Wenn `engineState.setInProgress && sensorDriven && st.setNum > 1` den bisherigen `SetRunningCard`-Zustand auslöst und der Zähler aktiv ist, ersetzt die Zählerkarte im Zustand `COUNTING` die generische „Set läuft“-Karte. Die gepinnte Trust-Zone am unteren Rand bleibt bestehen. Es gibt nicht zwei konkurrierende Laufanzeigen.

#### Zustände

| Zustand | Anzeige | Aktion |
|---|---|---|
| Funktion aus | keine Karte | — |
| Funktion an, kein Chip | schlanke Statuszeile statt voller Karte: „Kein Zähler verbunden“ | Text-Button „Verbinden“ → Einstellungen öffnen, Stage minimieren |
| Funktion an, Chip bekannt, nicht streamend | volle Karte: „Zähler nicht aktiv“ + Grund | „Erneut verbinden“ |
| Kein Profil | „Für diese Übung nicht kalibriert“ | `GhostButton` „Kalibrieren“ |
| Bereit | „Bereit“, Profilrevision | „Zählen“ nur bei manuellem Start; automatischer Start bleibt möglich |
| Zählt | große Live-Zahl, Wellenform, Qualität | `GhostButton` „Zählen stoppen“ |
| Gestoppt im selben Satz | letzte Live-Zahl, optional Nachzählung | „Weiter zählen“ |
| Abgebrochen/unbrauchbar | Fehlerwert und Grund | „Erneut versuchen“ oder „Kalibrieren“ |

#### Live-Zählung

- Label: „Wiederholungszähler“ in `label`, `TextSecondary`.
- Rechts daneben Qualitätswert in `caption`: „Signal gut“, „Signal gestört“ oder „Signal unzuverlässig“.
- Zahl: `RollingText` mit `counterValue`, `TextDisplay`.
- Einheit/Unterzeile: „gezählt“ in `caption`, `TextSecondary`.
- Wellenform: nur in `COUNTING`, Höhe 56 dp, feste Skala 0–3 g, Linie `TextDisplay` mit Alpha 0,9, Grundlinie `Border`.
- Quellenzeile: „Live-Zählung“ oder der konkrete Fehlergrund aus `SensorErrorReason`.
- Primäraktionen der bestehenden Bühne bleiben Gewicht, Reps und „Satz loggen“. Die Zählerkarte besitzt außer Start/Stop keine speichernde Aktion.

#### Manueller Start und Stopp

- Der automatische Start bei Handy-Ablegen ist der Normalfall.
- Der Button „Zählen“ existiert für den Fall, dass der Satz ohne Handy-Ablegen begonnen wurde.
- „Zählen stoppen“ beendet nur den Zähler. WORK bleibt offen.
- Erneutes „Weiter zählen“ im selben physischen Satz setzt denselben `CounterSetKey` fort, sofern das Profil unverändert ist.

### 4.4 REST — Pending-Bestätigung

#### Platzierung

Die Pending-Karte wird in `RestView` **unterhalb des Phasen-Pills und oberhalb der Transport-Controls** eingefügt. Damit ist sie nach dem Aufheben sichtbar, ohne den Countdown zu verdecken. Bei Pending wird der Ring auf maximal 200 dp begrenzt, damit Karte und Transport-Controls ohne langes Scrollen erreichbar bleiben.

#### Inhalt

- Titel: „Satz prüfen“ (`label`, `TextSecondary`).
- Kontextzeile: Übungsname und Satznummer (`bodySm`).
- Große bestätigte Zahl mit `counterValue` und Minus/Plus-Rundenbuttons à 48 dp.
- Hinweis: „Wird erst nach dem Speichern gezählt.“ (nur wenn Missverständnis möglich; nicht bei jeder Anzeige überladen).
- Auswahlzeilen als Flowtimer-Pills/Kartenzeilen:
  1. „Deine Eingabe“ — geplante oder vor der Grenze editierte Reps,
  2. „Live gezählt“ — nur bei brauchbarem Live-Ergebnis,
  3. „Nachzählung“ — nur bei `HIGH`-Confidence und Abweichung,
  4. „Geplante Reps“ — nur bei unbrauchbarem Zähler als Fallback.
- Ausgewählte Zeile: invertierte Nothing-Pill wie Rest-Presets (weißer Grund, schwarzer Text im Dark Mode).
- Diagnosezeile nur bei Auffälligkeit: „2 Aussetzer · Rate 48 Hz“ in `caption`.
- Hauptaktion: `PrimaryButton` „Satz speichern“.
- Sekundär, nur bei Unbrauchbarkeit: `GhostButton` „Mit geplanten Reps speichern“. Diese Aktion ist intern dieselbe Bestätigung mit `PLANNED_FALLBACK`, sie speichert niemals eine Sensor-Null.

#### Interaktion

- Tippen auf eine Auswahlzeile setzt `confirmedReps` und `origin`, speichert aber nicht.
- Tippen auf die Zahl öffnet den bestehenden `NumberInputDialog` für Reps.
- Minus/Plus ändern nur die Pending-Zahl.
- Jede Änderung nach Sichtbarkeit des Ergebnisses gilt als assistierte Korrektur für die Lern-Provenance.
- „Satz speichern“ ruft ausschließlich `SessionController.confirmPending(setToken)` auf. Die UI schreibt niemals selbst Events oder DB-Zeilen.
- Während der Berechnung (`ready=false`) zeigt die Karte „Zähler wird ausgewertet…“ und deaktiviert Speichern. Auswahl und Eingabe sind möglich, werden aber beim Eintreffen des Ergebnisses nicht überschrieben.
- **Rest-Transport während Pending:** Pause/Fortsetzen bleiben aktiv, weil sie die eingefrorene Satzgrenze nicht verändern. Preset-Auswahl und Nudge sind während Pending deaktiviert, weil sie die aufgeschobene Advance-Zielzeit verändern würden. Skip bleibt aktiv und markiert nur die aufgeschobene Advance. Die bestehenden `selectRest`-/`nudgeRest`-Guards bleiben; nur `pauseRest()`/`resumeRest()` erhalten eine Ausnahme vom Pending-Guard.
- **Benachrichtigung während Pending:** Eingaben in der Benachrichtigung aktualisieren die Pending-Zahl über denselben `onPendingValuesChanged`-Pfad. Die Aktion „Satz loggen“ speichert während Pending **nicht**; sie öffnet die App und fokussiert die Pending-Karte. Es gibt in V1 keine Confirm-Aktion in der Benachrichtigung.

### 4.5 DONE — letzter Satz

Wurde der letzte Satz mit aktivem Zähler beendet, erscheint dieselbe Pending-Karte in `SummaryView` **vor** den Statistik-Karten. Die Statistiken enthalten den letzten Satz erst nach der Bestätigung; die Karte trägt daher den Hinweis „Letzter Satz zählt noch nicht“.

- „Fertig“ ist deaktiviert, solange ein Pending existiert.
- „Satz hinzufügen“ ist deaktiviert, solange ein Pending existiert.
- Ein Zurück/Minimieren ist erlaubt; der Dock zeigt den Zustand „Satz prüfen“.

### 4.6 Dock und Sitzungsende

`ActiveSessionDock` zeigt bei Pending statt der normalen Statuszeile „Satz prüfen“. Der Resume-Button heißt dann „Prüfen“ statt „Weiter“.

Das Beenden aus dem Dock öffnet bei Pending einen eigenen Dialog:

- Titel: „Satz noch nicht gespeichert“
- Text: „Dieser Satz wurde gezählt, aber noch nicht gespeichert.“
- Aktionen:
  - „Satz prüfen“ → Stage öffnen,
  - „Verwerfen und beenden“ → `discardPendingAndEnd()`; destruktive Textfarbe nur an der Aktion,
  - „Abbrechen“.

Normales Beenden ohne Pending bleibt unverändert zweistufig über den bestehenden Dock-Dialog.

### 4.7 Verlauf / Session-Detail

In `SetRow` wird die Herkunft als ruhige dritte Information ergänzt, getrennt vom Satz-Trigger:

- Bestehende Trigger-Zeile bleibt: Handy-Sensor oder manuell.
- Neue zweite Caption-Zeile nur bei Sensor-Herkunft:
  - `SENSOR`: „Reps vom Zähler bestätigt“,
  - `SENSOR_CORRECTED`: „Reps nach Zähler korrigiert“,
  - `SENSOR_UNUSABLE`: „Zähler unbrauchbar · geplante Reps“.
- `MANUAL` erhält kein zusätzliches Label.
- `sensorReps` wird nicht als Ersatz für bestätigte Reps angezeigt. In der Detailansicht darf die rohe Live-Zahl höchstens als Diagnose-Kaption erscheinen, nicht in der Gewichts×Reps-Hauptzeile.

### 4.8 Kalibrier-Wizard

#### Navigation und Rahmen

- Eigene Fullscreen-Route in `AppTab`, oberhalb der Tab-Bar.
- Aufruf aus Übungsdetail und Profilverwaltung.
- Zurück-Priorität: erst sichtbarer Wizard, dann aufrufender Screen. Bei nicht-leerem Entwurf fragt Zurück vor dem Verwerfen.
- Design ausschließlich Flowtimer: Header mit Back-`IconButton`, Übungsname `subheading`, Geräte-Kurzlabel `caption`.
- Schrittanzeige: „Schritt 2 von 5“ (`label`) plus fünf 10-dp-Punkte wie `SetDots`; aktiver Punkt `TextDisplay`, erledigt `TextPrimary`, offen `Border`.
- Inhalt in `FlowtimerCard`, unten gepinnte Aktionen analog zur WORK-Trust-Zone.

#### Stufen

Vor der Ruhephase steht eine nicht speicherbare Vorbereitungszeile: „Zähler so befestigen wie im Training. Das Handy bleibt ruhig liegen.“ Es gibt keinen „Überspringen“-Pfad; die Vorbereitungszeile ist Teil der Ruhe-Anweisung.

1. **Ruhe**
   Anweisung: „Gerät ruhig ablegen. Nicht bewegen.“  
   Live-Werte: Sekunden, Gyro-Mittel, Accel-Sigma, Gate-Status.  
   Weiter erst bei `RestGateSnapshot.ready`.

2. **Einzel-Rep**  
   Anweisung: „Eine deutliche Wiederholung ausführen.“  
   Live-Wellenform und Zähler der erkannten Bewegung ohne gespeicherte Wertung.

3. **Bekannter Satz**  
   Anweisung: „5 Wiederholungen ausführen.“  
   Soll-Zahl ist initial 5. Nach der Stufe kann die tatsächliche Zahl korrigiert werden.

4. **Langsamer Satz**  
   Anweisung: „3 langsame Wiederholungen ausführen.“  
   Soll-Zahl initial 3, korrigierbar.

5. **Review**  
   Zeigt nachvollziehbare Fakten:
   - erkannte vs. erwartete Reps im bekannten Satz,
   - erkannte vs. erwartete Reps im langsamen Satz,
   - Intervall-Streuung,
   - Schwelle-zu-Rauschen-Verhältnis,
   - Achsqualität (`varianceShare`),
   - erwartete Rep-Dauer,
   - kalibrierte Accel-Schwelle mit Hinweis, dass das Accel-Voting bis zur Hardware-Freigabe inaktiv bleibt.

#### Aktionen je Stufe

- `PrimaryButton`: „Weiter“ oder in Review „Kalibrierung speichern“.
- `GhostButton`: „Stufe wiederholen“.
- Text-Button in Review: „Zum 5er-Satz zurück“, „Zum Langsam-Satz zurück“, „Von vorn“.
- Oben links: Zurück/Abbrechen. Bei vorhandenen Puffern folgt ein Verwerfungsdialog.

#### Fehlerzustände

- Ruhe zu bewegt: kein Dialog; Inline-Hinweis und Schritt bleibt aktiv.
- Zu wenig Aktivität in Einzel-Rep: Inline-Fehler, Stufe wiederholen.
- Achse undeutlich (`varianceShare < 0.4`): Review zeigt Warnung und deaktiviert Speichern; Weg zurück zum bekannten Satz.
- Signaltyp nicht GP: Review zeigt „Für diese Bewegung ist der Zähler nicht freigegeben“ und deaktiviert Speichern.
- Disconnect/Revoke mitten im Wizard: Sammeln stoppt, Puffer bleiben für `repeatStage()` erhalten; Verbindungsaktion wird angeboten.

### 4.9 Profilverwaltung

Eigener Flowtimer-Screen oder Sheet von Einstellungen/Übungsdetail:

- Liste je Übung: Name, Status, Revision, Gerät-Kurzlabel, Aktualisierungsdatum.
- Detail je Profil: aktive Revision, Kandidat nur in L2, Elternrevision, Historie.
- Aktionen: „Neu kalibrieren“, „Vorherige Revision aktivieren“ (manueller Rollback mit Bestätigungsdialog), „Für dieses Gerät löschen“, „Gerät vergessen“.
- Löschen eines Geräts entfernt alle Profile dieses Geräts erst nach ausdrücklicher Bestätigung; bloßes Trennen löscht nie Profile.

### 4.10 Navigation in `AppTab` und orthogonaler Feature-Schalter

#### Feature-Schalter

Der Schalter ist eine dauerhafte Nutzereinstellung, kein flüchtiger UI-Zustand:

- Ablage: `TimerPreferences` (DataStore), Schlüssel `rep_counter_enabled`, Standard `false`.
- Beobachtbar als `Flow<Boolean>` für `SessionController`, Settings-ViewModel und WORK-Panel.
- Aus: `SessionController.startCounter()` ist ein No-op, vorhandene Zählung wird abgebrochen, WORK-Panel wird nicht gerendert.
- Aus während Kalibrierung: Sammeln stoppt, Entwurf bleibt nur bis zum Verlassen des Wizards im ViewModel; kein Speichern.
- An allein verbindet nichts automatisch. Verbindung bleibt eine ausdrückliche Nutzeraktion.

#### AppTab-Zustand

`AppRoot` erhält drei zusätzliche, `rememberSaveable` geführte Zustände:

```kotlin
var calibrationExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
var calibrationProfilesOpen by rememberSaveable { mutableStateOf(false) }
```

- Der Wizard ist ein Fullscreen-Overlay über dem aktuellen Inhalt, kein Ersatz der darunterliegenden Route. Dadurch bleibt der aufrufende Screen (Übungsdetail oder Einstellungen) beim Zurückkehren erhalten.
- Die Profilverwaltung ist ein Fullscreen-Overlay über Einstellungen.
- Öffnet der Nutzer den Wizard aus der Session-Bühne, wird die Stage minimiert (`stageVisible = false`), die Sitzung läuft im Dock weiter. Der Wizard darf keine laufende Sitzungslogik beenden.
- `SessionScreen` erhält zwei neue Callbacks: `onOpenCounterSettings` und `onOpenCalibration(exerciseId)`. Beide minimieren die Stage zuerst, damit kein BLE-Start aus einem verdeckten Screen heraus entsteht.

#### Back-Priorität

Die bestehende Predictive-Back-Kette wird wie folgt erweitert:

1. Wizard-eigener Dirty-Handler (Verwerfen bestätigen),
2. Kalibrier-Wizard schließen,
3. Profilverwaltung schließen,
4. Rest-Musik-Editor / Bibliothek,
5. Einstellungen,
6. Stage minimieren,
7. Übungsdetail,
8. Tab zurück auf Home.

Der Wizard registriert seinen eigenen `BackHandler`, solange Puffer vorhanden sind. Erst im sauberen Zustand übernimmt die AppTab-Kette das Schließen. Der AppTab-`PredictiveBackHandler` muss `calibrationExerciseId != null` explizit ignorieren, damit nicht zwei Handler gleichzeitig dieselbe Geste konsumieren. Die Wizard- und Profil-Overlays werden in `AppRoot` **nach** Stage, Einstellungen und Rest-Musik in den `Box`-Baum eingehängt, damit sie immer oben liegen.

#### Keine Signatur-Explosion in `SettingsScreen`

Die bestehende `SettingsScreen`-Signatur bleibt unverändert. Der Zählerblock ist eine eigene Composable `RepCounterSettingsSection` in `ui/sensor`, die ihr ViewModel selbst aus `FlowtimerApp` bezieht und in die bestehende `SettingsCard`-Struktur eingesetzt wird. Neue Aufrufe aus Übungsdetail und WORK laufen über `AppTab`, nicht über immer mehr Parameter der Bestandsscreens.

---

## 5. BLE, Berechtigungen und Vordergrunddienst

### 5.1 Berechtigungs-Policy

Neue reine Komponente `BlePermissionPolicy` in `app/.../sensor`:

```kotlin
object BlePermissionPolicy {
    fun requiredRuntimePermissions(sdkInt: Int): List<String>
    fun hasAll(context: Context, sdkInt: Int): Boolean
}
```

Regeln:

| SDK | Runtime-Berechtigungen vor Scan/Connect |
|---|---|
| 31+ | `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` |
| 26–30 | `ACCESS_FINE_LOCATION`; Legacy-Bluetooth-Rechte bleiben normal deklariert |

- `BLUETOOTH_SCAN` bleibt im Manifest mit `neverForLocation` deklariert.
- Die Provider-Prüfung ist operationsspezifisch: Scan braucht `BLUETOOTH_SCAN` (bzw. Standort legacy), GATT/Connect braucht `BLUETOOTH_CONNECT`. Der Permission-Host darf beide Rechte in einem Nutzerfluss anfordern, der Provider blockiert eine Direktverbindung aber nicht allein wegen fehlendem Scan-Recht.
- Es wird keine Hintergrund-Standortberechtigung eingeführt.
- Location wird auf API 26–30 nur angefordert, wenn der Nutzer aktiv „Zähler verbinden“ tippt.
- Der Hinweistext muss sagen, dass Standort nur für die Bluetooth-Suche des Zählers gebraucht wird und nicht gespeichert wird.

### 5.2 Permission-Host

Neuer `RepCounterPermissionHost` in `AppRoot` (Activity-Ebene), weil `ActivityResultLauncher` nicht in Composables ohne Activity erzeugt werden darf:

- `RequestMultiplePermissions` für Scan/Connect bzw. Standort.
- Zweitprüfung beim Öffnen von Einstellungen, bei Verbinden und bei Start eines Satzes.
- Dauerhafte Ablehnung erkennt der Host über `shouldShowRequestPermissionRationale == false` nach mindestens einem Request und bietet App-Einstellungen an.
- Bluetooth aus: expliziter Enable-Intent; kein stilles Warten.
- Adapter fehlt: Zustand „Nicht verfügbar“, Verbindungsbutton deaktiviert mit Begründung.
- Widerruf während Session/Wizard: `RepCounterController` bricht nur den Zähler ab; Wizard stoppt das Sammeln und bietet Wiederholung nach Reconnect an.

### 5.3 Scan und Verbindung

- Scan nur nach Nutzeraktion; kein Auto-Scan beim App-Start oder Hintergrund.
- Filter: primär Service-UUID `fee0`; Fallback über Advertise-Namen `FlowRep` und `GymTracker`.
- Timeout 15 s, danach klassifizierter Fehler `NOT_FOUND`.
- Direkte Verbindung mit bekannter Adresse aus Profilen; Scan nur für neue Geräte.
- Während Scan/Connect ist der Button deaktiviert und zeigt den Zustand als Text.
- Abbruch durch Verlassen des Screens ruft Provider-Cleanup auf; es bleibt keine Scan-Registrierung zurück.
- Nach erfolgreicher Verbindung wird Streaming erst nach erstem gültigen Batch als `STREAMING` gemeldet.
- Explizites Trennen setzt `explicitDisconnect = true`; kein automatischer Reconnect in Hintergrundjobs. Ein späterer Nutzer-Connect löscht das Flag.

### 5.4 Protokoll und Zeitbasis

Es wird eine lokale, versionierte Protokoll-Spezifikation unter `docs/ble/protocol.yaml` angelegt und im Parser referenziert. Der Parser darf keine andere Quelle behaupten.

Neue Typen in `sensor-core`:

```kotlin
enum class SampleTimingQuality { EXACT, INTERPOLATED, ESTIMATED, UNKNOWN }

data class SensorSample(
    ... bestehende Felder ...,
    val timingQuality: SampleTimingQuality = SampleTimingQuality.UNKNOWN,
    val protocolVersion: Int = 0,
)
```

`BleProtocolParser.parseBatch` behält die reine Byte-Umwandlung. Die Zeitbasis wird zu einem zustandsführenden `LegacyBatchTimebase` im Provider:

1. **v2:** 20-ms-Abstand ist protokollgarantiert; Samples erhalten `EXACT`.
2. **v1:** Intra-Batch-Positionen werden aus benachbarten Geräte-Batch-Zeitstempeln interpoliert.
3. Es gibt genau einen Batch Lookahead. Der erste v1-Batch wird ohne Folge-Batch nicht als kalibrierbar ausgegeben. Trifft der Folge-Batch nicht innerhalb von 120 ms ein, wird der gehaltene Batch als `ESTIMATED` geflusht, damit die Live-Verzögerung begrenzt bleibt; Kalibrierung verwirft solche Samples für die Achsen-/Schwellenableitung.
4. Ein uint32-`millis()`-Überlauf wird zu monotonen `Long`-Zeitstempeln unwrapped.
5. Duplikate, Rücksprünge und Epoch-Wechsel resynchronisieren und markieren die betroffenen Samples als `ESTIMATED` oder verwerfen sie für Kalibrierung.
6. Fehlende Batches erzeugen eine Lücke in der Stream-Health, aber keine erfundenen Samples.
7. Health meldet `largeGapCount`, Paketverlust, Jitter-Unterläufe und den Anteil interpolierter Samples.
8. Kalibrierung und „zuverlässige“ Vorschläge dürfen `ESTIMATED` bei fehlender Nachbarzeit nicht als exakte Zeitbasis behandeln.

### 5.5 Transport-Härtung

1. Notify- und Poll-Pfad teilen dieselbe Batch-Verarbeitung.
2. Protokollfehler im Notify-Pfad werden gezählt und nach einer Schwelle wie im Poll-Pfad als Verbindungsfehler behandelt; sie dürfen nicht als unbehandelte Callback-Exception enden.
3. `JitterBuffer` bleibt Host-Taktgeber, aber seine Unterläufe und Drops sind Health-Signale. Ein Unterlauf während eines Satzes setzt die Signalqualität herab.
4. `BatchDedupTracker`, `GattOperationQueue`, MTU-Verhandlung und `SwitchingSensorProvider` werden mit portierten/adaptierten Tests abgesichert.
5. GATT-Operationen besitzen Timeouts und werden bei Disconnect oder explizitem Close abgebrochen.
6. Der Provider erhält `close()`; Switch-Provider delegiert `close()` an beide Seiten und beendet eigene Jobs.

### 5.6 Vordergrunddienst-Policy

Neue reine Komponente `SensorForegroundPolicy`:

```kotlin
data class ForegroundNeeds(
    val timerSessionActive: Boolean,
    val mediaPlaybackActive: Boolean,
    val counterStreaming: Boolean,
    val calibrationActive: Boolean,
    val blePermissionsGranted: Boolean,
    val sdkInt: Int,
)

fun requiredTypes(needs: ForegroundNeeds): Int
```

Regeln:

- Ohne BLE-Bedarf: bestehende Typen (`specialUse`, plus `mediaPlayback`, wenn Rest-Musik läuft).
- `connectedDevice` wird **nur** aufgenommen, wenn ein echter Zähler streamt oder eine Kalibrierung aktiv sammelt **und** die BLE-Berechtigungen erteilt sind.
- `TimerService.ensureForeground()` wechselt von der untypisierten zur typisierten Promotion (API-gegated `ServiceCompat`/Overload mit `foregroundServiceType`).
- Schlägt die Promotion fehl, bleibt der Timer im Prozess lauffähig; die UI zeigt den bestehenden Anchor-Hinweis. Der Zähler darf in diesem Fall nur im Vordergrund als verfügbar gelten.
- Ein einmal erworbener Typ wird innerhalb derselben Service-Laufzeit nicht als entfernt behauptet. Sinkt der Bedarf, bleibt die Promotion bis zum regulären Service-Ende bestehen; das ist funktional harmlos und wird nicht als „Berechtigung dauerhaft aktiv“ dargestellt.
- Das Manifest deklariert nur die maximal möglichen Typen und Berechtigungen. Die Laufzeit-Policy entscheidet über die angeforderte Teilmenge.
- Die Eingaben der Policy kommen aus einem zentralen `ForegroundNeeds`-Flow in `FlowtimerApp`, der Engine-Sessionzustand, aktive Rest-Musik-Wiedergabe, `RepCounterView.availability/phase` und den aktiven Kalibrierzustand kombiniert. `TimerService` beobachtet diesen Flow und promoten bei Bedarf nach; es gibt keine zweite, screen-lokale Wahrheit.

### 5.7 Sicherheit und Datenschutz

- Die volle BLE-Adresse ist ein technischer Schlüssel. Sie wird in UI, Logs und Exporten nicht im Klartext gezeigt.
- Kurzlabel sind aus den letzten vier Hex-Zeichen abgeleitet oder aus dem Advertise-Namen, falls der Nutzer ihn selbst sieht.
- Keine `INTERNET`-Berechtigung. Keine Cloud-Synchronisation von Traces oder Profilen in V1.
- `allowBackup="false"` bleibt unverändert.
- Roh-Traces sind Debug-only, opt-in, app-privat, zeitlich begrenzt und enthalten keine volle Adresse.

---

## 6. Persistenz

### 6.1 Bestehender Stand ist V1-Grundlage

Der aktuelle DB-Stand ist **Version 11**:

- v8: `calibration_profiles` sowie `session_sets.repSource` und `sensorReps`.
- v9: FK von `calibration_profiles.exerciseId` nach `exercises.id` mit `ON DELETE CASCADE`.
- v10/v11: Rest-Musik-Tabellen (nicht Teil dieses Plans).

Für V1 wird **keine neue DB-Version** eingeführt. Historische Schemas 1–11 und bestehende Migrationen bleiben unverändert.

### 6.2 Repository-Härtung

`RoomCalibrationProfileRepository` wird in folgenden Punkten korrigiert:

1. **Payload-Idempotenz:** Gleiche Revision mit anderem Inhalt ist ein Konflikt, nicht ein stilles Überschreiben. Verglichen werden alle Profilfelder außer `updatedAtMs` und `rowId`.
2. **Kandidatenallokation:** Neue Methode `saveCandidateRevision(draft, expectedActiveRevision)` in der App-Schicht. Sie allokiert oberhalb des Maximums aller Revisionen inklusive `RETIRED`, setzt `CANDIDATE`, `parentRevision = expectedActiveRevision` und liefert die gespeicherte Identität zurück. Der Core-`CalibrationRefiner` darf keine endgültige Revisionsnummer mehr vergeben; die App-Schicht ignoriert Revision und Status eines Refiner-Drafts und weist die echte Identität erst in L2 über diese Methode zu. Im Shadow-Modus wird der Draft gar nicht persistiert.
3. **Elternbindung:** `noteValidatedSetFor` erhält zusätzlich `expectedParentRevision`. Ein Kandidat zählt nur, wenn seine Elternrevision noch die aktive Revision ist.
4. **Atomare Token-Dedup:** Die Token-Prüfung muss innerhalb derselben serialisierten Operation stehen wie die Zählung. Für V1-Shadow ist die In-Memory-Dedup ausreichend, weil nichts promoten darf. Vor L2-Promotion ist eine durable Validierungstabelle Pflicht (siehe Abschnitt 9.3).
5. **Achsenvalidierung:** Achsen werden beim Speichern auf Einheitslänge normalisiert oder auf einen engen Toleranzbereich geprüft. Nullvektoren bleiben abgelehnt.
6. **Typisierte Fehler:** Stale-State- und Validierungsfehler erhalten stabile Fehlerarten statt nur `Unknown(String)`, damit die UI „Neu kalibrieren“, „Revision geändert“ und „Profil ungültig“ unterscheiden kann.

### 6.3 Codec

- `CalibrationProfileCodec` bleibt lokaler Kompatibilitäts-Reader für Fusion-Layouts v4/v5/v6.
- Schreiben bleibt auf das aktuelle Flowtimer-Format beschränkt; Fallback-Writer für ältere Versionen gibt es nicht.
- Der Codec erfindet keine Übungs- oder Geräte-IDs. Aufrufer binden Identität explizit.
- Striktheit bleibt: Feldanzahl muss zur Schema-Version passen; `NaN`, `Infinity`, fehlende Felder, unbekannte Enums und falsche Vektorlängen werden abgelehnt.
- Ein echter Fusion-Export ist als Fixture nachzuweisen, sobald ein Gerät/eine Datei verfügbar ist. Bis dahin gelten Hand-Fixtures aus der dokumentierten Feldreihenfolge nur als Formatbeweis, nicht als Gerätebeweis.

### 6.4 Aufräumen und Löschen

- Übung löschen: FK-Cascade entfernt Profile; laufender Wizard für diese Übung wird abgebrochen.
- Gerät vergessen: löscht alle Profile dieses Geräts nach Bestätigung.
- Alle Daten löschen: `FlowtimerApp` bricht zuerst `RepCounterController` und `TraceStore` ab und leert die Lernqueue, dann wird das bestehende `TrainingDataWiped` über die Engine emittiert; erst danach läuft das Recorder-Cleanup. Kein Lernjob darf nach dem Wipe noch ein Trace- oder Profil-Objekt zurückschreiben.
- Profilwechsel während eines Satzes: nur der Zähler bricht ab; die Sitzung verwendet keine Stale-Resultate.

---

## 7. Zählalgorithmus und Kalibrierung

### 7.1 Unveränderte Grundpipeline

Die portierte Pipeline bleibt bestehen:

```text
Bias-Korrektur → Projektion auf Profilachse → One-Euro-Filter → Hüllkurve
→ PeakDetector → TemplateMatcher → PhaseValidator → QualityScorer
```

Verbesserungen ändern Evidenz, Achsenherkunft und Nachzählung. Sie ersetzen die Pipeline nicht durch ein Modell oder einen neuen Zähler.

### 7.2 VZ-E: Template-Evidenz ehrlich machen (`noTemplate`)

#### Befund

Aktuell wird bei fehlendem Template `correlation = 1.0` an den Scorer gegeben. Das verleiht volle Formpunkte für eine nicht stattgefundene Prüfung.

#### Zielverhalten

`QualityScorer.score` erhält `correlation: Double?`:

- `null` bedeutet **unbekannte Template-Evidenz**.
- Bei `null` werden die übrigen Gewichte (ROM, Tempo, Symmetrie) proportional renormalisiert.
- Das Ergebnis trägt `templateEvidence = UNKNOWN` und ist damit von einem echten Template-Match unterscheidbar.
- Eine Rep ohne Template darf als Bootstrap-Vorschlag zählen, wenn die übrigen Evidenzen stimmen.
- Sie gilt nicht als „validiert“ für Lernpfad oder Promotion.
- Sie betritt den Template-Pool nicht.
- `QualityResult.correlationScore` bleibt aus Kompatibilität eine Anzeigezahl (neutraler Mittelwert), ist aber bei `UNKNOWN` nicht autoritativ. Diagnose und UI lesen ausschließlich `templateEvidence`; ein „50 % Template“ darf nie angezeigt werden.

#### Akzeptanztests

1. Perfekte ROM/Tempo/Symmetrie ohne Template wird akzeptiert, ist aber als `UNKNOWN` markiert.
2. Schlechte ROM/Tempo ohne Template wird abgelehnt.
3. Echte Korrelation `0.0` bleibt von `null` unterscheidbar.
4. Template-Pool wächst nach einer unbekannten Rep nicht.

### 7.3 VZ-R: Nachzählung mit set-eigener Achse

#### Zielverhalten

Die Nachzählung ist eine echte Zweitmeinung und darf weder Profilachse noch Live-Zahl als Prior verwenden.

1. Bias wird aus dem Profil oder, falls leer, aus den ruhigsten Samples der Satzränder geschätzt.
2. Aktive Gyro-Vektoren des Satzes werden gesammelt.
3. Aus ihnen leitet eine PCA die dominante Satzachse ab.
4. `varianceShare` der Satzachse entscheidet mit über die Confidence.
5. Die signierte Projektion auf die Satzachse durchläuft die bestehende Vollzyklus-Prüfung.
6. Eine Magnitude-Periodizität dient nur als Sanity-Check gegen Doppelzählung von Halbwellen. Weicht die aus der Magnitude-Periode abgeleitete Vollzykluszahl um mehr als eine Rep von der signierten Zählung ab, ist die Confidence höchstens `LOW`.
7. Confidence bleibt konservativ.

#### Confidence-Regeln

`HIGH` nur wenn:

- mindestens drei vollständige Zyklen,
- regelmäßige Intervalle,
- keine unüberbrückte Lücke,
- interpolierter Anteil kleiner als die bestehende Schwelle,
- Satzachsen-Varianzanteil ausreichend hoch,
- kein relevanter Ausreißer im Peak-Muster.

Sonst `LOW`. Ein `LOW`-Ergebnis erzeugt keinen Korrekturvorschlag.

#### Akzeptanztests

- Absichtlich orthogonale Profilachse: Live-Zählung darf danebenliegen, Nachzählung zählt korrekt.
- Wechselnde Achse mit niedriger Varianz: Confidence `LOW`.
- Zwei Magnitude-Lappen pro Rep: keine Doppelzählung.
- Unvollständige Endrep: zählt nicht.
- Lücke über 600 ms: nicht `HIGH`.

### 7.4 VZ-A: Achse aus dem bekannten Satz

#### Zielverhalten

1. Die Einzel-Rep liefert nur provisorische Aktivität und Dauer.
2. Nach dem bekannten 5er-Satz wird die Endachse aus allen aktiven Gyro-Vektoren dieses Satzes per PCA bestimmt.
3. Kandidatensignale und Sweep werden mit der Endachse neu gerechnet.
4. `varianceShare` wird über `AxisResult`, `CalibrationReview` und `GuidedCalibrationResult` bis in die UI durchgereicht.
5. Bei `varianceShare < 0.4` gilt die Achse in V1 als undeutlich: Review warnt, Speichern ist deaktiviert, Rücksprung zum bekannten Satz wird angeboten.
6. Die Schwelle 0,4 ist eine dokumentierte Startregel, keine gemessene Sicherheit. Sie wird nach dem ersten echten Korpus überprüft.

### 7.5 Rate und Template

Vor jeder Änderung an `TEMPLATE_LENGTH = 64` wird ein Raten-Invarianz-Test gebaut:

- dieselbe synthetische Rep bei 30 Hz, 50 Hz und 100 Hz,
- gleiche Zählung,
- hohe Template-Korrelation,
- keine systematische Dauer-Verkürzung.

Schlägt der Test fehl, wird zuerst die Fenstergewinnung zeitbasiert korrigiert (Fenstergrenzen aus Rep-Intervallen/Zeitstempeln), während die gespeicherten 64 Form-Bins erhalten bleiben. Eine blinde Vergrößerung oder Verkleinerung der Bin-Zahl ist verboten.

### 7.6 Phasen-Symmetrie, Achsen-Lernen, Accel

Diese Punkte werden **nicht** ungeprüft in V1 aktiviert:

| Thema | V1-Verhalten | Späterer Gate |
|---|---|---|
| Erwartete konzentrische Ratio | Legacy-Verhalten, Soll 0,5 | Nur als Replay-Experiment; Profilfelder erst mit späterer Schema-Version |
| Achse/θ im Lernpfad lernen | Shadow erlaubt Messung, kein Speichern/Aktivieren | DATA-1 + Hardware-Korpus |
| Accel-Schwelle | Aus gefilterten Sweep-Marks messen und speichern | Voting erst nach HW-3-Nutzennachweis |
| Orientation Tracking | Aus | Gate 11b-ähnlicher Nachweis |
| Scorer-Gewichte | Unverändert | Nur nach Fehleranalyse echter Traces |

Die Accel-Schwelle wird künftig aus demselben gefilterten Signal und denselben Sweep-Marks abgeleitet wie θ. Das ist eine Konsistenzverbesserung. Sie schaltet das Voting nicht frei. `ExerciseEngineConfig.accelEnabled` wird in der App zusätzlich durch eine Rollout-Policy (`accelVotingRolloutEnabled = false`) gesperrt. Der Refiner muss dieselbe Policy verwenden, sonst revalidiert er gegen ein Verhalten, das live gar nicht läuft.

## 8. Sitzungsintegration und Provenance

### 8.1 Physische Grenze zuerst

`SessionController` friert bei der physischen Grenze ein:

- `CounterSetKey`,
- Übungsname,
- Gewicht,
- geplante Reps,
- `RestSnapshot`,
- `TriggerSource`,
- finaler Satz ja/nein,
- ob der Nutzer die Reps vor der Grenze geändert hat.

Danach startet die bestehende Ruhe sofort. Die Nachzählung läuft asynchron und darf die Ruhe weder verzögern noch neu starten.

### 8.2 TruthQuality statt nur „editiert“

Die bestehende `RepSourceTracker`-Logik wird auf eine explizite TruthQuality erweitert:

```kotlin
enum class TruthQuality {
    BLIND_MANUAL,
    ASSISTED_CORRECTION,
    MACHINE_ACCEPTED,
    PLANNED_FALLBACK,
}
```

Regeln:

| Situation | TruthQuality | Lernnutzung |
|---|---|---|
| Keine Zählernutzung, Nutzer gibt Reps ein | `BLIND_MANUAL` | Trainingswahrheit ohne Maschine; für Zählerlernen fehlt jedoch die Trace |
| Geplante Reps vor dem Satz geändert | keine TruthQuality | Zielwert, keine gemessene Wahrheit |
| Reps nach sichtbarer Live-Zahl oder Maschinenwert geändert | `ASSISTED_CORRECTION` | nur Shadow/Diagnose, keine Promotion |
| Bekannte Anzahl im Kalibrier-Wizard | `BLIND_MANUAL` | einzige vorgesehene Validierungswahrheit für spätere Promotion |
| Live-Zahl unverändert akzeptiert | `MACHINE_ACCEPTED` | niemals Wahrheit |
| Nachzählung akzeptiert | `MACHINE_ACCEPTED` | niemals Wahrheit |
| Geplante Reps bei unbrauchbarem Zähler | `PLANNED_FALLBACK` | niemals Wahrheit für Zählerlernen |

Persistiert wird weiterhin nur `RepSource` (`MANUAL`, `SENSOR`, `SENSOR_CORRECTED`, `SENSOR_UNUSABLE`). `TruthQuality` bleibt In-Prozess-Metadatum der Lernpayload und wird nicht als Trainingswahrheit in die Historie geschrieben.

Wichtig: Ob eine Eingabe „blind“ war, wird aus dem Zeitpunkt relativ zum ersten sichtbaren Zählerwert bestimmt, nicht aus numerischer Gleichheit. Da das WORK-Panel die Live-Zahl zeigt, gelten Eingaben während eines gezählten Satzes in V1 grundsätzlich als assistiert. Eine echte Blind-Bestätigung wäre ein eigenes, später zu validierendes UX-Experiment und wird in V1 nicht gebaut.

### 8.3 Default-Auswahl im Pending

Die Vorauswahl ist keine Speicherung. Sie legt nur fest, welcher Wert in der Karte vorbelegt ist:

1. Hat der Nutzer die Reps **vor der physischen Grenze** geändert, bleibt dieser Wert vorbelegt; Herkunft wird erst durch die spätere Bestätigung als `MANUAL_ENTRY` geführt.
2. Sonst ist eine brauchbare Live-Zahl vorbelegt.
3. Ist die Live-Zahl unbrauchbar, aber eine `HIGH`-Nachzählung vorhanden, ist die Nachzählung vorbelegt.
4. Sonst sind die geplanten Reps vorbelegt (`PLANNED_FALLBACK`).

Die Karte beschriftet die Vorauswahl immer mit ihrer Herkunft. Erst der Tap auf „Satz speichern“ macht sie zur bestätigten Zahl.

### 8.4 Bestätigungs-API bleibt

Die UI verwendet ausschließlich:

- `pendingProposal`,
- `editPendingReps(reps, setToken)`,
- `choosePending(origin, setToken)`,
- `confirmPending(setToken)`,
- `discardPending()`,
- `closeNeedsConfirmation`.

`confirmPending` ist idempotent über den Set-Token. Nach dem ersten erfolgreichen Commit ist ein zweiter Aufruf wirkungslos.

### 8.5 Recorder und Lernqueue

1. `SessionRecorder` schreibt `session_sets` und `set_logs` in **einer** `withWriteTransaction`.
2. Nach erfolgreichem Commit wird die Lernpayload in eine begrenzte Queue eingereiht. Der Recorder-Event-Loop darf nicht auf Replay/Kandidatenberechnung warten.
3. Die Queue-Payload enthält **keinen Roh-Trace**. Sie enthält nur Set-Schlüssel, bestätigte Reps, `RepSource`, `TruthQuality` und Profilrevision. Der Learner holt den Trace aus einem app-scopigen `TraceStore` per `RepResultKey`.
4. `TraceStore` wird vom `RepCounterController` beim Stoppen befüllt und bei Consume, Ablauf, Abort, Übungs-/Gerätelöschung oder „Alle Daten löschen“ geleert. Fehlt der Trace, ist das Ergebnis `SKIPPED_NOT_ELIGIBLE`.
5. Ist die Queue voll, wird die Shadow-Auswertung für diesen Satz verworfen und gezählt; Trainingsdaten sind davon unberührt.
6. `CancellationException` wird niemals als Recording-Fehler verschluckt.
7. Lernfehler werden geloggt und in der Diagnose sichtbar, ändern aber den bereits gespeicherten Satz nicht.

## 9. Lernpfad

### 9.1 Shadow-Learner (V1)

Neuer `ProfileLearner` in `app/.../sensor`:

- serialisierte Verarbeitung in einer begrenzten Queue,
- ausschließlich nach erfolgreich committetem Satz,
- nur bei passender Session/Set/Übung/Gerät/Profilrevision,
- nur bei vollständiger, nicht abgelaufener Trace,
- `CalibrationRefiner.refine` mit Produktions-Rollout-Konfiguration,
- Ausgabe ist ein In-Memory-`ShadowLearningReport`:
  - `SKIPPED_NOT_ELIGIBLE`,
  - `SKIPPED_IMPLAUSIBLE`,
  - `SKIPPED_UNRELIABLE`,
  - `SKIPPED_NOT_REPRODUCIBLE`,
  - `CANDIDATE_COMPUTED` (nur Shadow, kein Persistieren),
  - `WOULD_PROMOTE` nur als Metrik, keine Aktion.

Der Shadow-Kandidat wird nicht in Room geschrieben. Aktive Profile bleiben durch Wizard und manuelle Aktionen bestimmt.

### 9.2 Was ein Kandidat in L2 einmal erfüllen muss

Diese Regeln werden jetzt festgelegt, aber nicht in V1 aktiviert:

1. Nur `BLIND_MANUAL` oder Wizard-Wahrheit kann validieren.
2. Drei **verschiedene** bestätigte Sätze gegen dieselbe Kandidatenrevision.
3. Replay muss die bestätigte Zahl mit der echten Live-Pipeline reproduzieren.
4. Zwei aufeinanderfolgende unabhängige Abweichungen von mindestens 3 Reps lösen Rollback aus.
5. Elternrevision muss noch aktiv sein.
6. Token-Dedup ist durable in einer Validierungstabelle.

### 9.3 Spätere Schema-Erweiterung für L2

Erst für L2 wird DB-Version 12 geplant:

- neue Tabelle `profile_validations` mit eindeutiger `(exerciseId, deviceId, candidateRevision, setTokenHash)`,
- Felder: bestätigte Reps, TruthQuality, Replay-Diff, Zeitstempel der Speicherung,
- keine Roh-Traces und keine volle BLE-Adresse im Validierungs-Datensatz.

Ohne diese Tabelle findet keine automatische Promotion statt.

## 10. Diagnose und Traces

### 10.1 Letzte Satz-Diagnose

`RepCounterController.lastDiagnostics` bleibt nach `consume()` trace-frei erhalten und enthält:

- Live-Zahl und Nachzählung,
- Signalqualität,
- gemessene Rate,
- Paketverlust und größte Lücke,
- ZUPT-Abbrüche,
- Ablehnungsgründe,
- Template-Evidenz,
- Profilrevision klein dargestellt.

Die Settings-UI zeigt die knappe Form; die volle Form bleibt lokaler Diagnose-Text ohne Rohdaten.

### 10.2 Debug-Trace-Recorder

- Schnittstelle: `SensorTraceRecorder`.
- Debug-Source-Set schreibt JSONL nur, wenn der Nutzer die Aufzeichnung in einer Debug-Build-Einstellung aktiviert.
- Release-Source-Set ist ein No-op ohne Schreibpfad.
- Begrenzung: Dauer und Dateigröße sind hart begrenzt; älteste Dateien werden nicht still exportiert.
- Jede Datei enthält: Formatversion, Gerätezeit und Empfangszeit getrennt, Protokollversion, Timing-Qualität, Profilrevision, Engine-Konfiguration, Set-Fenster, Samples, Rep-/Ablehnungsereignisse, Lücken, Rate und finale Provenance.
- Volle BLE-Adresse wird durch ein Kurzlabel oder einen stabilen Hash ersetzt.
- Manuelles Löschen ist in der Debug-Einstellungsfläche möglich.
- Ablage: `filesDir/sensor-traces/` (app-privat). Auslesen nur über Debug-Build (`run-as`/adb); kein Export-Button und kein Schreibpfad in Release.

### 10.3 Korpus-Formate

- `CorpusFiles` und Harness werden auf String-Übungs-UUIDs migriert. Legacy-numerische Fixtures werden als explizites Fremdformat gelesen und beim Schreiben nie mit `0` verwechselt.
- Berichte sind pro Übung: Exact-Match, MAE, Abweichungsrichtung, Ablehnungsgründe und Anteile unbrauchbarer Sätze.
- Synthetische Korpora beweisen nur Determinismus und Regressionsschutz, niemals echte Genauigkeit.

---

## 11. Umsetzungswellen

Relative Aufwands- und Risikoeinschätzung (keine Zeitprognose):

| Welle | Aufwand | Risiko | Hauptgrund |
|---|---|---|---|
| 0 Bereinigung | S | niedrig | Entfernen, keine Fachlogik |
| 1 Backend-Härtung | M | mittel-hoch | FGS, BLE-Zeitbasis, Repository, Provenance |
| 2 Zähl-Evidenz | M | mittel | Algorithmische Evidenzmodelle mit synthetischen Tests |
| 3 UI-Vertikalschnitt | L | mittel | Viele Screen-Zustände, aber ohne Hardware |
| 4 BLE + Wizard | L | hoch | Gerätepfade, Berechtigungen, geführte Kalibrierung |
| 5 Shadow-Lernen/Diagnose | M | mittel | Queue, Trace-Format, Corpus-Migration |
| 6 Datenphase | L | hoch | Echte Traces und Freischaltentscheidungen |
| 7 Hardware-Abnahme | M | hoch | Geräte-/OEM-Nachweise, nicht codegetrieben |

### Welle 0 — Planfestlegung und Bereinigung

**Ziel:** Eine einzige Wahrheit für Design, Entscheidungen und Scope herstellen.

Arbeiten:

1. Diesen Plan als normativ festschreiben; ältere widersprechende Abschnitte nicht mehr als Bauanleitung verwenden.
2. Branch- und Arbeitsbaumzustand dokumentieren; keine Rest-Musik-Dateien anfassen.
3. Ungenutzte Insel-Bausteine entfernen:
   - `ui/sensor/SensorIslandColors.kt`,
   - `ui/sensor/SensorIslandComponents.kt`,
   - `FlowtimerTypography.Poppins`,
   - Poppins-TTFs und `poppins_family.xml`.
4. Bestehende Basistests als Referenzlauf festhalten.
5. Feature-Flag für den Zähler standardmäßig aus einführen.
6. Nicht verdrahtete Altlasten entfernen, sofern nach der Diagnose-Einführung weiter ungenutzt: `InMemorySetDiagnosticsLog` in `app/.../sensor/ble`.

**Abnahme:** Keine Referenzen auf Insel/Poppins in Produktion; App kompiliert; bestehende Session- und Sensor-Backend-Tests bleiben grün.

### Welle 1 — Sicherheit und Backend-Härtung

**Ziel:** Kein neuer Nutzerpfad wird geöffnet, bevor Transport, Persistenz und Provenance sicher sind.

Arbeiten:

1. `BlePermissionPolicy` und `SensorForegroundPolicy` als reine, getestete Komponenten.
2. Typisierte FGS-Promotion in `TimerService`; Fallback- und Fehlerverhalten dokumentieren.
3. `SensorProvider.close()` ergänzen; `SwitchingSensorProvider` und `BleSensorProvider` schließen Jobs/GATT sauber.
4. Notify-Protokollfehler zentral behandeln; Stream-Status erst nach gültigem Batch.
5. Parser-Timing-Metadaten und `LegacyBatchTimebase` einführen.
6. Repository härten: Payload-Konflikt, Kandidatenallokation, Elternbindung, Achsen-Normierung, typisierte Fehler.
7. TruthQuality im `RepSourceTracker` und in `ConfirmedSetLearning` einführen.
8. `lastDiagnostics` trace-frei im Controller behalten.
9. Shadow-Lernqueue als entkoppelten Sink einführen; Recorder-Event-Loop bleibt frei.
10. Accel- und Orientation-Rollout produktiv sperren.
11. Lizenz-/Provenance-Inventar für portierte Dateien und verbleibende Fonts anlegen.

**Abnahme:** Policy-Tests, Parser-/Timebase-Tests, Repository-Tests und Architekturtest grün. Kein Connect-Button ist bereits erreichbar.

### Welle 2 — Zähl-Evidenz und Kalibriermath

**Ziel:** Die Kernverbesserungen VZ-E, VZ-R und VZ-A deterministisch beweisen.

Arbeiten:

1. Template-Evidenz (`MATCH/MISMATCH/UNKNOWN`) in `TemplateMatcher`, `QualityScorer`, `RepCounter`.
2. Unbekannte Reps nicht in den Template-Pool aufnehmen.
3. Nachzählung auf set-eigene PCA-Achse umstellen; Magnitude nur als Sanity-Check.
4. Kalibrierachse aus dem bekannten Satz; `varianceShare` bis in Review/Result durchreichen.
5. Raten-Invarianz-Tests; nur bei nachgewiesenem Fehler Fenstergewinnung zeitbasiert korrigieren.
6. Accel-Schwelle aus gefiltertem Sweep-Signal ableiten; Voting bleibt durch Rollout gesperrt.

**Abnahme:** Alle neuen Core-Tests grün; bestehende 173 Core-Tests bleiben grün oder werden nur mit dokumentierter Evidenzänderung angepasst.

### Welle 3 — Vertikalschnitt mit Fake-Steuerung

**Ziel:** Der gesamte Trainings- und Bestätigungsablauf ist mit Fake-View/Commands erlebbar, bevor echte Hardware gebraucht wird.

Arbeiten:

1. `RepCounterSettingsViewModel` und Permission-Host.
2. Einstellungen-Block „Wiederholungszähler“ im Flowtimer-Stil.
3. `RepCounterPanel` in WORK mit allen Zuständen und Wellenform.
4. `PendingRepProposalCard` in REST und DONE.
5. Dock- und Abschluss-Guards für Pending.
6. Herkunftszeile in `SessionDetailScreen`.
7. Vollständige EN/DE-Strings und Resource-Parity.

**Abnahme:** Robolectric-UI-Tests fahren Settings → WORK → Pending → Speichern → Verlauf ohne BLE-Hardware. Kein Pfad schreibt ohne Bestätigung. Zusätzlich Screenshot-Review aller neuen Flächen in Dark/Light bei 100 % und 200 % Schrift; Abweichungen zum Nothing-Contract werden vor Welle 4 behoben.

### Welle 4 — Echte Verbindung und geführte Kalibrierung

**Ziel:** Ein Nutzer kann einen echten Zähler verbinden, eine Übung vollständig kalibrieren und danach Sätze zählen.

Arbeiten:

1. Scan/Connect/Streaming mit finalen Permission- und FGS-Policies.
2. `CalibrationViewModel` mit serialisierten Commands, `SampleRateEstimator`, Worker-Dispatcher.
3. `CalibrationWizardScreen` mit allen fünf Stufen, Wiederholung, `redoFrom`, Zählerkorrektur, Review und Abbruchschutz.
4. `CalibrationProfilesScreen` mit Historie, manuellem Rollback und Gerätevergessen.
5. Übungsdetail-Zählerkarte und Navigation aus `AppTab`.
6. Save über `saveNewRevision(expectedActiveRevision)`.

**Abnahme:** Wizard-Durchlauf mit synthetischen Samples und, falls Gerät vorhanden, Smoke-Test auf echter Hardware. Gespeichertes Profil wird nach Neustart unverändert geladen.

### Welle 5 — Shadow-Lernen und Diagnose

**Ziel:** Messbare Lern- und Diagnose-Ergebnisse ohne Profilveränderung.

Arbeiten:

1. `ProfileLearner` als serialisierte Shadow-Queue.
2. Kandidatenberechnung und Replay-Bericht ohne Persistenz.
3. Debug-Trace-Recorder und Release-No-op.
4. Corpus-Harness auf UUIDs und neue Trace-Metadaten migrieren.
5. Per-Übung-Berichte für Exact-Match, MAE und Ablehnungsgründe.

**Abnahme:** Lernfehler blockieren weder Recording noch Timer. Release enthält keinen Raw-Trace-Schreibpfad.

### Welle 6 — Datenphase und spätere Freischaltungen

Diese Welle ist **kein** automatischer nächster Schritt. Sie beginnt erst nach Abschnitt 15.

Mögliche Inhalte nach Nachweis:

- VZ-4-Symmetrie als Replay-Experiment,
- VZ-6-Achse/θ-Lernen als Replay-Experiment,
- Accel-Voting-Freischaltung pro Profil,
- L2-Kandidatenpersistenz und Promotion mit DB v12.

Jede Freischaltung braucht eine eigene Entscheidung und eigene Tests.

### Welle 7 — Hardware-Abnahme und Release

- Firmware-/Protokollnachweis,
- OEM-/FGS-Nachweis,
- je Übung Genauigkeitsmatrix,
- Akku- und Reichweitenmessung,
- TalkBack-/200-%-/Reduced-Motion-Abnahme,
- ehrliche Release-Texte.

## 12. Dateiänderungsmatrix

Legende: **N** neu, **Ä** ändern, **T** Test, **L** löschen.

| Datei | Art | Inhalt |
|---|---|---|
| `docs/ble/protocol.yaml` | N | Kanonische lokale Protokollspezifikation |
| `docs/THIRD_PARTY_NOTICES.md` | N | Provenienz und Lizenzen portierter Dateien/Fonts |
| `sensor-core/build.gradle.kts` | Ä | Catalog-Versionen, `api` für Coroutines |
| `gradle/libs.versions.toml` | Ä | Coroutines-Core-Alias |
| `sensor-core/.../SensorModels.kt` | Ä | Timing-Qualität/Protokollversion, Template-Evidenz-Typen |
| `sensor-core/.../SensorProvider.kt` | Ä | `close()`-Default |
| `sensor-core/.../TemplateMatcher.kt` | Ä | Evidenz statt Pseudo-Korrelation |
| `sensor-core/.../QualityScorer.kt` | Ä | `correlation: Double?`, renormalisierte Gewichte |
| `sensor-core/.../RepCounter.kt` | Ä | UNKNOWN an Scorer; kein Pool-Eintrag |
| `sensor-core/.../SetRecount.kt` | Ä | Set-eigene Achse, Magnitude-Sanity |
| `sensor-core/.../RecountSignal.kt` | Ä | PCA-/Perioden-Hilfen |
| `sensor-core/.../ActiveSetController.kt` | Ä | Accel-Rollout-Sperre |
| `sensor-core/.../calibration/CalibrationController.kt` | Ä | Endachse aus bekanntem Satz, `varianceShare` |
| `sensor-core/.../calibration/CalibrationSweep.kt` | Ä | Achsen-/Sweep-Datenfluss, Accel-Messung |
| `sensor-core/.../calibration/CalibrationRefiner.kt` | Ä | Rollout-konforme Revalidierung |
| `app/.../sensor/BlePermissionPolicy.kt` | N | SDK-abhängige Runtime-Rechte |
| `app/.../sensor/SensorForegroundPolicy.kt` | N | FGS-Typmaske aus echtem Bedarf |
| `app/.../sensor/ble/LegacyBatchTimebase.kt` | N | v1-Lookahead, Unwrap, Timing-Qualität |
| `app/.../sensor/ble/BleProtocolParser.kt` | Ä | Versions-/Timing-Metadaten |
| `app/.../sensor/ble/BleSensorProvider.kt` | Ä | Fehlerpfade, Stream-Status, Close |
| `app/.../sensor/ble/SwitchingSensorProvider.kt` | Ä | Close-Delegation |
| `app/.../sensor/data/RoomCalibrationProfileRepository.kt` | Ä | Härtung aus Abschnitt 6.2 |
| `app/.../sensor/RepCounterController.kt` | Ä | `lastDiagnostics`, Feature-Gate |
| `app/.../sensor/RepSourceTracker.kt` | Ä | TruthQuality |
| `app/.../sensor/ProfileLearner.kt` | N | Shadow-Queue und Berichte |
| `app/.../sensor/TraceStore.kt` | N | Keyed, begrenzte Trace-Übergabe Recorder → Learner |
| `app/.../sensor/diag/*` | N | Debug-Recorder und Release-No-op |
| `app/.../data/TimerPreferences.kt` | Ä | `repCounterEnabled` (Standard false) |
| `app/.../ui/theme/FlowtimerTypography.kt` | Ä | `counterValue`; Poppins entfernen |
| `app/.../ui/theme/FlowtimerTheme.kt` | — | Keine Theme-Änderung |
| `app/src/main/res/font/poppins*` | L | Entfernen der Insel-Fonts |
| `app/.../ui/sensor/SensorIsland*.kt` | L | Entfernen der Insel-Bausteine |
| `app/.../ui/sensor/RepCounterSettingsViewModel.kt` | N | Settings- und Verbindungszustand |
| `app/.../ui/sensor/RepCounterPermissionHost.kt` | N | Activity-Result-Host |
| `app/.../ui/sensor/CalibrationViewModel.kt` | N | Wizard-Steuerung |
| `app/.../ui/sensor/CalibrationWizardScreen.kt` | N | Fünfstufiger Wizard |
| `app/.../ui/sensor/CalibrationProfilesScreen.kt` | N | Historie, Rollback, Vergessen |
| `app/.../ui/sensor/RepCounterText.kt` | N | Lokalisierte Fehler-/Diagnosetexte |
| `app/.../ui/session/RepCounterPanel.kt` | N | WORK-Zählerkarte |
| `app/.../ui/session/PendingRepProposalCard.kt` | N | REST/DONE-Bestätigung |
| `app/.../ui/session/SessionScreen.kt` | Ä | Panel, Pending, Wellenform, Guards |
| `app/.../ui/session/SessionController.kt` | Ä | TruthQuality, Pending-Übergaben |
| `app/.../ui/AppTab.kt` | Ä | Permission-Host, Wizard-Route, Back-Priorität |
| `app/.../ui/components/SettingsScreen.kt` | Ä | Zähler-Block |
| `app/.../ui/exercises/ExerciseDetailScreen.kt` | Ä | Zählerkarte und Navigations-Callback |
| `app/.../ui/history/SessionDetailScreen.kt` | Ä | Rep-Herkunft je Satz |
| `app/.../ui/ActiveSessionDock.kt` | Ä | Pending-Status und Dialog |
| `app/.../service/TimerService.kt` | Ä | Typisierte FGS-Promotion |
| `app/.../data/recording/SessionRecorder.kt` | Ä | Lernqueue statt blockierendem Sink |
| `app/src/main/AndroidManifest.xml` | Ä | Nur notwendige Permission-/FGS-Klarstellung |
| `app/src/main/res/values*/strings.xml` | Ä | Alle neuen Texte EN/DE |
| `app/src/test/.../sensor/ble/*` | T | Parser, Timebase, Transport, Switching |
| `app/src/test/.../ui/sensor/*` | T | Settings, Wizard, Navigation |
| `app/src/test/.../ui/session/*` | T | Panel, Pending, Dock, DONE |
| `sensor-core/src/test/.../*` | T | Evidenz, Recount, Axis, Rate |

## 13. Testplan

### 13.1 Bestehende Suite als Regressionsbasis

- `:sensor-core:test` — 173 bestehende Tests.
- App-Sensor-Tests: Controller, Session-Integration, Recorder, Repository, Codec, Migrationen.
- Bestehende `SessionControllerTest` und `DaoTest` bleiben unverändert grün.

### 13.2 Neue automatisierte Tests

| Testklasse | Kernfälle |
|---|---|
| `BlePermissionPolicyTest` | SDK 28/31/34, Scan/Connect, Standort nur legacy |
| `SensorForegroundPolicyTest` | kein BLE, BLE-Stream, Kalibrierung, fehlende Rechte, Musik |
| `BleProtocolParserTest` | v1/v2, Längen, Skalen, unbekannte Version, Timing-Qualität |
| `LegacyBatchTimebaseTest` | Lookahead, Verlust, Wrap, Epoch-Rücksprung, erster Batch |
| `JitterBufferTest` | Unterlauf, Drop-oldest, Drain-Verhalten |
| `BatchDedupTrackerTest` | Duplikat, Lücke, Verlustfenster, Reset |
| `BleTransportRegressionTest` | Notify-Fehlerzähler, Cleanup, kein Stream-Status vor Batch |
| `SwitchingSensorProviderTest` | Wechsel ohne Resubscribe-Verlust |
| `QualityEvidenceTest` | UNKNOWN renormalisiert, 0.0 bleibt unterscheidbar |
| `SetRecountSetDerivedAxisTest` | orthogonale Profilachse, niedrige Varianz, Halbwellen, Endrep |
| `CalibrationAxisTest` | Endachse aus 5er-Satz, `varianceShare`-Gate |
| `RateInvariantTemplateTest` | 30/50/100 Hz gleiche Zählung |
| `RoomCalibrationProfileRepositoryTest` (Erweiterung) | Payload-Konflikt, Kandidat, Elternbindung, Achsen-Norm |
| `ProfileLearnerShadowTest` | keine Persistenz, assistierte Korrekturen promoten nicht |
| `RepCounterPanelUiTest` | alle WORK-Zustände, reduzierte Motion |
| `PendingRepProposalUiTest` | REST/DONE, Auswahl, Editieren, Speichern, Verwerfen |
| `CalibrationWizardUiTest` | alle Stufen, Repeat, Redo, Fehler, Speichern gesperrt |
| `RepCounterSettingsUiTest` | Toggle aus, Permission fehlt, BT aus, Connect-Fehler |
| `RepSourceHistoryUiTest` | Trigger vs. Rep-Herkunft, MANUAL ohne Extra-Label |
| `SensorNavigationUiTest` | AppTab-Routen und Back-Priorität |
| `PendingTransportGuardTest` | Pause während Pending erlaubt, Preset/Nudge blockiert, Skip deferred einmal |
| `PendingNotificationTest` | Notification-Edit verändert Pending; Log-Aktion speichert nicht |
| `DeleteAllAbortTest` | Zähler, TraceStore und Lernqueue werden vor dem Wipe geleert |
| `PermissionRevocationResumeTest` | Widerruf bei Resume bricht nur Zähler/Wizard ab |
| `ExerciseDeleteDuringWizardTest` | Wizard für gelöschte Übung endet ohne Save |
| `RepCounterSemanticsTest` | Live-Zahl als ein Satz, Hinweise assertive, 200 % erreichbar |

### 13.3 Befehle und Gates

Jeder Befehl wird einzeln ausgeführt; `$LASTEXITCODE` wird unmittelbar geprüft. Ein Pipeline-Erfolg ersetzt niemals den Gradle-Exit-Code.

```powershell
.\gradlew.bat :sensor-core:test
.\gradlew.bat :app:testDebugUnitTest --tests 'com.flowtimer.app.sensor.*' --tests 'com.flowtimer.app.ui.session.SessionSensorIntegrationTest'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.flowtimer.app.ui.sensor.*'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.flowtimer.app.data.recording.SessionRecorderSensorTest'
.\gradlew.bat :app:kspDebugKotlin :app:compileReleaseKotlin
.\gradlew.bat :app:lintDebug
.\gradlew.bat :sensor-core:test :training-core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

Ergebnisse werden aus den `TEST-*.xml`-Dateien aggregiert. Gefilterte Läufe mit null Tests gelten als nicht bestanden.

### 13.4 Manuelle Software-Checks ohne Hardware

1. Funktion aus: Training ohne Zählerkarte und ohne Pending.
2. Funktion an, kein Chip: WORK zeigt Verbinden, Training bleibt manuell nutzbar.
3. Fake-Profil: Panel zeigt Ready/Counting/Stopped.
4. REST-Pending: Countdown läuft weiter, Speichern erfolgt erst nach Tap.
5. DONE-Pending: „Fertig“ bleibt blockiert.
6. Dock-Pending: „Prüfen“ öffnet die Stage; Verwerfen nur über Dialog.
7. Permission verweigert: keine Verbindung, keine Sperre des Trainings.
8. 200 % Schrift und schmaler Screen: alle Aktionen erreichbar.

## 14. Strings und Lokalisierung

Jeder neue Nutzertext wird in `values/strings.xml` (EN, Default) und `values-de/strings.xml` (DE) mit gleichen Platzhaltern angelegt.

Pflichtgruppen:

- Zähler-Titel, Status, Verbinden/Trennen, Berechtigungen, Bluetooth ein,
- Kalibrierung: Stufen, Anweisungen, Fehler, Review-Fakten, Speichern/Abbrechen,
- WORK: Live-Zahl, Signalqualität, Zählen/Stoppen, keine-Profile-Hinweise,
- Pending: Deine Eingabe, Live gezählt, Nachzählung, Geplante Reps, Satz speichern,
- Herkunft: vom Zähler bestätigt, nach Zähler korrigiert, Zähler unbrauchbar,
- Diagnose: Rate, Aussetzer, Ablehnungsgründe, Template unbekannt,
- Profile: kalibriert, neu kalibrieren, Revision, Rollback, Gerät vergessen,
- Accessibility: vollständige Sätze für Live-Zahl und Pending-Zustand.

Rep-Zahlen in sichtbaren Sätzen und TalkBack-Texten laufen über `<plurals>` (EN/DE getrennt), damit „1 Wiederholung“ und „10 Wiederholungen“ grammatisch korrekt sind. Keine deutschen Sätze im Kotlin-Code, keine rohen Exception-Texte in der UI, keine vollständigen BLE-Adressen.

## 15. Hardware- und Daten-Gates

Diese Gates bleiben offen, bis echte Belege vorliegen. Kein Softwaretest ersetzt sie.

| Gate | Nachweis | Erlaubte Aussage danach |
|---|---|---|
| HW-1 Firmware/Protokoll | Gerätetyp, Firmware-ID, v1/v2-Capture, Wrap/Gap-Verhalten | „Protokoll auf Gerät X mit Firmware Y geprüft“ |
| HW-2 Android/OEM | Zielgerät/OS/SDK, Permission-Revoke, FGS, Screen-off, Reconnect | „Hintergrundverhalten auf Gerät/OS geprüft“ |
| HW-3 Genauigkeit | ≥3 Sessions, je Übung Handwahrheit, feste/freie/wechselnde Achse | „Genauigkeit für diese Übungen/Geräte gemessen“ |
| HW-4 Energie/Reichweite | 45–60 min, 1–2 m, Körperabschattung | „Verbrauch/Reichweite unter Testbedingungen notiert“ |
| HW-5 Mensch/Accessibility | TalkBack, 200 %, Reduced Motion, echte Bestätigung | „UI auf Gerät/OS geprüft“ |
| DATA-1 Politikwechsel | Baseline vs. VZ-Experimente auf echten Traces | „Freischaltung für definierte Übungen begründet“ |

Die Berichte zeigen je Übung Exact-Match, MAE und Abweichungsrichtung. Ein aggregierter Gesamtwert darf schwache Übungen nicht verdecken.

## 16. Risiken und Gegenmaßnahmen

| Risiko | Gegenmaßnahme |
|---|---|
| BLE-Stream reißt im Satz ab | Nur Zähler abbricht; geplante Reps als Fallback mit `SENSOR_UNUSABLE` |
| Falsche Zählung wird gespeichert | Explizite Bestätigung; keine Auto-Akzeptanz |
| Profil korrupt | Fail-closed als „Neukalibrierung nötig“, niemals Partial-Repair |
| FGS-Typ wird abgelehnt | Timer bleibt lauffähig; Zähler nur Vordergrund, Anchor-Warnung |
| Template-Pool vergiftet sich | UNKNOWN-Reps und abgelehnte Reps betreten Pool nicht |
| Lernpfad bestätigt sich selbst | Shadow-Modus; Machine-Akzeptanz nie Wahrheit |
| Pending blockiert den Fluss | REST startet sofort; eine kompakte Karte mit Ein-Tap-Bestätigung |
| Alte v1-Firmware | Timing-Qualität sichtbar; Kalibrierung nur mit belastbarer Nachbarzeit |
| Branch wird unübersichtlich | Wellenweise kleine Commits, explizite Stage-Listen, keine fremden Dateien |

## 17. Release-Kriterien für V1

V1 darf als benutzbar bezeichnet werden, wenn:

1. Ohne aktivierten Zähler der Trainingsablauf unverändert funktioniert.
2. Ein Nutzer den Zähler in Einstellungen verbinden und trennen kann.
3. Eine Übung über den vollständigen Wizard kalibriert und nach Neustart wiedererkannt wird.
4. WORK Live-Zahl und Wellenform nur während des Zählens zeigt.
5. Jeder aktiv gezählte Satz erst nach expliziter Bestätigung gespeichert wird.
6. REST sofort startet und niemals auf Nachzählung wartet.
7. Verlauf Trigger und Rep-Herkunft getrennt zeigt.
8. Accel-Voting und Orientation Tracking produktiv aus bleiben.
9. Der Lernpfad nur Shadow-Berichte liefert und kein Profil verändert.
10. EN/DE-Parität, Accessibility-Tests und die volle Software-Gate-Kette grün sind.

Nicht Teil der V1-Aussage sind Genauigkeits-, Akku-, Firmware- oder OEM-Zusagen ohne Hardware-Nachweis.

## 18. Anhang: Entscheidungs- und Nachweisregister

### 18.1 Durch diesen Plan beantwortete Fragen

| Frage | Antwort |
|---|---|
| Design | Flowtimer Nothing bleibt vollständig erhalten; keine Fusion-Insel. |
| Bestätigung | Explizit immer, wenn der Zähler engagiert war. |
| Kalibrierung | Vollständiger Fünf-Stufen-Wizard Pflicht. |
| Lernen | Shadow-first; keine automatische Aktivierung in V1. |
| Gerätetaste | Nur Zähler starten/stoppen. |
| Nachzählung | Set-eigene Achse, keine Profil-Loop-Bestätigung. |
| Accel | Messen ja, Voting in V1 nein. |

### 18.2 Weiterhin externe Nachweise

Offen bleiben ausschließlich Belege, die ohne reale Geräte oder echte Trainingsdaten nicht erbracht werden können:

- Firmware-Identität und v1/v2-Timing auf echter Hardware,
- OEM-Verhalten zu Berechtigungen, Hintergrund und FGS,
- Übungsgenauigkeit mit Handwahrheit,
- Akkukosten und Reichweite,
- echte TalkBack-/Nutzerbestätigung.

Diese Punkte sind keine versteckten Entwicklungsreste. Sie sind die ausdrücklich getrennte Abnahme-Ebene nach der Software-Vollendung.

### 18.3 Traceability: Anforderung → Welle → Nachweis

| Anforderung | Welle | Nachweis |
|---|---|---|
| BLE steuert niemals Timer/Recording | 1, 3 | `SensorArchitectureTest`, `SessionSensorIntegrationTest` |
| Explizite Bestätigung bei engaged counter | 3 | `PendingRepProposalUiTest`, `SessionSensorIntegrationTest` |
| Rest startet an physischer Grenze | 3 | bestehende Session-Tests + Pending-UI-Test |
| Vollständiger Wizard | 4 | `CalibrationWizardUiTest`, Wizard-Smoke-Test |
| Profilrevisionen atomar und fail-closed | 1 | Repository-/Codec-/Migrationstests |
| Ehrliche Template-Evidenz | 2 | `QualityEvidenceTest`, `RepPipelineTest` |
| Achsenunabhängige Nachzählung | 2 | `SetRecountSetDerivedAxisTest` |
| FGS nur bei echtem BLE-Bedarf | 1, 4 | `SensorForegroundPolicyTest`, HW-2 |
| Shadow-Lernen ohne Profiländerung | 5 | `ProfileLearnerShadowTest` |
| Flowtimer-Design ohne Insel | 0, 3 | Component-/UI-Tests, Screenshot-Review 100 %/200 % |
| Verlauf mit Herkunft | 3 | `RepSourceHistoryUiTest` |
| Hardware-Genauigkeit | 7 | HW-3-Matrix je Übung |

---

**Ende des Plans.**





