# Full Example: batch-build-page mit Atomic Widgets

Vollstaendiger Aufruf fuer eine Hero-Section mit e-heading, e-paragraph, e-button.
Zeigt: Global Class Referenz, Local Style, Responsive Variants, Variable-Referenz.

## Voraussetzung: Variables pruefen

```
novamira/elementor-list-variables
-> Gibt alle e-gv-XXXXXXX IDs zurueck
-> Diese IDs in den style props verwenden
```

## Voraussetzung: Global Classes pruefen

```
novamira/elementor-list-global-classes
-> Gibt alle gc-XXXXXXX IDs zurueck
-> Diese IDs in settings.classes verwenden
```

## Der Aufruf

```json
{
  "title": "Meine V4 Seite",
  "slug": "meine-v4-seite",
  "status": "draft",
  "template": "elementor_header_footer",
  "elements": [
    {
      "type": "container",
      "id": "hero-section",
      "styles": {
        "s-hero-con": {
          "id": "s-hero-con",
          "type": "class",
          "label": "Base",
          "variants": [
            {
              "meta": { "breakpoint": "desktop", "state": null },
              "props": {
                "background": {
                  "$$type": "background",
                  "value": {
                    "background-overlay": [
                      {
                        "$$type": "background-color-overlay",
                        "value": {
                          "color": { "$$type": "global-color-variable", "value": "e-gv-ACCENT_ID" }
                        }
                      }
                    ],
                    "color": { "$$type": "global-color-variable", "value": "e-gv-ACCENT_ID" }
                  }
                },
                "padding": {
                  "$$type": "dimensions",
                  "value": {
                    "block-start":  { "$$type": "size", "value": { "size": 120, "unit": "px" } },
                    "block-end":    { "$$type": "size", "value": { "size": 120, "unit": "px" } },
                    "inline-start": { "$$type": "size", "value": { "size": 60,  "unit": "px" } },
                    "inline-end":   { "$$type": "size", "value": { "size": 60,  "unit": "px" } }
                  }
                },
                "display":         { "$$type": "string", "value": "flex" },
                "flex-direction":  { "$$type": "string", "value": "column" },
                "align-items":     { "$$type": "string", "value": "center" }
              },
              "custom_css": null
            },
            {
              "meta": { "breakpoint": "mobile", "state": null },
              "props": {
                "padding": {
                  "$$type": "dimensions",
                  "value": {
                    "block-start":  { "$$type": "size", "value": { "size": 60, "unit": "px" } },
                    "block-end":    { "$$type": "size", "value": { "size": 60, "unit": "px" } },
                    "inline-start": { "$$type": "size", "value": { "size": 24, "unit": "px" } },
                    "inline-end":   { "$$type": "size", "value": { "size": 24, "unit": "px" } }
                  }
                }
              },
              "custom_css": null
            }
          ]
        }
      },
      "children": [

        {
          "type": "e-paragraph",
          "id": "hero-kicker",
          "settings": {
            "classes":   { "$$type": "classes",  "value": ["gc-KICKER_CLASS_ID"] },
            "tag":       { "$$type": "string",   "value": "p" },
            "paragraph": { "$$type": "html-v3",  "value": { "content": { "$$type": "string", "value": "Willkommen" }, "children": [] } },
            "link":      { "$$type": "link",     "value": [] }
          },
          "styles": {}
        },

        {
          "type": "e-heading",
          "id": "hero-h1",
          "settings": {
            "classes": { "$$type": "classes", "value": ["gc-HERO_TITLE_CLASS_ID", "s-hero-h1-local"] },
            "tag":     { "$$type": "string",  "value": "h1" },
            "title":   { "$$type": "html-v3", "value": { "content": { "$$type": "string", "value": "Ihre Hauptueberschrift" }, "children": [] } },
            "link":    { "$$type": "link",    "value": [] }
          },
          "styles": {
            "s-hero-h1-local": {
              "id": "s-hero-h1-local",
              "type": "class",
              "label": "Base",
              "variants": [
                {
                  "meta": { "breakpoint": "desktop", "state": null },
                  "props": {
                    "text-align": { "$$type": "string", "value": "center" }
                  },
                  "custom_css": null
                }
              ]
            }
          }
        },

        {
          "type": "e-paragraph",
          "id": "hero-desc",
          "settings": {
            "classes":   { "$$type": "classes", "value": ["gc-BODY_TEXT_CLASS_ID"] },
            "tag":       { "$$type": "string",  "value": "p" },
            "paragraph": { "$$type": "html-v3", "value": { "content": { "$$type": "string", "value": "Ihr Beschreibungstext kommt hier rein. Klar, pragnant, uberzeugend." }, "children": [] } },
            "link":      { "$$type": "link",    "value": [] }
          },
          "styles": {}
        },

        {
          "type": "e-button",
          "id": "hero-cta",
          "settings": {
            "classes": { "$$type": "classes", "value": ["gc-BTN_PRIMARY_CLASS_ID"] },
            "tag":     { "$$type": "string",  "value": "a" },
            "text":    { "$$type": "html-v3", "value": { "content": { "$$type": "string", "value": "Jetzt starten" }, "children": [] } },
            "link":    { "$$type": "link",    "value": {
              "href":          { "$$type": "string",  "value": "#" },
              "isTargetBlank": { "$$type": "boolean", "value": false },
              "tag":           { "$$type": "string",  "value": "a" }
            }}
          },
          "styles": {}
        }

      ]
    }
  ]
}
```

## Typische Global Class Struktur (erstellt via elementor-create-global-class)

```json
{
  "label": "hero-title",
  "variants": [
    {
      "meta": { "breakpoint": null, "state": null },
      "props": {
        "font-family":  { "$$type": "global-font-variable",  "value": "e-gv-FONT_HEADING_ID" },
        "font-size":    { "$$type": "global-size-variable",  "value": "e-gv-SIZE_60_ID" },
        "font-weight":  { "$$type": "string", "value": "600" },
        "color":        { "$$type": "global-color-variable", "value": "e-gv-SECONDARY_ID" },
        "line-height":  { "$$type": "size", "value": { "size": 1.2, "unit": "em" } }
      }
    },
    {
      "meta": { "breakpoint": "mobile", "state": null },
      "props": {
        "font-size": { "$$type": "size", "value": { "size": 36, "unit": "px" } }
      }
    }
  ]
}
```

## V3 -> V4 Konvertierung: Hero Section

### V3 Original (site-settings.json Analyse)
```
H1: font-family=Montserrat Alternates, size=60px, weight=600, mobile=40px
Farbe: #020505 (secondary)
```

### V4 Umsetzung
```
1. Variable pruefen: e-gv-XXX fuer #020505 (secondary)
2. Global Class pruefen: gc-XXX mit font-size 60px + Variable-Referenz
3. e-heading mit gc-XXX in settings.classes
4. Mobile Variant: font-size 40px (in Global Class oder Local Style)
```
