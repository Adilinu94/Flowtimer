---
phase: 25-ui-feinschliff-welle-4
plan: 01
subsystem: ui
tags: [compose, robolectric, rest-music, settings, datastore]

requires:
  - phase: 22-rest-musik-fundament
    provides: RestMusicMode, RestMusicSettings mit NO_TRACK/±200 ms, Bibliothek, Strings-Gerüst
  - phase: 24-rest-musik-wiedergabe
    provides: RestMusicUiState mit Off/NoTracks/Playing/NoFit
provides:
  - RestMusicCard (vier Zustaende, Modus-Dialog, Bibliotheks-Sprung) — unverdrahtet
  - RestMusicSettingsContent (Modus-Segmente, fester Song, Latenz-Stepper) — unverdrahtet
  - Bibliotheks-Aktion "Als festen Song setzen" mit AKTIV-Markierung
  - 21 Robolectric-Faelle fuer Karte, Sektion und Bibliotheks-Aktion
affects: [25-02, 26-gear-verify]

tech-stack:
  added: []
  patterns:
    - "Zustandskarte mit fester Zeilenzahl statt AnimatedVisibility, damit Reduced Motion der Ruhezustand ist"
    - "Wert + Callback in der Sektion, Schreibpfad bleibt beim Aufrufer"

key-files:
  created:
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicCard.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicSettingsSection.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicCardUiTest.kt
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicSettingsSectionUiTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/ui/components/SettingsScreen.kt
    - app/src/main/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values-de/strings.xml
    - app/src/test/java/com/flowtimer/app/ui/restmusic/RestMusicLibraryUiTest.kt

key-decisions:
  - "Latenz als ±10-ms-Stepper statt Slider (Bauplan §9.4): 400 ms Reichweite laesst sich nicht auf 10 ms genau treffen"
  - "Sektionszeile heisst 'Gewaehlter Song', nicht 'Fester Song' — der Segment-Knopf darueber traegt den Namen bereits"
  - "Song setzen schaltet den Modus mit; ein gespeicherter Song ohne Moduswechsel haette keine hoerbare Folge"

patterns-established:
  - "RestMusicCard: zwei Textzeilen in jedem Zustand, Badge als Geschwister der gewichteten Spalte -> keine Hoehenaenderung"
  - "RestMusicMode.labelRes() als einzige Label-Quelle fuer Badge, Dialog und Sektion"

requirements-completed: [RM-UI-01, RM-UI-03, RM-UI-04]

duration: 21min
completed: 2026-10-31
---

# Phase 25 Plan 01: Rest-Karte, Settings-Sektion, Bibliotheks-Aktion

**Rest-Karte mit vier Zustaenden und Modus-Dialog, Settings-Sektion mit Modus-Segmenten und ±10-ms-Latenz-Stepper, Bibliotheks-Aktion "Als festen Song setzen" — alle drei unverdrahtet und einzeln belegt.**

## Performance

- **Duration:** 21 min
- **Started:** 2026-10-31T10:45:11+01:00
- **Completed:** 2026-10-31T11:05:45+01:00
- **Tasks:** 5
- **Files modified:** 9

## Accomplishments

- Die Karte zeigt Off/NoTracks/Playing/NoFit mit genau zwei Zeilen und nachweislich identischer Hoehe (vier Karten in einer Column, Hoehen verglichen)
- Langes Druecken oeffnet den Modus-Dialog; "Fester Song" ist ohne gewaehlten Song deaktiviert und nennt den Grund
- Die Settings-Sektion bietet drei Modus-Segmente, den Namen des gewaehlten Songs und einen Latenz-Stepper in 10-ms-Schritten, geklemmt auf ±200 ms
- Ein analysierter Song laesst sich in der Bibliothek als fester Song setzen, wird sofort als AKTIV markiert und schaltet den Modus mit
- Alle neuen Texte stehen in Englisch und Deutsch; `ResourceParityTest` bleibt gruen

## Task Commits

1. **Task 1: RestMusicCard mit Modus-Dialog** — `7b62fb0` (feat)
2. **Task 2: RestMusicSettingsContent mit Latenz-Stepper** — `f60cd26` (feat)
3. **Task 3: Bibliothek — fester Song setzen und markieren** — `8b7958d` (feat)
4. **Task 4: Robolectric-Tests** — `535d320` (test)
5. **Task 5: Wellen-Gate** — kein Commit (reine Verifikation)

## Files Created/Modified

