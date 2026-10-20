---
phase: 17-nothing-dark-contract-fonts
plan: 06
subsystem: ui
tags: [compose, nothing-dark, gates, uat-checkpoint, nav-icon-only]
requires:
  - phase: 17-05
    provides: "Elf Rest-Screens auf Nothing-Tokens"
provides:
  - "Gate-Protokoll mit gemessenen Werten (Eliminierung, Build, Test, Lint)"
  - "Glas-Audit-Tabelle fuer Phase 20"
  - "Bottom-Nav auf Icon-only (Nutzerentscheid 2026-10-19) mit vier neu gezeichneten Tab-Glyphen"
  - "Offener menschlicher UAT-Checkpoint (Zero-Tap, Overtime, Countdown)"
affects: [phase-18, phase-19, phase-20, phase-21]
tech-stack:
  added: []
  patterns: [Eliminations-Gates als Token-Gate, Icon-only-Nav mit Accessibility-Namen, Geraete-UAT auf echtem Geraet]
key-files:
  created:
    - app/src/test/java/com/flowtimer/app/ui/NavItemSemanticsTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/AdaptiveScaffold.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerSize.kt
    - app/src/main/res/drawable/ic_tab_home.xml
    - app/src/main/res/drawable/ic_tab_exercises.xml
    - app/src/main/res/drawable/ic_tab_build.xml
    - app/src/main/res/drawable/ic_tab_progress.xml
key-decisions:
  - "Bottom-Nav ohne Textzeile: Label-Rolle (83,7 dp) passte nicht in die 72-dp-Spalte, 'Fortschritt' wurde mitten im Wort abgeschnitten"
  - "Tab-Namen bleiben als Accessibility-Beschriftung des fokussierbaren Knotens erhalten"
  - "Auswahl-Zustand als weisser Dot (40 dp) hinter dem Glyphen statt gefuelltem Block"
  - "Emulator-ANR als Umgebungsproblem eingeordnet, nicht als App-Regression (Geraetelauf: 1,2-1,7 s Kaltstart, 0 ANR)"
patterns-established:
  - "Geraetepruefung auf echtem Geraet schlaegt Emulator-ANR-Diagnose, wenn der Host unter Speicherdruck steht"
requirements-completed: [ND-DARK-01, ND-DARK-02, ND-DARK-03, ND-DARK-04, ND-TYPE-01, ND-TYPE-02, ND-TYPE-03, ND-TYPE-04]
duration: multi-session
completed: 2026-10-19
---

# Phase 17 Plan 06: Abschluss, Gates und Gerätebefund

**Eliminations-, Build-, Test- und Lint-Gates sind grün und protokolliert. Der Bottom-Nav wurde auf Icon-only umgestellt, weil das Label-Contract den deutschen Tab-Namen nicht darstellbar machte. Die menschliche UAT-Freigabe steht aus — Phase 17 ist damit noch nicht abgeschlossen.**

## Accomplishments

- Vier Eliminierungs-Gates gemessen und protokolliert (Satoshi 0, Lime 1 dokumentierte Ausnahme, Gradient 0, tnum 0).
- Glas-Inventar gegen die Baseline `cb43fe7` geprüft: 12 Textvorkommen in 10 Dateien (11 Aufrufe + 1 Definition) — eine Verwendung weniger als die Baseline `cb43fe7`: der Glaskreis hinter dem Einstellen-Symbol auf dem Home-Screen ist mit dem Nutzerentscheid (Zahnrad ohne Kreis) entfallen. Keine neue Verwendung.
- `GlassSurface.kt` bekam ausschließlich die ND-GLASS-02-Ziel-Token-Deklaration im KDoc; Signatur und Verhalten unangetastet.
- Build-/Test-/Lint-Kette grün; Testzahl und Lint-Warnzahl gemessen und festgehalten.
- Bottom-Nav auf Icon-only umgestellt (Nutzerentscheid 2026-10-19) inkl. vier neu gezeichneten Tab-Glyphen und weißem Auswahl-Dot.
- Emulator-ANR als Umgebungsproblem eingeordnet und auf dem echten Gerät gegengeprüft.

