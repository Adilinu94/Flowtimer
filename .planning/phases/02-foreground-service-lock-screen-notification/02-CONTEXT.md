# Phase 2: Foreground Service & Lock-Screen-Notification - Context

**Gathered:** 2026-08-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Der Timer wird aus dem Activity/ViewModel in einen **Foreground Service** verlagert, sodass er mit ausgeschaltetem Screen und in der Tasche korrekt weiterläuft. Er ist als **Lock-Screen-Notification mit Chronometer** sichtbar und dort per **Action-Buttons** steuerbar. Bei Ablauf der Rest-Zeit gibt es **Vibration + Chime** (ausschließlich über Bluetooth-Kopfhörer). Kein Session-Ende-Flow (Phase 3), keine Motion-Erkennung (Phase 3), kein Preset-Wechsel aus der Notification.

Requirements: TIMER-02, NOTIF-01, NOTIF-02, FEEDBACK-01.

</domain>

<decisions>
## Implementation Decisions

### Notification-Lifecycle (Service & Notification)
- **D-20:** Notification + Foreground Service erscheinen ab dem **ersten Timer-Start** dauerhaft und bleiben auch bei Pause/Reset sichtbar — der Nutzer kann jederzeit vom Sperrbildschirm weitermachen. Trigger = erster Start (nicht „Nächster Satz"/„Skip" im Idle-Zustand).
- **D-21:** Die Notification ist **wegwischbar UND** verschwindet automatisch nach **~10 Minuten Leerlauf** (Timer nicht am Laufen). Nach dem Auto-Dismiss erscheint sie beim nächsten Start wieder.
- **D-22:** Bei Ablauf der Rest-Zeit (Start der Overtime) gibt es **nur Ton + Vibration** — kein Heads-up, kein Aufwecken des Screens.
- **D-23:** App aus dem App-Switcher (Recents) wegwischen → der Timer läuft im Foreground Service **weiter**.
- **D-24:** Notification während eines laufenden Timers wegwischen → der Timer läuft **weiter**; die Notification kehrt beim nächsten Zustandswechsel zurück.
- **D-25:** Notification-Berechtigung verweigert (Android 13+, POST_NOTIFICATIONS) → Timer läuft **trotzdem weiter** (nur in der App sichtbar), beim Öffnen erscheint ein dezenter Hinweis auf die fehlende Berechtigung.
- **D-26:** Der Countdown ist auf dem Sperrbildschirm **immer sichtbar** — auch wenn das Gerät „Benachrichtigungen auf Sperrbildschirm ausblenden" eingestellt hat (Channel mit hoher Priorität + öffentlicher Sperrbildschirm-Sichtbarkeit).
- **D-27:** Ein **Geräte-Neustart** stellt den Timer-Zustand **nicht** wieder her — die App startet frisch (kein Persistieren über Neustarts hinweg im MVP).

### Chime & Vibration (FEEDBACK-01)
- **D-28:** Der Sound ist **nutzer-wählbar**: System-Klingeltöne/-Notification-Sounds **plus eigene Sounds einpflegbar** (Custom-Import).
- **D-29:** Die Sound-Auswahl erfolgt über einen **In-App-Picker** — kleiner Einstellungs-Zugang (z. B. Zahnrad) auf dem Timer-Screen öffnet den Picker (System-Klingeltöne + eigener Sound-Import).
- **D-30:** Das Signal ertönt **einmal** (kein Wiederholen bis zur Quittierung).
- **D-31:** Der Ton wird **ausschließlich über Bluetooth-Kopfhörer** ausgegeben — **nie über den Handylautsprecher** — und ertönt **auch bei Stumm/Do-Not-Disturb**.
- **D-32:** Sind **keine Bluetooth-Kopfhörer verbunden**, gibt es beim Ablauf **nur Vibration, keinen Ton** (strikt: nie Lautsprecher).
- **D-33:** Die Vibration ist **lang anhaltend** (anhaltendes Vibrieren, ~1 Sekunde).

### Notification-Action-Buttons (NOTIF-02)
- **D-34:** **3 Action-Buttons + Tap**: Pause/Start (kontextuell), Skip, Nächster Satz in der Notification; **Reset nur in der App**; Antippen der Notification öffnet die App. (MediaStyle wurde verworfen.)
- **D-35:** Der primäre Button ist **kontextuell** — zeigt „Pause" wenn der Timer läuft, „Start/Weiter" wenn pausiert oder bereit.

### Notification-Inhalt (NOTIF-01)
- **D-36:** Titel **„Set N · X s"** (Set-Nummer + aktives Preset) + Countdown als Chronometer — entspricht dem App-Screen (D-18).
- **D-37:** Bei Ablauf wechselt die Notification auf die **Overtime-Anzeige „+0:07"** (Lime hervorgehoben), konsistent mit D-05 und dem Screen.

