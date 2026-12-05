# Repo-Analyse aller Branches (2026-12-05)

Umfassende Bestandsaufnahme: `Adilinu94/Flowtimer` (GitHub + lokal),
Schwester-Repos `Adilinu94/Fusion-` und `Adilinu94/flowrep`, Submodule
`Adilinu94/training-core`, dazu die heutigen Geräte-Befunde vom echten
M5StickC Plus2 + Redmi Note 11 (Android 14). Ziel: alle Verbesserungs-
potenziale finden, die in den Branches/Repos stecken.

## 1. Kernaussage

- **GitHub ist veraltet:** `origin/master` und
  `origin/feature/training-core` stehen beide auf `6ff7783`
  (2026-08-24). Lokal liegt `master` **43 Commits** und
  `feat/sensor-ble-umbau` **66 Commits** weiter — beides **nicht
  gepusht**. Dazu kommen zwei ungetrackte Planungs-Dokumente
  (`docs/UMBAUPLAN_..._FUSION_2026-10-16.md`, 372 KB,
  `docs/BAUPLAN_REST_MUSIK_...md`). Das ist das größte Verlustrisiko.
- **Die "vielen Infos" liegen in den Schwester-Repos:**
  `Fusion-` (Zähl-Robustheit, ADR-0028ff, Hardware-Testplan, Archiv des
  ursprünglichen FlowRep) und `flowrep` (**Firmware-Quelle** des
  Sticks, Original-Protokoll, DSP-Labor-Tools).
- Der Stick auf dem Tisch ist **Protokoll v2** (53 Byte, Versionsbyte 2,
  firmwareseitiges 20-ms-Pacing) — heute am Draht verifiziert. Die
  geflashte Firmware meldet sich als `GymTracker`, die Repo-Quelle als
  `FlowRep` — der Stick läuft also einemidentifizierbar älteren Build
  als der Quelle im `flowrep`-Repo.

## 2. Branch-Inventar

### Flowtimer (dieses Repo)

| Ref | Stand | Inhalt / Wert |
|---|---|---|
| `origin/master` | `6ff7783`, 2026-08-24 | GitHub-Stand: V2-Code + getfit-reference, `.planning` bis Phase ~16, training-core-Submodule. Keine CI-Datei. |
| `origin/feature/training-core` | `6ff7783` | Identisch zu `origin/master` (Branch wurde von master eingeholt bzw. ist bedeutungslos). |
| lokal `master` | `9ebc45f`, 2026-10-20, +43 | **Nicht gepusht.** Phase 17 (Nothing-Redesign, Notification-/Timer-Härtung, Zeitansage), `docs/VERBESSERUNGSANALYSE_2026-09.md`, `.github/workflows/ci.yml`. |
| lokal `feature/training-core` | `6ff7783` | Nur der Submodule-Umstellungspunkt; sonst ohne Eigenwert. |
| lokal `feat/sensor-ble-umbau` | `39324f2`, 2026-12-05, +66 auf master | Sensor-Integration (Wellen 1–3 alt, dann 261026-Checkpoints), Rest-Musik Phasen 22–26, dann der Sensor-Neubau Wellen 0–5 (`de2d368`…`39324f2`), Screenshot-Review. **Nicht gepusht.** Dazu heute uncommitted: CME-Fix + t0-Fix (s. §6). |
| `stash@{0}` | `9dae94e` auf `9ebc45f` | Phase-17-Notification-Arbeit (8 Dateien, +164/−18, inkl. Tests). Bewusst aufbewahrt, nicht anwenden ohne Prüfung. |
| Tag `v1.0` | — | Historischer Release-Marker. |

### Fusion- (`Adilinu94/Fusion-`, Default `master`)

