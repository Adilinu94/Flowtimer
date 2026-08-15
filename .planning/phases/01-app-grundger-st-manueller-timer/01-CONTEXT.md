# Phase 1: App-Grundgerüst & manueller Timer - Context

**Gathered:** 2026-08-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Installierbare Android-App (Kotlin + Jetpack Compose) mit Dark-Theme-UI, Kreis-Progress-Countdown, wählbaren Rest-Presets und voller manueller Timer-Kontrolle (Start, Pause, Reset, Skip, Nächster Satz inkl. Set-Zähler). Kein Foreground Service / Notification (Phase 2), keine Motion-Erkennung (Phase 3).

Requirements: APP-01, TIMER-01, TIMER-04.

</domain>

<decisions>
## Implementation Decisions

### App-Rahmendaten
- **D-01:** minSdk API 26 (Android 8.0) — Notification-Channels (Phase 2) verfügbar, große Gerätabdeckung
- **D-02:** Portrait-Lock (kein Landscape-Layout)
- **D-03:** App-Name "Flowtimer", Package `com.flowtimer.app`
- **D-04:** Platzhalter-Launcher-Icon in Phase 1; echtes Branding-Icon später

### Timer-Verhalten
- **D-05:** Bei Erreichen von 0 zählt der Timer sofort weiter hoch (Count-up, z. B. Anzeige "+0:07") — bereitet Overtime-Tracking (Phase 3) vor
- **D-06:** "Skip" bricht den Rest ab: Timer stoppt/resettet, direkter Übergang zum nächsten Satz
- **D-07:** "Nächster Satz" führt einen Set-Zähler mit („Set 3“) und resettet den Timer auf das aktive Preset
- **D-08:** "Pause" friert den Countdown ein; Resume läuft exakt an derselben Stelle weiter

### Preset-Handling
- **D-09:** Fixe Schnellauswahl 60/90/120 s plus frei einstellbarer Wert (Regler/Eingabe)
- **D-10:** Gewählte Rest-Zeit wird persistiert (Preferences/DataStore) — beim nächsten App-Start wieder aktiv
- **D-11:** Live-Wechsel des Presets während eines laufenden Timers übernimmt die neue Rest-Zeit sofort (TIMER-01)

### UI-Aufbau & Stil
- **D-12:** Design-System: siehe `design/BRAND-SYSTEM.md` (verbindlich). Premium Fitness Tech / Editorial Minimalism, Apple/WHOOP/NTC-inspiriert
- **D-13:** Akzentfarbe ist **Signature Lime #DFFF2F** (ersetzt die anfängliche Annahme "rote Akzente" aus den iOS-Screenshots) — Lime ist die einzige Signalfarbe, kontrolliert eingesetzt
- **D-14:** Dark-Screen: Primary Black #0D0D0D als App-Hintergrund, weißer Text, Lime für Progress-Ring und Primary-CTA
- **D-15:** Typografie: Raleway (Google Fonts), Gewichte 600/700/800; Timer-Zahl als Hero-Display
- **D-16:** Ein einziger Timer-Screen ohne Navigation — Kreis-Progress groß im Zentrum, Presets, Steuerungen
- **D-17:** Steuerungs-Layout: eine primäre runde Start/Pause-Taste (Lime) + Reset/Skip/"Nächster Satz" als dezentere Text-/Ghost-Buttons darunter
- **D-18:** Leichte Extras auf dem Screen: Kontext-Hinweis zum laufenden Workout („Set 3 · 90 s“)
- **D-19:** Buttons als Pill-Shape (Radius 999), Cards 24dp, sehr subtile Schatten; Outline-Icons mit 2dp Stroke; Progress-Ring mit smooth Spring Animation

### Claude's Discretion
- DI-Framework (Hilt vs. manuell), ViewModel-Struktur, Timer-Implementierung (Coroutines/Flow), konkrete Compose-Komponenten-Aufteilung
- Ob der frei einstellbare Preset-Wert per Slider oder +/--Steuerung gelöst wird
- Ob Raleway als gebundene Font-Datei oder via Google-Fonts-Abhängigkeit eingebunden wird (Offline-Nutzung beachten)

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Design
- `design/BRAND-SYSTEM.md` — Verbindliches Brand- & UI-Design-System (Farben, Typo, Spacing, Radius, Motion, UX-Prinzipien). Grundlage für APP-01.
- `INFO.txt` — Feature-Beschreibung der iOS-Referenz-App (Verhalten, nicht Styling)
- `230x498bb.webp`, `230x498bb (1).webp` … `230x498bb (3).webp` — iOS-Referenz-Screenshots (Layout-Ideen für Kreis-Progress und Summary-Tabelle; Farben durch D-13/D-14 ersetzt)

### Planning
- `.planning/PROJECT.md` — Projekt-Kontext und Constraints
- `.planning/REQUIREMENTS.md` — REQ-IDs dieser Phase: APP-01, TIMER-01, TIMER-04
- `.planning/ROADMAP.md` § Phase 1 — Success Criteria

</canonical_refs>

<code_context>
## Existing Code Insights

Greenfield-Projekt — kein bestehender Code. Keine wiederverwendbaren Assets.

### Integration Points
- Timer-State sollte ab Phase 1 so gekapselt sein, dass Phase 2 (Foreground Service) und Phase 3 (Sensor-Trigger) andocken können, ohne die UI-Logik umzuschreiben.

</code_context>

<specifics>
## Specific Ideas

- Timer zählt nach 0 sofort weiter hoch ("+0:07"-Stil) — Nutzer will Overtime-Gefühl schon in Phase 1
- Set-Zähler sichtbar auf dem Screen („Set 3 · 90 s“) — Motivation, Sätze zu sehen
- Eine einzige Schriftfamilie (Raleway) für das ganze System

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope

</deferred>

---

*Phase: 1-App-Grundgerüst & manueller Timer*
*Context gathered: 2026-08-15*
