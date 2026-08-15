# Phase 4: Design-System & App-Skeleton - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-15
**Phase:** 4-Design-System & App-Skeleton
**Areas discussed:** Typografie, Dark-Mode-Strategie, Notification-Optik, Bestands-Screens & Platzhalter, Fortschrittskreis

---

## Gray-Area-Auswahl

Alle 4 angebotenen Bereiche wurden zur Diskussion ausgewählt (multiSelect: Typografie, Dark-Mode-Strategie, Notification-Optik, Bestands-Screens & Platzhalter). Der 5. Bereich (Fortschrittskreis) kam als freie User-Antwort auf die Done-Frage hinzu.

## Typografie

### Frage 1: Schrift-Richtung

| Option | Description | Selected |
|--------|-------------|----------|
| Kit-geometrische Sans (Recommended) | Neue geometrische Sans-Familie wird gebundelt, Raleway geht in Rente — passt zum Gate „Kit-Design komplett übernehmen" | |
| Raleway behalten | v1.0-Markenzeichen bleibt, null neue Assets, aber Abweichung vom Kit-Charakter | |
| Claude entscheidet | Design-Umsetzung wählt nach Re-Analyse der Screenshots | |

**User's choice:** Zunächst verklickt auf „Raleway behalten" (User: „Frag mich bitte nochmal, ich hab mich verklickt"), dann freie Antwort: **Satoshi** mit eigenem lokalem Font-Ordner (`satoshi/`).
**Notes:** User fragte, ob die Font nutzbar ist und ob ein anderes Format nötig ist. Geprüft: 10 OTF-Dateien (Light/Regular/Medium/Bold/Black + Italics) vorhanden; OTF ist für Android `res/font/` direkt nutzbar (nur Rename nötig); ITF/Fontshare-Lizenz erlaubt kommerzielles Bundling.

### Frage 2: Schnitte

| Option | Description | Selected |
|--------|-------------|----------|
| 4 Gewichte (Recommended) | Regular/Medium/Bold/Black (~190 KB), spiegelt aktuelles Raleway-Setup | ✓ |
| 5 (+ Light) | Zusätzlich Light 300 (~45 KB mehr) | |
| Alle 10 Dateien | Inkl. aller Italics (~500 KB) — Ballast für eine Timer-App | |

**User's choice:** 4 Gewichte.

### Frage 3: Typo-Skala

| Option | Description | Selected |
|--------|-------------|----------|
| Kit-Skala ableiten (Recommended) | Skala wird aus den Kit-Screens abgeleitet und in Satoshi definiert (DESIGN-03) | ✓ |
| Aktuelle Skala behalten | Hero 80sp bis SmallLabel 12sp bleiben, nur Familie wechselt | |

**User's choice:** Kit-Skala ableiten.

### Frage 4a: Ziffern-Darstellung

| Option | Description | Selected |
|--------|-------------|----------|
| Feste Ziffernbreite (Recommended) | Tabular Figures prüfen/nutzen — kein Wackeln beim Sekundentick | ✓ |
| Claude entscheidet | Zentrierte Anzeige, Breiten-Schwankung in Kauf nehmen | |

**User's choice:** Feste Ziffernbreite.

### Frage 4b: Raleway-Dateien

| Option | Description | Selected |
|--------|-------------|----------|
| Entfernen (Recommended) | Raleway-TTFs (~450 KB) löschen, sobald Satoshi sitzt | ✓ |
| Behalten | Als Reserve liegen lassen | |

**User's choice:** Entfernen.

## Dark-Mode-Strategie

| Option | Description | Selected |
|--------|-------------|----------|
| Light-only (Recommended) | App immer im Kit-Light-Design; Force-Dark deaktiviert; Dark-Mode als v2-Idee | ✓ |
| System-Follow (hell+dunkel) | Zweite abgeleitete Palette — jede Folge-Phase muss beide Themes liefern/testen, ohne Kit-Dark-Referenz | |

**User's choice:** Light-only.
**Notes:** Kit ist rein hell; eine Dark-Ableitung wäre frei erfunden gewesen und hätte alle 6 Phasen verteuert.

## Notification-Optik

### Frage 1: Overtime-Hervorhebung