## Gate-Protokoll (gemessen 2026-10-19)

### Eliminierungs-Gates

| Gate | Muster | Erwartung | Gemessen | Status |
|---|---|---|---|---|
| Satoshi | `Satoshi\|satoshi` | 0 | 0 | PASS |
| Lime | `AccentLime\|LimeSoft\|LimeSofter\|D8FF3E\|DFFE24\|ACCENT_LIME` | 1 (dokumentierte Ausnahme) | 1 — `res/drawable/ic_launcher_foreground.xml:15` | PASS |
| Gradient | `GradientLime\|GradientBlue\|RuntimeShader\|AMBIENT_GRADIENT` | 0 | 0 | PASS |
| tnum | `tnum` | 0 | 0 | PASS |

Die einzige Lime-Ausnahme ist das Launcher-Icon (`#DFFE24`), das als Light-Asset mit dem Light-Pass in Phase 21 neu gezeichnet wird. Kein UI-Code ist betroffen.

### Build / Test / Lint

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Build | `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL |
| Tests | `.\gradlew.bat :app:testDebugUnitTest :training-core:test` | 132 App-Tests + 46 Core-Tests grün, 0 Fehler, 0 übersprungen |
| Lint | `.\gradlew.bat :app:lintDebug` | 0 Errors, 16 Warnungen (Gradle-/Versions-Hinweise + 3 ungenutzte Family-XMLs, alle vorbestehend) |

Die 132 App-Tests umfassen 4 neue Tests in `NavItemSemanticsTest.kt` (Accessibility-Name, Selected-State, Klickaktion, kein sichtbarer Tab-Text), 4 neue Tests in `StressFixesTest.kt` (deutsches Muskel-Label, unbekannter Key bleibt stehen, Workout-Plural passt zur Zahl, Standard-Rest ist im Preset-Angebot) sowie die neuen M3-Typografie-, Signal-Textfarben- und Doto-Achsen-Tests aus der Review-Runde.

### Glas-Audit (Übergabe an Phase 20)

11 Aufrufe + 1 Definition (gegenüber `cb43fe7` eine Verwendung weniger, siehe oben):

| Stelle | Schicht | Phase-20-Einordnung |
|---|---|---|
| `AppTab.kt` (Bottom-Nav) | Nav-Layer | behalten mit Ziel-Tokens |
| `AdaptiveScaffold.kt` (Nav-Rail) | Nav-Layer | behalten mit Ziel-Tokens |
| `ActiveSessionDock.kt` (Dock) | Nav-Layer | behalten mit Ziel-Tokens |
| `SessionScreen.kt` × 3 | Content | umstellen auf Surface + Border |
| `HomeScreen.kt` × 1 (HeroCard) | Content | umstellen |
| `WeekStrip.kt` | Content | umstellen |
| `DashboardSection.kt` | Content | umstellen |
| `OnboardingScreen.kt` | Overlay | Phase 20 entscheidet (Surface + Border) |
| `GlassIconButton.kt` | Komponente | folgt je Verwendungskontext |
| `GlassSurface.kt` (Definition) | Bibliothek | Ziel-KDoc in Phase 17 deklariert, Umbau Phase 20 |

**Ziel-Tokens (ND-GLASS-02, nur deklariert):** Tint `Surface #111111` @ 0.72 (identisch zum API-<33-Fallback), Haarlinie `BorderVisible`, Blur 10 dp bleibt, Vibrancy und Lens entfallen — flach und monochrom.

## Gerätebefund: Emulator-ANR ist ein Umgebungsproblem

Auf dem Emulator (API 36.1, x86_64, 2 GB RAM) traten während der Abschlussprüfung drei ANRs auf (`Input dispatching timed out … Waited 5015 ms`). Die gesicherten Traces zeigen:

