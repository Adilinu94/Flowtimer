---
phase: 17-nothing-dark-contract-fonts
baseline: cb43fe7
status: in_progress
reviewer: main-agent
reviewed_at: 2026-10-16
---

# Phase 17: Remap Review

Die unabhaengige Subagent-Review brach mit einem Providerfehler ab
(Azure-Ressource der Session stimmt nicht ueberein). Dieser Bericht ist daher
eine direkte Source-/Contract-Review des Hauptagenten, keine unabhaengige Freigabe.

## Runde 1: Zustaende, Kontrast, Typografie und bestehende Tests

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-01 | Medium | `SessionScreen.kt`, RestView: Overtime hatte weissen Ring/Track bei roten Numerals; UI-SPEC verlangt beide rot. | Arc und gepulster Track verwenden InterruptRed; normaler Track verwendet Border. Finales Build-/Test-Gate ausstehend. |
| R17-02 | Medium | `SessionScreen.kt`, PRCard: roter Dekorbalken im normalen DONE-Zustand verletzt Interrupt-Reservierung. | BorderVisible statt InterruptRed, Layout erhalten. |
| R17-03 | Medium | `FlowtimerTheme.kt`: MaterialTheme erhielt keine Typography; implizite Dialog-/Field-Texte fielen auf Plattformfonts zurueck. | Alle 15 M3-Standardrollen auf Nothing-Rollen gebunden; Dark-/Light-Regressionstests ergaenzt. |
| R17-04 | Medium | `ui/` label-/action-Aufrufe: mehrere Nav-, Segment- und CTA-Texte ohne vorgeschriebene CAPS. | Caller-seitiges uppercase, keine String-Ressource geaendert. Vollscan folgt. |
| R17-05 | Medium | `BuilderScreen.kt`, Wiederherstellungsfehler: kleiner roter caption-Text unterschreitet den Contract-Floor. | TextPrimary mit InterruptRed-Border, bestehender Text/Handler erhalten. |
| R17-06 | Medium | `SettingsScreen.kt`, Loeschdialog: impliziter kleiner roter Buttontext ohne Contract-Border. | Explizite action-CAPS-Rolle plus rote Border. |
| R17-07 | Medium | `ComponentGalleryUiTest.kt:134-142,179-180`: Assertions erwarteten nach CAPS-Remap noch Mixed Case. | Erwartungen auf CAPS aktualisiert; Touch-/Fontscale-Checks erhalten. |
| R17-08 | High (Compile) | `BuilderScreen.kt` und `SettingsScreen.kt`: Review-Borderfix ohne `foundation.border`-Import. | Imports ergaenzt; Build-Gate folgt. |

Neue Funde: 8. Build/Test/Lint dieser ersten Fixrunde am 2026-10-16 gruen.

## Runde 2: Plattformpfade, Item-Vollscan und Vertragskonsistenz

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-09 | Medium | `SessionScreen.kt`, WorkView/StageLoading/RestView/SummaryView: Vollflaechen waren Surface statt Black. | Dark-OLED-Floors korrigiert, keine Layout-/Handleraenderung. |
| R17-10 | Medium | `SessionScreen.kt`, WorkView: verbleibender Brush.verticalGradient in der gepinnten Trust-Zone. | Flache Hintergrundfuellung, Pinning unveraendert. |
| R17-11 | Medium (Dokumentation) | `FlowtimerTypography.kt:16`, `doto_family.xml`: behaupteter wght-Bereich 400-700; Datei hat wght 100-900, Default 900, ROND 0-100. | Bereich korrigiert, explizite 500/600-Achsen plus Regressionstest, XML auf 500. Lokaler Compose-Bytecode belegt: vorheriger Font-Aufruf setzte bereits Gewichtsachsen; ein 900er Renderfehler war nur eine Hypothese, kein bestaetigter Bug. |
| R17-12 | Medium | Dialogaktionen in ActiveSessionDock/HistoryScreen/ExerciseDetailScreen/ExercisesScreen/SessionScreen sowie Builder-Empty/Picker und Onboarding-Skip waren noch Mixed Case. | Explizite action/CAPS, Copy-Ressourcen und Handler unveraendert. |
| R17-13 | Medium | Settings-Hints, Home-Greeting und Dashboard/SessionDetail-Empty-Zweittexte waren trotz lesbarem Inhalt caption statt bodySm. | Call-Sites klassifiziert und auf bodySm remappt; echte Metadaten bleiben caption. |

Neue Funde: 5. Laufender Stand: 13 Funde; finale Gate-Kette nach letzter Korrektur folgt.