| Branch | Stand | Wert für Flowtimer |
|---|---|---|
| `master` | `7c38967`, 2026-09-28 | DropSync-App: Sensor-Domain (`data/sensor`, GATT-Port `9a6f83f`, reine Kalibrier-Funktionen `5106adf`), Shadow-Recorder, 30 ADRs, `docs/HARDWARE_TESTPLAN.md`, `docs/archive/flowrep-import/` (Original-Dart-Code + alle Design-Dokumente). |
| `fusion/zaehl-und-drop-verbesserungen` | `f85d3bc`, 2026-10-10, +39 auf master | **Der wichtigste Zweig.** ADR-0028 (Zählrobustheit + Nachzählung), `SetRecount.kt`/`RecountSignal.kt`, `CountingRobustnessTest`, Hardware-Testplan Teil H, Beat-Raster-Drop (ADR-0030). Fast alles davon ist im Flowtimer-Port gelandet (s. §5); offen: Korpus/Harness und Hardware-Abnahme. |
| `wip/fremde-sessions-2026-08-23` | `729ac46`, +13 | Design-Spec „Flowtimer-Integration" (gemeinsamer training-core, ADR-0016), Koordinations-Dokument Abschnitte S/T/U. Historisch wertvoll, code-seitig überholt. |
| `dependabot/*` ×4 | div. | Nur Dependency-Bumps. Kein Inhalt. |

### flowrep (`Adilinu94/flowrep`, Default `main`)

| Branch | Stand | Wert |
|---|---|---|
| `main` | `1661f69` | **Firmware-Quelle** `firmware/src/main.cpp` (474 Zeilen, PlatformIO, NimBLE), Dart-App, `tools/` (golden_csv_harness, dsp_lab, webcam_rep_counter), `docs/design/*` inkl. `RECHERCHE_ZAEHLROBUSTHEIT.md`, `IMU_REP_COUNTER_VERIFICATION_2026-07-26.md`, `16_M5_BUTTON_COUNT_CONTROL.md`. |
| `docs/fusion-design-shadow-pipeline-routinen` | `9962fb8` (+1) | Nur Doku-Konsistenz im Fusion-Design-Dokument. Kein Code-Wert über `main` hinaus. |

### training-core (`Adilinu94/training-core`, Submodule)

Ein Commit `76ad245` (2026-08-24): `PrCalculator`, `Streak`,
`TargetMath`, `WeekAgg`, `Units`, `WorkoutMath`, `WeightFormat` +
Tests. Von Flowtimer als `v1.0.0` gepinnt. Achtung: Fusion hat danach
weitergebaut (Milli-kg-Logik, Dezimalkomma — `4436aa9` auf
Fusion-master) — ein Abgleich/Bump steht aus.

## 3. Firmware: Quelle vs. Stick auf dem Tisch

Quelle: `flowrep/firmware/src/main.cpp`. Heute seriell + BLE
verifiziert (COM3/CH9102, BLE-Scan, PC-GATT-Inspektion, Handy-Logcat):

- **Protokoll v2 bestätigt:** 53-Byte-Batches, Byte 4 = `0x02`,
  Skalen 0,001 g / 0,02 °/s, 20-ms-Pacing pro Sample im Firmware-Loop,
  Batch-Timestamp = `millis()` von Sample 0. Unsere
  `docs/ble/protocol.yaml` ist im Kern korrekt, aber unvollständig
  (s. Backlog P0-3).
- **Auto-Start:** Streaming beginnt beim Verbinden ohne Kommando; das
  App-Kommando `0x01` pausiert 500 ms (deferred start) — harmlos, aber
  der App-Start-Stopp sollte bewusst so bleiben.
- **Zusatz-Charakteristik `fee3` = Batterie** (Spannungs-%) + Kommando
  `0x03` REQUEST_BATTERY, `0x04` Dummy-Modus. Die App nutzt `fee3`
  bisher nicht; unsere `protocol.yaml` dokumentiert es gar nicht.
- **Kein Schlafmodus** in der Firmware. Das Verschwinden des Sticks
  heute (~19:39, GATT-Timeout im App-Log) war mit hoher
  Wahrscheinlichkeit **leerer Akku** (Display + BLE Dauerbetrieb).
  Die App erfährt davon erst durch den Timeout — Batterie-Anzeige ist
  der wichtigste fehlende Schutz (P0-2).
- **Kein Gyro-Bias-Abgleich** in der Firmware. Der Bias springt pro
  Boot (heute gemessen: ≈0 °/s nach Reset, (−23,0,−13) °/s beim ersten
  Boot, (+18,−49,+45) °/s nach USB-Neustart). Das gespeicherte
  Kalibrier-Profil trägt den Bias des Kalibrier-Boots — nach einem
  Stick-Neustart ist er falsch (P0-4).
- **Namens-Diskrepanz:** Quelle `DEVICE_NAME "FlowRep"`, Stick meldet
  GAP-Name `GymTracker` (Legacy). Die App scannt beides — ok —, aber
  der Stick läuft nicht dem Repo-Stand entsprechend. Ein Neu-Flash aus
  der Quelle (mit Versions-Print im Boot-Log) würde Diagnose und
  Doku wieder zusammenführen.
