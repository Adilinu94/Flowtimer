---
name: elementor-v4-atomic-builder-praxiserkenntnisse
description: >
  CHOCO-Analyse-Praxiserkenntnisse — 8 kritische Fehlerquellen beim Elementor V4 Atomic Build.
  Immer laden wenn:
  - Ein V4-Build reviewed oder debuggt wird
  - Global Classes erstellt werden
  - Ein neuer Atomic Build gestartet wird (als Pflicht-Checklist)
  - Nach einem Build die QA-Prüfung läuft
  - Fehler wie "kein Styling sichtbar" oder "leere Container" auftreten
---

# Elementor V4 Praxiserkenntnisse — CHOCO-Analyse

Destilliert aus der Post-Mortem-Analyse eines realen CHOCO-Landingpage-Builds.  
Diese 8 Fehler sind die häufigsten und kritischsten beim V4 Atomic Builder.

---

## 🔴 Fehler 1 — Leer-classes auf ALLEN Widgets *(kritischster Fehler)*

**Was passiert:** Global Classes werden via `create-global-class` korrekt erstellt — aber kein einziges Widget erhält die Class-ID. Alle Widgets haben `"classes": []`.

**Konsequenz:** Nulles Styling. Die Page ist nackt, egal wie viele Global Classes existieren.

**Richtig:**
```json
{
  "widgetType": "e-heading",
  "settings": {
    "classes": ["gc-24eeb123"],   // ← PFLICHT: echte gc-ID
    "title": "Mein Heading"
  }
}
```

**Falsch:**
```json
{
  "settings": {
    "classes": [],   // ← FEHLER: Class existiert, wird aber nie zugewiesen
    "title": "Mein Heading"
  }
}
```

**Pflicht-Prüfung nach jedem Build:**  
→ Jeden Widget-Node einzeln durchgehen: Hat `settings.classes` eine echte `gc-*` ID?  
→ `classes: []` = unstyled Widget = Fehler.

---

## 🔴 Fehler 2 — Duplizierte Local Styles statt Global Classes

**Was passiert:** Identische Styles werden als `sectionheading`, `sectionheading2`, `sectionheading3` dreimal definiert — und als `nutritionrow1` bis `nutritionrow7` siebenmal. Das ist V3-Denken.

**V4-Prinzip:** Eine Global Class, die überall referenziert wird.  
Eine Änderung → alle Instanzen aktualisiert.

**Richtig (V4):**
```json
// Eine Global Class erstellen:
{ "name": "gc-section-heading", "styles": { "color": "e-gv-..." } }

// Dann dreimal referenzieren:
Widget A → "classes": ["gc-section-heading"]
Widget B → "classes": ["gc-section-heading"]
Widget C → "classes": ["gc-section-heading"]
```

**Falsch (V3-Denken):**
```json
// Drei separate lokale Styles:
"sectionheading"  → { "color": "#333" }
"sectionheading2" → { "color": "#333" }   // identisch!
"sectionheading3" → { "color": "#333" }   // identisch!
```

---

## 🔴 Fehler 3 — Hardcodierte Farben und Fonts statt Design Tokens

**Was passiert:** Statt Global Variables werden direkte Hex-Werte und Font-Namen eingetragen.

**Falsch:**
```json
"background-color": "#B3E5C3"
"font-family": "Barlow"
"color": "#1A1A2E"
```

**Richtig:**
```json
"background-color": "e-gv-9057774"
"font-family": "e-gv-3812456"
"color": "e-gv-1234567"
```

**Warum:** Hardcodierte Werte brechen Design-Konsistenz und Global-Variable-Updates.  
Immer zuerst `elementor-list-variables` aufrufen und die korrekten `e-gv-*` IDs verwenden.

---

## 🟠 Fehler 4 — `<p>`-Tag in `e-paragraph`

**Was passiert:** Der Content wird mit HTML-Tag übergeben → Elementor wrapping erzeugt doppeltes `<p><p>Text</p></p>`.

**Falsch:**
```json
{ "paragraph": "<p>Dieser Text beschreibt das Produkt.</p>" }
```