## Runde 3: Dark/Light-Vertragsgrenzen und Kompilierung

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-14 | High (Lesbarkeit) | `LightFlowtimerColors`: TextDisplay und Black sind beide #0D0E10; direkter Dark-Remap machte aktive Pills/Primary-CTAs im Light-Pfad unlesbar. | Dark verwendet weiterhin TextDisplay/Black; Light verwendet denselben Signal-Fill mit vorhandenem OnPrimary. Betroffene CTA-/Selected-/Switch-/Nav-Call-Sites korrigiert, zwei gerenderte Dark/Light-Textfarbtests. Keine neuen Tokens, keine Light-Politur. |
| R17-15 | High (Lesbarkeit) | `SessionScreen.kt` erbte Light-Tokens: dunkle Numerals auf dem jetzt dunklen Screen-Floor; alte Buehne nutzte weisse Stage-Texte auch unter Light. | AppTab bindet die bestehende Dark-Buehne an FlowtimerTheme(true); Dark-Mode-Praeferenz und System-Bar-Restore bleiben unveraendert, gleichwertige Light-Buehne erst Phase 21. |
| R17-16 | High (Compile) | Explizites Font-variationSettings erfordert ExperimentalTextApi-Opt-in. | Opt-in lokal an Doto und Regressionstest ergaenzt; komplette Kette erneut erforderlich. |
| R17-17 | Medium | Floating Field-Labels in Builder/Exercises/ExerciseDetail/SessionDetail umgingen label/CAPS. | Explizite label-Rolle mit caller-seitigen CAPS, Felddaten/Handler unveraendert. |

Neue Funde: 4. Laufender Stand: 17 Funde.

## Runde 4: 14-Linsen-Vollscan und Laufzeitgrenze

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-18 | Low (Dokumentation) | `17-UI-SPEC.md`, Typography/Glas-Inventar/Kontrast: 10 statt 11 Rollen, 13 statt 12 Aufrufe; mehrere ungenaue Kontrastwerte. Summaries 02–04 wiederholten inzwischen korrigierte Zwischenstände. | Live-Zählung und sRGB-Messwerte eingetragen, historische Summaries mit expliziten Abschlusskorrekturen ergänzt. Design-Werte und Freigabeumfang unverändert. |
| R17-19 | Medium (Lint) | `doto_family.xml:11`: neue Achsenangabe nur API 28+, minSdk 26; XML-Familie hat keine App-Verbraucher. | Unnötige XML-Achsenangabe entfernt, explizite Compose-500/600 beibehalten. Finale Kette grün: 125 App + 46 Core Tests; 0 Lint-Errors, wieder 16 bestehende Warnungen. |
| R17-20 | High (Laufzeit, Ursache offen) | Emulator API 36.1, Debug-Kaltstart: FocusEvent-Timeout 5015–5018 ms, drei ANR-Ereignisse. Trace: Android-VSync/Compose-Layout, kein bewiesener App-Deadlock. | Trace gesichert; keine spekulative Codeänderung. Kontrollvergleich mit Baseline und Wiederanlauf läuft. Kein Runtime-/UAT-Pass behauptet. |

Neue Funde: 3. Laufender Stand: 20 Funde (19 korrigiert, Laufzeituntersuchung offen).

## Runde 5: Geraetepruefung (echtes Geraet statt Emulator)

Der Emulator (API 36.1, 2 GB RAM) zeigte drei ANRs. Die Traces zeigten keinen App-Deadlock, sondern `DisplayEventReceiver.getLatestVsyncEventData` bzw. einen Compose-Layout-Pass, bei CPU-Last durch `system_server` (62 %) und `graphics.composer` (58 % kernel) auf einem Host mit ~3 GB freiem RAM und laufenden Gradle-Daemons. Ein ANR hatte `Foreground: No`. Auf dem echten Geraet (Xiaomi 21081111RG, Android 14) lagen die Kaltstarts bei 1,2-1,7 s ohne ANR und ohne Crash. Einstufung: Umgebungs-/Host-Druckproblem, keine belegte App-Regression — mit dem Vorbehalt, dass ein Emulator-ANR unter Last nicht vollstaendig ausgeschlossen ist.

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-21 | High (Lesbarkeit) | Bottom-Nav auf dem Geraet: „FORTSCHRI" wurde mitten im Wort abgeschnitten. `label` = Space Mono Bold 11 sp + 0,88 sp Tracking braucht 83,7 dp, `navItemWidth` = 72 dp. Ursache: der CAPS-Remap auf Mono, nicht die Spaltenbreite. | Nutzerentscheid: Bottom-Nav auf Icon-only. Sicht-Text entfernt, Auswahl als weisser Dot (40 dp), vier Tab-Glyphen neu gezeichnet (Haus / Hantel / Planzeilen+Plus / Balken). |
| R17-22 | Medium (A11y) | Nach der Icon-only-Umstellung fehlte der Tab-Name: die Semantik-Dump zeigte `content-desc` nur am Icon-Kind, der fokussierbare Knoten blieb unbenannt. | Name sitzt jetzt als `contentDescription` auf dem `selectable`-Knoten, Icon ohne eigene Beschreibung. Regressionstest `NavItemSemanticsTest` prueft Name, Selected-State, Klickaktion und Abwesenheit sichtbaren Texts. |
| R17-23 | Low (Kontrast) | Aktiver Nav-Zustand war ein gefuellter 72-dp-Block um Icon+Text; ohne Text las sich der Block als schwerer weisser Kreis. | Auswahl-Flaeche auf 40 dp Dot um das 24-dp-Glyphen verkleinert, Icon auf `iconMd` (24 dp) statt 20 dp. |