- Der Haupt-Thread stand in `DisplayEventReceiver.getLatestVsyncEventData` bzw. in einem Compose-Layout-Pass — **kein** App-Deadlock, kein blockierter Mutex.
- Die CPU-Last lag laut Trace-Anteil überwiegend bei `system_server` (62 %) und `graphics.composer` (58 % kernel), der Host hatte nur ~3 GB freien RAM, während mehrere Gradle-Daemons liefen.
- Der Emulator-Dump zeigte `Foreground: No` für den zweiten ANR — die App war nicht einmal im Vordergrund.

Gegenprobe auf dem **echten Gerät** (Xiaomi 21081111RG, Android 14): Kaltstart 1,2–1,7 s, wiederholt ohne ANR, ohne Crash, Dark-Kaltstart ohne hellen Frame. Der Emulator-Befund wird deshalb als **Umgebungs-/Host-Druckproblem eingestuft, nicht als App-Regression** — mit dem ausdrücklichen Vorbehalt, dass ein Emulator-ANR unter Last nicht vollständig ausgeschlossen ist. Er belegt weder einen Fehler in der App noch dessen Abwesenheit.

## Bottom-Nav: Icon-only (Nutzerentscheid 2026-10-19)

Der Nutzer hat die Entfernung der Tab-Namen angeordnet. Technischer Anlass: „Fortschritt" braucht in der Label-Rolle (Space Mono Bold 11 sp + 0,88 sp Tracking) 83,7 dp, die Spalte bietet 72 dp — auf dem Gerät wurde der Name mitten im Wort abgeschnitten („FORTSCHRI"). Ein sichtbarer Tab-Text war mit dem Label-Contract nicht darstellbar.

| Element | Umsetzung |
|---|---|
| Auswahl | Weißer Dot (40 dp, `navIndicator`) hinter dem aktiven Glyphen, Glyphe schwarz. Statt gefülltem Block und Textzeile. |
| Inaktiv | Glyphe `TextSecondary`, kein Hintergrund. |
| Namen | Nur noch als `contentDescription` des fokussierbaren Tab-Knotens — die Tabs sind für TalkBack nicht stumm. |
| Glyphen | Haus / Hantel / Planzeilen+Plus / Balkendiagramm, je 24 dp, 2 dp Stroke, runde Enden, kein Fill. |
| Rail | Identische Anatomie und identischer Dot, damit beide Layouts nicht auseinanderlaufen. |
| Tab-Anzahl | Unverändert 4. |

Vertrag, UI-SPEC und Review sind entsprechend aktualisiert; `17-UI-SPEC.md` enthält die neue Sektion „Bottom-Nav: Icon-only".

## Deviations / Issues

- **Emulator-ANR** (s.o.): eingeordnet als Umgebungsproblem, nicht spekulativ im Code „gefixt“.
- **`NavItem` ist `internal` statt `private`**, damit der neue Semantik-Test die echte Komponente prüft statt einer Nachbildung.
- **Unabhängige Review** brach mit einem Providerfehler ab (Azure-Ressource der Session stimmt nicht überein). Die Review-Runde 1–4 in `17-REVIEW.md` ist eine direkte Source-/Contract-Prüfung des Hauptagenten und **keine unabhängige Freigabe**.
- Messkorrekturen aus der Review-Runde (Doto-Achsenbereich, Kontrastwerte, Rollen- und Glas-Zählung) sind in `17-UI-SPEC.md` und den Summaries 02–04 nachgezogen; die Design-Werte selbst wurden nicht verschoben.

## Threat-Modell-Abdeckung