- `ui/restmusic/RestMusicCard.kt` — Karte, Modus-Dialog, `RestMusicMode.labelRes()`
- `ui/restmusic/RestMusicSettingsSection.kt` — `RestMusicSettingsContent` als ColumnScope-Erweiterung
- `ui/components/SettingsScreen.kt` — nur `SettingsActionButton` von `private` auf `internal`
- `ui/restmusic/RestMusicLibraryScreen.kt` — fester Song, AKTIV-Markierung, Moduswechsel
- `res/values/strings.xml`, `res/values-de/strings.xml` — 20 neue Strings plus ein Plural
- `test/.../RestMusicCardUiTest.kt` (9), `RestMusicSettingsSectionUiTest.kt` (9), `RestMusicLibraryUiTest.kt` (+1 = 3)

## Decisions Made

- **Stepper statt Slider:** Bauplan §9.4 nennt einen −200…+200-Slider; ND-SHELL-01 verlangt fuer Zahlenwerte einen `<` Wert `>`-Stepper. Ein 400-ms-Slider mit 3-dp-Daumen trifft keine 10 ms.
- **"Gewaehlter Song" als Zeilenlabel:** Der Segment-Knopf darueber heisst bereits "Fester Song"; identischer Text haette einen Screenreader doppelt lesen lassen und die Testsuche mehrdeutig gemacht.
- **Song setzen schaltet den Modus mit:** Beide Schreibvorgaenge laufen in einer Coroutine, weil die Aktion sonst keine hoerbare Folge haette.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `SettingsActionButton` schon in Task 1 auf `internal` gehoben**
- **Found during:** Task 1 (RestMusicCard mit Modus-Dialog)
- **Issue:** Der Dialog benutzt das Segment-Primitive; solange es `private` war, kompilierte Task 1 nicht.
- **Fix:** Sichtbarkeit in Task 1 geaendert statt in Task 2; der geplante Task-2-Schritt entfaellt damit.
- **Files modified:** `ui/components/SettingsScreen.kt`
- **Verification:** `./gradlew :app:compileDebugKotlin` gruen
- **Committed in:** `7b62fb0`

**2. [Rule 1 - Bug] Sektionszeile hiess wie der Segment-Knopf**
- **Found during:** Task 4 (Tests)
- **Issue:** `rest_music_mode_fixed` = "Fixed song" wurde zweimal gerendert (Segment und Zeilenlabel); `onNodeWithText` haette zwei Treffer gehabt, ein Screenreader zweimal dasselbe gelesen.
- **Fix:** Neuer String `rest_music_fixed_track` ("Chosen song" / "Gewählter Song") fuer die Zeile.
- **Files modified:** `RestMusicSettingsSection.kt`, beide `strings.xml`
- **Verification:** Sektionstests finden "FIXED SONG" jetzt eindeutig
- **Committed in:** `535d320`

**3. [Rule 1 - Bug] DataStore-Polling im Bibliothekstest raste mit dem Schreibvorgang**
- **Found during:** Task 4
- **Issue:** `mode.first()` im `waitUntil`-Praedikat oeffnete die Prefs-Datei, waehrend der zweite `saveMode`-Schreibvorgang sie umbenennen wollte — unter Windows `Unable to rename … preferences_pb.tmp`.
- **Fix:** Ein langlebiger Collector auf `Dispatchers.IO` schreibt den beobachteten Modus in eine `AtomicReference`; der Test pollt nur die Referenz.
- **Files modified:** `RestMusicLibraryUiTest.kt`
- **Verification:** Test 3/3 gruen, kein IO-Fehler mehr
- **Committed in:** `535d320`

---

**Total deviations:** 3 auto-fixed (1 blocking, 2 Bugs)
**Impact on plan:** Alle drei waren noetig fuer Kompilierbarkeit bzw. korrekte Tests. Kein Scope-Zuwachs: keine Verdrahtung in SessionScreen, AppTab oder SettingsOverlay.

## Issues Encountered

- Testaufteilung weicht von der Planung ab: `createComposeRule().setContent` darf pro Test nur einmal laufen, deshalb wurden "Klemmung an beiden Enden" und "fester Song benannt/leer" in je zwei Tests getrennt (9 + 9 statt 8 + 7).
- Der Hoehen-Test vergleicht ueber `onAllNodesWithTag("rest_music_card")` statt ueber eigene Kartentags: der interne Tag der Karte gewinnt gegen einen vom Aufrufer uebergebenen.

## User Setup Required

None — keine externe Konfiguration.

## Next Phase Readiness

- Alle drei Bausteine sind gebaut, getestet und unverdrahtet — genau die Vorbedingung fuer 25-02.
- Offen bleibt alles Geraetespezifische: Schriftgroessen 200 %, echte Touch-Zonen, haptisches Feedback beim langen Druck. Das gehoert in den v4.0-Geraete-UAT.

---
*Phase: 25-ui-feinschliff-welle-4*
*Completed: 2026-10-31*
