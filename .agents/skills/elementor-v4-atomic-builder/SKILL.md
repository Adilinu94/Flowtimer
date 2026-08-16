---
name: elementor-v4-atomic-builder
description: >
  Expert workflow for building and rebuilding Elementor pages using V4 Atomic Widgets
  (e-heading, e-paragraph, e-button, e-image, e-svg, e-divider). Use this skill whenever:
  - A V3 Elementor page needs to be rebuilt in V4
  - A new page should be created with Atomic Widgets only
  - Global Classes or Variables need to be created/applied
  - The $$type settings format is needed for atomic widgets
  - adrians-batch-build-page ability is being used
  - Someone asks "build this in Elementor V4" or "use atomic widgets"
  - A page needs responsive variants (mobile/tablet breakpoints)
  Always use this skill before writing any Elementor V4 element tree or calling batch-build-page.
---

# Elementor V4 Atomic Page Builder

Dieses Skill beschreibt das vollstandige System zum Bauen von Elementor V4 Seiten
mit Atomic Widgets, Global Classes und Variables via Novamira MCP.

---

## Pflicht-Workflow

### A) Neue Seite von Grund auf

```
1. Kit pruefen         -> novamira/elementor-check-setup (atomic.runtime_available pruefen!)
2. Design System       -> novamira/elementor-list-variables + novamira/elementor-list-global-classes
   Falls leer/neu      -> adrians-kit-convert-v3-to-v4 ODER adrians-batch-create-variables + create-global-class
3. Layout planen       -> ERST Entscheidungsbaum (unten), DANN Element-Tree
4. Seite erstellen     -> novamira/adrians-batch-build-page (erstellt + baut in einem Call)
5. Page-Settings       -> novamira/adrians-page-settings (Template, hide_title, body_classes)
6. QA ausfuehren       -> adrians-page-audit + adrians-visual-qa + adrians-responsive-audit
7. Iterativ patchen    -> novamira/adrians-patch-element-styles (niemals fuer Korrekturen neu aufbauen!)
```

### B) V3-Seite nach V4 konvertieren

```
1. Kit pruefen         -> novamira/elementor-check-setup
2. Design System       -> adrians-kit-convert-v3-to-v4 (falls noch nicht geschehen)
3. Seite analysieren   -> novamira/elementor-get-content (Skeleton), dann je Abschnitt full_dump
4. Abschnitt fuer Abschnitt konvertieren -> add-element tree: (transformierter Baum)
5. QA                  -> adrians-page-audit + adrians-visual-qa + adrians-responsive-audit
6. Korrekturen         -> adrians-patch-element-styles
```

### C) HTML / Screenshot / Figma -> V4

```
1. Quelle analysieren  -> novamira/adrians-html-to-elementor-widget-plan (HTML-Input)
2. Design System       -> wie A), Schritt 2
3. Seite bauen         -> adrians-batch-build-page basierend auf dem Widget-Plan
4. QA + Patch          -> wie A), Schritt 6+7
```

### Design-System-Aufbau (von Null)

Reihenfolge ist zwingend:
```
1. Farb-Variablen       -> adrians-batch-create-variables (type:color, alle Markenfarben)
2. Font-Variablen       -> adrians-batch-create-variables (type:font, alle Schriftfamilien)
3. Groessen-Variablen   -> adrians-batch-create-variables (type:size, Spacings + Font-Sizes)
4. Global Classes       -> elementor-create-global-class (referenziert Variablen, keine Hex-Werte!)
5. Variable in Klasse   -> adrians-apply-variable-to-class (Binding erstellen)
6. Responsive Variante  -> adrians-add-class-variant (tablet/mobile Overrides)
7. Export sichern       -> adrians-export-design-system (Backup vor Seiten-Arbeit)
```

REGEL: Global Classes enthalten NIEMALS Hardcode-Hex-Farben. Immer Variable-Referenzen.
PRUEFUNG: adrians-list-class-variants zeigt ob Variablen korrekt gebunden sind.

---

## Layout-Entscheidungsbaum (KRITISCH - vor jedem Abschnitt beachten!)

**HARDREGEL: Maximale DOM-Tiefe = 3 Ebenen**
```
Ebene 1: Abschnitt (section)    -> e-div-block mit display:grid oder display:flex
Ebene 2: Spalte/Zelle           -> e-div-block oder e-flexbox fuer Inhalt einer Zelle
Ebene 3: Widget                 -> e-heading, e-paragraph, e-button etc.
```
Wenn du mehr als 3 Ebenen planst: STOP. Du loest es mit dem falschen Layout-Werkzeug.