- T-17-01 (M3-Mapping): Mapping 1:1 aus dem UI-SPEC; Kontrasttabelle nachgemessen und korrigiert.
- T-17-03 (Font-Tampering): OFL-Quellen, `doto_variable.ttf` wght 100–900 mit explizit gepinnten 500/600-Achsen, Regressionstest vorhanden.
- T-17-09 (Nav-/Touch-Logik): Navigation und Handler unverändert; Touch-Area bleibt 72 × 48 dp, Name nur als Semantik.
- T-17-11 (Lime-Ausnahme): dokumentiert, Phase 21.
- T-17-12 (Gate-Protokoll): alle Gate-Befehle mit gemessenen Werten in diesem Dokument.
- T-17-SC (Dependencies): keine neue Dependency, keine neue Permission, kein INTERNET.

## Geraete-Stresstest (2026-10-20, Xiaomi 21081111RG / Android 14)

Auftragsgemaess wurde der **Aufheben-/Ablegen-Sensorpfad nicht getestet**
(die Frage, ob die Funktion ueberhaupt bleiben soll, ist offen). Alles
andere lief auf dem echten Geraet.

### Getestet (bestanden)

| Bereich | Ergebnis |
|---|---|
| Kaltstart | 1,0-1,6 s, kein ANR, kein Crash, Dark-Kaltstart ohne hellen Frame |
| Home | Header, Hero, Streak/Woche, Stats, Uebungsliste, Muskelgruppen |
| Einstellungen | Rest-Start, Bewegungserkennung, Mindest-Satzdauer, Auto-Modus, Sound, Lautstaerke, Ducking, Vibration (inkl. Testknopf), Dark Mode, Datenbereich (nicht ausgeloest) |
| Uebungen | Suche, Muskel-Filter, Detail, Anlegen, Loeschen mit Dialog |
| Bauen | Plan, Sattzahl, Reihenfolge, Picker (Mehrfachauswahl), Start |
| Session | Buehne, Gewicht/Wdh, Prefill aus dem letzten Satz, Satz loggen, Rest-Countdown, Presets, Transportaktionen, Zusammenfassung |
| Dock / Shell | Dock sichtbar, WEITER/ENDE, Ende mit Rueckfrage |
| Notification | Foreground-Service laeuft, Titel „Set 1 · 90 s", drei Aktionen (Start/Skip/Naechster Satz) |
| Hintergrund / Rotation | Home-Dr��ck + Return: Session intakt; Hoch-/Querformat: Zustand intakt |
| Verlauf | Zeitfenster-Chips, Suche, PR-Liste mit e1RM, Session-Detail, Loeschen per Langdruck |
| Light/Dark | beide Modi rendern, Selected/Primary lesbar |

### Gefunden und behoben (11 Funde, siehe `17-REVIEW.md` Runde 6)

- Muskel-Filter-Chips zeigten englische Speicher-Keys (`CHEST`) neben deutschen
  Zeilen darunter.
- Der Standard-Rest (90 s) fehlte in der Preset-Liste — die Leiste konnte den
  laufenden Rest nie markieren, waehrend die Notification 90 s ansagte.
- Die Dock-Statuszeile wurde mitten im Wort hart abgeschnitten.
- Eine unterbrochene Session (`RECOVERED`) war im Verlauf nicht als solche
  erkennbar.
- „1 WORKOUTS" — der Stats-Label war ein fester Plural.
- Der Uebungsname wurde im Builder nach einer Zeile abgeschnitten.
- Home: Begruessung entfernt, Datum als Mono-CAPS-Label, Zahnrad ohne Kreis.
- Bottom-Nav: Pill 344 → 248 dp, Glyphen 20 → 28 dp, Auswahl-Dot 40 → 44 dp.

### Offen zur Entscheidung (nicht behoben)

- **Session-Loeschung laesst die Saetze stehen.** `set_logs` haben keine
  Session-Beziehung; die ge logged Saetze bleiben in der Uebungshistorie und
  im PR-Bestand. Einzelsaetze sind nirgends loeschbar. Fix waere eine
  `sessionId`-Spalte (Schema) oder ein Loeschen ueber das Session-Zeitfenster
  — beides fasst das Datenmodell an und ist eine Entscheidung des Nutzers.
