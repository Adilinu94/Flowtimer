# Flowtimer Brand & Design System

> Referenzstil: Premium Fitness Tech trifft Editorial Minimalism. Apple Human Interface Design, WHOOP, Nike Training Club und moderne SaaS-Produkte verschmelzen mit einer starken Sportmarken-Ästhetik. Die gesamte visuelle Identität basiert auf maximalem Kontrast, aggressiver Klarheit und einer einzigen dominanten Signalfarbe.

**Hinweis zur App-Umsetzung:** Für die Timer-App wird die Dark-Sektion-Variante verwendet (Primary Black #0D0D0D als App-Hintergrund), da die App im Training dunkel und kontrastreich sein soll. Lime bleibt die einzige Signalfarbe (Priorität 1). Maße in px sind Web-Richtwerte — in Compose in dp umsetzen.

---

# Brand Personality

* Energetisch, Motivierend, Premium, Sportlich, Zugänglich, Technologisch, Vertrauenswürdig, Fortschrittsorientiert, Clean, Selbstbewusst

Die Designsprache kommuniziert Leistung statt Luxus. Sichtbare Ergebnisse, Aktivität und Momentum.

---

# Core Visual Philosophy

1. **Schwarz erzeugt Fokus.** Fast alle Elemente existieren auf neutralen hellen Flächen oder tiefen schwarzen Flächen.
2. **Lime erzeugt Energie.** Die Akzentfarbe zieht Aufmerksamkeit ausschließlich auf wichtige Aktionen.
3. **Weiß erzeugt Ruhe.** Große Weißräume verhindern visuelle Überladung.

---

# Color System

## Primary Black — `#0D0D0D`
Verwendung: Primäre Buttons, Navigation, Dark Sections, Headlines auf hellem Hintergrund, Icons, Footer, Hero Overlays

## Pure White — `#FFFFFF`
Verwendung: Hauptflächen, Cards, UI Backgrounds, Negative Space, Text auf Dark Sections

## Signature Lime — `#DFFF2F`
Ungefährer Bereich: `#D7FF34` – `#E0FF36`
Verwendung: Primary CTA, Stat Highlights, Active States, **Progress Indicators**, Tags, Highlights, Icons, Charts

Die Farbe wird sehr kontrolliert eingesetzt. Lime besitzt fast immer Priorität 1.

## Soft Gray — `#F5F5F5`
Secondary Backgrounds, Cards, Light Containers

## Border Gray — `#EAEAEA`
Hairline Borders, Dividers, Input Outlines

## Neutral Text Gray — `#6B6B6B`
Secondary Text, Descriptions, Labels, Metadata

## Color Ratios

| Farbe | Anteil |
|-------|--------|
| Weiß | 60% |
| Schwarz | 25% |
| Lime | 10% |
| Grau | 5% |

---

# Typography

## Font: Raleway (einzige Schriftfamilie)

Einsatz: Headlines, Hero Statements, **große Zahlen (Timer-Display)**, Display-Texte, Body

Gewichte: Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800 — hauptsächlich 600/700/800.

## Scale

| Stufe | Größe | Eigenschaften |
|-------|-------|---------------|
| Hero | 72–96 | Line-Height 95%, Tracking −2% |
| H1 | 56 | |
| H2 | 40 | |
| H3 | 32 | |
| H4 | 24 | |
| Body Large | 18 | |
| Body | 16 | luftige Zeilenhöhe |
| Caption | 14 | |
| Small Label | 12 | |

Große Headlines: sehr enge Zeilenhöhe, kaum Tracking, starke Gewichtung. Body: mehr Zeilenhöhe, niedriges Gewicht.

---

# Spacing System

`4 · 8 · 12 · 16 · 24 · 32 · 48 · 64 · 80 · 96 · 120`

---

# Border Radius

* Buttons: `999px` (Pill Shape)
* Cards: `24px`
* Floating Components: `40px`

---

# Shadow System

Sehr subtil, nie stark:
`0 10px 30px rgba(0,0,0,0.08)` oder `0 20px 60px rgba(0,0,0,0.12)`

---

# Buttons

* **Primary:** Lime-Hintergrund, schwarzer Text, Pill-Shape, hoch (56px), font-weight 700
* **Secondary:** Schwarzer Hintergrund, weißer Text
* **Ghost:** Weiße Fläche, schwarzer Border

---

# Iconography

Outline-Icons, 2px Stroke, geometrisch, einfach, keine Details, Apple-ähnliche Konsistenz.

---

# UI Design Language

* Große Zahlen
* **Große Progress Rings**
* Wenige Farben
* Klar definierte Informationshierarchie
* Wenig Text
* Sofort verständliche Statistiken

---

# Motion Design

* Progress Rings: Smooth Spring Animation
* Counter: Count Up
* Buttons: 250ms ease
* Charts: Line Draw Animation

---

# UX Principles

1. Information sofort sichtbar.
2. Fortschritt immer visualisieren.
3. Primäre Aktion immer klar erkennbar.
4. Maximale Lesbarkeit.
5. Wenige Entscheidungen pro Screen.
6. Gamification ohne Überladung.
7. Jede Seite besitzt einen klaren Fokus.