### Welches Container-Element wofuer?

| Szenario | Element | display | Warum |
|---|---|---|---|
| 2- oder 3-Spalten nebeneinander | `e-div-block` | `grid` | 2D-Layout -> Grid |
| Karten-Raster (gleiche Groesse) | `e-div-block` | `grid` | 2D-Layout -> Grid |
| Widgets untereinander (vertikal) | `e-div-block` | `flex`, `flex-direction:column` | 1D -> Flex |
| Icon + Text in einer Zeile | `e-flexbox` ODER flex-direction auf Eltern | `flex`, `flex-direction:row` | 1D -> Flex |
| Hintergrund-Ebene | KEIN eigenes Element! | Direkt als Style-Prop | Kein Wrapper-Element |
| Overflow:hidden | KEIN eigenes Element! | Direkt als Style-Prop auf Eltern | Kein Wrapper-Element |
| Inhalt zentrieren | `e-div-block` | `grid`, `place-items:center` | Einfacher als Flex-Trick |
| Background-Image-Section | `e-div-block` | `grid` oder `flex` + background Style | Hintergrund ist Prop, kein Element |

### Grid vs. Flexbox - Die Grundregel

```
NUR EINE RICHTUNG (reine Zeile ODER reine Spalte)?  -> Flexbox (e-flexbox)
ZWEI RICHTUNGEN gleichzeitig (Zeilen UND Spalten)?  -> CSS Grid (e-div-block mit display:grid)
PASST IN KEIN SCHEMA + max. 1 Kind?                 -> e-div-block (block, kein display:flex/grid)
```

### Typische Abschnitt-Muster (fertig zum Kopieren)

**Hero: Text links, Bild rechts (2 Spalten)**
```
e-div-block [section-wrapper]
  display: grid
  grid-template-columns: 1fr 1fr
  gap: 60px
  padding: 120px 80px
  |
  +-- e-div-block [text-col]
  |     display: flex, flex-direction: column, gap: 24px
  |     |
  |     +-- e-heading (h1)
  |     +-- e-paragraph
  |     +-- e-button
  |
  +-- e-div-block [image-col]
        (Bild als Background oder e-image direkt)
```
DOM-Tiefe: 3. Kein hero-bg, kein hero-overflow, kein hero-content-row.

**Kicker (Icon + Text in einer Zeile) - KEIN extra Wrapper!**
```
Der Kicker lebt als flex-row DIREKT in der text-col:
  e-flexbox [kicker] ODER text-col bekommt align-items:flex-start
  display: flex, flex-direction: row, align-items: center, gap: 8px
  |
  +-- e-svg (Icon, 18x18px)
  +-- e-heading (tag:span, Kicker-Text)
```
DOM-Tiefe: 2 ab text-col. Kein separater "kicker-row" Container wenn text-col bereits flex ist.

**Stats-Grid (3 oder 4 gleichgrosse Kacheln)**
```
e-div-block [stats]
  display: grid
  grid-template-columns: repeat(3, 1fr)
  gap: 32px
  |
  +-- e-div-block [stat-item]  (3x)
        display: flex, flex-direction: column, gap: 8px
        |
        +-- e-heading (Zahl, h3)
        +-- e-heading (Label, tag:p)
```
DOM-Tiefe: 3. Kein stats-wrapper > stats-grid > stat-col.

**Feature-Cards in einer Reihe**
```
e-div-block [cards]
  display: grid
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr))
  gap: 24px
  |
  +-- e-div-block [card]  (N x)
        padding, border-radius, background
        display: flex, flex-direction: column, gap: 16px
        |
        +-- e-svg (Icon)
        +-- e-heading (Title)
        +-- e-paragraph (Text)
```

---

## Anti-Patterns (NIEMALS so bauen)

### ❌ Background-Layer als eigenes Element
```
e-flexbox [hero]
  e-flexbox [hero-bg]     <- FALSCH: Wrapper nur fuer Hintergrund
    e-flexbox [content]
```
**Richtig:** Background direkt als Style-Prop auf [hero] setzen.

### ❌ Overflow-Wrapper
```
e-flexbox [col]
  e-flexbox [overflow-wrapper]   <- FALSCH: overflow:hidden als Wrapper
    e-flexbox [text]
```
**Richtig:** `overflow: hidden` direkt auf [col] als Style-Prop.

