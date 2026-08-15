# Phase 2: Foreground Service & Lock-Screen-Notification - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-15
**Phase:** 2-Foreground Service & Lock-Screen-Notification
**Areas discussed:** Notification-Lifecycle, Chime & Vibration, Action-Buttons, Notification-Inhalt

---

## Notification-Lifecycle

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Wann erscheint die Notification? | **Ab dem ersten Start dauerhaft** / Nur solange läuft / Immer sobald App offen war | D-20 |
| Wie wird die Notification beendet? | Wegwischen / Automatisch bei Leerlauf / **Beides** | D-21 |
| Bei Ablauf Screen aufwecken/aufpoppen? | **Nur Ton + Vibration** / Heads-up / Screen geht an | D-22 |
| App aus Recents wegwischen? | **Ja, weiterlaufen** / Nein, stoppen | D-23 |
| Leerlauf-Auto-Dismiss nach? | 3 min / 5 min / **~10 min** / Du entscheidest | D-21 |
| Wegwischen während Timer läuft? | **Timer läuft weiter** / Timer stoppt | D-24 |
| Berechtigung verweigert (Android 13+)? | **Timer läuft trotzdem weiter** / Ohne Hinweis / Nutzung blockieren | D-25 |
| Sichtbar trotz „Benachrichtigungen ausblenden"? | **Ja, immer sichtbar** / Geräteeinstellung respektieren | D-26 |
| Geräte-Neustart überleben? | **Nein, frisch starten** / Ja, wiederherstellen | D-27 |

---

## Chime & Vibration

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Welcher Sound? | (Freitext) „Nutzer soll Sound auswählen können (Standard-Klingeltöne) **und eigene Sounds einpflegen** können" | D-28 |
| Wie oft ertönen? | **Einmal** / Wiederholen bis quittiert | D-30 |
| Auch bei Stumm/DND? | (Freitext) „Ja auch auf Stumm, aber WICHTIG: Ton **nur über Bluetooth-Kopfhörer, nie über Handylautsprecher**" | D-31 |
| Vibration? | Kurzes Muster (3 Pulse) / Ein Impuls / **Lang anhaltend** | D-33 |
| Keine BT-Kopfhörer verbunden? | **Nur Vibration, kein Ton** / Lautsprecher als Fallback | D-32 |
| Wo Sound auswählen? | **In-App-Picker** / System-Kanal / Beides | D-29 |

**Notes:** „Ton nur über Bluetooth" ist eine strikte Vorgabe — Researcher muss BT-A2DP-Erkennung und Machbarkeit prüfen; ohne BT nur Vibration.

---

## Action-Buttons

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Wie 4 Aktionen in max. 3 Slots? | **3 Buttons + Tap** / MediaStyle (bis 5) / Zusammenlegen | D-34 |
| Primärer Button kontextuell? | **Ja, kontextuell** / Nein, feste Buttons | D-35 |

**Notes:** Reset nur in der App; Skip + Nächster Satz bleiben getrennte Buttons; MediaStyle verworfen.

---

## Notification-Inhalt

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Was zusätzlich zum Countdown? | **Set + Preset + Countdown** / Nur Countdown / Set + Countdown | D-36 |
| Overtime in der Notification? | **Ja, „+0:07" anzeigen** / Nein, nur bis 0 | D-37 |

---

## Claude's Discretion

Service-Architektur, BT-A2DP-Erkennung, Notification-Channel-Definition, Audio-API für den Chime, Wake-Lock/Doze-Handling, POST_NOTIFICATIONS-Request, Umsetzung des Sound-Pickers (RingtoneManager vs. Datei-Picker), Zahnrad als Screen oder Dialog.

## Deferred Ideas

- Preset-Wechsel direkt aus der Notification (nicht in NOTIF-02).
- Session-Ende-Flow / Set-Zähler-Reset → Phase 3 (APP-02).
- Timer-Zustand über Geräte-Neustart persistieren → aus MVP herausgehalten (D-27).