Neue Funde: 3. Laufender Stand: 23 Funde (22 korrigiert, UAT-Checkpoint offen).

## Runde 6: Geraete-Stresstest (Xiaomi 21081111RG, Android 14, 2026-10-20)

Der Aufheben-/Ablegen-Sensorpfad wurde auftragsgemaess **nicht** getestet
(Entscheidung des Nutzers, ob die Funktion ueberhaupt bleiben soll). Alles
andere wurde auf dem echten Geraet durchgefuehrt: Kaltstart, Onboarding-
uebersprungen, Home, Einstellungen (alle Schalter, Regler, Chips, Vibrations-
test), Uebungen (Suche, Filter, Detail, Anlegen, Loeschen), Bauen (Plan,
Start), Session (Buehne, Countdown, Satz loggen, Rest-Presets, Zusammen-
fassung), Dock, Notification, Hintergrund/Return, Rotation, Verlauf (Filter,
Suche, Loeschen) und Light/Dark.

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-24 | High (Sprache) | `ExercisesScreen.kt`, MuscleChips: die Filter-Chips renderten den rohen Speicher-Key (`CHEST`, `BACK`, `LEGS`), waehrend die Uebungszeilen darunter korrekt `BRUST`, `RUECKEN`, `BEINE` zeigten. Zwei Sprachen auf einem Screen. | Chips laufen durch denselben `muscleLabel`-Mapper wie die Zeilen. Regressionstest `StressFixesTest`. |
| R17-25 | Medium (Vertrag) | `SessionScreen.kt`, REST_PRESETS = 60/120/180/280, der Standard des Engines und der Notifikation ist aber 90 s. Die Preset-Leiste konnte den laufenden Rest also nie markieren, waehrend die Notification "Set 1 · 90 s" ansagte. | 90 s (1:30) in die Liste, Leiste scrollbar, "+"-Knopf bleibt sichtbar. Regressionstest: Default-Rest muss in der Liste sein. |
| R17-26 | Medium (Lesbarkeit) | `ActiveSessionDock.kt`: die Statuszeile wurde mitten im Wort hart abgeschnitten ("Set 1 / 3 · Bereit für"), ohne Ellipse. Ursache: lange deutsche Dock-Strings in einer schmalen Mono-Spalte neben zwei runden Knoepfen. | Dock-Strings gekuerzt ("Naechster Satz", "Pause · %s", "Letzter Satz") plus `overflow = Ellipsis`. |
| R17-27 | Medium (Daten) | `HistoryScreen.kt`, SessionCard: eine unterbrochene Session liegt als `RECOVERED` in der DB (der Recorder markiert so abgebrochene Sessions), die Karte zeigte nur "0 Saetze · 0:00" — wie ein kaputter Eintrag. | Zeile "UNTERBROCHEN" in der Session-Karte; `STATUS_RECOVERED` dafuer oeffentlich gemacht. |
| R17-28 | Medium (Sprache) | `HomeScreen.kt`, StatCard: das Label war der feste Plural "WORKOUTS", die Zahl stand daneben — bei einem Workout stand dort "1 WORKOUTS". | `home_stat_workouts` ist jetzt ein Plural-Resource, der zur Zahl passt. |
| R17-29 | Low (Lesbarkeit) | `BuilderScreen.kt`, DraftRow: der Uebungsname wurde nach einer Zeile abgeschnitten ("1. Hammer Breit Rud…"), also genau die Information, die die Zeile identifiziert. | Name bricht auf zwei Zeilen um. |
| R17-30 | Low (Konsistenz) | `HomeScreen.kt`, Kopfzeile: Begruessung ("Guten Tag") plus Datum in 24 sp — zwei Kopfzeilen, von denen die groessere ein Datum ist. | Auftragsgemaess (Nutzerentscheid 2026-10-20): Begruessung entfernt, Datum als Mono-CAPS-Label. Die drei Begruessungs-Strings sind aus `strings.xml` und `values-de/strings.xml` entfernt. |
| R17-31 | Low (Design) | `HomeScreen.kt`, Einstellen-Symbol: ein Glaskreis hinter dem Zahnrad, also eine zweite Flaeche neben den Karten darunter. | Auftragsgemaess (Nutzerentscheid 2026-10-20): Zahnrad ohne Kreis, 48-dp-Trefferflaeche, `contentDescription` unveraendert. |
| R17-32 | Medium (Design) | `AppTab.kt`, Bottom-Nav: die Pill war 344 dp breit (fast die volle Bildschirmbreite) bei nur 20-dp-Glyphen — sehr viel Leerraum um kleine Symbole. | Pill auf 248 dp (Item 56 dp), Glyphen auf 28 dp, Auswahl-Dot auf 44 dp. Rail-Anatomie mitgezogen. |
| R17-33 | Medium (Daten) | `set_logs` haben keine Session-Beziehung: das Loeschen einer Session im Verlauf laesst die ge logged Saetze in der Uebungshistorie und im PR-Bestand stehen. Einzelne Saetze sind nirgends loeschbar. | **Nicht behoben — Entscheidung offen.** Der Fix waere eine `sessionId`-Spalte in `set_logs` (Schema-Aenderung) oder ein Loeschen ueber das Zeitfenster der Session. Beides fasst das Datenmodell an und ist eine Entscheidung des Nutzers, keine Kosmetik. |
| R17-34 | Low (Design) | `HistoryScreen.kt`: unter jeder Session-Karte steht sichtbar "ZUM LOESCHEN LANGE DRUECKEN" — eine Meta-Anweisung im Label-Look auf jeder Zeile. | **Nicht behoben — Entscheidung offen.** Der Hinweis macht die Geste auffindbar, kostet aber eine Zeile pro Eintrag. Alternative waere ein Traeger-Kontextmenue. |