### ❌ Kicker-Row als separate Ebene
```
e-flexbox [text-col]
  e-flexbox [kicker-row]   <- FALSCH wenn text-col bereits Flex ist
    e-svg
    e-heading
```
**Richtig:** Wenn `text-col` bereits `display:flex, flex-direction:column` hat, wird `kicker-row` als EINZIGES direktes Kind das selbst `flex-direction:row` setzt - das ist OK. Aber kein eigener Wrapper fuer den Kicker wenn es sich vermeiden laesst.

### ❌ "Accent-Col" als Wrapper einer einzelnen Spalte
```
e-flexbox [col]
  e-flexbox [accent-col]   <- FALSCH: Wrapper der nur 1 Kind hat
    e-flexbox [content]
```
**Richtig:** Direkt das Content-Element, oder grid-Zelle ohne Zwischen-Wrapper.

### ❌ Flexbox fuer 2D-Layout erzwingen
```
e-flexbox [row]   <- FALSCH fuer 3-spaltig mit festen Breiten
  e-flexbox [col1] width:33%
  e-flexbox [col2] width:33%
  e-flexbox [col3] width:33%
```
**Richtig:** `e-div-block` mit `display:grid; grid-template-columns: 1fr 1fr 1fr`

---

## Verfuegbare Atomic Widgets

| Widget Type            | Props (settings)                          | Wann benutzen          |
|------------------------|-------------------------------------------|------------------------|
| `e-heading`            | `title`, `tag`, `classes`, `link`         | Alle Ueberschriften    |
| `e-paragraph`          | `paragraph`, `tag`, `classes`, `link`     | Fliestext / Body       |
| `e-button`             | `text`, `link`, `tag`, `classes`          | CTAs, Links            |
| `e-image`              | `image`, `link`, `classes`                | Bilder                 |
| `e-svg`                | `svg`, `link`, `classes`                  | Icons, SVG-Grafiken    |
| `e-divider`            | `classes`                                 | Trennlinien            |
| `e-youtube`            | `source`, `autoplay`, `mute`, `classes`   | YouTube Videos         |
| `e-self-hosted-video`  | `source`, `autoplay`, `controls`, etc.    | Eigene Videos          |

**REGEL:** Immer Atomic Widgets verwenden. Kein `heading`, `text-editor`, `html` (V3).
Wenn kein passendes Atomic Widget existiert -> Custom Atomic Widget entwickeln.

---

## Das $$type System

Jeder Wert in `settings` und `styles.props` ist typisiert:

```json
{ "$$type": "string",   "value": "h1" }
{ "$$type": "boolean",  "value": true }
{ "$$type": "html-v3",  "value": { "content": { "$$type": "string", "value": "Mein Text" }, "children": [] } }
{ "$$type": "size",     "value": { "size": 48, "unit": "px" } }
{ "$$type": "color",    "value": "#FF0101" }
{ "$$type": "global-color-variable", "value": "e-gv-XXXXXXX" }
{ "$$type": "global-size-variable",  "value": "e-gv-XXXXXXX" }
{ "$$type": "global-font-variable",  "value": "e-gv-XXXXXXX" }
{ "$$type": "classes",  "value": ["gc-XXXXX", "s-local-id"] }
{ "$$type": "link",     "value": { "href": { "$$type": "string", "value": "#" }, "isTargetBlank": { "$$type": "boolean", "value": false }, "tag": { "$$type": "string", "value": "a" } } }
```

Dimensions (padding/margin):
```json
{ "$$type": "dimensions", "value": {
    "block-start":  { "$$type": "size", "value": { "size": 60, "unit": "px" } },
    "block-end":    { "$$type": "size", "value": { "size": 60, "unit": "px" } },
    "inline-start": { "$$type": "size", "value": { "size": 40, "unit": "px" } },
    "inline-end":   { "$$type": "size", "value": { "size": 40, "unit": "px" } }
}}
```

---

## Vollstaendige Widget-Struktur (Datenbankformat)

