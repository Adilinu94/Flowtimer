# -*- coding: utf-8 -*-
"""Ergaenzt die Kapitel 'Zaehlogik verbessern' und 'Fusion-Design in Flowtimer'."""
P = r"G:\AI Agentur\Flowtimer\docs\UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md"
doc = open(P, encoding="utf-8").read()

CH_ZAEHLLOGIK = r"""---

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
* **Zusatznutzen:** `axisAnalysis` berechnet bereits `varianceShare` (`CalibrationSweep.kt:134`) — den Anteil der Varianz in der PCA-Achse. Dieser Wert wird **nirgends ausgewertet**. Er ist der natürliche Qualitätsindikator der Achse: unter ~0,4 ist die Achse für diese Übung unbrauchbar, und das sollte als **sichtbarer Zustand** gemeldet werden („Achse nicht eindeutig — Kalibrierung mit anderer Bewegung"), statt still eine schlechte Achse zu liefern.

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
| A4 | `varianceShare` als Achs-Güte auswerten | `CalibrationSweep.kt:134` | mittel | TP-4.6 |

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

"""

CH_DESIGN = r"""---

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

"""

anchor = "## Integration in die aktuelle Nothing-UI"
assert anchor in doc
doc = doc.replace(anchor, CH_ZAEHLLOGIK + "\n" + CH_DESIGN + "\n" + anchor, 1)
open(P, "w", encoding="utf-8", newline="").write(doc)
print("Beide Kapitel eingefuegt. Neue Zeilen:", doc.count("\n"))