### Funktional bestaetigt (kein Defekt)

- Kaltstart 1,0-1,6 s, kein ANR, kein Crash, Dark-Kaltstart ohne hellen Frame.
- Notification mit Aktionen ("Start", "Skip", "Naechster Satz"), Foreground-Service laeuft, App ueberlebt Home/Return, Rotation (Hoch-/Querformat) ohne Zustandsverlust.
- Countdown-Buehne: Doto-Hero, Ring, weisse Track-Farbe, Preset-Markierung, A11y-Zeit ("56 Sekunden") und Aktionen ("Pause anhalten", "15 Sekunden abziehen", "Rest ueberspringen", "30 Sekunden dazugeben").
- Gewicht-Prefill aus dem letzten Satz funktioniert (0 kg nur bei einer Uebung ohne Historie — korrekt, kein Bug).
- Uebungen: Suche, Muskel-Filter, Anlegen, Loeschen mit Dialog, Detail.
- Verlauf: Suche, Zeitfenster-Chips, PR-Liste, e1RM, Session-Detail.
- Light-Mode: alle Screens rendern, Selected/Primary lesbar.

### Pruefgrenzen dieser Runde

- **Aufheben-/Ablegen-Sensorpfad**: nicht getestet (auftragsgemaess).
- **Onboarding**: nicht getestet — ein frischer Start loescht die Trainingsdaten des Nutzers; der Screen wurde nur im Code gelesen.
- **Zeitfenster-Filter im Verlauf**: alle Sessions liegen im aktuellen Monat, die Filter sind daher auf dem Geraet nicht unterscheidbar; die Verdrahtung wurde im Code geprueft.
- **Tablet-/Rail-Layout**: kein Geraet mit >= 600 dp verfuegbar.

Neue Funde: 11. Laufender Stand nach Runde 7: 38 Funde (35 korrigiert, 2 offen zur Entscheidung, 1 UAT-Checkpoint).

## Runde 7: Der Signalton (Geraet, 2026-10-20)

Befund aus der Nutzer-Meldung "ich hoere keine Toene". Der Nutzer hatte
zuerst selbst die Ursache gefunden (Handy auf Stumm) — die Untersuchung
hatte danach zwei weitere, im Code liegende Ursachen gefunden.

### Messungen (Xiaomi 21081111RG, Android 14)