**Richtig:**
```json
{ "paragraph": "Dieser Text beschreibt das Produkt." }
```

**Regel:** `e-paragraph` erwartet reinen Text oder Inline-HTML (z.B. `<strong>`, `<em>`), aber **keinen Block-Level-Wrapper**.

---

## 🟠 Fehler 5 — `url: null` fehlt bei `image-src`

**Was passiert:** Eine Bild-ID wird gesetzt, aber das explizite `url: null` fehlt daneben.

**Falsch:**
```json
"image-src": {
  "$$type": "image",
  "id": 1234
}
```

**Richtig:**
```json
"image-src": {
  "$$type": "image",
  "id": 1234,
  "url": null
}
```

**Warum:** Das V4 $$type-Format erfordert beide Felder. Fehlendes `url: null` kann zu Rendering-Fehlern führen.

---

## 🟠 Fehler 6 — Bild-Position geraten statt aus V3-Original gedrillt

**Was passiert:** Bildposition wird mit einem Standardwert geraten (`"center center"`) statt aus dem V3-Original-Dump zu lesen.

**Falsch:** Annahme `"center center"` ohne Prüfung.

**Richtig:** V3-Original-Dump aufrufen → `background_position` Wert exakt übernehmen.  
Beispiel: Adi hatte `"center right"` — ein Detail das visuell erheblichen Unterschied macht.

**Regel:** Bei jeder V3 → V4 Konvertierung:  
1. `elementor-get-content` mit `full_dump: true` aufrufen  
2. Jeden visuellen Wert (Position, Größe, Abstände) aus dem Original **lesen**, nicht raten

---

## 🔴 Fehler 7 — Scope-Creep: Nicht angeforderte Elemente gebaut

**Was passiert:** Obwohl explizit gesagt wurde "Nährwert-Infos weglassen", wurden +22 Extra-Elemente (Nährwerttabelle) gebaut.

**Regel:** Wenn der User sagt "lass X weg" → X wird nicht gebaut, auch nicht als Bonus-Feature.  
Scope = genau das, was besprochen wurde. Nicht mehr.

**Konsequenz hier:** +22 unnötige Elemente, die reviewed, entfernt und debuggt werden müssen.

---

## 🟠 Fehler 8 — Flexbox-Base-Klasse als inhaltsloser Dummy

**Was passiert:** Die `e-flexbox-base` Global Class (z.B. `gc-24eeb...`) wurde auf jeden Container gesetzt — aber ohne eigene Styles darüber definiert zu haben. Die Container waren dadurch strukturell leer.

**Falsch:**
```json
// gc-24eeb existiert, aber hat keine Styles:
{ "display": "flex" }   // ← nur das, ohne gap, align, justify etc.
```

**Richtig:** Jede Global Class die zugewiesen wird, muss vollständige, bewusste Styles tragen.  
Global Class erstellen = bewusste Entscheidung über ALLE benötigten Properties.

---

## ✅ Pflicht-Checklist nach jedem Build

```
[ ] Jeder Widget-Node hat mindestens eine gc-ID in settings.classes
[ ] Keine leeren classes: [] auf gestylten Elementen
[ ] Alle Farben/Fonts referenzieren e-gv-* Variables (keine Hex-Werte)
[ ] e-paragraph-Content ohne <p>-Tags
[ ] Bild-Settings: id + url: null beide vorhanden
[ ] Bildpositionen aus V3-Original gelesen, nicht geraten
[ ] Nur im Scope besprochene Elemente gebaut
[ ] Jede zugewiesene Global Class trägt vollständige Styles
```

---

## Kern-Lernprinzip

> **Global Classes erstellen ≠ Global Classes zuweisen.**  
> Beide Schritte sind Pflicht. Erstellen ohne Zuweisen = kein Styling.  
> Nach dem Build: Jeden Widget-Node einzeln prüfen ob `settings.classes` eine echte `gc-ID` enthält.

---

## Verbindung zu Haupt-Skill

Dieses Skill ergänzt `elementor-v4-atomic-builder` (SKILL.md im selben Verzeichnis).  
Beide Skills gemeinsam laden für produktionsreife V4-Builds.
