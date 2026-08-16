# Reusable patterns (Framer → Elementor V3) — **widget-first**

HTML is an escape hatch, not the default. See `widget-first.md` for the decision tree.

---

## Pattern A — Floating glass header (widgets)

**When:** Sticky nav = two floating glass pills over the hero.

### Structure (preferred)

```
container.site-header          // fixed, transparent, z-index high
  container.header-inner       // row, space-between, isInner
    container.logo-pill        // isInner, width initial
      image | icon             // mark
      heading                  // brand name
    container.nav-pill         // isInner, width initial, row, gap
      button (link style) × N  // or text links via buttons "link" type
      button.book-cta          // solid fill white / dark text
```

### CSS (WPCode) — style **pills**, never the full header bar

```css
.site-header {
  position: fixed !important;
  top: 16px !important;
  left: 0; right: 0;
  z-index: 9999 !important;
  background: transparent !important;
  pointer-events: none;
}
.site-header .header-inner { pointer-events: auto; max-width: 1200px; margin: 0 auto; }
.logo-pill, .nav-pill {
  background: rgba(20,36,36,.55);
  backdrop-filter: blur(14px);
  border-radius: 999px;
}
.site-header.header-scrolled .logo-pill,
.site-header.header-scrolled .nav-pill {
  background: rgba(9,41,43,.92);
}
```

### Escape hatch

Single HTML nav only if multi-link glass pill cannot match with buttons — still keep CTA as real `button` when possible.

### Anti-pattern

- Full-width background on `.site-header.header-scrolled`
- Outline Elementor button as primary CTA when source is solid white fill

---

## Pattern B — Horizontal stats row (widgets)

```
container.stats-row   // flex row, center, wrap, gap
  container.stat-item // isInner + _element_width:initial + custom width or auto
    heading           // number
    text-editor       // label
  divider | 1px container
  …
```

**Critical:** every `stat-item` must **not** be unconstrained full width (see `v3-gotchas.md`). Prefer width fix over HTML.

---

## Pattern C — Orbit cluster (image widgets + heading)

```
container.orbit-stage
  container.orbit-wrapper     // absolute; CSS rotate animation
    container.orbit-item.orbit-i-0 → image
    container.orbit-item.orbit-i-1 → image
    …
  heading.orbit-title         // white serif; z-index above orbit
```

```css
.orbit-stage { position: relative; width: min(900px,100%); height: 560px; }
.orbit-wrapper { position: absolute; inset: 0; animation: ch-orbit 28s linear infinite; }
.orbit-item {
  position: absolute; top: 50%; left: 50%;
  width: 120px; height: 120px; margin: -60px;
  border-radius: 18px; overflow: hidden;
}
/* set --i via class or nth-child in CSS */
.orbit-i-0 { transform: rotate(0deg) translateY(-210px) rotate(0deg); }
.orbit-i-1 { transform: rotate(60deg) translateY(-210px) rotate(-60deg); }
/* … */
.orbit-title {
  position: relative; z-index: 2;
  color: #fff !important;
  -webkit-text-fill-color: #fff;
  text-align: center;
  max-width: 420px;
}
@keyframes ch-orbit { to { transform: rotate(360deg); } }
```

**Never** put orbit photos only inside an HTML string.

---

## Pattern D — Team / logo marquee (widgets + CSS)

```
container.team-marquee        // overflow:hidden
  container.team-track        // flex row, nowrap; animated
    container.doctor-card     // fixed width via _element_custom_width
      image
      heading
      text-editor
    … duplicate set for seamless loop
```

```css
.team-marquee { overflow: hidden; width: 100%; }
.team-track {
  display: flex;
  gap: 16px;
  width: max-content;
  animation: ch-marquee 40s linear infinite;
}
@keyframes ch-marquee { to { transform: translateX(-50%); } }
```

Motion is CSS/GSAP. Cards are real widgets.

---

## Pattern E — Service / feature cards (widgets)

**Photo card**

```
container.services-grid // wrap row
  container.service-card
    image
    container.meta
      heading
      text-editor?
      button?
```

**Icon feature**

```
container → icon-box
// or icon + heading + text-editor + button
```

Use Elementor border-radius / box-shadow on the card container; image object-fit via CSS class if needed.

---

## Pattern F — GSAP text (heading + WPCode)

```
heading | text-editor
  css_classes: gsap-split-text
  full copy in widget settings
```

WPCode targets `.gsap-split-text` — no HTML paragraph widget.

---

## Pattern G — WPCode split

| Snippet | Location | Role |
|---|---|---|
| Fonts + CSS | `site_wide_header` | Google Fonts + structural CSS, scoped `body.page-id-N` |
| GSAP | `site_wide_footer` | gsap + ScrollTrigger + init |

```js
if (!document.body.classList.contains('page-id-4868')) return;
```

---

## Pattern H — Offline tree builder

Generate JSON locally for large pages; still **emit native widgets**, not HTML dumps.

```js
const image = (url, alt, classes) => ({
  id: id('w'),
  elType: 'widget',
  widgetType: 'image',
  settings: { image: { url, alt }, css_classes: classes },
});
const heading = (title, tag, classes, extra = {}) => ({
  id: id('w'),
  elType: 'widget',
  widgetType: 'heading',
  settings: { title, header_size: tag, css_classes: classes, ...extra },
});
```

Deploy: upload-link → PHP inject → `elementor-clear-document-cache`.

---

## Pattern Z — HTML escape hatch (rare)

Use only for:

- Tiny custom SVG without media asset
- Third-party embed iframe
- Temporary debug

If a pattern above can be done with containers + widgets + CSS, **do that**.