| Messung | Wert |
|---|---|
| Player des App-Prozesses (vorher) | `type:android.media.MediaPlayer u/pid:10731 state:started usage=USAGE_MEDIA content=CONTENT_TYPE_MUSIC` |
| Ausgabegeraet (vorher) | `deviceId:48701` = **"BT A2DP Out"** (Port 48701, `AUDIO_DEVICE_OUT_BLUETOOTH_A2DP`) |
| Ausgabegeraet (mit USAGE_ALARM, ohne Pin) | `deviceId:3` = **"Speaker"** (`AUDIO_DEVICE_OUT_SPEAKER`) |
| Ausgabegeraet (mit USAGE_ALARM + `setPreferredDevice(A2DP)`) | `deviceId:48701` = **"BT A2DP Out"** |
| Media-Lautstaerke des Geraets | 5 von 15 |
| Wecker-Lautstaerke des Geraets | 7 von 15 |
| `STREAM_MUSIC` bei Stumm | `Muted: false` — der Stream war also nicht stummgeschaltet, der **Geraete-Ausgang** war es |
| Ton der App (mit Pin) | vom Nutzer bestaetigt: ueber die Bluetooth-Kopfhoerer hoerbar |

### Funde

| ID | Schwere | Fund / Referenz | Korrekturstand |
|---|---|---|---|
| R17-35 | High (Kernwert) | `RestFeedback.kt`: der Signalton lief ueber `USAGE_MEDIA` / `STREAM_MUSIC`. Auf diesem Geraet schluckt die Stummschaltung den kompletten Bluetooth-Ausgang — das Ende einer Pause ging in Stille vorbei. Genau der Ausfall, den ein Timer nicht haben darf. | Der Ton laeuft jetzt ueber `USAGE_ALARM` / `CONTENT_TYPE_SONIFICATION`: der Wecker-Stream wird vom Klingelschalter nicht stummgeschaltet und folgt der Wecker-Lautstaerke. |
| R17-36 | High (Vertrag) | Mit `USAGE_ALARM` routet dieses Geraet den Player auf den **Handylautsprecher** (deviceId 3) — trotz angeschlossener Kopfhoerer. Das haette die Gym-Regel ("nie der Lautsprecher") gebrochen: der Ton haette im Laden laut geboesent. | `setPreferredDevice()` mit der A2DP-Senke, die die App ohnehin schon ermittelt. Gemessen wieder `deviceId:48701` = BT A2DP Out. Der alte `setPreferredDevice`-Verdacht (falsche Senke: SCO vor A2DP) ist strukturell ausgeschlossen: die Senke wird gezielt gewaehlt, SCO ist per Definition ausgeschlossen. |
| R17-37 | Medium (Rückfall) | `playTone()` (Fallback ohne Ton-Datei) nutzte `STREAM_MUSIC`; mit `STREAM_ALARM` wuerde der Ton auf den Lautsprecher gehen, weil ein `ToneGenerator` nicht auf ein Geraet gepinnt werden kann. | Der Fallback bleibt auf `STREAM_MUSIC` — dort folgt der Ton der Kopfhoerer-Senke. Die Gym-Regel hat Vorrang; der Fallback ist der seltene Pfad (keine Ton-Datei). |
| R17-38 | Medium (UX) | Die App hat nie erklaert, warum sie still bleibt: ohne Kopfhoerer (Gym-Regel) oder bei stummem Geraet gab es keinerlei Rueckmeldung — ein kaputter Ton und ein absichtliches Schweigen waren nicht unterscheidbar. Das hat genau die Fehlersuche gekostet. | Neuer Live-Hinweis in den Einstellungen: "Der Signalton laeuft ueber deine Kopfhoerer." bzw. "Kein Ton: keine Kopfhoerer verbunden. Der Lautsprecher bleibt stumm." (`rememberHeadphoneConnected`, Broadcast-Receiver fuer Kabel- und BT-Wechsel). |

### Regressionstests

`RestFeedbackAudioTest`: der Signalton muss auf dem Wecker-Stream liegen
(sonst holt der naechste Refactor die Stummschaltung-Stillheit zurueck), und
ohne Kopfhoerer darf ueberhaupt keine Senke existieren.

### Was der Nutzer pruefen muss

Der stumme Zustand selbst ist nicht automatisierbar: der Signalton muss
wahrend eines Ruhefensters mit stummem Geraet ueber die Kopfhoerer kommen.
Der Nutzer bestaetigt das am Geraet (ein Punkt auf der UAT-Liste).

## Runde 8: Zeitansage statt "Eigene Datei" (2026-10-20)

Nutzerentscheid: neben „System-Sound" soll es die Option **Zeitansage** geben,
„Eigene Datei" entfällt. Drei MP3s liegen mit der App; sie werden während der
Pause gesprochen.

