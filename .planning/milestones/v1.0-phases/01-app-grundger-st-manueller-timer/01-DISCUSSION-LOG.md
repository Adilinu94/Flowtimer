# Phase 1: App-Grundgerüst & manueller Timer - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-15
**Phase:** 1-App-Grundgerüst & manueller Timer
**Areas discussed:** App-Rahmendaten, Timer-Verhalten, Preset-Handling, UI-Aufbau & Stil

---

## App-Rahmendaten

### minSdk

| Option | Description | Selected |
|--------|-------------|----------|
| API 26 | Größte Gerätabdeckung, Notification-Channels ab API 26 | ✓ |
| API 29+ | Moderne APIs, kleinere Nutzerbasis | |
| API 33+ | Aktuelle Geräte, einfachste Compose-Annahmen | |

**User's choice:** API 26

### Orientierung

| Option | Description | Selected |
|--------|-------------|----------|
| Portrait-Lock | Einhand-App, kein Landscape-Aufwand | ✓ |
| Beide | Layout reagiert auf Rotation | |

**User's choice:** Portrait-Lock

### App-Name/Package

| Option | Description | Selected |
|--------|-------------|----------|
| Flowtimer | Wie iOS-Vorlage, Package com.flowtimer.app | ✓ |
| Anderer Name | Individuell | |

**User's choice:** Flowtimer / com.flowtimer.app

### App-Icon

| Option | Description | Selected |
|--------|-------------|----------|
| Platzhalter | Standard-Icon in Phase 1 | ✓ |
| Simple Custom-Icon | Rot/Timer-Motiv in allen Dichten | |

**User's choice:** Platzhalter

---

## Timer-Verhalten

### Verhalten bei 0 (Phase 1, ohne Sound)

| Option | Description | Selected |
|--------|-------------|----------|
| Stehen bleiben | Bleibt bei 00:00, Overtime ab Phase 3 | |
| Sofort hochzählen | Count-up als Vorbereitung auf Overtime | ✓ |

**User's choice:** Sofort hochzählen (Anzeige "+0:07")

### Skip

| Option | Description | Selected |
|--------|-------------|----------|
| Rest abbrechen | Timer stoppt/resettet, direkt zum nächsten Satz | ✓ |
| Rest neu starten | Verwirft Zeit, startet voll neu | |

**User's choice:** Rest abbrechen

### Nächster Satz / Set-Zähler

| Option | Description | Selected |
|--------|-------------|----------|
| Set-Zähler + Reset | Zählt Sätze mit, resettet Timer auf Preset | ✓ |
| Ohne Zähler | Funktional wie Skip, minimaler | |

**User's choice:** Set-Zähler + Reset

### Pause

| Option | Description | Selected |
|--------|-------------|----------|
| Einfrieren | Resume läuft exakt dort weiter | ✓ |
| Reset bei Pause | Resume startet neu | |

**User's choice:** Einfrieren

---

## Preset-Handling

### Preset-Modell

| Option | Description | Selected |
|--------|-------------|----------|
| Fix + frei | 60/90/120 Schnellauswahl + freier Wert | ✓ |
| Nur fix | Nur drei Fixwerte | |
| Frei verwaltbar | Beliebig viele eigene Presets, editierbar | |

**User's choice:** Fix + frei

### Persistenz

| Option | Description | Selected |
|--------|-------------|----------|
| Speichern | Preferences/DataStore, beim nächsten Workout aktiv | ✓ |
| Nicht speichern | Default nach Neustart | |

**User's choice:** Speichern

### Live-Wechsel

| Option | Description | Selected |
|--------|-------------|----------|
| Sofort übernehmen | Laufender Timer nutzt neue Zeit sofort | ✓ |
| Erst nächster Satz | Laufender Timer unverändert | |

**User's choice:** Sofort übernehmen

---

## UI-Aufbau & Stil

### Stil-Fidelität

| Option | Description | Selected |
|--------|-------------|----------|
| Eng an iOS-Vorlage | Layout/Kreis/Farbwelt aus Screenshots | |
| Frei interpretiert | Nur Farbwelt + Kreis, Android-typisch | |

**User's choice:** Eigene Antwort — Nutzer übergab vollständiges Brand-Design-System (Premium Fitness Tech / Editorial Minimalism, Lime-Akzent #DFFF2F statt Rot, Raleway). Gespeichert unter `design/BRAND-SYSTEM.md`. Ersetzt die Styling-Annahme aus den iOS-Screenshots.

### Screens

| Option | Description | Selected |
|--------|-------------|----------|
| Ein Screen | Nur Timer-Screen, keine Navigation | ✓ |
| Zwei Screens | Timer + Einstellungen | |

**User's choice:** Ein Screen

### Steuerungs-Layout

| Option | Description | Selected |
|--------|-------------|----------|
| Primär + Text | Runde Start/Pause-Taste (Lime), Rest als Text-Buttons | ✓ |
| Vier Icon-Buttons | Alle gleichwertig in einer Reihe | |

**User's choice:** Primär + Text

### Screen-Extras

| Option | Description | Selected |
|--------|-------------|----------|
| Nichts weiter | Pur, nur Timer-Screen | |
| Leichte Extras | Kontext-Hinweis („Set 3 · 90 s“) auf dem Screen | ✓ |

**User's choice:** Leichte Extras

---

## Claude's Discretion

- DI-Framework (Hilt vs. manuell), ViewModel-Struktur, Timer-Implementierung (Coroutines/Flow)
- Slider vs. +/--Steuerung für freien Preset-Wert
- Raleway-Einbindung (Font-Datei vs. Google-Fonts-Abhängigkeit, Offline-Nutzung)

## Deferred Ideas

Keine — Diskussion blieb im Phasen-Scope.