- **Display zeigt keine Batterie** (nur Debug-Zähler) und rendert
  alle 250 ms im Loop — Display-I2C kann das Sample-Pacing jitterbehaftet
  machen (Loop-Blockade). Kleinere Baustelle, in der Firmware lösbar.

## 4. Geräte-Befunde heute (2026-12-05, Redmi Note 11 / Android 14)

| # | Befund | Status |
|---|---|---|
| 1 | **App-Crash beim WEITER in Kalibrier-Stufe 2**: `ConcurrentModificationException` in `axisAnalysis`. Ursache: BLE-Collector schreibt parallel in die Puffer-`ArrayList`, während Main sie iteriert. Nur auf echter Hardware sichtbar (Unit-Tests füttern single-threaded). | **Behoben heute** (synchronisierte Buffer + Snapshots, Regressionstest). Auf dem Gerät verifiziert: Stufe 2→3 ohne Crash. Uncommitted. |
| 2 | **t0-Aufblähung:** `axisAnalysis` nahm t0 = erstes→letztes aktives Sample über den ganzen Puffer. Handling vor/nach der Rep (Aufnehmen/Tippen) ergibt 30 s+; der Sweep (Refraktor 0,35–0,75×t0) kann dann nie die Soll-Zahl 5 zählen. Live-Zähler in Stufe 3 blieb bei 2/5. | **Behoben heute** (t0 = Segment um den stärksten Peak, Unit-Test). Uncommitted, Neu-Kalibrierung auf dem Gerät steht aus. |
| 3 | System-Zurück im **sauberen** Kalibrier-Wizard beendet die App (App-BackHandler ist im Wizard deaktiviert, Wizard-Handler nur bei `isDirty` aktiv) statt zum Detail zurückzukehren. Pfeil in der App-Leiste funktioniert. | Offen (kleiner Fix). |
| 4 | Settings/Wizard-Scroll-Content läuft unter die Statusleiste (kein Top-Inset beim Scrollen). | Offen (Kosmetik). |
| 5 | Stufe-2-Anzeige „Erkannte Wiederholungen“ zählt **Aktivitäts-Bursts**, nicht Reps (RC-8, Code-Kommentar sagt es offen) — für Nutzer irreführend (1 Curl = 2, Wackeln zählt mit). | Offen (UX: ehrlicheres Label oder echte Provisional-Zählung wie Stufe B/C). |
| 6 | Kalibrierungs-Liste (leer) ohne „Neu“-Aktion — Sackgasse; Einstieg nur über Übungsdetail. | Offen (UX). |
| 7 | Panel-Button „Verbinden“ springt mitten im Satz in die Einstellungen (Session minimiert). Funktioniert, ist aber ein harter Kontextwechsel. | Offen (UX-Entscheidung). |
| 8 | In den Einstellungen kein Fortschritts-Text während der Scan-Suche (nur Buttonwechsel); Abbruch über „Trennen“ sauber, Timeout-Fehlermeldung ehrlich. | Offen (klein). |
| 9 | Nach dem CME-Crash hat die App die unterbrochene Session beim Neustart als abgeschlossenes Workout gebucht (Daten erhalten, Satz verloren). | Beobachtet; Recovery-Verhalten prüfen. |
| 10 | Alles andere heute **grün**: BLE-Scan/Connect/Streaming (MTU 517), Berechtigungs-Flow (Nearby Devices), Vordergrund-Notification mit Aktionen (Gewicht/Wdh/Satz loggen), manuelle Session (PR 2,5 kg × 10), Rest-Steuerung (+30/−15/Pause), Rest-Musik-Bibliothek mit echten Songs/Drop-Daten, Dark/Light, deutsche Lokalisierung. | — |
| 11 | Vorbestehend (Screenshot-Review): Home-Zahnrad bei 200 % Schrift nicht erreichbar. | Offen, nicht Zähler-spezifisch. |

## 5. Abgleich Fusion/flowrep → Flowtimer: was ist schon da, was fehlt?