- **„ZUM LOESCHEN LANGE DRUECKEN" unter jeder Verlauf-Karte.** Der Hinweis
  macht die Geste auffindbar, kostet aber eine Zeile pro Eintrag.
- **Onboarding** wurde nicht getestet: ein frischer Start loescht die
  Trainingsdaten des Nutzers. Nur im Code gelesen.
- **Tablet-/Rail-Layout**: kein Geraet mit >= 600 dp verfuegbar.

### Pruefgrenzen

- Die Zeitfenster-Filter im Verlauf sind auf dem Geraet nicht unterscheidbar
  (alle Sessions liegen im aktuellen Monat); die Verdrahtung wurde im Code
  geprueft.
- Der Sensorpfad ist auftragsgemaess ausgespart.

## Zeitansage statt „Eigene Datei" (Nutzerentscheid 2026-10-20)

Die Klang-Auswahl hat jetzt zwei Modi: **System-Sound** (gepickter
Systemton) und **Zeitansage**. Die Option „Eigene Datei" ist entfallen.

| Schwelle | Datei | Größe |
|---|---|---|
| 60 s Rest | `res/raw/announce_1min.mp3` | 80 KB |
| 30 s Rest | `res/raw/announce_30s.mp3` | 85 KB |
| 10 s Rest | `res/raw/announce_10s.mp3` | 210 KB |

Die Dateien liegen bei der App, es braucht keine Dateiauswahl und kein Netz.
Die Ansage feuert, wenn der Countdown die Schwelle **überschreitet** — ein
Sprung (Restdauer mitten im Lauf gewechselt) löst nichts aus, sonst würde
ein gekürzter Rest noch „eine Minute" ansagen.

Im Ansage-Modus ersetzt der Countdown ab zehn den Schluss-Signalton (er
zählt bis null); die Vibration bleibt. Im System-Sound-Modus läuft alles wie
bisher.

**Auf dem Gerät verifiziert** (echte Pause mit 90 s): Ansagen bei 59 s, 29 s
und 9 s Restzeit, alle auf `deviceId:48701` = „BT A2DP Out" mit
`USAGE_ALARM` — also über die Bluetooth-Kopfhörer, nicht über den
Handylautsprecher.



## Lautstärke und Takt der Zeitansage (2026-10-20)

Zwei Nutzerbefunde, beide gemessen und behoben:

**Lautstärke.** Der App-Regler kann nur innerhalb des System-Stream-Pegels
skalieren (`MediaPlayer.setVolume` ist auf 1,0 gedeckelt), und der Weckerpegel
des Geräts stand bei 7 von 15. Die Dateien selbst sind mit -1,7 bis -3,2 dBFS
fast voll. Der Player bekommt jetzt eine `LoudnessEnhancer`-Stufe (+6 dB) —
auf dem Gerät als Effect-Chain sichtbar („Loudness Enhancer / The Android Open
Source Project"). Die App zeigt zusätzlich den echten Limitierer an: „Wecker-
lautstärke des Handys: 7 von 15 — der App-Regler skaliert nur innerhalb dieses
Werts."

**Takt.** Die Hüllkurve der 10-Sekunden-Datei zeigt elf Segmente („10" …
„1" plus „GO" von 8,10 bis 8,82 s) und danach 3,2 s Stille. Bei
Normalgeschwindigkeit kam das „GO" also ~1,2 s zu früh. Mit Faktor **0,81**
(`PlaybackParams`, Ton unverändert) landen die Zahlen auf ihrer Sekunde und
das „GO" beginnt genau bei 0 — auf dem Gerät gemessen (Ansagen bei 60 s /
30 s / 10 s Anzeigewert, Player 13,3+ s statt 12,0 s).

