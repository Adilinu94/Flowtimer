# Flowtimer V4 — Umbauplan

> **Status:** Bestandsaufnahme abgeschlossen, **Wellen 1–3 umgesetzt** außer den
> in §5.0 genannten Punkten (Screenshot-Matrix, 3.10, Geräte-UAT, signiertes
> Release). **Der Status lebt in §5.0** — die Abschnitte 1–4 halten die Befunde
> fest, wie sie zum Analysezeitpunkt waren; sie sind keine offene Aufgabenliste
> mehr.
> **Datum:** 2026-09-13 (Status nachgezogen am selben Tag)
> **Verhältnis zu V3:** Kein neues Design-Versprechen. `V3-REDESIGN.md` bleibt die
> Designabsicht; dieses Dokument ist der Umbauplan, der sie auf Android 17
> einlöst — plus die technischen Schulden, die zwischen Code und Design
> aufgelaufen sind.
> **Verhältnis zur Geräte-UAT:** V4 **blockiert** die UAT nicht, aber §1.2 und
> §3.11 müssen *in* der UAT mitverifiziert werden, weil beide nur auf echter
> Hardware entscheidbar sind.
> **Geltung bei Widerspruch:** Für Design-Fragen gewinnt `BRAND-SYSTEM.md`, für
> Compile-Fragen der Code (bestehende Regel aus dem Brand-System). Für
> Plattform-Fragen gewinnt dieses Dokument, weil es gegen die offiziellen
> Android-17-Docs geprüft ist.

---

## 0. Wie dieses Dokument zu lesen ist

### 0.1 Verifikationsbasis

Die Spalte „Analyse" ist der Stand, gegen den die Befunde in §1–§4 erhoben
wurden; „Heute" ist der Stand nach der Umsetzung (§5.0).

| Größe | Analyse | Heute | Wie gemessen |
|---|---|---|---|
| Kotlin-Dateien (App + Core) | 64 | 85 | `find … -name "*.kt"` |
| Unit-Tests | 102, 0 Fehler (App 56, Core 46) | **165, 0 Fehler** (App 119, Core 46) | `:app:testDebugUnitTest :training-core:test` |
| Lint | 22 Findings, 0 Errors | **11 Findings, 0 Errors** (alle Versions-Hinweise) | `:app:lintDebug` |
| Screens | 9 (`*Screen.kt`) + Shell `AppTab.kt` | 9 + `AppTab.kt` (+ `AdaptiveScaffold.kt`, `ActiveSessionDock.kt`) | `find ui -name "*Screen.kt"` |
| Strings | 204, nur `values/` | **250 je Locale** in `values/` (EN, Default) + `values-de/` (DE), Parität testgesichert | `strings.xml`, `ls res/` |
| Compose-UI-Tests | 0 | **1 Suite** (`ComponentGalleryUiTest`) unter Robolectric auf der JVM | `ui-test-junit4` als `testImplementation` |
| Instrumentierte Tests | nur `MigrationTest` | `MigrationTest` deckt v3→v7 | `:app:assembleDebugAndroidTest` |

Lint-Verteilung: 10× `PluralsCandidate`, 4× `GradleDependency`, 4×
`NewerVersionAvailable`, 1× `OldTargetApi`, 1× `AndroidGradlePluginVersion`,
1× `DataExtractionRules`, 1× `UnusedResources`.

### 0.2 Legende

| Kennzeichen | Bedeutung |
|---|---|
| **P0** | Bricht auf Android 17 oder blockiert ein auslieferungsfähiges Artefakt. Vor dem Release. |
| **P1** | Falsches Verhalten, toter Code, Inkonsistenz. Innerhalb des Umbaus. |
| **P2** | Ausbau und Politur. Nach dem Release vertretbar. |
| **Aufwand** | S ≈ < 2 h · M ≈ 1 Tag · L ≈ 2–4 Tage |
| **Risiko** | 🟢 isoliert · 🟡 berührt mehrere Screens · 🔴 berührt Datenmodell oder Session-Lifecycle |

Jeder Punkt hat die Form **Symptom → Beleg → Wirkung → Umbau → Verifikation**.

---

## 1. P0 — Release- und Plattformblocker

### 1.1 `targetSdk 36` ist eine Sackgasse

**Symptom.** `app/build.gradle.kts:19` deklariert `targetSdk = 36`, `compileSdk = 37`.
Lint meldet `OldTargetApi`. Die App verlässt sich auf den Opt-out aus der
Orientierungs-Ignoranz — genau den Opt-out, den es ab API 37 nicht mehr gibt.

**Beleg.**
- `app/build.gradle.kts` — `compileSdk = 37`, `targetSdk = 36`, `versionName = 2.0.0`
- `app/src/main/AndroidManifest.xml:21` — `android:screenOrientation="portrait"`, mit
  ausführlicher Notiz, die den Android-16-`>=600dp`-Fall bereits einräumt