```json
{
  "id": "hero-title",
  "elType": "widget",
  "widgetType": "e-heading",
  "settings": {
    "classes": { "$$type": "classes", "value": ["gc-GLOBAL_ID", "s-local-id"] },
    "tag":     { "$$type": "string",  "value": "h1" },
    "title":   { "$$type": "html-v3", "value": { "content": { "$$type": "string", "value": "Ueberschrift" }, "children": [] } },
    "link":    { "$$type": "link",    "value": [] }
  },
  "styles": {
    "s-local-id": {
      "id": "s-local-id",
      "type": "class",
      "label": "Base",
      "variants": [
        {
          "meta": { "breakpoint": "desktop", "state": null },
          "props": {
            "color":     { "$$type": "global-color-variable", "value": "e-gv-XXXXXXX" },
            "font-size": { "$$type": "size", "value": { "size": 60, "unit": "px" } }
          },
          "custom_css": null
        },
        {
          "meta": { "breakpoint": "mobile", "state": null },
          "props": {
            "font-size": { "$$type": "size", "value": { "size": 36, "unit": "px" } }
          },
          "custom_css": null
        }
      ]
    }
  },
  "elements": []
}
```

**Kritisch:**
- `settings` enthaelt KEINE Style-Werte (das waere V3). Styles gehoeren in `styles`.
- `settings.classes` referenziert BEIDE: globale Klassen (`gc-`) UND lokale Styles (`s-`)
- Lokale Styles werden im `styles` Objekt des gleichen Widgets definiert
- Global Classes muessen vorher existieren (via `elementor-create-global-class`)

---

## Klassen-System (3 Ebenen - Prioritaet beachten)

### Ebene 1: Global Variables (Design Tokens)
ID-Format: `e-gv-XXXXXXX` (7 Hex-Chars nach `e-gv-`)
Referenz in style props: `{ "$$type": "global-color-variable", "value": "e-gv-ID" }`
Abilities: `elementor-list-variables`, `elementor-create-variable`, `adrians-batch-create-variables`

### Ebene 2: Global Classes (Kit-weit, wiederverwendbar)
ID-Format: `gc-XXXXXXXXXXXXXXXXX` (lange Hex-ID)
Referenz in settings.classes: `{ "$$type": "classes", "value": ["gc-ID"] }`
Sollen Variables referenzieren, KEINE Hardcode-Hex-Werte!
Abilities: `elementor-list-global-classes`, `elementor-create-global-class`

### Ebene 3: Local Styles (Widget-spezifisch)
ID-Format: `s-` + beliebiger Name (z.B. `s-hero-title`)
Im `styles` Objekt des Widgets definiert, in `settings.classes` referenziert.
Nur fuer einmalige Widget-spezifische Overrides.

**Aufbau-Reihenfolge:**
1. Variables anlegen (Farben, Fonts, Groessen)
2. Global Classes erstellen die Variables referenzieren
3. Seite aufbauen, Global Classes in `settings.classes` zuweisen
4. Nur fuer Ausnahmen: Local Styles im `styles` Objekt

---

## Breakpoints

| Key       | Viewport         |
|-----------|-----------------|
| `desktop` | 1025px+          |
| `tablet`  | 768px - 1024px   |
| `mobile`  | 0 - 767px        |

States: `null`, `hover`, `focus`, `active`

Immer alle 3 Breakpoints definieren wenn responsive Unterschiede existieren.

---

## V3 -> V4 Mapping

### Widget-Mapping

| V3 Widget     | V4 Atomic Equivalent              | Notiz                              |
|---------------|-----------------------------------|------------------------------------|
| `heading`     | `e-heading`                       | title -> html-v3 Format            |
| `text-editor` | `e-paragraph`                     | editor -> paragraph html-v3        |
| `button`      | `e-button`                        | text -> html-v3, link separat      |
| `image`       | `e-image`                         | image -> image $$type              |
| `divider`     | `e-divider`                       | Nur Styling via classes            |
| `video`       | `e-youtube` / `e-self-hosted-video` | Je nach Quelle                   |
| `icon`        | `e-svg`                           | SVG direkt oder Media Library      |
| `spacer`      | e-div-block mit min-height Style  | Kein spacer Widget                 |
| `html`        | KEIN Equivalent -> Custom Widget  | Eigene Atomic Widget Klasse bauen  |
| `icon-list`   | KEIN Equivalent -> Custom Widget  | Eigene Atomic Widget Klasse bauen  |
| `counter`     | KEIN Equivalent -> Custom Widget  | Eigene Atomic Widget Klasse bauen  |

### Struktur-Mapping (WICHTIG - haeufigste Fehlerquelle)