| Element | Umsetzung |
|---|---|
| Dateien | `res/raw/announce_1min.mp3` (80 KB), `announce_30s.mp3` (85 KB), `announce_10s.mp3` (210 KB) — mit der App ausgeliefert, kein Netz, keine Dateiauswahl. |
| Auslöser | Der Countdown **überschreitet** die Schwelle (nicht: erreicht sie): 60 s, 30 s, 10 s. Erkannt in `SoundAnnouncement.thresholdCrossed`. |
| Sprungschutz | Ein Tick ändert die Restzeit um 0 oder 1 s, ein Sprung (Restdauer mitten im Lauf gewechselt) um mehr. Nur ein Tick löst eine Ansage aus — sonst würde ein auf 30 s gekürzter Rest noch „eine Minute" ansagen. |
| Wiedergabe | `RestFeedback.announce`: MediaPlayer auf dem Roh-Asset, **denselben** Audio-Attributen wie der Signalton (`USAGE_ALARM`) und auf die A2DP-Senke gepinnt (`setPreferredDevice`, API 28+). |
| Ende der Pause | Im Ansage-Modus ersetzt der Countdown ab zehn den Schluss-Signalton (er zählt bis null) — die Vibration bleibt. Der Schluss-Signalton läuft unverändert im System-Sound-Modus. |
| Anzeige | Die Einstellungen zeigen „Aktiv: Zeitansage" plus den Hinweis, wann gesprochen wird. Die „Aktiv"-Zeile nennt jetzt den **gepickten** Systemton („Flute") statt immer „Standardton". |

### Messung auf dem Gerät (echte Pause, 90 s)

| Restzeit beim Ton | Ausgabegerät | Usage |
|---|---|---|
| 59 s | `deviceId:48701` = „BT A2DP Out" | `USAGE_ALARM` |
| 29 s | `deviceId:48701` | `USAGE_ALARM` |
| 9 s | `deviceId:48701` | `USAGE_ALARM` |

Alle drei Ansagen kommen über die Bluetooth-Kopfhörer, keine über den
Handylautsprecher. Die Ansagen feuern exakt an den Schwellen.

### Nebeneffekt, der mitgefixt wurde

Der Import-Pfad für eigene Dateien ist entfallen (`SoundStore.import`,
`SoundStore.isImported` — toter Code). Übrig bleibt die Aufräum-Funktion:
Sie löscht beim Start die Dateien, die ein älterer Stand unter
`filesDir/sounds` hinterlassen hat.

### Regressionstests

`SoundAnnouncementTest`: die drei Schwellen, das Überschreiten, kein Trigger
innerhalb einer Schwelle, kein Trigger bei einem Sprung, und ein Rest kürzer
als eine Minute.

## Runde 9: Lautstaerke und Zeitansage-Takt (2026-10-20)

Zwei Nutzerbefunde: „der Countdown ist nicht laut genug, obwohl er auf 100 %
steht" und „der 10-Sekunden-Countdown ist ein wenig zu schnell, das GOO kommt
nicht auf 0".

### Befund 1: Der Countdown war nicht laut genug

| Messung | Wert |
|---|---|
| Peak der drei Dateien | -2,8 / -3,2 / -1,7 dBFS — die Dateien sind fast voll |
| Media-Lautstaerke / Wecker-Lautstaerke | 5 von 15 / **7 von 15** |
| App-Regler | 1,0 (100 %) |
| `LoudnessEnhancer` auf dem Geraet | vorhanden: Effect-Chain zeigt „Loudness Enhancer / The Android Open Source Project" an der App-Session |

Der App-Regler kann nur **innerhalb** des System-Stream-Pegels skalieren
(`MediaPlayer.setVolume` ist auf 1,0 gedeckelt). Bei 7 von 15 Weckerpegel
war 100 % app-intern also rund 47 % des moeglichen Pegels — und die Music
(dann mit Spotify im Fokus) verdeckt das.

**Korrektur:** Der Player bekommt jetzt eine `LoudnessEnhancer`-Stufe
(+600 mB, 6 dB) hinter der Audiokette. Das ist die Plattform-Option
fuer genau diesen Fall und aendert die Systemeinstellungen nicht. Zusaetzlich
zeigt die App jetzt den echten Limitierer an: „Weckerlautstaerke des Handys:
7 von 15 — der App-Regler skaliert nur innerhalb dieses Werts."

**Nebenbefund:** Der Fokus-Request benutzte die Alarm-Attribute und wurde
vom System **nicht** in den Fokus-Stack uebernommen — das Ducking war damit
ein toter Schalter. Der Request nutzt jetzt `USAGE_MEDIA`; die Wiedergabe
behaelt ihre Alarm-Attribute und die Kopfhoerer-Route. Da der Schalter beim
Nutzer aus ist, wird seine Musik nicht leiser (so gewuenscht).

### Befund 2: Der 10-Sekunden-Countdown kam zu frueh

Hüllkurve der Datei (25-ms-Fenster, 12 % der Spitze): **elf** Segmente —
„10" (0,05 s) … „1" (7,27 s) und „GO" (8,10–8,82 s) — danach 3,2 s
Stille. Die Datei ist 12,04 s lang, gesprochen wird aber nur bis 8,82 s.

Bei Normalgeschwindigkeit sagt das „GO" also, **wenn die Anzeige noch ~1,9 s
zeigt** — es kam rund 1,2 s zu frueh an. Die Datei ist im Schnitt ~0,75 s pro
Zahl gepackt, der Countdown braucht 1,0 s pro Zahl.

**Korrektur:** Die Datei laeuft mit Faktor **0,81** (`PlaybackParams` — der
Ton bleibt unveraendert). Damit landen die Zahlen auf ihrer Sekunde („10" bei
9,94 s, „9" bei 9,01 s, „1" bei 1,03 s) und das „GO" beginnt genau bei 0.
Auf dem Geraet gemessen: der Player laeuft 13,3+ s statt 12,0 s, die
Ansagen feuern bei 60 s / 30 s / 10 s Anzeigewert.

### Regressionstests

`SoundAnnouncementTest` deckt die Schwellen ab; die Taktkorrektur selbst ist
eine Zahl im Code (mit der begruendenden Messung im Kommentar) und wurde
gegen die echte Datei auf dem Geraet verifiziert.

## Runde 10: Die Notification (2026-10-20)

Zwei Nutzerwünsche: die verbleibende Zeit ohne Ausklappen sehen und im
Trainingslog Gewicht und Wiederholungen direkt in der Notification eintragen
und den Countdown von dort starten.

### Befund 1: Die Restzeit war versteckt

Die Notification zeigte im Titel „Set 1 · 90 s" und im Text die Restzeit. Auf
dem Geraet ist der Text die erste Zeile, die gekuerzt oder ausgeblendet wird —
der Countdown war also nur nach dem Ausklappen sichtbar.

**Korrektur:** Die Restzeit ist jetzt der **Titel** („1:28"), der Text nennt den
Kontext („Ruhe · Bankdruecken · Set 1 von 3"). Das ist die Zeile, die Android
prominent zeigt und die nie verschwindet. Der Fortschrittsbalken (Live Update)
bleibt darunter.

### Befund 2: Kein Loggen aus der Notification

Im Arbeits-Status (WORK) zeigte die Notification nur die Transportaktionen
(Start / Skip / Naechster Satz) — die Werte fuer Gewicht und Wiederholungen
konnten nur auf dem Bildschirm gesetzt werden.

**Korrektur:** Drei Aktionen im Arbeits-Status:

| Aktion | Typ | Wirkung |
|---|---|---|
| Gewicht | Inline-Eingabe (`RemoteInput`), vorbefuellt mit dem letzten Gewicht | setzt den Wert fuer den naechsten Satz |
| Wdh | Inline-Eingabe, vorbefuellt mit den letzten Wdh | setzt die Wiederholungen |
| Satz loggen | Broadcast | loggt den Satz mit den Werten und startet die Pause |

Die Werte liegen im `TimerState` (das ist die einzige app-weite Quelle, aus
der die Notification liest), die Session publiziert sie dorthin. Der
„Satz loggen"-Knopf laeuft ueber `TrainingListener` zurueck zum
Session-Controller — der kennt die Session-Semantik (Uebung, Satzzaehler, PR).

Der PendingIntent der beiden Eingabefelder ist bewusst **mutable**: das System
trägt den getippten Text in die Intent-Extras ein, ein immutables
PendingIntent wuerde ihn verwerfen. Der Receiver ist nicht exportiert.

### Messung auf dem Geraet

| Zustand | Titel | Text | Aktionen |
|---|---|---|---|
| Arbeits-Status | `tedt` | `Set 1/3 · Gewicht und Wdh eintragen` | Gewicht, Wdh, Satz loggen |
| Countdown | `1:28` → `1:23` | `Ruhe · tedt · Set 1 von 3` | Pause, Skip, Naechster Satz |
| Ueberzeit | `+0:12` | `Ueberzeit · tedt · Set 1 von 3` | wie Countdown |

### Regressionstests

`TimerNotificationBuilderTest`: die Restzeit ist der Titel (der Kern der
Anforderung), der Kontext steht im Text, der Arbeits-Status nennt die
Uebung im Titel und bietet drei Aktionen mit zwei Inline-Feldern, der
Countdown behaelt die Transportaktionen, die Ueberzeit zeigt das Plus.

## Gesamtergebnis

- Korrigierte Funde: 22 von 23. Der offene Punkt ist kein Code-Fehler, sondern die menschliche UAT-Freigabe.
- Aktiver Nav-Zustand entspricht jetzt der Nothing-Reservierung (weisses Signal, kein Rot) und dem Nutzerentscheid (Icon-only).
- Die Review bleibt eine direkte Source-/Contract-Pruefung des Hauptagenten; die unabhaengige Variante scheiterte am Azure-Providerfehler und ist keine Freigabe.

| Linse | Spezifischer Check / Ergebnis |
|---|---|
| 1 Dateien/Vollständigkeit | Vollständiger Git-Diff gegen cb43fe7: alle Remap-Ziele und Test-Source-Set enthalten; keine unbekannten Dateien gelöscht. |
| 2 Einzelitems | Alle label/action-Aufrufe sowie caption, Farben und Selected-Branches gescannt. Kandidaten PR, numerische Presets und upstream-uppercase targetLabel sind korrekt. |
| 3 Kategorien | Source-/Eliminierungs-/Font-/Kontrast-/Build-/Unit-/Lint-Gates getrennt von Runtime und menschlicher UAT; keine Testkategorie als Ersatz für eine andere ausgegeben. |
| 4 Cleanup/Performance | Keine neuen Timer, Listener oder Ressourcen-Lifecycles; bestehende Animationen unverändert. Emulator-Kaltstart-ANR als R17-20 untersucht, nicht weginterpretiert. |
| 5 Verträge | M3-15-Rollen + Custom-Tokens konsistent; bestehende public Composable-Signaturen erhalten. Keine Client/Server-Schnittstelle vorhanden/geändert. |
| 6 Plattformpfade | Dark/Light-Selected-Tests grün; Bühne weiter dark; API-33-Glasimplementierung und Fallback unverändert; Font-XML-API-Warnung behoben. |
| 7 Fehler/Offline | Fehlertext lesbar + rote Border, Destructive-2-Tap erhalten; Fonts lokal, Manifest weiterhin ohne INTERNET. |
| 8 Zustände | WORK/REST/Paused/Overtime/DONE sowie Dock minimieren/fortsetzen beibehalten; Overtime-Farbe und neutraler DONE-PR-Dekor geprüft. |
| 9 Interaktion/A11y | Back-/Click-/Picker-/Stepper-Handler im Diff unverändert; 48-dp-Gates und Light/Dark × 100/200-%-Galerie grün; rote 13-sp-Bold-Textabweichung ausdrücklich kein AA-Pass. |
| 10 Infrastruktur | Manifest, Gradle, Launch-Themes, Farben und Font-XMLs gelesen; Konfiguration unverändert außer geplantem OLED-Farbwert und Font-Ressourcen. Globale GSD-Installation nicht verändert. |
| 11 Sicherheit | Keine neuen Secrets, Berechtigungen oder Netzwerkflächen; keine Credentials in Review-Artefakten. Notification ausschließlich Weiß-Akzent. |
| 12 Daten | Datenlayer, Recorder, TimerEngine, MotionDetector, TimerService und training-core unverändert im Scope-Diff; bestehende DAOs/Migrations-/Controller-Tests grün. |
| 13 Bestehende Qualität | Neue Textfarbtests lesen tatsächliche gerenderte TextLayoutResults; Fonttest prüft Ressource, Weight und Achse; M3-Test deckt alle 15 Rollen ab, aber keine Jitter-UAT. |
| 14 Konsistenz | 11 Typo-Rollen, 5 TTF + 3 XML, 22 TODO-NOTHING-19, 12 Glas-Aufrufe + Definition in 10 Dateien nachgemessen. STATE/ROADMAP und Checkpoint-Protokoll werden auf tatsächlichen Stand gebracht. |

## Noch offene Verifikation

- Alle 14 Linsen gegen den Live-Diff und die Phasengrenzen abschliessen.
- Eliminierungs-, Font-, Glas- und Scope-Scans nach letztem Fix.
- Finale Build-/Test-/Lint-Kette.
- Menschliche Dark-/Countdown-Jitter-/Overtime-/Zero-Tap-UAT.

Die UAT ist eine verbleibende Abhaengigkeit, kein vom Source-Review beweisbarer Pass.
