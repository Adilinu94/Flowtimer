# Style Props Referenz: Alle verfuegbaren V4 Style Properties

Alle Properties die in `styles.variants[].props` verwendet werden koennen.
Jede Property muss im $$type Format angegeben werden.

---

## Layout

```
width           size | global-size-variable
height          size | global-size-variable
min-width       size | global-size-variable
min-height      size | global-size-variable
max-width       size | global-size-variable
max-height      size | global-size-variable
aspect-ratio    string (z.B. "16/9")
overflow        string: visible | hidden | auto
object-fit      string: fill | cover | contain | none | scale-down
```

## Position

```
position        string: static | relative | absolute | fixed | sticky
inset-block-start   size | global-size-variable  (top)
inset-block-end     size | global-size-variable  (bottom)
inset-inline-start  size | global-size-variable  (left)
inset-inline-end    size | global-size-variable  (right)
z-index         number
```

## Abstande

```
padding         dimensions | size | global-size-variable
margin          dimensions | size | global-size-variable
```

Dimensions Format:
```json
{ "$$type": "dimensions", "value": {
  "block-start":  { "$$type": "size", "value": { "size": 20, "unit": "px" } },
  "block-end":    { "$$type": "size", "value": { "size": 20, "unit": "px" } },
  "inline-start": { "$$type": "size", "value": { "size": 20, "unit": "px" } },
  "inline-end":   { "$$type": "size", "value": { "size": 20, "unit": "px" } }
}}
```

## Typografie

```
font-family     string | global-font-variable
font-size       size | global-size-variable
font-weight     string: 100|200|300|400|500|600|700|800|900|normal|bold
font-style      string: normal | italic | oblique
line-height     size | global-size-variable
letter-spacing  size | global-size-variable
word-spacing    size | global-size-variable
text-align      string: start | center | end | justify
text-transform  string: none | capitalize | uppercase | lowercase
text-decoration string
color           color | global-color-variable
direction       string: ltr | rtl
```

## Hintergrund

```
background      (background $$type - komplex, siehe unten)
```

Einfacher Hintergrund (Farbe):
```json
{ "$$type": "background", "value": {
  "background-overlay": [
    { "$$type": "background-color-overlay", "value": {
      "color": { "$$type": "color", "value": "#183D3E" }
    }}
  ],
  "color": { "$$type": "color", "value": "#183D3E" }
}}
```

Hintergrund mit Variable:
```json
{ "$$type": "background", "value": {
  "background-overlay": [
    { "$$type": "background-color-overlay", "value": {
      "color": { "$$type": "global-color-variable", "value": "e-gv-ID" }
    }}
  ],
  "color": { "$$type": "global-color-variable", "value": "e-gv-ID" }
}}
```

## Rahmen

```
border-style    string: none | solid | dashed | dotted | double
border-width    border-width | size | global-size-variable
border-color    color | global-color-variable
border-radius   border-radius | size | global-size-variable
```

Border-Radius alle Ecken:
```json
{ "$$type": "border-radius", "value": {
  "start-start": { "$$type": "size", "value": { "size": 8, "unit": "px" } },
  "start-end":   { "$$type": "size", "value": { "size": 8, "unit": "px" } },
  "end-start":   { "$$type": "size", "value": { "size": 8, "unit": "px" } },
  "end-end":     { "$$type": "size", "value": { "size": 8, "unit": "px" } }
}}
```

## Flexbox / Grid

```
display         string: block | inline | flex | grid | none | inline-flex
flex-direction  string: row | row-reverse | column | column-reverse
flex-wrap       string: wrap | nowrap | wrap-reverse
justify-content string: center | start | end | space-between | space-around | flex-start | flex-end
justify-items   string: normal | stretch | center | start | end
align-content   string: center | start | end | space-between | space-around
align-items     string: normal | stretch | center | start | end | flex-start | flex-end
align-self      string: auto | center | start | end | stretch
gap             layout-direction | size | global-size-variable
order           number
grid-template-columns  string (z.B. "1fr 1fr 1fr")
grid-template-rows     string
grid-auto-flow  string: row | column | row dense | column dense
grid-column     span
grid-row        span
```

Gap mit unterschiedlichen Werten:
```json
{ "$$type": "layout-direction", "value": {
  "column": { "$$type": "size", "value": { "size": 20, "unit": "px" } },
  "row":    { "$$type": "size", "value": { "size": 40, "unit": "px" } }
}}
```

## Effekte

```
opacity         size (0.0 - 1.0)
box-shadow      (box-shadow $$type - Array von shadows)
filter          (filter $$type)
backdrop-filter (backdrop-filter $$type)
mix-blend-mode  string: normal | multiply | screen | overlay | darken | lighten ...
transform       (transform $$type)
transition      (transition $$type)
cursor          string: pointer
```

Box-Shadow Beispiel:
```json
{ "$$type": "box-shadow", "value": [
  { "$$type": "shadow", "value": {
    "hOffset": { "$$type": "size", "value": { "size": 0,  "unit": "px" } },
    "vOffset": { "$$type": "size", "value": { "size": 4,  "unit": "px" } },
    "blur":    { "$$type": "size", "value": { "size": 20, "unit": "px" } },
    "spread":  { "$$type": "size", "value": { "size": 0,  "unit": "px" } },
    "color":   { "$$type": "color", "value": "#00000033" }
  }}
]}
```

Transform Beispiel (translateY):
```json
{ "$$type": "transform", "value": {
  "transform-functions": [
    { "$$type": "transform-move", "value": {
      "x": { "$$type": "size", "value": { "size": 0,  "unit": "px" } },
      "y": { "$$type": "size", "value": { "size": -10, "unit": "px" } }
    }}
  ]
}}
```

## Units Referenz

```
px  em  rem  vw  vh  %  ch  ms  s  deg  rad
auto  custom  vmin  vmax
```