| V3 Struktur                        | Schlechte V4-Umsetzung           | Richtige V4-Umsetzung              |
|------------------------------------|----------------------------------|------------------------------------|
| Section > Column > Column          | 3 verschachtelte e-flexbox       | 1 e-div-block mit display:grid     |
| Section mit Background-Image       | e-flexbox [bg] + e-flexbox [con] | 1 e-div-block, Background als Prop |
| Section > Inner Section > Columns  | 4+ Ebenen e-flexbox              | 2 Ebenen: grid-Container > flex-Col|
| 3 gleich breite Spalten            | e-flexbox width:33% x3           | grid-template-columns:1fr 1fr 1fr  |
| Icon + Text nebeneinander (Kicker) | Eigenes e-flexbox als Wrapper    | flex-direction:row auf Eltern      |
| overflow:hidden Abschnitt          | Eigenes e-flexbox als Wrapper    | overflow:hidden als Style-Prop     |

### Konvertierungs-Checkliste pro Abschnitt
```
Vor dem Bauen jeden Abschnitts:
[ ] Wie viele Spalten? -> Wenn 2+: e-div-block mit display:grid verwenden
[ ] Hintergrundbild/-farbe? -> Als Style-Prop, kein Extra-Wrapper-Element
[ ] overflow:hidden noetig? -> Als Style-Prop, kein Wrapper-Element
[ ] Kicker (Icon+Text)? -> flex-direction:row auf dem naechsten Elternelement
[ ] DOM-Tiefe > 3? -> Layout-Ansatz ueberdenken, Grid einsetzen
```

---

## Vollstaendiges Beispiel: batch-build-page Aufruf

Fuer Details zum vollstaendigen Beispiel -> `references/full-example.md`
Fuer alle verfuegbaren Style Props -> `references/style-props.md`

---

## QA-Workflow (nach jedem Build)

Jede neue/konvertierte Seite MUSS diese 4 Checks durchlaufen:

```
1. novamira/adrians-page-audit post_id:X
   Prueft: Leer-Container, fehlende Alt-Texte, kaputte interne Links, Heading-Hierarchie

2. novamira/adrians-visual-qa post_id:X
   Prueft: Overflow-Risiken, Z-Index-Konflikte, negative Margins, Overlap

3. novamira/adrians-responsive-audit post_id:X
   Prueft: Breakpoint-Varianten, Sichtbarkeit pro Breakpoint, V4 vs V3 Responsive-Settings

4. novamira/adrians-class-audit scope:"all"
   Prueft: Welche Global Classes sind ungenutzt? Welche werden referenziert aber fehlen?
```

Kritische Findings -> sofort mit `adrians-patch-element-styles` beheben, nicht neu aufbauen.

---

## Haeufige Fehler

| Fehler                                | Ursache                                      | Fix                                                                 |
|---------------------------------------|----------------------------------------------|---------------------------------------------------------------------|
| Widget zeigt keine Styles             | Global Class ID falsch                       | `list-global-classes` -> ID pruefen                                 |
| Farbe ignoriert Variable              | Hardcode `#hex` statt Variable-Ref           | `adrians-apply-variable-to-class` verwenden                         |
| Responsive bricht                     | Nur desktop Variant                          | `adrians-add-class-variant` fuer tablet + mobile                    |
| Text fehlt                            | Falsches $$type                              | `html-v3` Format pruefen                                            |
| Container zu schmal                   | `content_width` fehlt                        | `"content_width": "full"` setzen                                    |
| Spalten brechen auf mobile            | Flexbox statt Grid                           | `display:grid` + `grid-template-columns:"1fr"` fuer mobile          |
| DOM zu tief (>3 Ebenen)               | Alles mit Flexbox geloest                    | Grid fuer 2D-Layouts einsetzen                                       |
| Hintergrund nicht sichtbar            | Background in separatem Element              | Background als Style-Prop auf Sektion                               |
| Kicker-Icon und Text-Versatz          | Verschachtelter Flex-Wrapper                 | `flex-direction:row` direkt auf Elternelement                       |
| `atomic.runtime_available` = false    | V4 nicht aktiviert                           | WP Admin > Elementor > Settings > Atomic Editor aktivieren          |
| Global Class aendert sich site-weit   | Statt Local Style verwendet                  | Fuer einmalige Styles: Local Style im `styles`-Objekt des Widgets   |
| Patch schlaegt fehl (not_found)       | `style_id` existiert nicht                   | `elementor-get-content element_id:X` -> style_id aus `styles` lesen |
| Variable in Klasse nicht gebunden     | `create-global-class` mit Hex, kein Binding  | `adrians-apply-variable-to-class` nachtraeglich ausfuehren          |
| Kit-Konvertierung ueberschreibt       | `strategy: overwrite` statt `skip`           | `dry_run: true` zuerst, dann Strategie waehlen                      |
| Unused Global Classes                 | Klassen angelegt, nie angewendet             | `adrians-class-audit` -> unused bereinigen                          |