| Option | Description | Selected |
|--------|-------------|----------|
| Lime-Vollfläche behalten (Recommended) | `setColorized(true)` bleibt der laute Alarm-Moment; Lime-Akzent via `setColor` | ✓ |
| Dezente Overtime | Nur „+M:SS"-Text ohne Flächenwechsel | |

**User's choice:** Lime-Vollfläche behalten.

### Frage 2: System-Theme

| Option | Description | Selected |
|--------|-------------|----------|
| System-Rendering akzeptieren (Recommended) | Hintergrund folgt Gerät-Theme (Android-Standard); wir steuern Akzent + Colorized; kein Channel-Wechsel nötig | ✓ |
| Custom-Layout erzwingen | RemoteViews mit voller Farbkontrolle — aufwändig, fragil, schlechte Lock-Screen-Kompatibilität | |

**User's choice:** System-Rendering akzeptieren.
**Notes:** Vor der Frage wurde der Code geprüft (`TimerNotificationBuilder`): Farben hängen am Builder (`setColor`/`setColorized`), NICHT am Channel — daher bleibt `timer_channel` unverändert. Das entschärfte die Research-Pitfall „Channel immutable" für diese Phase.

## Bestands-Screens & Platzhalter

### Frage 1: Timer-Interim-Restyle

| Option | Description | Selected |
|--------|-------------|----------|
| Voll-Restyle, Layout bleibt (Recommended) | Kit-Tokens auf alle Flächen/Ziffern/Buttons; Layout bleibt v1.0; Phase 6 baut nur noch Layout um | ✓ |
| Nur Farb-/Font-Swap | Hex + Font tauschen, Komponenten-Styling unangetastet — sichtbare Alt-Bauweise bis Phase 6 | |

**User's choice:** Voll-Restyle, Layout bleibt.

### Frage 2: Settings-Screen

| Option | Description | Selected |
|--------|-------------|----------|
| Finaler Kit-Look jetzt (Recommended) | Phase 4 liefert den finalen Settings-Look; keine spätere Phase owns Settings | ✓ |
| Nur mit-rethemen | Feinschliff später ohne zugewiesene Phase | |

**User's choice:** Finaler Kit-Look jetzt.

### Frage 3: Verlauf-Platzhalter

| Option | Description | Selected |
|--------|-------------|----------|
| Kit-Empty-State (Recommended) | Finales Empty-State-Design (Icon + „Noch keine Sessions"); Phase 7 baut darauf auf | ✓ |
| Simpler Hinweis | Text-Platzhalter, wird komplett ersetzt | |

**User's choice:** Kit-Empty-State.

## Fortschrittskreis (User-Einbringung)

**Auslöser:** Freie Antwort auf die Done-Frage: „Wichtig für mich ist auch der Fortschrittskreis, ein dicker Kreis der rund um den Countdown geht, der den aktuellen Stand vom Countdown anzeigt. Design wie im Screenshot design_screen_2.png."

### Frage: Track-Kreis

| Option | Description | Selected |
|--------|-------------|----------|
| Mit hellem Track (Recommended) | Dezenter heller Kreis-Track hinter dem Lime-Bogen — Ring immer als voller Kreis sichtbar | ✓ |
| Nur Fortschrittsbogen | Kein Hintergrundkreis — wirkt bei Session-Start fast leer | |

**User's choice:** Mit hellem Track.
**Notes:** `design_screen_2.png` wurde als User-Referenz in die Canonical Refs aufgenommen. Aktueller `CountdownRing`: 12 dp Stroke, `StrokeCap.Round` — Kit-Maß wird aus dem Screenshot abgeleitet.

## Claude's Discretion

- Satoshi-Einbau-Details (Family-XML vs. direkte Refs, Umbenennungsschema, Weight-Mapping)
- Exakte Ring-Geometrie (Strichstärke, Kappen) aus design_screen_2.png
- Bottom-Nav-Details (M3 NavigationBar, AppTab-Enum, Icon-/Label- Gestaltung, Gear-Platzierung)
- Room/KSP-Versions-Pinning und Smoke-Test-Form
- System-Bars-/Edge-to-Edge-Umsetzung
- Ergänzung eines M3 lightColorScheme neben den CompositionLocals

## Deferred Ideas

- Dark-Mode / System-Follow mit abgeleiteter dunkler Palette — v2-Backlog
- Notification-Small-Icon-Redesign — Phase 9 (POL-03, App-Icon/Monochrome)
