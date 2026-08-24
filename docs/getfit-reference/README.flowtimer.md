# GetFitPro — UI-Referenz für Flowtimer

Dieser Ordner enthält eine Kopie des **GetFitPro**-Quellcodes als Referenz für die
UI-Aufteilung (Screen-Struktur, Interaktionen, Datenfluss). Die App selbst wird
**nicht** gebaut oder ausgeliefert — Flowtimer übernimmt Layout + Funktion,
adaptiert auf das Flowtimer-Design (Bento + Glass + `#1D1D1D`/Lime).

## Attribution

- **Projekt:** GetFit / GetFitPro — https://github.com/warpirate/GetFitPro
- **Lizenz:** MIT — siehe [LICENSE](./LICENSE)
- **Copyright:** (c) 2026 warpirate

Flowtimer nutzt GetFitPro als Referenz-Implementierung für die Domain-Logik
(PR/e1RM, Streak, Wochenaggregation, Target-Math, Session-Engine) und für die
UI-Aufteilung der Screens. Die portierten Dateien tragen einen Quellenverweis im
Header.

## Inhalt

- `src/` — vollständiger GetFitPro-Quellcode (Kotlin, Compose), unverändert
- `CLAUDE.md` / `README.md` — Projektkontext und Doku der Quelle
- `LICENSE` — MIT-Lizenztext