Bereits im Flowtimer-Port vorhanden (verifiziert im Code):
ADR-0028-Robustheit vollständig (`MIN_NEGATIVE_DEPTH_FRACTION=0.15`,
Gap-Interpolation 500 ms, ZUPT-Fraction 0,5, `largeGapCount`/
`zuptAbortedPending`), `SetRecount` + `RecountSignal`,
`ActiveSetController`, `ExerciseEnginePipeline`, komplette
Kalibrier-Pipeline, Shadow-Lernen (`ProfileLearner`, nur Diagnose),
Trace-Recorder (JSONL, Debug-Build). Die Fusion-Befunde B5.4 etc. sind
damit abgedeckt.

Fehlt / steht aus (alle mit Quelle):

- **Korpus + Harness** (Fusion `golden_shadow_corpus` +
  `shadow_harness.py`, Gate-11b-Szenarien A1–A9 und H1–H4): Flowtimer
  hat den JSONL-Recorder, aber weder Korpus noch Harness im Repo.
  Ohne den ist jede Zählgenauigkeit unbelegt (P0-5).
- **Hardware-Testplan als Protokoll**: Fusion Teil A/H ist fertig
  formuliert (5 Gate-Szenarien × 3 Sessions, Exact-Match 100 %). In
  Flowtimer existieren die HW-Gates nur als Plan-Text, ohne
  Freigabe-Tabelle. Heute begonnene Geräte-Läufe gehören als erste
  Zeilen in so eine Tabelle (P0-5).
- **Richtungs-bewusste Zählung / Biomechanik-Priors**
  (`HANDOFF_DIRECTION_AWARE_COUNTING`, `EXERCISE_BIOMECHANICAL_PRIORS`,
  `DIRECTIONAL_GP_SHADOW_ROLLOUT`): Forschungsstand im Archiv, im
  Produkt bewusst nicht aktiv (Rollout-Policy sperrt Accel-Voting/
  Orientation). Erst nach Korpus-Beleg angehen.
- **BtnA-Semantik** (`16_M5_BUTTON_COUNT_CONTROL.md`): FlowRep-UX =
  Start Zählen / Satz beenden mit Korrektur-Dialog + einstellbarem
  Vib-/Ton-Feedback. Flowtimer: BtnA toggelt nur Start/Stopp der
  Zählung (`RepCounterController.kt:160ff`), **auf dem Gerät noch nie
  gedrückt/getestet**. Angleiche oder bewusst dokumentiere die
  Abweichung (P1).
- **training-core-Bump**: Fusion-master hat Milli-kg/Dezimalkomma
  nachgezogen (`4436aa9`); Flowtimer hängt auf v1.0.0. Prüfen, ob die
  Flowtimer-Domain (eigene PR-/Streak-Logik im App-Code?) dadurch
  Duplikate enthält (P2).

## 6. Priorisierte Verbesserungs-Backlog

### P0 — vor jeder Genauigkeits-Aussage / Datenverlust-Schutz

1. **Pushen & sichern:** `master`, `feat/sensor-ble-umbau` und die
   zwei ungetrackten Planungs-Docs nach GitHub bringen; ggf.
   `feature/training-core` auf GitHub löschen (identisch master).
   *Quelle: §1.*
2. **Kalibrierung auf dem Gerät abschließen** (mit den heutigen
   Fixes CME + t0): 5 Stufen für „Testen 😉“, Review, Speichern; dann
   Live-Zählung im Satz 2 mit Pending-Bestätigung durchspielen.
   *Quelle: Geräte-Session heute, Stufe 3 war erreicht.*
3. **Batterie sichtbar machen:** `fee3` in `docs/ble/protocol.yaml`
   aufnehmen (inkl. `0x03`/`0x04` aus der Firmware-Quelle), App liest
   Prozent (Poll/Read), zeigt es in Panel + Einstellungen und warnt
   bei niedrig. Firmware: Akku aufs Stick-Display.
4. **Gyro-Bias pro Boot neutralisieren:** Bias beim Session-Start
   aus einer Ruhephase (Stick still bzw. Phone-Ablegen-Fenster)
   neu schätzen statt nur dem Profil-Bias zu trauen — oder den
   Nutzer nach Stick-Neustart zur Re-Kalibrierung auffordern.
   Beleg: Bias-Sprünge bis ~68 °/s zwischen Boots.
5. **Korpus/Gate nach Fusion-Vorbild:** JSONL-Manifest-Schema +
   Harness aus Fusion-`tools/golden_shadow_corpus` übernehmen,
   Gate-11b-Szenarien A1–A9/H1–H4 als Flowtimer-Freigabe-Protokoll
   führen. Erst danach Accel-Voting/Orientation/L2-Lernen freischalten.