### Claude's Discretion
- Service-Architektur (gebundener/ungebundener Service, StateFlow-Sync Service↔UI, ForegroundServiceType), exakte BT-Erkennung (A2DP/`AudioManager`), Notification-Channel-Definition, Audio-API für den Chime, Wake-Lock/Doze-Handling, POST_NOTIFICATIONS-Runtime-Request.
- Umsetzung des In-App-Sound-Pickers (RingtoneManager vs. eigener Datei-Picker für Custom-Sounds).
- Ob der Zahnrad-Zugang ein eigener kleiner Screen oder ein Dialog ist.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Design
- `design/BRAND-SYSTEM.md` — Verbindliches Brand- & UI-Design-System (Farben: Primary Black `#0D0D0D`, Signature Lime `#DFFF2F`; Typografie Raleway; Radius/Spacing). Grundlage für Notification-Optik und Sound-Picker-UI.
- `INFO.txt` — Feature-Beschreibung der iOS-Referenz-App (Lock Screen / Dynamic Island, Pause/Reset/Skip/Next-Set, Haptics & Chime).

### Planning & Requirements
- `.planning/PROJECT.md` — Projekt-Kontext, Constraints (Foreground Service ist Pflicht), Key Decisions.
- `.planning/REQUIREMENTS.md` — REQ-IDs dieser Phase: TIMER-02, NOTIF-01, NOTIF-02, FEEDBACK-01.
- `.planning/ROADMAP.md` § Phase 2 — Goal + Success Criteria.

### Prior Phase
- `.planning/phases/01-app-grundger-st-manueller-timer/01-CONTEXT.md` — Gelockte Entscheidungen D-01..D-19 (Timer-Verhalten D-05..D-08, Presets D-09..D-11, Design D-12..D-19).
- `.planning/phases/01-app-grundger-st-manueller-timer/01-RESEARCH.md` — Prior-Research (Timer-State-Architektur, DataStore, manuelle DI, `delay()`-Drift-Hinweis für exakte Zeiterfassung).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/com/flowtimer/app/ui/theme/` — `FlowtimerColors` (SignatureLime `#DFFF2F`, PrimaryBlack `#0D0D0D`), `FlowtimerTypography` (Raleway), `FlowtimerTheme`. Für Notification-Farben (Lime-Overtime) und Picker-UI wiederverwendbar.
- `app/src/main/java/com/flowtimer/app/ui/components/` — `CountdownRing`, `PrimaryButton`, `GhostButton`, `PresetSelector`. Pill-Shape/Radien aus dem Brand-System.
- `app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt` — DataStore-Persistenz für das gewählte Preset (Muster für ggf. Sound-Präferenz-Persistenz).

### Established Patterns
- Manuelle DI ohne Hilt: `FlowtimerApp` hält Singletons (`timerPreferences`), `TimerViewModelFactory` injiziert sie. Ein Service muss Zugriff auf die gleichen Abhängigkeiten erhalten.
- Single Activity (`MainActivity`) + `TimerScreen` als einziger Screen; Portrait-Lock in der `AndroidManifest.xml`.
- `TimerUiState` mit `TimerPhase { Idle, Running, Paused, Overtime }`, `remainingSeconds`, `overtimeSeconds`, `selectedPreset`, `currentSet`.

### Integration Points
- **Zentrale Umbaustelle:** Die Timer-Logik liegt aktuell im UI-gebundenen `TimerViewModel` (`viewModelScope` + `delay(1000L)`). Phase 2 muss den **autoritativen Timer-State in den Foreground Service** verlagern; `TimerScreen`/`TimerViewModel` binden dann an den Service-State (z. B. über einen geteilten `StateFlow`), statt den Countdown selbst zu treiben.
- `AndroidManifest.xml` hat **noch keinen `<service>`** — Foreground Service + Permission (`FOREGROUND_SERVICE`, ggf. `FOREGROUND_SERVICE_SPECIAL_USE`/`..._MEDIA_PLAYBACK` o. ä.) sowie POST_NOTIFICATIONS müssen ergänzt werden.
- `delay()`-Drift (aus 01-RESEARCH): Für den Hintergrund-Countdown sollte eine absolute Zeitreferenz (`System.currentTimeMillis()` / `elapsedRealtime()`) statt reinem `delay` genutzt werden.

</code_context>

<specifics>
## Specific Ideas

- **„Ton nur über Bluetooth, nie über Lautsprecher"** ist eine bewusste, strikte Vorgabe des Nutzers — der Researcher muss die technische Machbarkeit und die BT-A2DP-Erkennung sauber prüfen; ohne BT nur Vibration.
- Nutzer wählt den Sound selbst (System-Klingeltöne + eigene Sounds) — kein fester, vorgegebener Chime-Sound.
- **MediaStyle-Notification wurde explizit verworfen** — stattdessen 3 Buttons + Tap.

</specifics>

<deferred>
## Deferred Ideas

- **Preset-Wechsel direkt aus der Notification** — nicht in NOTIF-02 enthalten; mögliche spätere Erweiterung (Roadmap-Backlog).
- **Session-Ende-Flow („Workout beenden")** und Set-Zähler-Reset → APP-02, Phase 3.
- **Timer-Zustand über Geräte-Neustart persistieren** → bewusst aus MVP herausgehalten (D-27).

</deferred>

---

*Phase: 2-Foreground Service & Lock-Screen-Notification*
*Context gathered: 2026-08-15*
