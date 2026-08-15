# Phase 3: Motion-Erkennung & Session-Polish - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-15
**Phase:** 3-Motion-Erkennung & Session-Polish
**Areas discussed:** Session-Lifecycle, Set-/Rest-Erkennung, False-Positive-Toleranz, Overtime-Tracking

---

## Session-Lifecycle

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Wie startet/beendet der Nutzer die Erkennung? | **Expliziter Start + Beenden** / Immer aktiv / Toggle | D-38 |
| Wo werden Sensitivität + Mindest-Dauer eingestellt? | **Einstellungs-Screen** / Separater Einstieg / Dialog | D-39 |
| Was passiert beim Beenden? | **Stoppen + Reset** / Plus Kurz-Zusammenfassung / Nur stoppen | D-38 |

---

## Set-/Rest-Erkennung

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Was zählt als Set→Rest? | (Freitext) „Default ohne Mindestdauer, aber in den Einstellungen einstellbar" | D-40 |
| Was zeigt die App während „Set läuft"? | **Deutlicher Zustand** / Nur dezent / Nichts | D-41 |
| Wann zählt der Set-Zähler hoch? | **Beim Aufheben** / Beim Ablegen / Nur manuell | D-42 |

**Notes:** Manuelle Buttons bleiben im Auto-Modus bedienbar (D-43).

---

## False-Positive-Toleranz

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Wie aggressiv/konservativ erkennen? | Fest & konservativ / **Nutzer-einstellbar** / Du entscheidest | D-44 |

**Notes:** Sensitivität in drei Stufen, Default konservativ.

---

## Overtime-Tracking

| Frage | Optionen (gewählt fett) | Entscheidung |
|-------|--------------------------|--------------|
| Wie wird Overtime getrackt? | **Pro Set zurückgesetzt** / Session-Summe / Beides | D-45 |

---

## Claude's Discretion

Sensor-Wahl (Accelerometer/Stationary/Significant Motion), Filter-/Schwellwert-Implementierung, Mapping der Sensitivitäts-Stufen, „Set läuft"-Visualisierung, Persistenz-Keys.

## Deferred Ideas

- Workout-Summary/Historie (SUM-01..03) → v2
- Overtime-Session-Summe → verworfen (pro Set)
- Feinere Sensitivität (mehr als 3 Stufen) → später