6. **Offene Geräte-Fixes aus §4:** sauberer Wizard-Back (Nr. 3),
   Statusleisten-Inset (Nr. 4), ehrliche Stufe-2-Anzeige (Nr. 5) —
   klein, zusammen ein Commit.

### P1 — Zählqualität & UX

7. **BtnA-UX angleichen & testen:** Semantik aus
   `16_M5_BUTTON_COUNT_CONTROL.md` (Start / Satz beenden + Korrektur)
   gegen aktuelle Toggle-Implementierung entscheiden; auf dem Gerät
   mit gedrückter Taste verifizieren.
8. **Wizard-Einstieg entzerren:** Countdown vor der Erfassung
   (Nutzer-Vorschlag 2026-12-05: 3-2-1 bis zum Start der Bewegung)
   und „Neu kalibrieren"-Aktion in der (leeren) Profil-Liste.
9. **Verbinden-UX im Panel:** statt Sprung in die Einstellungen
   im Panel selbst suchen/anzeigen (oder klar als „Einstellungen
   öffnen" beschriften); Such-Fortschritt in den Einstellungen
   als Text anzeigen.
10. **Firmware aus `flowrep`-Quelle neu flashen** (Name `FlowRep`,
    Versions-Print im Boot-Log), Display-Batterie + weniger
    Loop-Blockade (Render seltener/ohne I2C im Sample-Gate). Erst
    danach ist die Repo-Doku wieder die Wahrheit über den Stick.
11. **Shadow-Korpus aus den heutigen Läufen:** Die heutigen
    BLE-/Serial-Aufzeichnungen (PC-GATT-Capture, App-Logcat) als
    erste Korpus-Artefakte ablegen; Serial mithören war dabei sehr
    ergiebig (Bias, Crash-Zeitpunkt).

### P2 — App-Gesundheit & Prozess (aus `VERBESSERUNGSANALYSE_2026-09.md`, STATE.md)

12. Session-State über Activity-Recreation (Portrait-Lock ab
    Android 16 unzuverlässig; Ziel-SDK 37) — Geräte-UAT Rotation
    steht noch aus.
13. Timer-Ownership (Engine-Singleton vs. Composable) und
    Session-Event-Kanal (Verwurf möglich) zusammenführen.
14. „Alle Daten löschen" Runtime-Referenzen (nach Wave-1-Härtung
    gegenprüfen), WakeLock-Dauer vs. Hardware-Trigger, Pick-Up über
    Raw-Type-ID 25.
15. Offene Geräte-Checkpoints laut STATE.md: Phase-17-UAT
    (TalkBack/Rotation/Light-Dark menschlich), Phase-26-Rest-Musik
    (Fokusverlust, Kopfhörer, zweites Messgerät, −9 ms belegt).
16. training-core-Bump gegen Fusion-master prüfen (Milli-kg etc.);
    doppelte Domain-Logik in der App abbauen.
17. CI auf GitHub aktivieren (Workflow existiert lokal seit
    Sep., Remote ist älter) inkl. der Gate-Disziplin aus Fusion
    (Spotless/Detekt sind dort Pflicht — für Flowtimer bewusst
    schlank halten: Unit-Tests + Lint).

## 7. Was heute schon bewiesen ist (nicht wiederholen)

- BLE-Kette Handy↔Stick Ende-zu-Ende: Scan (fee0-Name egal),
  Connect, MTU 517, Notifications, Streaming in <5 s; ehrlicher
  Timeout ohne Stick; sauberer Abbruch.
- Firmware v2 auf dem Draht (53 B, Skalen, Pacing) — HW-1 im Kern
  erledigt, nur als Protokoll-Zeile zu führen.
- CME- und t0-Ursachen gefunden, gefixt, per Unit-Test + Gerät
  verifiziert (Fixes noch uncommitted auf `feat/sensor-ble-umbau`).
- Manuelle Session ohne Zähler läuft unverändert (Zero-Tap-Loop
  unangetastet), Notification-Aktionen verdrahtet.

*Erstellt 2026-12-05 aus Fern- und Lokal-Refs aller vier Repos
(Flowtimer, Fusion-, flowrep, training-core) plus Geräte-Lauf.*