---

## Novamira Abilities — Vollstaendige Referenz

### Setup & Analyse
```
novamira/elementor-check-setup              -> atomic.runtime_available pruefen (VOR allem!)
novamira/adrians-list-elementor-pages       -> Alle Elementor-Seiten auflisten (filter, stats)
novamira/adrians-html-to-elementor-widget-plan -> HTML analysieren, Widget-Konvertierungsplan erstellen
novamira/adrians-export-design-system       -> Komplettes Design-System exportieren (Backup)
novamira/adrians-import-design-system       -> Design-System importieren (cross-site)
```

### Lesen
```
novamira/elementor-list-variables           -> Alle V4 Variables (e-gv-XXX IDs)
novamira/elementor-list-global-classes      -> Alle Global Classes (gc-XXX IDs)
novamira/adrians-list-class-variants        -> Varianten einer Global Class (Breakpoints, Props)
novamira/elementor-get-content              -> Seiteninhalte lesen (Skeleton + element_id fuer Subtree)
novamira/elementor-list-v3-styles           -> V3 Kit-Farben + Typographie
novamira/elementor-get-schema               -> Widget-Schemas (list/get)
novamira/elementor-get-style-schema         -> V4 Style-Props Schema
novamira/elementor-list-dynamic-tags        -> Verfuegbare Dynamic Tags
novamira/adrians-get-page-markdown          -> Seite als Markdown (Content-Uebersicht)
novamira/adrians-page-settings              -> Page-Level Settings lesen (Template, CSS, etc.)
```

### Variables (Design Tokens)
```
novamira/adrians-batch-create-variables     -> MEHRERE Variables auf einmal (bevorzugt!)
novamira/elementor-create-variable          -> Eine Variable einzeln anlegen
novamira/elementor-edit-variable            -> Variable bearbeiten (Label oder Wert)
novamira/elementor-delete-variable          -> Variable loeschen
novamira/adrians-apply-variable-to-class    -> Variable in Global Class binden (Binding!)
```

### Global Classes
```
novamira/elementor-create-global-class      -> Neue Global Class anlegen
novamira/elementor-edit-global-class        -> Global Class bearbeiten (label oder styles)
novamira/elementor-delete-global-class      -> Global Class loeschen
novamira/elementor-apply-global-class       -> Global Class auf atomic Widget anwenden
novamira/adrians-add-class-variant          -> Responsive/State Variant hinzufuegen
novamira/adrians-edit-class-variant         -> Bestehende Variant bearbeiten
novamira/adrians-batch-class                -> Global Class auf MEHRERE Elemente gleichzeitig
novamira/adrians-remove-global-class        -> Global Class von Element entfernen
novamira/adrians-class-audit                -> Alle Klassen vs. Nutzung pruefen (unused, missing)
```

### V3 Global Styles (nur lesen/migrieren)
```
novamira/elementor-list-v3-styles           -> V3 Farben + Typographie lesen
novamira/elementor-create-v3-color          -> V3 Farbe anlegen (nur wenn benoetigt)
novamira/elementor-edit-v3-color            -> V3 Farbe bearbeiten
novamira/elementor-create-v3-typography     -> V3 Typographie-Preset anlegen
novamira/adrians-kit-convert-v3-to-v4       -> V3 Kit -> V4 Variables + Classes (BEVORZUGT!)
```

### Seite bauen & bearbeiten
```
novamira/adrians-batch-build-page           -> KOMPLETTE Seite in einem Call (bevorzugt!)
novamira/elementor-add-element              -> Einzelnes Element einfuegen (tree: fuer Subtree)
novamira/elementor-edit-element             -> Element-Settings aendern (partial merge)
novamira/elementor-set-content              -> Kompletten Seitenbaum ersetzen
novamira/elementor-delete-element           -> Element loeschen
novamira/adrians-patch-element-styles       -> ITERATIVE Korrekturen (Style, Settings, CSS pro Element)
novamira/adrians-page-settings              -> Template, hide_title, custom_css, body_classes setzen
novamira/elementor-apply-dynamic-tag        -> Dynamic Tag auf Widget-Setting anwenden
```