- [Behavior changes 17](https://developer.android.com/about/versions/17/behavior-changes-17):
  „Developers have the option to opt out of these changes with SDK 36, but this
  opt-out will no longer be available for apps that target Android 17 (API level 37)
  or higher."
- [Android Developers Blog 02/2026](https://android-developers.googleblog.com/2026/02/prepare-your-app-for-resizability-and.html):
  „For Google Play, new apps and updates will be required to target API level 37 …
  mandatory for distribution in August 2027."

**Wirkung.** Auf einem Tablet ist die Bühne heute ein 296-dp-Ring in der Mitte
einer ~1000-dp-Fläche. Das ist kein Fehler, der bei `targetSdk 37` *auftritt* — er
ist schon da und wird dann unumgehbar. Das ist der offene Punkt **O3** aus
`V3-REDESIGN.md` §0.4, der jetzt eine Deadline hat.

**Umbau.**
1. Entscheidung dokumentieren: **adaptiv** statt phone-only (Empfehlung: adaptiv —
   Tablet-Nutzer sind in einem Gym realistisch, und die Alternative „phone-only"
   erzwingt spätestens 2027 ein Layout, das heute schon niemand geplant hat).
2. `material3-adaptive` + `WindowSizeClass` einführen. Für `compactWidth` bleibt
   alles wie heute; ab `mediumWidth` eine Zwei-Pane-Bühne (Rail mit Satzliste /
   Übungen links, Stage rechts), siehe §3.9.
3. `targetSdk = 37`, `screenOrientation` bleibt als *Tablet-Kompromiss* erhalten,
   aber die Manifest-Notiz wird auf „rein deklarativ, systemseitig ignoriert"
   umgeschrieben — kein Code darf mehr davon abhängen.
4. UAT-Matrix um „Tablet, Split-Screen, Foldable aufgeklappt" erweitern.

**Verifikation.** Lint `OldTargetApi` verschwindet · manuell auf einem
≥ 600 dp-Emulator: Rotation kippt die Bühne nicht in einen defekten Zustand ·
`SessionViewModel`-Vertrag aus `SessionViewModel.kt` hält (ein Controller pro
Session, auch bei Konfigurationswechsel).

**Aufwand** M–L · **Risiko** 🟡

---

### 1.2 Background-Audio-Hardening schaltet den Chime stumm — lautlos

**Symptom.** Android 17 verbietet Hintergrund-Audio-Interaktionen ohne
Vordergrunddienst mit *while-in-use*-Capability (WIU). Der Chime und das
Audio-Ducking der App laufen genau in diese Regel — und scheitern **ohne
Exception und ohne Fehlermeldung**.

**Beleg.**
- `FlowtimerApp.kt:115` — app-Scope-Collector; `:119` `RestFeedback.play(...)` beim
  Übergang `Running → Overtime`, `:132` `RestFeedback.prepare(...)`
- `RestFeedback.kt:36` `play()` → `:273` `playSound()` → `MediaPlayer.start()`
  und `:196` `requestDuck()` → `AudioManager.requestAudioFocus(...)`
- `TimerEngine.kt:215` `appInForeground`, `:218` `onAppBackgrounded()`,
  `:254` `startServiceIfBackground()` — der Guard steigt bei `appInForeground`
  sofort aus, d. h. der Service wird **erst nach** dem Vordergrundverlassen
  gestartet. `:265` markiert den Fall „FGS-Start abgelehnt" als
  `backgroundAnchorFailed`.
- [Background audio hardening](https://developer.android.com/about/versions/17/changes/bg-audio):
  „All apps running on Android 17 that have these background audio interactions
  must have a visible activity or must be running a foreground service that is not
  of type SHORT_SERVICE." … „If the app targets Android 17 (API level 37), there is
  an additional restriction. If the app is running in the background, the app must be
  running a foreground service that has while-in-use (WIU) capabilities."
  … „A foreground service is granted WIU capabilities if it is started in response to
  a user-initiated operation or while the app is visible to the user."
- Ebenfalls dort: „Audio playback — Playback is silenced. No exceptions, no failure
  message provided by any API." / „Audio focus request — Returns
  AUDIOFOCUS_REQUEST_FAILED".

**Wirkung.** Der ausdrückliche Kernnutzen der App ist ein Signal, das auch ohne
Blick aufs Display ankommt. Für Kopfhörer-Nutzer fällt genau das auf Android 17
weg — und zwar still. Die Vibration bleibt (nicht betroffen), der Ton und das
Ducking nicht. Der Fehler ist im Debug-Build unsichtbar, weil im Vordergrund
keine Beschränkung gilt.

**Unsicherheit, die bleiben darf.** Ob ein FGS-Start aus
`ProcessLifecycleOwner.onStop` bereits als Hintergrund-Start zählt, ist von
OEM/Timing abhängig — die Docs nennen für WIU „while the app is visible or granted
background activity launch capability". Deshalb ist der Umbau *strukturell* (nicht
„vielleicht reparieren") und die Verifikation *instrumentiert*.

**Umbau.**
1. **FGS im Vordergrund starten.** Der Service wird nicht mehr beim Weggehen
   gestartet, sondern beim **Session-Start** und beim **Rest-Start** (beide
   geschehen per Definition im Vordergrund, `appInForeground == true`) und bleibt
   dann stehen. `onAppBackgrounded()` startet nur noch *nach*, wenn beim
   Vordergrundverlassen noch kein Service lief (echter Nachzügler-Fall).
2. **Signal im Vordergrund erzeugen.** Bei einem reinen Vordergrund-Rest ist keine
   Verstärkung nötig; der Fall „Service fehlt, App im Hintergrund" wird im UI
   sichtbar statt still (der `_backgroundAnchorFailed`-Zustand existiert bereits —
   an die Bühne hängen, siehe §3.1).
3. **UAT-Punkt.** `adb shell cmd audio set-enable-hardening throw` in die
   Geräte-UAT aufnehmen. Damit schlägt der Fehler laut fehl statt still.
   Gegenprobe: `dumpsys audio` bzw. `logcat` auf Zeilen mit `AudioHardening`
   prüfen — `level: full` heißt „FGS läuft, aber ohne WIU", `level: partial` heißt
   „überhaupt kein FGS".
4. **Kein `USAGE_ALARM`-Ausweg.** Die WIU-Ausnahme für Alarm-Streams setzt
   `SCHEDULE_EXACT_ALARM` voraus — eine zusätzliche Berechtigung für ein Problem,
   das der Vordergrundstart ohnehin löst. Nicht der richtige Weg.

**Verifikation.** Neuer UAT-Test „Pause läuft, App im Hintergrund, Kopfhörer
verbunden → Chime hörbar" auf Android 17 · `adb`-Gegenprobe ohne
`AudioHardening`-Eintrag · Regressionstest auf Android 14/15 unverändert.

**Aufwand** S–M · **Risiko** 🟡

---

### 1.3 Es gibt keinen Release-Build

**Symptom.** Die App hat für `versionName 2.0.0` keinen einzigen Release-
Build-Typ. Kein R8, kein Ressourcen-Shrinking, keine Signing-Config, keine
ProGuard-Regeln, kein Baseline-Profile.

**Beleg.**
- `app/build.gradle.kts` — `android { }` endet nach `dependencies`; **kein
  `buildTypes`-Block** (verifiziert per Datei-Read, der Block ist nicht nur leer,
  er fehlt)
- `ls app/` → `build/ build.gradle.kts schemas/ src/` — **keine
  `proguard-rules.pro`**
- `settings.gradle.kts` — nur `:app` und `:training-core`, **kein
  `:baselineprofile`-Modul**
- Lint `AndroidGradlePluginVersion`: Gradle 9.5.0 → 9.7.1 verfügbar

**Wirkung.** Der Code ist gut getestet und wird nie in der Form gebaut, in der er
ausgeliefert wird. Konkret fehlen: 30–60 % APK/AAB-Größe (die 4 OTF-Schnitte
allein sind ein spürbarer Posten), R8-Optimierung als Laufzeitgewinn, Obfuscation,
und ein Baseline Profile für Compose + Room + DataStore — der Kaltstart-Pfad der
App. Ein Mapping-File für Crash-Reports existiert damit auch nicht.

**Umbau.**
1. `buildTypes { release { isMinifyEnabled = true; isShrinkResources = true;
   proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
   "proguard-rules.pro") } }`
2. `proguard-rules.pro` mit Keep-Regeln für Room/KSP-Generated, DataStore und
   `io.github.kyant0:backdrop` (Reflection/Shader-Pfade) — und einem
   Vollbuild-Test, der beweist, dass die Regeln greifen.
3. Signing-Config aus `local.properties`/Environment, nicht eingecheckt.
4. `:baselineprofile`-Modul mit `StartupProfile`: `AppRoot`, `HomeScreen` und
   `SessionScreen` als abgedeckte Pfade.
5. `android:dataExtractionRules` ergänzen (Lint `DataExtractionRules`) — bei
   `allowBackup="false"` explizit festhalten, dass nichts in die Cloud geht.

**Verifikation.** `:app:assembleRelease` + `:app:bundleRelease` grün ·
`:app:lintRelease` ohne neue Findings · Release-APK auf Gerät starten und die
Kernpfade durchklicken (R8-Fehler zeigen sich erst zur Laufzeit) ·
Baseline-Profile-Effekt mit `adb shell am start -W` vorher/nachher messen.

**Aufwand** M · **Risiko** 🟡

---

### 1.4 Play-Review: `specialUse` begründen

**Symptom.** Der Foreground-Service-Typ ist `specialUse` mit Subtyp „rest timer
countdown". Das ist korrekt deklariert, aber `specialUse` ist laut Play-Policy
ausdrücklich Last Resort mit Begründungspflicht.

**Beleg.** `AndroidManifest.xml` — `<service … android:foregroundServiceType="specialUse">`
mit `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
android:value="rest timer countdown" />`. Berechtigungen
`FOREGROUND_SERVICE` und `FOREGROUND_SERVICE_SPECIAL_USE` vorhanden.

**Wirkung.** Ein Review-Ablehnungsrisiko, kein Bug. Positiv: `specialUse` hat
keinen Timeout — `shortService` wäre hier falsch gewesen, und
`mediaPlayback`/`connectedDevice` passen inhaltlich nicht.

**Umbau.** Die Justification schriftlich in der Play Console hinterlegen:
Sensor-getriebener Rest-Timer, der ohne Vordergrunddienst bei ausgeschaltetem
Display die Bewegungserkennung (die Kernfunktion) nicht zuverlässig aufrechterhalten
kann. Kein Location-, Kamera-, Mikrofon- oder Medienzugriff. In §8 der
Verifikationsmatrix als Release-Gate aufnehmen.

**Aufwand** S · **Risiko** 🟢

---

## 2. P1 — Vertrauen, Korrektheit, Konsistenz

### 2.1 Das Verlassen der Bühne committet das Training — ohne Rückfrage, ohne Undo

**Symptom.** Ein Back-Gesture auf der Bühne beendet die Session **endgültig** und
schreibt sie als `COMPLETED` weg. Es gibt keinen Bestätigungsschritt und kein Undo.

**Beleg.** `AppTab.kt:101` `BackHandler(...)` → `:105` `sessionViewModel.end()`,
`:143` `onExit = { sessionViewModel.end() }`;
`SessionController.kt:321` `finish()` (emittiert `SessionEnded`),
`:354` `dispose()` ruft `finish()`; `SessionViewModel.end()` /
`onCleared()`.

**Wirkung.** Genau der Fehler, den ein Nutzer nicht verzeiht: „ich wollte kurz in
den Verlauf schauen" löscht den Trainingsabend aus der gefühlten Realität — die
Sätze sind geschrieben, aber die Session ist zu. Es gibt nichts, was sie
zurückholt. Für eine App, deren Verkaufsargument Verlässlichkeit ist, ist das die
teuerste kleine Lücke im Set.

**Umbau.** Das ist derselbe Umbau wie §3.2 und sollte zusammen gedacht werden:
Back auf der Bühne **minimiert** die Session (Dock auf Home), es beendet sie nicht.
Das explizite Ende wandert auf den DONE-Screen („Fertig") und auf ein
Kontextmenü/Dock-Aktion („Training beenden"). Für den Fall, dass ein Beenden doch
versehentlich passiert: ein `Snackbar`-Undo, das die gerade finalisierte Session
wieder öffnet, bevor sie in den Aggregaten auftaucht — oder, einfacher und
ehrlicher, ein Bestätigungsdialog mit dem Session-Namen.

**Verifikation.** Neuer Testfall: Session starten → Back → Home zeigt Dock mit
laufender Session → über Dock zurück in die Bühne → Satz loggen → Session endet
korrekt. Zusätzlich Unit-Test auf `SessionViewModel`: `end()` ist der *einzige*
Pfad zu `finish()`.

**Aufwand** M · **Risiko** 🔴

---

### 2.2 Eine laufende Pause lässt sich in der UI nicht anhalten

**Symptom.** `TimerEngine.pause()` und `resume()` existieren, sind aber
ausschließlich über die Notification-Actions erreichbar.

**Beleg.** `TimerService.kt:87` `ACTION_PAUSE -> engine.pause()`, `:88`
`ACTION_RESUME -> engine.resume()`; `TimerViewModel.kt:23` `fun pause()` (Aufrufer:
keiner). `SessionScreen.kt` — `WorkView` kennt „Satz loggen" + Stepper, `RestView`
(`:601`) kennt Nudge/Skip, keine der beiden kennt Pause.

**Wirkung.** Wer während der Pause angerufen wird, hat keine Handlung außer Skip
oder Abbrechen. Pause ist in einem Gym-Use-Case keine Nische — sie ist der
Standardfall „ich muss kurz weg".

**Umbau.** Transport-Zeile in `RestView`: Pause/Resume als 52-dp-Sekundärbutton
(analog `FlowtimerSize.transportSecondary`), Zustand sichtbar („Pausiert · 0:47").
Wichtig: ein pausierter Countdown darf **nicht** als laufender Rest in der
Aufzeichnung landen — die `restActualSeconds`-Berechnung in
`SessionController.logSet()` (`:191`) läuft über `SystemClock.elapsedRealtime()`
und würde Pausenzeit mitzählen. Ein `pausedTotalMs`-Offset ist deshalb Teil des
Umbaus, nicht optional.

**Verifikation.** Unit-Test: Rest 60 s → Pause 30 s → Resume → Loggen ⇒
`restActualSeconds = 60`, nicht 90.

**Aufwand** M · **Risiko** 🟡

---

### 2.3 Unerreichbare Features und toter Code

**Symptom.** Mehrere vollständig implementierte Features haben keinen einzigen
Aufrufer in der UI. Verifiziert per Call-Graph über `grep -rn`.

| Feature | Vorhanden in | Aufrufer | Befund |
|---|---|---|---|
| Mindest-Satzdauer | `TimerPreferences.kt:31` (`MIN_SET_DURATION_KEY`), `:111` (Flow), `:182` (Save); `TimerEngine.kt:87-88`, `:376`; `MotionDetector.kt:296` (Konsument); `TimerViewModel.kt:14`, `:37` | **0** | Komplett verdrahtet außer der Einstellung, die es setzt |
| Smart Progression | `TimerPreferences.kt:76` (`SMART_SUGGESTION_KEY`), `:147`, `:243`; `SessionEngine.kt:161` `suggestNextWeight()` | **0** | Key + Flow + Save + Domain-Funktion ohne Nutzer |
| „Bench-Modus" 140 sp | `FlowtimerTypography.kt:24` `display` | **0** | Dead Token aus V3 §3/§5 |
| Volume-A11y-String | `strings.xml:24` `settings_volume_state` | **0** | Lint `UnusedResources`; stattdessen hardcodiert in `SettingsScreen.kt:326` |
| `TimerViewModel` | **24** Member (8 Getter, 16 Methoden) | `AppTab.kt:216-221` + 8 Methodenreferenzen = **13** | **11 von 24 ungenutzt** — tote Fassade der entfernten Timer-Tab |
| `REST_PRESETS` | `SessionScreen.kt:114` = `listOf(60, 120, 180, 280)` | 2 | `280 s` = 4:40 — vermutlich ein Tippfehler für `240` |

**Wirkung.** Drei Probleme, nicht eines: (a) Die Mindest-Satzdauer ist die
einzige Stellschraube gegen Fehlerkennungen, die dem Nutzer *fehlt*, obwohl der
Code sie bereits respektiert — ein Support-Fall, der nicht nötig wäre.
(b) Toter Code kostet bei jeder Refaktorierung Zeit und täuscht Vollständigkeit
vor. (c) `TimerViewModel` ist eine Fassade ohne Zweck und der einzige Grund, warum
`TimerViewModelFactory` existiert.

**Umbau.**
1. **Mindest-Satzdauer sichtbar machen.** In `SettingsScreen` unter
   „Bewegungserkennung", direkt nach der Sensitivität: diskreter Stepper oder
   Slider 0–10 s in 1-s-Schritten, Default 0 („aus"). Text muss erklären, was er
   tut: „Kürzere Bewegungen werden als Fehlauslösung verworfen."
2. **Smart Progression entscheiden.** Entweder UI (`suggestNextWeight()` in
   `WorkView` als Vorschlags-Chip neben dem Gewichts-Stepper) oder vollständig
   entfernen (Key, Flow, Save, Domain-Funktion, zugehörige Tests prüfen). Beides
   ist vertretbar; „implementiert und unerreichbar" ist es nicht.
3. `display`, den `TimerViewModel`-Überhang (11 ungenutzte Member) und
   `TimerViewModelFactory` entfernen — wobei `settings_volume_state` **benutzt**
   statt gelöscht wird (siehe §2.9).
4. `REST_PRESETS`: `280` → `240` prüfen und in `BuilderViewModel`-artiger Form
   dokumentieren, warum genau diese vier Werte. Alternativ ein „Benutzerdefiniert"-
   Preset, wenn 240 tatsächlich falsch war.

**Verifikation.** `grep -rn` auf jeden entfernten Bezeichner muss leer sein ·
Lint `UnusedResources` verschwindet · neue Screenshot-/Unit-Abdeckung für
Mindest-Satzdauer in `MotionDetector.handlePickUp` (injizierbar machen, siehe §2.8).

**Aufwand** M · **Risiko** 🟡

---

### 2.4 i18n ist verkehrt herum aufgebaut

**Symptom.** Deutsch liegt in `values/`, also im *Default*-Ressourcensatz. Jede
nicht-deutsche Locale bekommt deutsche Texte, während einzelne Formatierungen
gleichzeitig die System-Locale verwenden. Das Ergebnis ist ein inkonsistenter
Mix, der auf einem englischen Gerät sichtbar wird.

**Beleg.**
- `strings.xml` — 204 Strings, alle in `values/`; **kein `values-de/`**. Der
  Resourcenbaum enthält nur `values/` und `values-v29/` — also keinen einzigen
  Locale-Qualifier, Deutsch ist der Default.
- `HomeScreen.kt:53` `HOME_DATE = DateTimeFormatter.ofPattern("EEEE, d. MMMM",
  Locale.GERMAN)` — fest deutsch
- `WeekBars.kt:54` `WEEK_LABEL = … Locale.GERMAN` — fest deutsch
- `HistoryScreen.kt:59-60` `HISTORY_DATE`, `PR_DATE` und
  `SessionDetailScreen.kt:48` `DETAIL_DATE` — **ohne** Locale, also System-Locale
- `MuscleGroups.kt:10` `MUSCLE_GROUPS = listOf("Brust", "Rücken", "Beine",
  "Schultern", "Arme", "Core", "Gesäß")` — und `WEEKDAY_LABELS`
- `Entities.kt:23` `val muscle: String` mit Kommentar „German muscle group
  (Brust/Rücken/…)", `:18` `Index("muscle")` — **die deutschen Labels sind
  persistierte Daten**
- `TimerNotificationBuilder.kt:63` `setContentText("Pausiert · …")` — nicht in
  `strings.xml`
- `TimerNotificationBuilder.formatTime()` — `"%d:%02d".format(...)`, also
  locale-abhängig (arabische/persische Ziffern möglich); `fmtClock` in
  `Formatters.kt` hat dasselbe Muster
- `"${fmtW(x)} kg × ${y}"` inline an 6 Stellen: `HomeScreen.kt:381`,
  `ExercisesScreen.kt:264`, `ExerciseDetailScreen.kt:295`,
  `HistoryScreen.kt:233`, `SessionDetailScreen.kt:197`, `SessionEngine.kt:88`

**Wirkung.**
- **Heute sichtbar:** Home zeigt „Freitag, 12. September", der Verlauf direkt
  daneben „Fri, 12 Sep". Zwei Datumsformate in einer App, abhängig vom Gerät.
- **Zukunft blockiert:** Weil `MUSCLE_GROUPS`-Labels in der DB stehen, ist jede
  spätere Übersetzung eine **Datenmigration** samt Index-Neuaufbau. Diese
  Entscheidung ist billig heute und teuer später.
- Einheiten: „kg" ist hardcodiert. Für lb-Märkte ist das ebenso eine Migration.

**Umbau.**
1. Deutsch nach `values-de/` verschieben, `values/` auf Englisch setzen. Dann ist
   der Fallback korrekt und die App bleibt für den heutigen Nutzer identisch.
2. **Muskelgruppen auf stabile Schlüssel umstellen** — auch wenn heute nur Deutsch
   existiert. `ExerciseEntity.muscle` speichert künftig z. B. `CHEST`, `BACK`,
   `LEGS`, `SHOULDERS`, `ARMS`, `CORE`, `GLUTES`; das Label kommt aus
   `stringResource`. Das ist eine Room-Migration (v5 → v6) mit `UPDATE`-Mapping —
   und sie muss **jetzt** passieren, solange die Wertemenge klein und bekannt ist.
   Die Migrations-Infrastruktur mit echten Tests ist bereits vorhanden
   (`Migrations.kt`, `MigrationTest.kt`), das ist der richtige Ort.
3. Ein einziger Formatter für „Gewicht × Wiederholungen", inklusive Einheit:
   `formatWeightReps(kg, reps, locale)` in `Formatters.kt`, der `WeightFormat`
   aus `training-core` nutzt. Alle 6 Call-Sites darauf umstellen.
4. `TimerNotificationBuilder`: „Pausiert ·" nach `strings.xml`; `Locale.ROOT` für
   die Uhrzeitformatierung (Ziffern sind hier nie zu übersetzen).
5. Datumsformatierer vereinheitlichen: eine Stelle, die ein
   `DateTimeFormatter`-Paar (kurz/lang) aus der aktuellen Locale baut. Kein
   `Locale.GERMAN` in einer UI-Datei.

**Verifikation.** Neuer Test: `values-de`-Strings decken jeden in `values/`
verwendeten Bezeichner ab (Resource-Vollständigkeitstest) · neue Unit-Tests für
`formatWeightReps` und den Datums-Helper · `MigrationTest` um den v5→v6-Fall
erweitern · Lint `PluralsCandidate` (10 Stück) im selben Zug abarbeiten.

**Aufwand** L · **Risiko** 🔴 (Migrations- und Datenmodell-Anteil)

---

### 2.5 Design-Token-Drift: drei Lime-Werte

**Symptom.** Der Akzent der App, der Akzent der Notification und die verbindliche
Dokumentation nennen drei verschiedene Werte.

**Beleg.**

| Ort | Wert |
|---|---|
| `FlowtimerColors.kt:71` (Dark) und `:107` (Light) `AccentLime` | `#D8FF3E` |
| `TimerNotificationBuilder.kt:20` `private const val LIME` | `#DFFE24` |
| `design/BRAND-SYSTEM.md` §2 (laut eigener Aussage verbindlich) | `#DFFE24` |
| `design/V3-REDESIGN.md` §2 | `#D8FF3E` |

Zusätzlich driften die Lime-Abstufungen: `LimeSoft` ist dark `#E4FF70`, light
`#E6FB5E`.

**Wirkung.** Die Notification — der einzige Ort, an dem die App außerhalb des
eigenen Fensters sichtbar ist — trägt einen sichtbar anderen Akzent als die App.
Und die beiden Design-Dokumente widersprechen sich, obwohl `BRAND-SYSTEM.md` für
sich in Anspruch nimmt, bei Abweichung zu gewinnen. Damit ist die „bei Abweichung
gewinnt X"-Regel faktisch wirkungslos.

**Umbau.** `FlowtimerColors` zur einzigen Quelle machen (sie ist ohnehin die,
gegen die gebaut wird). `TimerNotificationBuilder` bekommt den Wert aus dem Theme
gereicht statt einer eigenen Konstante. `BRAND-SYSTEM.md` §2 und
`V3-REDESIGN.md` §2 in einem Durchgang auf den tatsächlichen Wert korrigieren —
und die Korrektur mit einer Fußnote versehen, damit die Änderung nachvollziehbar
ist. `LimeSoft`-Dark/Light entweder bewusst unterschiedlich lassen (dann
dokumentieren, warum) oder angleichen.

**Verifikation.** Grep auf `DFFE24` und `D8FF3E` im Repo liefert genau eine
Trefferstelle pro Wert, und die liegt in `FlowtimerColors.kt` bzw. in den Docs.

**Aufwand** S · **Risiko** 🟢

---

### 2.6 Rest-Bookkeeping existiert zweimal, wörtlich

**Symptom.** `TimerEngine.emitSetCompleted()` und `SessionController.logSet()`
enthalten denselben ~30-Zeilen-Block: Trigger-Verzweigung, monotone Deltas,
`overtimeSeconds = max(0, actual − target)`, Fallback-Kette für fehlende
Zeitstempel.

**Beleg.** `TimerEngine.kt:610` `private fun emitSetCompleted(trigger:
TriggerSource)` vs. `SessionController.kt:191` `private fun logSet(trigger:
TriggerSource)` — gleiche Struktur, gleiche Kommentare, gleiche Formeln.
`TimerEngine.kt` hat 701 Zeilen mit fünf Verantwortungen (Tick, Sensor-Bridge,
Recording-Hooks, Service-Intents, Prefs-Spiegelung).

**Wirkung.** Zwei Wahrheiten für dieselbe Zahl. Die Tests decken `SessionEngine`
(13 Tests) ab, aber nicht diesen Pfad — die Doppelung ist also auch nicht durch
Tests abgesichert. Bei jeder künftigen Änderung an der Restzeit-Semantik muss man
zwei Stellen finden, und die zweite ist die, die man vergisst.

**Umbau.**
1. `RestTiming` als Wert-Typ: hält `restStartedAt`, `restStartedElapsed`,
   `setStartedAt`, `setStartedElapsed`, `lastRestTarget` und liefert
   `restActualSeconds(trigger)`, `overtimeSeconds(trigger)`,
   `setStartedAtFor(trigger)`. Beide Aufrufer füttern nur noch denselben Typ.
2. `TimerEngine` in `CountdownEngine` (Tick + Pause/Overtime) und
   `SessionRecorderBridge` (Event-Emission) schneiden. Die Sensor-Bridge bleibt,
   wo sie ist; die Service-Intents wandern in den Service.
3. Der Umbau ist **nur dann** sinnvoll, wenn er mit Tests kommt (§2.8) — sonst
   tauscht man Duplikation gegen Regressionsrisiko.

**Verifikation.** Neue Unit-Tests für `RestTiming` (alle Trigger-Pfade, fehlende
Zeitstempel, DST-Sprung, „Rest länger als 1 h") · `SessionEngineTest` bleibt grün ·
identische Zahlen aus beiden Pfaden im selben Szenario.

**Aufwand** M–L · **Risiko** 🔴

---

### 2.7 Drei Screens rendern einen leeren Frame statt eines Ladezustands

**Symptom.** Drei Screens geben `null`-Zustände als leeren Bildschirm aus.

**Beleg.**
- `SessionScreen.kt:180` — `val st = sessionState ?: return // still loading prefill — blank frame`
- `SessionDetailScreen.kt:67` — `val session = data ?: return // still loading — blank frame`
- `ExerciseDetailScreen.kt:87` — `val ex = exercise ?: return`

**Wirkung.** Bei Session-Detail und Übungs-Detail ist der leere Frame ein
kurzer Blitz — kosmetisch. Bei `SessionScreen` ist es der Moment **direkt nach
dem Tap auf „Training starten"**, und dort ist er am schlimmsten: die
Übungs-IDs sind zum Startzeitpunkt bereits bekannt, es gibt also keinen Grund,
auf die Prefill-Query zu warten.

**Umbau.**
1. `SessionViewModel.start(exerciseIds, name)` erzeugt sofort einen
   **optimistischen** `SessionState` aus den IDs (Namen und Muscle-Gruppen sind
   aus dem Builder/Detail bekannt und können mitgereicht werden) und reichert ihn
   nach dem DB-Read an (letztes Gewicht, Bestwerte). `workflow: WORK` ist damit
   ab dem ersten Frame korrekt beschriftet.
2. Für die zwei Detail-Screens: ein Skelett in der Größe des späteren Inhalts
   statt eines leeren Frames, oder — besser — Navigation erst nach dem ersten
   Emission (dann ist der Übergang der Ladezustand).

**Verifikation.** Bildschirmaufnahme des Session-Starts: kein schwarzer Frame ·
Compose-Test, der `SessionScreen` mit einem gerade gestarteten Zustand rendert und
den Übungsnamen sofort findet.

**Aufwand** M · **Risiko** 🟡

---

### 2.8 Test-Lücken

**Symptom.** Die Unit-Tests sind gut, aber sie decken ausschließlich die reine
Domänenschicht ab. Kein einziger Test existiert für die Android-gekoppelte
Schicht und für die UI.

**Beleg.** 102 Tests in 17 Klassen; alle testen `domain/` oder `training-core/`.
Ungetestet: `MotionDetector`, `TimerEngine`, `SessionController`,
`SessionRecorder`, `RestFeedback`, `TimerPreferences`, alle DAOs,
`TimerNotificationBuilder` und alle 9 Compose-Screens.

Positiv und ausdrücklich erwähnt: `RestMapTest` deckt `encodeRestMap`/
`decodeRestMap` inklusive Round-Trip, Leerfällen und kaputten Einträgen ab — das
Persistenzformat ist also **nicht** die Lücke, die es auf den ersten Blick wäre.

**Wirkung.** Die Schicht, in der die echten Fehler stecken (Timing, Lifecycle,
Sensor-Zustand), hat null automatische Absicherung. `TimerEngine` ist die einzige
Klasse, deren Regression den Kernnutzen zerstört, und sie ist per Konstruktion
untestbar, weil sie `Context` nimmt und ihr Zustand in einem Feld-Sammelsurium
liegt.

**Umbau.**
1. **Compose-UI-Tests überhaupt ermöglichen:** `androidx.compose.ui:ui-test-junit4`
   als `androidTestImplementation` ergänzen. `ui-test-manifest` ist bereits
   vorhanden, aber wirkungslos — die Dependency fehlt.
2. **Robolectric für die Android-Schicht.** Damit werden DataStore,
   `TimerPreferences` (Round-Trip jedes Keys), Room-DAOs und der
   `MigrationTest` ohne Gerät lauffähig — der Migrationstest ist zu wertvoll, um
   an einen Emulator gebunden zu bleiben.
3. **`SessionController` testbar machen.** Der Engpass ist die direkte
   `TimerEngine`-Abhängigkeit. Ein schmales Interface (`RestControl`:
   `startRest`, `stop`, `state`) genügt; der Controller bekommt es im Test als
   Fake. Damit ist der komplette Work/Rest/DONE-Zyklus als JVM-Test prüfbar —
   der wertvollste einzelne Test im Projekt.
4. **Screenshot-Tests** (Roborazzi oder Paparazzi) für die Matrix, die die App
   ohnehin explizit behandelt: hell × dunkel × 100 %/200 % Font-Scale ×
   Reduced-Motion an/aus. Das ist der billigste Regressionsschutz für ein Projekt
   mit 204 Strings und zwei Farbschemata.
5. **`TimerNotificationBuilder`** testen: Phasen → Titel/Text/Chronometer/
   Colorized/Actions. Reine Datenabbildung, sofort prüfbar.

**Verifikation.** `:app:testDebugUnitTest` mit deutlich erhöhter Zahl und
mindestens: `RestTiming`-Suite, `SessionController`-Suite, `TimerPreferences`-
Suite, `TimerNotificationBuilder`-Suite. Screenshot-Referenzen eingecheckt.

**Aufwand** L · **Risiko** 🟡

---

### 2.9 Kleinere Korrektheiten (Sammelposten)

| # | Punkt | Beleg | Fix |
|---|---|---|---|
| 1 | Volume-A11y hart codiert | `SettingsScreen.kt:326` `stateDescription = "$volumePercent %"` | `stringResource(R.string.settings_volume_state, volumePercent)` — der String existiert bereits |
| 2 | Uhrzeit locale-abhängig | `TimerNotificationBuilder.formatTime()`, `Formatters.fmtClock` | `Locale.ROOT` |
| 3 | `280 s`-Preset unklar | `SessionScreen.kt:114` | verifizieren ob `240` gemeint war, sonst begründen oder „Benutzerdefiniert" ergänzen |
| 4 | `dataExtractionRules` fehlt | Lint `DataExtractionRules` | `<application android:dataExtractionRules="@xml/data_extraction_rules">` |
| 5 | Dependency-Rückstand | Lint `GradleDependency`, `NewerVersionAvailable` | Gradle 9.5.0 → 9.7.1; Kotlin 2.4.0 → 2.4.10; `activity-compose` 1.10.0 → **1.13.0**; `lifecycle` 2.9.0 → **2.11.0**; `backdrop` 2.0.0 → 2.0.1; `truth` 1.4.4 → 1.4.5 |
| 6 | 10× `PluralsCandidate` | Lint | Strings mit Zahlen auf `plurals` umstellen (im Zug von §2.4) |

Punkt 5 ist nicht Kosmetik: `activity-compose 1.13` und `lifecycle 2.11` sind die
Versionen, in denen Predictive Back und Lifecycle-Compose-Verhalten (§3.8)
sauber zusammenspielen.

**Aufwand** S–M · **Risiko** 🟢

---

## 3. P2 — UI/UX-Ausbau

### 3.1 Die Bühne verliert ihr eigenes Versprechen (Doc vs. Code)

**Symptom.** `V3-REDESIGN.md` §1 definiert eine Kern-Grundthese („in 1,5 m alles
erfassbar, ohne das Handy aufzuheben") und §5 drei Distanz-Modi. Der Code setzt
keinen der Distanz-Modi um.

**Beleg.**
- `V3-REDESIGN.md` §5 ARMED/WORK/REST: „WORK = BENCH-MODUS … Nur Übungsname 56sp +
  ‚SET 2/3' + Armed-Atmung. Keine Buttons."
- `SessionScreen.kt:265` `WorkView` — rendert zwei `StepperCard`s, einen
  PR-Badge und einen „Satz loggen"-Button. Nichts davon ist aus 2 m lesbar.
- `SessionScreen.kt:385` `ArmedIndicator()` steht **am Ende** des
  `verticalScroll`-Inhalts in `WorkView`. `ArmedIndicator` selbst: `:467`.
- `SessionScreen.kt:125` `DIGIT_RING_RATIO = 84f / 296f`; `RestView` (`:601`)
  füllt den Ring mit `progress = remaining / restTotal` — voller Bogen bei
  voller Restzeit, und die Farbe läuft von `AccentLime` (viel Zeit) zu
  `LightBlue` (keine Zeit).

**Wirkung.** Drei konkrete Verluste:
1. Der 2-m-Modus existiert nicht, obwohl er die Begründung des ganzen Layouts ist.
2. Ausgerechnet das Vertrauens-Element („Sensor bereit / Ablegen zum Starten")
   liegt auf knappen Screens unter dem Falz. Ein Trust-Indikator, den man
   scrollen muss, ist kein Trust-Indikator.
3. Die Ringfarbe widerspricht dem eigenen Farbsystem: `V3-REDESIGN.md` §1 legt
   fest „Lime = ‚System arbeitet jetzt'". Lime bei *voller* Restzeit ist das
   Gegenteil.

**Umbau.**
1. **WORK auf zwei Ausprägungen bringen.** Eine distanz-taugliche Hauptansicht
   (Übungsname in `stat`/`hero`, `SET n/m`, Armed-Atmung, Sensor-Flash) und die
   Stepper/Aktionen darunter bzw. hinter einem „Bearbeiten"-Affordance. Damit ist
   die These eingelöst, ohne die Handhabbarkeit zu verlieren — man sieht aus 2 m,
   *welcher* Satz läuft, und greift nur ein, wenn man wirklich etwas ändern will.
2. **`ArmedIndicator` an den unteren Viewport-Rand pinnen** — ein `Box`-Overlay
   über dem Scroll-Inhalt, nicht dessen letztes Element.
3. **`backgroundAnchorFailed` sichtbar machen.** Der Zustand existiert
   (`TimerEngine.kt:265`) und ist genau dann wichtig, wenn die Erkennung im
   Hintergrund nicht mehr garantiert ist. Er gehört als Warnzeile in dieselbe
   gepinnte Zone — das ist der Unterschied zwischen „still kaputt" und
   „nachvollziehbar eingeschränkt".
4. **Ringfarbe an das Token-System angleichen**: Akzent nur in der letzten Phase
   (z. B. unter 25 % Restzeit) oder invers füllend. Gleichzeitig das
   Segment-Ring-Konzept aus V3 §5/§0.4-O4 bewerten — 60/90/120 Segmente à 1 s
   wären aus 2 m abzählbar, was ein glatter Bogen nicht ist.

**Verifikation.** Manuell bei 2 m Abstand auf einem Gerät im Querformat/Tablet:
Übungsname und `SET n/m` lesbar ohne Nachjustieren · `ArmedIndicator` auf einem
kleinen Screen (z. B. 5"-Emulator) sichtbar ohne Scrollen.

**Aufwand** M–L · **Risiko** 🟡

---

### 3.2 Active-Session-Dock

**Symptom.** Es gibt keinen Zustand „Session läuft, aber die Bühne ist zu".

**Beleg.** `AppTab.kt:95` `SessionViewModel` ist activity-scoped (Infrastruktur
vorhanden), aber `:101-105` verdrahtet Back auf der Bühne direkt auf
`sessionViewModel.end()`, und die Tab-Leiste wird bei laufender Session komplett
ausgeblendet („The bar hides on detail/session"). Es gibt also keinen Ort, an dem
eine laufende Session sichtbar wäre, außer der Bühne selbst.

**Wirkung.** Zusammen mit §2.1 ist das die zentrale Produkterfahrung, die fehlt:
im Gym will man zwischen Satz-Sets, Verlauf und Übungsbibliothek wechseln können,
ohne das Workout zu beenden. `V3-REDESIGN.md` §6/§0.4-O1 nennt genau das (Dock +
Quick-Start) und markiert die Voraussetzung als erfüllt.

**Umbau.**
1. `SessionViewModel` behält den Controller unabhängig davon, welcher Screen
   gerendert wird. `AppRoot` rendert `SessionScreen` nur, wenn `stageVisible` —
   nicht, wenn ein Controller existiert.
2. **Active-Session-Dock** auf Home (und als Badge an der Tab-Leiste): Übungsname,
   `SET n/m`, laufende Restzeit, zwei Aktionen („Zurück zur Bühne", „Beenden").
   Genau ein Lime-Akzent, konsistent mit §6 des V3-Plans.
3. Tab-Leiste bleibt sichtbar, wenn eine Session läuft — das ist die strukturelle
   Voraussetzung für den Dock.
4. `V3-REDESIGN.md` §0.4/O1 von „offen" auf „umgesetzt" setzen.

**Verifikation.** UAT-Flow: Training starten → Home → Verlauf → zurück in die
Bühne, Satz-Zähler und Restzeit durchgehend konsistent · Prozess-Tod während der
Session endet weiterhin im `RECOVERED`-Pfad, nicht im Dock.

**Aufwand** M · **Risiko** 🔴 (hängt an §2.1)

---

### 3.3 Verlauf skaliert nicht

**Symptom.** Eine ungruppierte Liste mit vier Sektionen, ohne Suche und ohne
Filter, mit einer destruktiven Aktion direkt im Tap-Bereich jeder Karte.

**Beleg.** `HistoryScreen.kt:157-192` — `LazyColumn` mit `DashboardSection`
(`:157`), PRs (`:167`), Targets (`:174`), Sessions (`:181`), ohne Suchfeld, ohne
Zeitraum-Filter, ohne Datumsgruppierung. `SessionCard` rendert das Löschen als
`IconButton` **innerhalb** der antippbaren `FlowtimerCard`.

**Wirkung.** Ab ein paar Dutzend Sessions ist „welche Session war das?" eine
Scroll-Übung. Und die einzige irreversible Aktion des Screens liegt unmittelbar
neben der Fläche, auf die der Daumen ohnehin zielt.

**Umbau.**
1. Suche + Filter: Freitext über Übungs-/Workout-Namen, Zeitraum (30 Tage / 3
   Monate / Jahr / alles), optional Filter auf „nur Sessions mit PR".
2. Gruppierung nach Woche oder Monat mit Sticky Header — die Aggregation dafür
   liegt bereits in `training-core`.
3. **Destruktives entkoppeln**: Löschen per Swipe oder Long-Press-Kontextmenü
   statt als Knopf in der Karte. Der 48-dp-Treffer bleibt erhalten, wandert aber
   aus der Daumenbahn.
4. Der Dashboard-Block ist selbst bei leerem Verlauf die erste Sektion — prüfen,
   ob er bei vielen Sessions eher als aufklappbarer Kopf gehört.

**Verifikation.** UAT mit 100+ Sessions (Seed-Script oder Debug-Dump) ·
Screenshot-Test für den gefilterten und den leeren Fall.

**Aufwand** M–L · **Risiko** 🟡

---

### 3.4 Session-Detail ist eine Sackgasse

**Symptom.** Die Detailansicht kann nur lesen. `SessionDetailScreen.kt`
(`:67`–`:200`) rendert Kopfzeile, vier Kennzahlen und die Satzliste — ohne jede
Aktion außer Zurück.

**Wirkung.** Der Screen ist der Ort, an dem ein Lifter entscheidet, was er nächstes
Mal tut — und genau dort kann er nichts tun.

**Umbau.**
1. **„Diese Session wiederholen"** — `SessionViewModel.start(exerciseIds, name)`
   nimmt bereits eine ID-Liste; die Übungs-IDs liegen in `session.sets` vor. Ein
   Knopf, kein neuer Datenpfad.
2. **Notiz pro Session** (eine Zeile Text, `WorkoutSessionEntity.note`) — verlangt
   eine Room-Migration, ist aber der günstigste Weg zu „warum lief es schlecht?".
3. **PR-Verlauf pro Übung** statt nur des aktuellen Bestwerts: die Set-Logs sind
   da, `bestForLogs` liefert nur den Endpunkt.

**Verifikation.** UAT: Session wiederholen startet mit denselben Übungen und den
letzten Gewichten · Notiz überlebt Rotation und Prozess-Tod.

**Aufwand** M · **Risiko** 🟡

---

### 3.5 Die erste Sekunde jedes Starts ist hell

**Symptom.** Das Start-Theme ist hellblau, das gespeicherte Default-Theme ist
dunkel. Jeder Kaltstart blitzt hell auf.

**Beleg.**
- `values/themes.xml` und `values-v29/themes.xml`: `windowBackground`,
  `statusBarColor`, `navigationBarColor` = `@color/kit_light_blue` (`#B7D0F9`);
  `windowLightStatusBar = true`. Beide Dateien identisch, kein Nacht-Pendant.
- `TimerPreferences.kt` — `darkMode` defaultet auf **true** („v3 is Dark-First")
- `MainActivity.kt` — `enableEdgeToEdge(...)` + `setContent { … }`; **kein
  `SplashScreen`-API-Aufruf**, keine `windowSplashScreenBackground`-Resource
- Kein `values-night/` im Resourcenbaum (verifiziert per `find`)

**Wirkung.** Die erste Wahrnehmung jeder Nutzung ist ein heller Blitz, gefolgt von
einer dunklen App — auf dem Weg, den der Nutzer *am häufigsten* geht. Bei einer
App, deren Design-Dokument Dark-First als Markenentscheidung führt, ist das ein
sichtbarer Bruch der eigenen Entscheidung.

**Umbau.**
1. `androidx.core:core-splashscreen` + `Theme.SplashScreen` als Start-Theme.
2. Zwei Splash-Ressourcen (`values` hell / `values-night` dunkel) oder — besser —
   `windowSplashScreenBackground` an die gespeicherte Präferenz koppeln, die vor
   `setContent` synchron gelesen wird.
3. `windowLightStatusBar` aus dem Theme entfernen und ausschließlich aus
   `MainActivity` setzen (dort passiert es bereits im `DisposableEffect`), damit
   es keine zweite Wahrheit gibt.

**Verifikation.** Kaltstart-Bildschirmaufnahme in beiden Themes: kein heller
Frame vor dem dunklen Inhalt · `adb shell am start -W` bleibt unverändert
(kein Startup-Regress).

**Aufwand** S–M · **Risiko** 🟢

---

### 3.6 Neue Kontaktpunkte: Quick-Settings-Tile, App-Shortcut, Widget

**Symptom.** Der Weg zu einem Training ist „App öffnen → Tab → Übung wählen →
starten". Für eine App, deren Kernversprechen „kein einziger Fingertipp" ist, ist
der Einstieg zu lang.

**Wirkung.** Die App ist im eigenen Loop schneller als jede Konkurrenz und im
Einstieg langsamer als jede. Das ist der günstigste Ort, den Kernwert zu
verstärken.

**Umbau (drei unabhängige Häppchen, in dieser Reihenfolge).**
1. **Static App Shortcut** (Long-Press auf das Icon) — ~15 Zeilen `shortcuts.xml`,
   kein Code. „Freies Training starten" + „Einstellungen".
2. **Quick-Settings-Tile** (`TileService`): ein Tap aus jeder App startet ein
   freies Training. Das ist die Zero-Tap-Idee konsequent zu Ende gedacht.
3. **Glance-Widget** mit laufender Restzeit — Android hat kein Dynamic Island,
   aber ein Homescreen-Widget, das die 90 s herunterzählt, übernimmt die Rolle.
   `androidx.glance` + `SessionViewModel` als Datenquelle; `AppWidget` braucht
   `updatePeriodMillis` = 0 und eine eigene tickende Aktualisierung.

**Verifikation.** Auf Gerät: Shortcut startet · Tile erscheint im
Quick-Settings-Editor und startet · Widget zählt mit und bleibt nach
Prozess-Tod korrekt (Session ist dann beendet → Widget zeigt Leerlaufzustand).

**Aufwand** M (Shortcut S, Tile S, Widget M) · **Risiko** 🟡

---

### 3.7 Live Updates / `ProgressStyle` — die größte offene UI-Chance

**Symptom.** Die Notification nutzt die klassische `NotificationCompat.Builder`-
Darstellung. Android 16 hat dafür einen neuen, promoteten Darstellungstyp.

**Beleg.** `TimerNotificationBuilder.kt:36` `build()` — Chronometer + Colorized +
drei Actions. Kein `ProgressStyle`. Docs:
[Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
(„Android 16 introduces progress-centric notifications … `Notification.ProgressStyle`
… you can denote states and milestones in a user journey using points and segments"),
[Compose-Guide zu Live Updates](https://developer.android.com/develop/ui/compose/notifications/live-update).

**Wirkung.** Ein Rest-Countdown ist der Lehrbuchfall für dieses API: Fortschritt
start-to-end, mehrere Etappen (Sätze), eine klare Endbedingung. Die App würde im
Status-Bar-Chip und auf dem Lockscreen mitlaufen — an genau den Orten, an denen man
während eines Satzes hinschaut — statt als gewöhnliche Benachrichtigung in der
Liste zu verschwinden. Das ist die sichtbarste Modernisierung, die verfügbar ist,
und sie betrifft genau eine Datei.

**Umbau.**
1. `NotificationCompat.ProgressStyle` (androidx.core-Backport unter API 36,
   Plattform-`ProgressStyle` ab 36) in `TimerNotificationBuilder`.
2. Segmente = Sätze, `Point`s = Satz-Meilensteine, Tracker-Icon = Übung/Glyphe.
3. Wichtig: Android 17 begrenzt `Bitmap`/`Icon`-Speicher im RemoteViews-Parcel
   (`1.5 * screen width * screen height * 4`) und wirft bei Überschreitung eine
   fatale `IllegalArgumentException` — Tracker-Icon klein halten, kein Foto.
4. Die bestehenden drei Actions bleiben; `setColorized(true)` in Overtime bleibt.

**Verifikation.** Auf einem API-36+-Gerät: Notification erscheint promotet, der
Fortschrittsbalken läuft, Segmente stimmen mit der Satzzahl · API-30-Gerät:
Fallback-Darstellung identisch zu heute.

**Aufwand** S–M · **Risiko** 🟡

---

### 3.8 Predictive Back

**Symptom.** Die App nutzt `BackHandler`, nimmt aber nicht an der
Predictive-Back-Animation teil.

**Beleg.** `AppTab.kt:101` `BackHandler(...)` mit dynamischem `enabled`. Bei
`targetSdk 36` ist Predictive Back systemseitig aktiv; `BackHandler` ist
kompatibel, liefert aber kein „hinten reinschauen".

**Wirkung.** Die drei Vollbild-Overlays (Settings, Session, Detail) fühlen sich
beim Zurück-Gesture weniger nativ an als der Rest von Android 16/17.

**Umbau.** `PredictiveBackHandler` in `AppRoot` für die Overlay-Übergänge, plus
die Prioritätskette aus `AppTab.kt:101-105` unverändert beibehalten. Zusammen mit
dem Dependency-Bump auf `activity-compose 1.13` / `lifecycle 2.11` (§2.9) machen.

**Verifikation.** Gesture-Back auf allen drei Overlays zeigt den Vorgänger-Screen
angedeutet · Verhalten auf API 30 unverändert.

**Aufwand** S · **Risiko** 🟡

---

### 3.9 Adaptives Layout ≥ 600 dp

**Symptom.** Die Bühne ist eine zentrierte Einzelspalte, unabhängig von der
Fensterbreite.

**Beleg.** `SessionScreen.kt:125, 601ff` — fester 296-dp-Ring, horizontal
zentriert; `AppTab.kt` — einspaltiger Inhaltsbereich. `V3-REDESIGN.md` §0.4/O3
markiert das als offen.

**Wirkung.** Auf einem Tablet schwebt ein 296-dp-Element in einer ~1000-dp-Fläche.
Ab API 37 ist das nicht mehr optional (§1.1).

**Umbau.** `material3-adaptive` + `WindowSizeClass`: `compactWidth` heutiges
Layout, `mediumWidth`/`expandedWidth` eine Zwei-Pane-Bühne (Rail mit
Satzliste/Übungsnavigation, rechts die Stage), und für den Verlauf die klassische
List-Detail-Trennung statt Vollbild-Overlay. Das ist derselbe Umbau wie §1.1
Punkt 2 — bewusst hier wiederholt, damit die Verbindung nicht verloren geht.

**Verifikation.** Emulator ≥ 600 dp: kein zentrierter Ring im leeren Raum ·
Rotation/Split-Screen ohne Zustandsverlust · UAT-Matrix erweitert.

**Aufwand** L · **Risiko** 🔴

---

### 3.10 Material 3 Expressive Motion

**Symptom.** Die App baut ihre Bewegungs-Sprache von Hand: `FlowtimerMotion`
(`FlowtimerMotion.kt`) definiert fünf Spring-Presets mit handgetunten
Stiffness-/Damping-Zahlen (`PRESS_STIFFNESS = 700f`, `EXPRESSIVE_DAMPING = 0.6f`,
`THEATRICAL_STIFFNESS = 200f`, …).

**Wirkung.** Kein Defekt — die Presets sind konsistent und werden überall
verwendet. Aber die Zahlen sind selbst getunt und damit eine Wartungslast, die
das Framework inzwischen parametrisiert anbietet
([M3 Expressive Motion-Theming](https://m3.material.io/blog/m3-expressive-motion-theming):
„motion physics defined through a set of motion properties … customized or
overridden as needed").

**Umbau.** Optional und nachrangig: prüfen, ob die fünf Presets auf
Motion-Scheme-Tokens abbildbar sind und `MaterialExpressiveTheme` die
`MaterialTheme`-Hülle in `FlowtimerTheme.kt` ersetzt. Nur machen, wenn die
visuelle Sprache dabei erhalten bleibt — dieses Dokument ist kein Anlass, die
Marke umzubauen.

**Verifikation.** Screenshot-Vergleich aller Screens vor/nach · Reduced-Motion-Pfad
unverändert grün.

**Aufwand** M · **Risiko** 🟡

---

### 3.11 MotionDetector: Genauigkeit statt Vermutung

**Symptom.** Die Put-Down-Erkennung im Fallback-Pfad nutzt ausschließlich die
Accelerometer-Magnitude und einen „still für N ms"-Schwellwert.

**Beleg.** `MotionDetector.kt:90-105` (`SensitivityProfile` mit `stillDurationMs`
/ `stillTolerance` / `pickUpDeviation`), `:125` `ACCEL_SAMPLING_US = 50_000`,
`:289` `handlePickUp`. Die Magnitude-Heuristik kann „Handy liegt auf der Bank"
nicht von „Handy in der Hosentasche im Stehen" unterscheiden — beide sind
magnitude-still.

**Wirkung.** Das ist der Ursprung des „fühlt sich unzuverlässig an"-Gefühls, das
die Geräte-UAT klären soll. Ein Gyroskop-Signal (Varianz nahe null *und* Lage
stabil) trennt die beiden Fälle physikalisch statt heuristisch. `TYPE_GYROSCOPE`
ist ebenfalls batchfähig, kostet also keinen zusätzlichen Weckruf.

**Umbau.**
1. **Put-Down-Schwelle um Rotationsvarianz erweitern.** Batched
   `TYPE_GYROSCOPE` mitregistrieren, wenn der Accelerometer-Fallback läuft (nur
   dort — die Hardware-Trigger bleiben unangetastet), und Put-Down nur akzeptieren,
   wenn Magnitude *und* Winkelrate für die Stilldauer stabil sind. Das ist eine
   Änderung an genau einer Klasse und lässt sich auf dem Gerät sofort bewerten.
2. **Session-Detection-Log.** Die Settings-Diagnose zeigt heute den *Live*-Zustand
   (`SettingsScreen` „Sensor-Diagnose"). Ergänzen um die letzten N Sessions:
   Pipeline, Zahl der Put-Down-/Pick-Up-Trigger, Zahl der manuellen Korrekturen.
   Damit wird UAT-Datenauswertung möglich, statt auf Zuruf zu tunen.
3. `handlePickUp`/`handlePutDown` injizierbar machen (Uhr + Schwellen als
   Parameter), damit die Logik ohne Gerät prüfbar wird — Voraussetzung für §2.8.

**Verifikation.** UAT-A/B auf demselben Gerät: Zahl der Fehlauslösungen pro
Training mit/ohne Gyro-Bedingung · Unit-Tests für die Schwellwertlogik mit
synthetischen Sensor-Sequenzen.

**Aufwand** M · **Risiko** 🟡

---

## 4. Recherche-Referenzen

| Thema | Quelle |
|---|---|
| Android 17 — Apps mit `targetSdk 37` | https://developer.android.com/about/versions/17/behavior-changes-17 |
| Android 17 — alle Apps (Memory-Limiter, Audio) | https://developer.android.com/about/versions/17/behavior-changes-all |
| Background-Audio-Hardening + WIU | https://developer.android.com/about/versions/17/changes/bg-audio |
| Resizability/Orientation ab API 37, Play-Deadline 08/2027 | https://android-developers.googleblog.com/2026/02/prepare-your-app-for-resizability-and.html |
| ProgressStyle / Live Updates | https://developer.android.com/about/versions/16/features/progress-centric-notifications |
| Live Update Notification in Compose | https://developer.android.com/develop/ui/compose/notifications/live-update |
| Compose-Performance (Best Practices) | https://developer.android.com/develop/ui/compose/performance/bestpractices |
| Compose Stability / Strong Skipping | https://developer.android.com/develop/ui/compose/performance/stability/strongskipping |
| M3 Expressive Motion-Theming | https://m3.material.io/blog/m3-expressive-motion-theming |
| Mobile-Design-Skill (touch-psychology, mobile-performance, platform-android) | `.agents/skills/mobile-design/` |

---

## 5. Umbau-Roadmap

### 5.0 Umsetzungsstand (2026-09-13)

Umgesetzt und verifiziert (`:app:testDebugUnitTest` + `:training-core:test` →
**165 Tests, 0 Fehler** · `:app:lintDebug` → **11 Findings, 0 Errors** (alle
11 sind Versions-Hinweise von `GradleDependency`/`NewerVersionAvailable`/
`AndroidGradlePluginVersion`, kein Code-Finding) · `:app:assembleRelease`
(R8 + Resource-Shrinking → signierbares `app-release-unsigned.apk`, 2,4 MB) und
`:app:assembleDebugAndroidTest` grün):

**Welle 1 vollständig** — 1.1 `targetSdk 37` + Manifest-Begründung, 1.2 FGS-Start
im Vordergrund, 1.3 `buildTypes`/R8/Shrinking/`proguard-rules.pro`/
`dataExtractionRules`, 1.4 `specialUse`-Begründung im FGS-Subtyp, 2.5 ein
Lime-Token, 2.3 toter Code entfernt + Mindest-Satzdauer in den Einstellungen,
2.9 Sammelposten.

**Welle 2 vollständig** — 2.1 + 3.2 Dock + Back minimiert + sichtbare Tab-Leiste,
2.2 Pause/Resume inkl. `pausedTotalMs`, 3.5 Splash/Start-Theme, 2.7 kein leerer
Frame + `StageLoading`, 2.4 i18n-Swap (`values-de/` + englischer Default),
Muskel-Key-Migration **v5→v6**, ein Gewichtsformatter, ein Datums-Formatter,
2.6 `RestTiming`, 2.8 Robolectric-Infrastruktur + neue Suiten.

**Welle 3 vollständig** (außer 3.10) — 3.7 `ProgressStyle`/Live Update +
Notification-Actions über `RestControl`, 3.6 App-Shortcuts + Quick-Settings-Tile,
3.3 Verlauf mit Suche/Zeitraum/Monatsgruppierung und entkoppeltem Löschen
(Long-Press), 3.4 „Workout wiederholen" + **Session-Notiz (Migration v6→v7)** +
**PR-Verlauf pro Übung**, 3.1 Distanz-Tier + gepinnter Armed-Indicator +
Anker-Warnung + Ringfarbe, 3.8 Predictive Back, 3.9 **adaptives Zwei-Pane
(`AdaptiveScaffold`, `WIDE_LAYOUT_MIN_WIDTH_DP = 600`)**, 3.11 **Gyro-gestützte
Put-Down-Erkennung** (`SensitivityProfile.gyroTolerance`, `gyroIsStill()`) +
Pipeline-Log in den Einstellungen + Sensor-Logzeile mit `gyroAssist=…`.

Aus der Verbesserungsanalyse (`docs/VERBESSERUNGSANALYSE_2026-09.md`) sind
zusätzlich alle P0/P1/P2-Punkte bis auf die unten genannten abgearbeitet — u. a.
Session-State in `SessionViewModel` + `rememberSaveable`, `Channel.UNLIMITED` für
Session-Events, Wipe-Reihenfolge (`endSession()` vor `TrainingDataWiped`),
Wake-Lock nur noch im Accelerometer-Fallback (`handleWakeLock(state, pipeline)`),
Live-`ContentObserver` für Reduced Motion, skalierender Countdown-Ring
(`RING_FONT_SCALE_CAP` + `DIGIT_RING_RATIO` statt fixer 296 dp/84 sp),
48-dp-Touch-Ziele (`FlowtimerSize.touchTarget`), ein Datums-Formatter
(`AppDateFormats`) und der deutsche String-Bestand in `values-de/`.

Offen (mit Grund):

| Punkt | Stand |
|---|---|
| **2.8** Screenshot-Matrix | Pixel-Baselines (Roborazzi/Paparazzi) sind nicht eingerichtet. Die *Abdeckung* gibt es aber schon assertion-basiert: `ComponentGalleryUiTest` rendert die geteilten Controls in hell/dunkel × 100 %/200 % Font-Scale und prüft die 48-dp-Ziele. Offen bleibt nur der Bildvergleich gegen Referenzen. |
| **3.10** M3-Expressive-Motion | ausdrücklich nachrangig, bewusst nicht angefasst. |
| **Geräte-UAT** | Der eigentliche Rest: Emulator/Robolectric können Ablegen/Aufheben nicht prüfen. Die Gyro-Schwelle (3.11) ist ein Geräte-A/B, kein Code-Rest. Siehe `.planning/STATE.md` → Operator Next Steps. |
| **Signiertes Release** | `assembleRelease` läuft und erzeugt ein unsigniertes APK; für ein signiertes Artefakt fehlen Keystore-Credentials (`FLOWTIMER_KEYSTORE*` in `local.properties`/ENV), bewusst nicht im Repo. |

### Welle 1 — Release-Blocker (klein, klar abgrenzbar) — ✅ umgesetzt (§5.0)

Die Kästchen bleiben als Planungsstand stehen; den Ist-Stand führt §5.0.

- [ ] **1.1** Adaptive Entscheidung dokumentieren, `targetSdk 37`, UAT-Matrix erweitern
- [ ] **1.2** FGS im Vordergrund starten (Session-Start / Rest-Start); UAT-Punkt
      `adb shell cmd audio set-enable-hardening throw`
- [ ] **1.3** `buildTypes` + R8 + Shrinking + Signing + `proguard-rules.pro` +
      Baseline-Profile-Modul; `dataExtractionRules`
- [ ] **1.4** `specialUse`-Justification schriftlich
- [ ] **2.5** Lime-Token auf eine Quelle; beide Docs korrigieren
- [ ] **2.3** Toten Code entfernen / Mindest-Satzdauer sichtbar machen
- [ ] **2.9** Sammelposten (A11y-String, `Locale.ROOT`, `dataExtractionRules`,
      Dependency-Bumps)

**DoD Welle 1.** `:app:assembleRelease` und `:app:bundleRelease` grün ·
`:app:lintRelease` ohne neue Findings · `targetSdk 37` ohne `OldTargetApi` ·
Release-APK auf Gerät durchgeklickt · Chime-Test auf Android 17 bestanden.

### Welle 2 — Vertrauen & Korrektheit — ✅ umgesetzt (§5.0)

- [ ] **2.1 + 3.2** Back minimiert statt beendet; Active-Session-Dock;
      Tab-Leiste bleibt sichtbar
- [ ] **2.2** Pause/Resume in der Bühne inkl. `pausedTotalMs`-Offset
- [ ] **3.5** Splash/Start-Theme (hell/dunkel)
- [ ] **2.7** Kein leerer Frame beim Session-Start; Skelette in den Details
- [ ] **2.4** i18n-Architektur + Muskelgruppen-Migration v5→v6 + ein
      Gewichtsformatter
- [ ] **2.6** `RestTiming`-Extraktion (nur mit Tests aus 2.8)
- [ ] **2.8** `ui-test-junit4`, Robolectric, `SessionController`-Fake,
      Screenshot-Matrix, `TimerNotificationBuilder`-Tests

**DoD Welle 2.** Testzahl deutlich über 102 ohne neue Fehler · Screenshot-Referenzen
für hell/dunkel × 100 %/200 % eingepfropft · UAT-Flow „Training starten → Home →
Verlauf → zurück zur Bühne" besteht · Migrationstest v5→v6 grün.

### Welle 3 — Ausbau — ✅ umgesetzt außer 3.10 (§5.0)

- [ ] **3.7** `ProgressStyle` / Live Update
- [ ] **3.6** App-Shortcut, Quick-Settings-Tile, Glance-Widget
- [ ] **3.3** Verlauf: Suche, Filter, Gruppierung, Destruktives entkoppeln
- [ ] **3.4** Session wiederholen, Notiz, PR-Verlauf
- [ ] **3.1** Bühne: Distanz-Tier, gepinnter Armed-Indicator,
      `backgroundAnchorFailed`, Ringfarbe
- [ ] **3.8** Predictive Back
- [ ] **3.9** Adaptives Zwei-Pane-Layout
- [ ] **3.11** Gyro-gestützte Put-Down-Erkennung + Session-Detection-Log
- [ ] **3.10** M3-Expressive-Motion (optional, nachrangig)

**DoD Welle 3.** UAT-Matrix vollständig (inkl. Tablet, Split-Screen, Android 14/15/16/17) ·
Live Update auf API 36+ sichtbar · Widget überlebt Prozess-Tod korrekt.

---

## 6. Ausdrücklich nicht anfassen

Diese Teile sind entweder korrekt oder bereits bewusst entschieden. Sie sind hier
festgehalten, damit der Umbau sie nicht „aufräumt":

- **Write-Ahead-Recording + Recovery** — open-Session-Zeile vor dem ersten Satz,
  `finalize()` in einer `withWriteTransaction`, `recoverOpenSessions()` **vor** dem
  Event-Collector in `FlowtimerApp.kt:157-173` (`STATUS_RECOVERED`).
- **Trigger-Attribution am Verzweigungspunkt** statt heuristisch im Recorder.
- **`Channel.UNLIMITED` + `receiveAsFlow()`** als Event-Pfad (`TimerEngine`),
  konsistent mit `SessionRecorder.kt`.
- **`TrainingDataWiped` über denselben geordneten Kanal** — der Wipe kann kein
  `SessionStarted`/`SetCompleted` überholen; `clearAllTables()` im Recorder, damit
  der Single-Writer bleibt.
- **Migrationskette v3→v5 mit echten Tests** statt destruktivem Fallback
  (`Migrations.kt`, `MigrationTest.kt` deckt genau den Historien-Verlust-Fall ab).
- **`deriveHomeUiState` / `DashboardData` / `Stats`** und die `flowOn(Dispatchers.Default)`-
  Verlagerung — die Ableitungen gehören ins ViewModel, nicht in die Composition.
- **A11y-Arbeit** — `clearAndSetSemantics` mit gesprochenem Uhrformat,
  `heading()`-Semantik, korrekt gefixte API-Gates (Vibration API 33, Haptik API 34)
  mit `Throwable`-Catches.
- **Volumen in Milli-kg-Integern** über `training-core` — die drei
  Double-Implementierungen sind wirklich weg.
- **Reduced-Motion-Pfad** für alle Deko-Animationen, live beobachtet per
  `ContentObserver`.
- **Die Entscheidung „4 Tabs statt 3"** und die **gestrichene Session-Signatur**
  (`V3-REDESIGN.md` §0.2) — bewusst so entschieden, mit Begründung.
- **Portrait-Deklaration im Manifest** — bleibt stehen, aber nur noch als
  Kompromiss; kein Code darf mehr davon abhängen (siehe §1.1).

---

## 7. Offene Entscheidungen

Status-Spalte nachgezogen: E1–E4, E6 sind entschieden und **umgesetzt** (§5.0),
E5 und E7 sind weiter offen.

| # | Frage | Empfehlung | Status |
|---|---|---|---|
| E1 | Adaptiv auf ≥ 600 dp oder phone-only? | **Adaptiv.** Phone-only erzwingt spätestens 08/2027 ein Layout, das heute niemand geplant hat; Tablet im Gym ist realistisch. | **Entschieden + umgesetzt** (`AdaptiveScaffold`, §3.9) |
| E2 | Smart Progression bauen oder entfernen? | **Entscheiden, nicht liegen lassen.** Empfehlung: entfernen (kein Nutzer hat es je gesehen, `suggestNextWeight` ist trivial nachrüstbar). | **Umgesetzt**: entfernt (§2.3) |
| E3 | Mindest-Satzdauer in den Settings sichtbar machen? | **Ja.** Es ist die einzige Stellschraube gegen Fehlauslösungen und sie ist bereits implementiert. | **Entschieden + umgesetzt** (`MinSetDurationSelector`) |
| E4 | Session-Notiz (verlangt Migration)? | **Ja, zusammen mit der Muskelgruppen-Migration** — eine v5→v6-Migration statt zwei. | **Umgesetzt, aber als zwei Migrationen** (v5→v6 Muskel-Keys, v6→v7 Notiz-Spalte): jede Stufe bleibt einzeln testbar (`MigrationTest`) |
| E5 | `REST_PRESETS` 280 = Tippfehler für 240? | **Auf Gerät/Nutzer klären.** Falls unklar: „Benutzerdefiniert" statt geratenem Wert. | **Offen** — nur der Nutzer kann das beantworten |
| E6 | Segment-Ring (V3 §5/O4) jetzt oder später? | **Später**, aber im selben Durchgang wie §3.1 entscheiden — die Ringfarbe wird dort ohnehin angefasst. | **Vertagt.** §3.1 hat die Ringfarbe korrigiert; der Ring ist weiter ein Einzelbogen (`CountdownRing`), kein Segment-Ring. Als eigenes Feature offen |
| E7 | M3 Expressive übernehmen? | **Optional, nachrangig.** Nur bei erhaltenem visuellem Ergebnis. | **Offen/nachrangig** (§3.10) |

---

## 8. Verifikationsmatrix (Release-Gates)

Stand-Spalte: ✅ in dieser Umgebung ausgeführt und grün · ⏳ braucht Gerät,
Play Console oder einen Screenshot-Baseline-Lauf.

| Gate | Prüfung | Werkzeug | Stand |
|---|---|---|---|
| Build | `:app:assembleRelease` grün (R8 + Shrinking), `:app:bundleRelease` | Gradle | ✅ `app-release-unsigned.apk`, 2,4 MB · ⏳ `bundleRelease` mit Keystore |
| Statik | `:app:lintDebug` ohne Errors | AGP Lint | ✅ 0 Errors, 11 Versions-Hinweise |
| Tests | `:app:testDebugUnitTest`, `:training-core:test` | Gradle (Robolectric auf der JVM) | ✅ 165 Tests, 0 Fehler |
| Instrumentierte Tests | `:app:assembleDebugAndroidTest` kompiliert | Gradle | ✅ grün (Ausführung braucht Emulator) |
| Migration | v3→v4→v5→v6 (Muskel-Keys)→v7 (Notiz) | `MigrationTest` | ✅ kompiliert; Ausführung auf Emulator |
| Start | Kein heller Frame vor dunklem Inhalt; `am start -W` ohne Regress | Screenshot + adb | ⏳ |
| Audio 17 | Chime + Ducking im Hintergrund hörbar, keine `AudioHardening`-Zeile | UAT + `logcat`/`dumpsys audio` | ⏳ |
| FGS | Service startet im Vordergrund; `level: full` tritt nicht auf | UAT + `adb` | ⏳ |
| Session | Back minimiert statt beendet; Dock konsistent; Wiederaufnahme nach Prozess-Tod = `RECOVERED` | UAT | ⏳ |
| Layout | ≥ 600 dp, Rotation, Split-Screen, Foldable aufgeklappt | Emulator + Gerät | ⏳ (Code steht, `AdaptiveScaffold`) |
| A11y | TalkBack über alle 9 Screens; Font-Scale 200 %; Reduced-Motion an | UAT | ⏳ (Code steht, Ring skaliert, 48-dp-Ziele) |
| Notification | Live-Update-Darstellung auf API 36+, Fallback API 30 | Gerät | ⏳ |
| Play | `specialUse`-Justification hinterlegt | Play Console | ⏳ |

Der einzige verbleibende Block ist damit die **Geräte-UAT** — er lässt sich nur
auf Hardware abarbeiten, nicht durch weitere Code-Änderungen.

---

## 9. Betroffene Dateien (Kurzübersicht)

Was tatsächlich angefasst wurde (kein Plan, sondern Ist-Stand). Ein
`:baselineprofile`-Modul und ein `res/values-night/` wurden bewusst **nicht**
angelegt: Das Start-Theme erledigt den Hell-Blitz (✅3.5), und Baseline-Profile
sind ohne Gerätemessung nicht sinnvoll befüllbar.

| Bereich | Dateien |
|---|---|
| Build/Manifest | `app/build.gradle.kts` (targetSdk 37, `buildTypes`/R8/Shrinking/Signing, `resourceConfigurations`), `gradle/libs.versions.toml`, `app/proguard-rules.pro` (neu), `app/src/main/AndroidManifest.xml` (Tile, Shortcut-Meta, `backup_rules`), `.github/workflows/ci.yml` (neu) |
| Session-Kern | `service/TimerEngine.kt`, `ui/session/SessionController.kt`, `ui/session/SessionViewModel.kt` (neu), `ui/session/SessionScreen.kt`, `ui/AppTab.kt`, `ui/ActiveSessionDock.kt` (neu), `ui/AdaptiveScaffold.kt` (neu), `ui/AppAction.kt` (neu), `domain/SessionEngine.kt`, `domain/RestTiming.kt` (neu) |
| Service/Notification | `service/TimerService.kt`, `service/TimerNotificationBuilder.kt`, `service/RestFeedback.kt`, `service/RestControl.kt` (neu), `service/FreeTrainingTileService.kt` (neu) |
| Sensorik | `service/MotionDetector.kt` (Gyro-Unterstützung + Pipeline-Log), `ui/components/SettingsScreen.kt` (Pipeline-Anzeige, Mindest-Satzdauer) |
| Daten | `data/TimerPreferences.kt`, `data/SessionPreferences.kt` (neu, schmale Lese-Sicht für den Session-Zyklus — macht ihn ohne DataStore testbar), `entity/Entities.kt` (+`note`), `data/db/Migrations.kt` (v5→v6, v6→v7), `data/db/SessionDb.kt`, `data/db/SetLogDao.kt` (`prHistory`), `schemas/…/6.json`, `7.json` |
| UI/Theme | `ui/theme/FlowtimerColors.kt`, `FlowtimerTypography.kt`, `FlowtimerSize.kt`, `FlowtimerMotion.kt`, `ui/home/*`, `ui/history/*`, `ui/exercises/*`, `ui/builder/*`, `ui/components/{MuscleLabel,WeightText,MinSetDurationSelector}.kt` (neu), `domain/DateFormats.kt` (neu) |
| Ressourcen | `res/values/strings.xml` (EN, Default) + `res/values-de/strings.xml` (DE, 250 Einträge, Parität testgesichert), `res/xml/{data_extraction_rules,backup_rules,shortcuts}.xml`, `res/values/{colors,themes}.xml`, `res/values-v29/themes.xml` |
| Tests | `app/src/test/**` (22 Klassen unter Robolectric), `app/src/androidTest/.../MigrationTest.kt` (v3→v7), `app/src/test/resources/robolectric.properties` |
| Doku | `design/V4-UMBAU.md` (dieses), `docs/VERBESSERUNGSANALYSE_2026-09.md` |
| Docs | `design/BRAND-SYSTEM.md` (§2 Lime), `design/V3-REDESIGN.md` (§0.4 O1/O3 abhaken, §2 Lime) |

---

*V4-Umbauplan, 2026-09-13. Grundlage: Code-Bestandsaufnahme (102 Tests, 22 Lint-Findings),
Plattform-Recherche Android 16/17, Mobile-Design-Skill. Ersetzt keine Designentscheidung —
er macht sie terminierbar.*