**Nebenbefund:** Der Fokus-Request des Signaltons benutzte die Alarm-Attribute
und wurde vom System nicht in den Fokus-Stack übernommen — das Ducking war
ein toter Schalter. Er nutzt jetzt `USAGE_MEDIA`; die Wiedergabe behält ihre
Alarm-Attribute und die Kopfhörer-Route. Da der Schalter beim Nutzer aus
ist, bleibt seine Musik unangetastet.

## Die Notification (2026-10-20)

Zwei Nutzerwünsche, beide umgesetzt und auf dem Gerät gemessen:

**Die Restzeit ohne Ausklappen.** Die Restzeit stand vorher im *Text* der
Notification — auf dem Gerät die erste Zeile, die gekürzt oder ausgeblendet
wird. Jetzt steht sie im **Titel** („1:28"), der Text nennt den Kontext
(„Ruhe · Bankdrücken · Set 1 von 3"), der Fortschrittsbalken bleibt darunter.

**Loggen aus der Notification.** Im Arbeits-Status bietet die Notification
drei Aktionen: „Gewicht" und „Wdh" als Inline-Eingabefelder (vorbefüllt mit
den letzten Werten) und „Satz loggen", das den Satz mit diesen Werten
protokolliert und die Pause startet. Die Werte liegen im `TimerState` — die
einzige app-weite Quelle, aus der die Notification liest; der Session-Controller
publiziert sie dorthin und bekommt den Log-Befehl über `TrainingListener`
zurück.

Gemessen auf dem Gerät:

| Zustand | Titel | Text | Aktionen |
|---|---|---|---|
| Arbeits-Status | `tedt` | `Set 1/3 · Gewicht und Wdh eintragen` | Gewicht, Wdh, Satz loggen |
| Countdown | `1:28` → `1:23` | `Ruhe · tedt · Set 1 von 3` | Pause, Skip, Nächster Satz |

Die automatisierte Kette beweist Abwesenheit (null Lime, null Satoshi, null Gradient, null tnum) und Stabilität (Build, Tests, Lint). Sie beweist **nicht** Anmutung. Es fehlt die menschliche Bestätigung am laufenden Build:

1. **Dark-Kaltstart** — kein heller Frame, alle Screens auf OLED-Schwarz, kein Lime-Pixel.
2. **Fonts** — Rest-Countdown in Doto als Hero, UI-Texte in Space Grotesk, Zahlen/Labels in Space Mono ALL CAPS.
3. **Rot-Regel** — alle vier Tabs im Normalzustand enthalten null Rot; Overtime färbt Numerals und Balken rot.
4. **Countdown-Jitter** — Doto-Ziffern stehen während 60 s breit (kein horizontales Wackeln).
5. **Zero-Tap-Loop** — Ablegen startet den Set, Aufheben startet den Rest automatisch.
6. **Bottom-Nav** — vier Icons unterscheidbar, aktiver Tab am weißen Dot, Trefferflächen ausreichend.
7. **Signalton bei stummem Gerät** — der Ton muss während eines Ruhefensters mit stummem Handy über die Bluetooth-Kopfhörer kommen und darf **nicht** aus dem Handylautsprecher (Gym-Regel).

**Ergebnis: ausstehend.** Wird der Checkpoint nicht bestätigt, bleibt Plan 06 offen und Phase 18 startet nicht.

## Der Signalton: Diagnose auf dem Gerät (2026-10-20)

Nutzer-Meldung: „keine Töne". Der Nutzer fand zuerst selbst die Ursache
(Handy auf Stumm) — die Messung auf dem Gerät fand drei weitere Punkte.

**Was gemessen wurde** (`dumpsys audio`, `dumpsys media.audio_flinger`):

| Sachverhalt | Wert |
|---|---|
| Ausgabegerät des Players (vorher) | `deviceId:48701` = „BT A2DP Out" — die Bluetooth-Kopfhörer |
| Ausgabegerät mit `USAGE_ALARM` ohne Pin | `deviceId:3` = „Speaker" — der Handylautsprecher |
| Ausgabegerät mit `USAGE_ALARM` + Pin | wieder `deviceId:48701` = „BT A2DP Out" |
| Media-Lautstärke / Wecker-Lautstärke | 5 von 15 / 7 von 15 |
| `STREAM_MUSIC` im Stumm-Zustand | `Muted: false` — der Stream war nicht stumm, der Geräte-Ausgang |

**Die drei Befunde und ihre Korrektur:**

1. Der Ton lief auf dem **Medien-Stream**. Auf diesem Gerät schluckt die
   Stummschaltung den kompletten Bluetooth-Ausgang — das Ende einer Pause
   ging in Stille vorbei. Der Ton liegt jetzt auf dem **Wecker-Stream**
   (`USAGE_ALARM`): vom Klingelschalter nicht stummgeschaltet, und er folgt
   der Wecker- statt der Medien-Lautstärke.
2. Mit Wecker-Semantik routet dieses Gerät auf den **Handylautsprecher** —
   das hätte die Gym-Regel gebrochen (der Ton hätte im Laden laut geblöent).
   Der Player wird jetzt per `setPreferredDevice` auf genau die A2DP-Senke
   gepinnt, die die App ohnehin ermittelt. Gemessen wieder „BT A2DP Out".
   Der alte Verdacht gegen `setPreferredDevice` (falsche Senke) ist
   strukturell ausgeschlossen: die Senke wird gezielt gewählt, und SCO ist
   per Definition ausgeschlossen.
3. Der Fallback ohne Ton-Datei (`ToneGenerator`) bleibt auf dem Medien-Stream:
   ein `ToneGenerator` lässt sich nicht auf ein Gerät pinnen, und mit dem
   Wecker-Stream würde er auf dem Lautsprecher landen. Hier hat die
   Gym-Regel Vorrang.

**Dazu ein UX-Fix:** Die App hat nie erklärt, warum sie still bleibt — ein
kaputter Ton und ein absichtliches Schweigen waren nicht unterscheidbar, was
genau die Fehlersuche gekostet hat. Die Einstellungen sagen jetzt live:
„Der Signalton läuft über deine Kopfhörer." bzw. „Kein Ton: keine Kopfhörer
verbunden. Der Lautsprecher bleibt stumm."

## Probe-Daten gelöscht

Auftragsgemäß („waren nur Probe-Daten") wurden die Testdaten über den
eigenen Weg der App entfernt (`Alle Daten löschen` mit Bestätigung):
0 Sessions, 0 session_sets, 0 set_logs, 0 Übungen, 0 Ziele. Die
Einstellungen (Dark Mode, Rest-Start ABLEGEN, Vibrationsdauer 1300 ms,
Signalton „Flute", Lautstärke 100 %) blieben unverändert.

## Next Phase Readiness

- Technisch ist Phase 17 abnahmebereit; es fehlt ausschließlich die menschliche Freigabe.
- Phase 18 (Instrumenten-Stage) startet erst nach dieser Freigabe. Light-Finalisierung bleibt Phase 21, Glas-Umbau bleibt Phase 20.

---
*Phase: 17-nothing-dark-contract-fonts, Plan: 06*
*Gate-Protokoll erstellt: 2026-10-19 — UAT-Freigabe offen*

## Self-Check: TEILWEISE PASSED

- Eliminierungs-Gates mit gemessenen Werten — FOUND
- Build-/Test-/Lint-Kette grün, Zahlen im Gate-Protokoll — FOUND
- Glas-Inventar 11 Aufrufe + 1 Definition (nach dem Nutzerentscheid zum Home-Header) — FOUND
- Bottom-Nav Icon-only auf echtem Gerät verifiziert (Screenshots + Semantik-Dump) — FOUND
- **Menschliche UAT-Freigabe — AUSSTEHEND (Checkpoint nicht bestanden)**