### Elemente kopieren & wiederverwenden
```
novamira/adrians-clone-element              -> Element (+ Kinder) klonen, innerhalb/zwischen Seiten
novamira/adrians-reorder-element            -> Element verschieben (neue Position/neues Elternelement)
novamira/adrians-duplicate-page             -> Ganze Seite duplizieren (incl. Elementor-Daten)
novamira/adrians-create-component           -> Elemente als Library-Template speichern
novamira/adrians-insert-component           -> Library-Template in Seite einfuegen
novamira/adrians-global-widgets             -> Global Widgets verwalten (list/save/insert)
```

### Interactions & Animationen
```
novamira/elementor-list-interactions        -> Interactions eines atomic Widgets auflisten
novamira/elementor-add-interaction          -> Interaction hinzufuegen (load/hover/scroll)
novamira/adrians-edit-interaction           -> Bestehende Interaction bearbeiten
novamira/elementor-delete-interaction       -> Interaction loeschen
```

### Media
```
novamira/adrians-media-upload               -> Datei in Media Library hochladen (base64)
novamira/adrians-list-media                 -> Media Library durchsuchen (MIME, Datum, etc.)
novamira/adrians-edit-media                 -> Alt-Text, Titel, Caption bearbeiten
novamira/adrians-delete-media               -> Medien loeschen (mit Safety-Check!)
novamira/adrians-media-usage                -> Wo wird ein Attachment verwendet?
novamira/adrians-featured-image             -> Featured Image lesen/setzen/entfernen
```

### QA & Audit (NACH jedem Build ausfuehren!)
```
novamira/adrians-page-audit                 -> Leer-Container, Alt-Texte, Links, Heading-Hierarchie
novamira/adrians-visual-qa                  -> Overflow, Z-Index, Negative Margins, Overlap
novamira/adrians-responsive-audit           -> Breakpoint-Sichtbarkeit, V4 Variants, V3 Settings
novamira/adrians-class-audit                -> Unused Classes, fehlende Class-Referenzen
```

### Custom Atomic Widgets (fortgeschritten)
```
novamira/elementor-create-atomic-widget     -> Custom V4 Widget erstellen (PHP + Twig)
novamira/adrians-detach-component           -> Template-Instanz in normale Elemente aufloesen
```

### Konvertierung
```
novamira/adrians-kit-convert-v3-to-v4       -> V3 Kit-Styles -> V4 Variables + Classes
novamira/adrians-convert-kit-to-v4          -> DEPRECATED, adrians-kit-convert-v3-to-v4 benutzen
```

### System
```
novamira/execute-php                        -> PHP direkt ausfuehren (Fallback fuer Luecken)
novamira/read-file                          -> Datei lesen
novamira/write-file                         -> Datei schreiben (nur Sandbox fuer .php)
novamira/list-directory                     -> Verzeichnis auflisten
novamira/memory-list / memory-get / memory-save / memory-delete -> Persistentes Gedaechtnis
```

---

## Iterativer Patch-Workflow (WICHTIG: nie neu aufbauen fuer Korrekturen)

Nach dem ersten Build: `adrians-patch-element-styles` verwenden, NICHT `batch-build-page` neu aufrufen.

```
Schritt 1: Element-ID kennen   -> aus batch-build-page Rueckgabe oder elementor-get-content
Schritt 2: Patch erstellen     -> { element_id, style_id, breakpoint, state, props }
Schritt 3: Ausfuehren          -> adrians-patch-element-styles
```

Patch-Faehigkeiten:
- `props`: Style-Props aendern/erganzen (pro Breakpoint + State)
- `settings`: Widget-Settings aendern (title, tag, classes)
- `custom_css`: Raw CSS pro Variant injizieren
- `add_style`: Neuen Style-Eintrag zum Element hinzufuegen
- `add_class`: Global Class ID zum Element hinzufuegen

Beispiel: Nur die mobile Schriftgroesse einer Ueberschrift anpassen:
```json
{
  "post_id": 4520,
  "patches": [{
    "element_id": "hero-title",
    "style_id": "s-hero-title-base",
    "breakpoint": "mobile",
    "state": null,
    "props": {
      "font-size": { "$$type": "size", "value": { "size": 32, "unit": "px" } }
    }
  }]
}
```
