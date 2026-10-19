---
phase: 17-nothing-dark-contract-fonts
plan: 06
subsystem: ui
tags: [compose, nothing-dark, gates, uat-checkpoint, nav-icon-only]
requires:
  - phase: 17-05
    provides: "Elf Rest-Screens auf Nothing-Tokens"
provides:
  - "Gate-Protokoll mit gemessenen Werten (Eliminierung, Build, Test, Lint)"
  - "Glas-Audit-Tabelle fuer Phase 20"
  - "Bottom-Nav auf Icon-only (Nutzerentscheid 2026-10-19) mit vier neu gezeichneten Tab-Glyphen"
  - "Offener menschlicher UAT-Checkpoint (Zero-Tap, Overtime, Countdown)"
affects: [phase-18, phase-19, phase-20, phase-21]
tech-stack:
  added: []
  patterns: [Eliminations-Gates als Token-Gate, Icon-only-Nav mit Accessibility-Namen, Geraete-UAT auf echtem Geraet]
key-files:
  created:
    - app/src/test/java/com/flowtimer/app/ui/NavItemSemanticsTest.kt
  modified:
    - app/src/main/java/com/flowtimer/app/ui/AppTab.kt
    - app/src/main/java/com/flowtimer/app/ui/AdaptiveScaffold.kt
    - app/src/main/java/com/flowtimer/app/ui/theme/FlowtimerSize.kt
    - app/src/main/res/drawable/ic_tab_home.xml
    - app/src/main/res/drawable/ic_tab_exercises.xml
    - app/src/main/res/drawable/ic_tab_build.xml
    - app/src/main/res/drawable/ic_tab_progress.xml
key-decisions:
  - "Bottom-Nav ohne Textzeile: Label-Rolle (83,7 dp) passte nicht in die 72-dp-Spalte, 'Fortschritt' wurde mitten im Wort abgeschnitten"
  - "Tab-Namen bleiben als Accessibility-Beschriftung des fokussierbaren Knotens erhalten"
  - "Auswahl-Zustand als weisser Dot (40 dp) hinter dem Glyphen statt gefuelltem Block"
  - "Emulator-ANR als Umgebungsproblem eingeordnet, nicht als App-Regression (Geraetelauf: 1,2-1,7 s Kaltstart, 0 ANR)"
patterns-established:
  - "Geraetepruefung auf echtem Geraet schlaegt Emulator-ANR-Diagnose, wenn der Host unter Speicherdruck steht"
requirements-completed: [ND-DARK-01, ND-DARK-02, ND-DARK-03, ND-DARK-04, ND-TYPE-01, ND-TYPE-02, ND-TYPE-03, ND-TYPE-04]
duration: multi-session
completed: 2026-10-19
---

# Phase 17 Plan 06: Abschluss, Gates und Gerätebefund

**Eliminations-, Build-, Test- und Lint-Gates sind grün und protokolliert. Der Bottom-Nav wurde auf Icon-only umgestellt, weil das Label-Contract den deutschen Tab-Namen nicht darstellbar machte. Die menschliche UAT-Freigabe steht aus — Phase 17 ist damit noch nicht abgeschlossen.**

## Accomplishments

- Vier Eliminierungs-Gates gemessen und protokolliert (Satoshi 0, Lime 1 dokumentierte Ausnahme, Gradient 0, tnum 0).
- Glas-Inventar gegen die Baseline `cb43fe7` geprüft: 13 Textvorkommen in 10 Dateien (12 Aufrufe + 1 Definition) — keine neue oder verlorene Verwendung.
- `GlassSurface.kt` bekam ausschließlich die ND-GLASS-02-Ziel-Token-Deklaration im KDoc; Signatur und Verhalten unangetastet.
- Build-/Test-/Lint-Kette grün; Testzahl und Lint-Warnzahl gemessen und festgehalten.
- Bottom-Nav auf Icon-only umgestellt (Nutzerentscheid 2026-10-19) inkl. vier neu gezeichneten Tab-Glyphen und weißem Auswahl-Dot.
- Emulator-ANR als Umgebungsproblem eingeordnet und auf dem echten Gerät gegengeprüft.

## Gate-Protokoll (gemessen 2026-10-19)

### Eliminierungs-Gates

| Gate | Muster | Erwartung | Gemessen | Status |
|---|---|---|---|---|
| Satoshi | `Satoshi\|satoshi` | 0 | 0 | PASS |
| Lime | `AccentLime\|LimeSoft\|LimeSofter\|D8FF3E\|DFFE24\|ACCENT_LIME` | 1 (dokumentierte Ausnahme) | 1 — `res/drawable/ic_launcher_foreground.xml:15` | PASS |
| Gradient | `GradientLime\|GradientBlue\|RuntimeShader\|AMBIENT_GRADIENT` | 0 | 0 | PASS |
| tnum | `tnum` | 0 | 0 | PASS |

Die einzige Lime-Ausnahme ist das Launcher-Icon (`#DFFE24`), das als Light-Asset mit dem Light-Pass in Phase 21 neu gezeichnet wird. Kein UI-Code ist betroffen.

### Build / Test / Lint

| Schritt | Befehl | Ergebnis |
|---|---|---|
| Build | `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL |
| Tests | `.\gradlew.bat :app:testDebugUnitTest :training-core:test` | 128 App-Tests + 46 Core-Tests grün, 0 Fehler, 0 übersprungen |
| Lint | `.\gradlew.bat :app:lintDebug` | 0 Errors, 16 Warnungen (Gradle-/Versions-Hinweise + 3 ungenutzte Family-XMLs, alle vorbestehend) |

Die 128 App-Tests umfassen 4 neue Tests in `NavItemSemanticsTest.kt` (Accessibility-Name, Selected-State, Klickaktion, kein sichtbarer Tab-Text) sowie die neuen M3-Typografie-, Signal-Textfarben- und Doto-Achsen-Tests aus der Review-Runde.

### Glas-Audit (Übergabe an Phase 20)

12 Aufrufe + 1 Definition, unverändert gegenüber `cb43fe7`:

| Stelle | Schicht | Phase-20-Einordnung |
|---|---|---|
| `AppTab.kt` (Bottom-Nav) | Nav-Layer | behalten mit Ziel-Tokens |
| `AdaptiveScaffold.kt` (Nav-Rail) | Nav-Layer | behalten mit Ziel-Tokens |
| `ActiveSessionDock.kt` (Dock) | Nav-Layer | behalten mit Ziel-Tokens |
| `SessionScreen.kt` × 3 | Content | umstellen auf Surface + Border |
| `HomeScreen.kt` × 2 | Content | umstellen |
| `WeekStrip.kt` | Content | umstellen |
| `DashboardSection.kt` | Content | umstellen |
| `OnboardingScreen.kt` | Overlay | Phase 20 entscheidet (Surface + Border) |
| `GlassIconButton.kt` | Komponente | folgt je Verwendungskontext |
| `GlassSurface.kt` (Definition) | Bibliothek | Ziel-KDoc in Phase 17 deklariert, Umbau Phase 20 |

**Ziel-Tokens (ND-GLASS-02, nur deklariert):** Tint `Surface #111111` @ 0.72 (identisch zum API-<33-Fallback), Haarlinie `BorderVisible`, Blur 10 dp bleibt, Vibrancy und Lens entfallen — flach und monochrom.

## Gerätebefund: Emulator-ANR ist ein Umgebungsproblem

Auf dem Emulator (API 36.1, x86_64, 2 GB RAM) traten während der Abschlussprüfung drei ANRs auf (`Input dispatching timed out … Waited 5015 ms`). Die gesicherten Traces zeigen:

- Der Haupt-Thread stand in `DisplayEventReceiver.getLatestVsyncEventData` bzw. in einem Compose-Layout-Pass — **kein** App-Deadlock, kein blockierter Mutex.
- Die CPU-Last lag laut Trace-Anteil überwiegend bei `system_server` (62 %) und `graphics.composer` (58 % kernel), der Host hatte nur ~3 GB freien RAM, während mehrere Gradle-Daemons liefen.
- Der Emulator-Dump zeigte `Foreground: No` für den zweiten ANR — die App war nicht einmal im Vordergrund.

Gegenprobe auf dem **echten Gerät** (Xiaomi 21081111RG, Android 14): Kaltstart 1,2–1,7 s, wiederholt ohne ANR, ohne Crash, Dark-Kaltstart ohne hellen Frame. Der Emulator-Befund wird deshalb als **Umgebungs-/Host-Druckproblem eingestuft, nicht als App-Regression** — mit dem ausdrücklichen Vorbehalt, dass ein Emulator-ANR unter Last nicht vollständig ausgeschlossen ist. Er belegt weder einen Fehler in der App noch dessen Abwesenheit.

## Bottom-Nav: Icon-only (Nutzerentscheid 2026-10-19)

Der Nutzer hat die Entfernung der Tab-Namen angeordnet. Technischer Anlass: „Fortschritt" braucht in der Label-Rolle (Space Mono Bold 11 sp + 0,88 sp Tracking) 83,7 dp, die Spalte bietet 72 dp — auf dem Gerät wurde der Name mitten im Wort abgeschnitten („FORTSCHRI"). Ein sichtbarer Tab-Text war mit dem Label-Contract nicht darstellbar.

| Element | Umsetzung |
|---|---|
| Auswahl | Weißer Dot (40 dp, `navIndicator`) hinter dem aktiven Glyphen, Glyphe schwarz. Statt gefülltem Block und Textzeile. |
| Inaktiv | Glyphe `TextSecondary`, kein Hintergrund. |
| Namen | Nur noch als `contentDescription` des fokussierbaren Tab-Knotens — die Tabs sind für TalkBack nicht stumm. |
| Glyphen | Haus / Hantel / Planzeilen+Plus / Balkendiagramm, je 24 dp, 2 dp Stroke, runde Enden, kein Fill. |
| Rail | Identische Anatomie und identischer Dot, damit beide Layouts nicht auseinanderlaufen. |
| Tab-Anzahl | Unverändert 4. |

Vertrag, UI-SPEC und Review sind entsprechend aktualisiert; `17-UI-SPEC.md` enthält die neue Sektion „Bottom-Nav: Icon-only".

## Deviations / Issues

- **Emulator-ANR** (s.o.): eingeordnet als Umgebungsproblem, nicht spekulativ im Code „gefixt“.
- **`NavItem` ist `internal` statt `private`**, damit der neue Semantik-Test die echte Komponente prüft statt einer Nachbildung.
- **Unabhängige Review** brach mit einem Providerfehler ab (Azure-Ressource der Session stimmt nicht überein). Die Review-Runde 1–4 in `17-REVIEW.md` ist eine direkte Source-/Contract-Prüfung des Hauptagenten und **keine unabhängige Freigabe**.
- Messkorrekturen aus der Review-Runde (Doto-Achsenbereich, Kontrastwerte, Rollen- und Glas-Zählung) sind in `17-UI-SPEC.md` und den Summaries 02–04 nachgezogen; die Design-Werte selbst wurden nicht verschoben.

## Threat-Modell-Abdeckung

- T-17-01 (M3-Mapping): Mapping 1:1 aus dem UI-SPEC; Kontrasttabelle nachgemessen und korrigiert.
- T-17-03 (Font-Tampering): OFL-Quellen, `doto_variable.ttf` wght 100–900 mit explizit gepinnten 500/600-Achsen, Regressionstest vorhanden.
- T-17-09 (Nav-/Touch-Logik): Navigation und Handler unverändert; Touch-Area bleibt 72 × 48 dp, Name nur als Semantik.
- T-17-11 (Lime-Ausnahme): dokumentiert, Phase 21.
- T-17-12 (Gate-Protokoll): alle Gate-Befehle mit gemessenen Werten in diesem Dokument.
- T-17-SC (Dependencies): keine neue Dependency, keine neue Permission, kein INTERNET.

## Offener Checkpoint: menschliche UAT

Die automatisierte Kette beweist Abwesenheit (null Lime, null Satoshi, null Gradient, null tnum) und Stabilität (Build, Tests, Lint). Sie beweist **nicht** Anmutung. Es fehlt die menschliche Bestätigung am laufenden Build:

1. **Dark-Kaltstart** — kein heller Frame, alle Screens auf OLED-Schwarz, kein Lime-Pixel.
2. **Fonts** — Rest-Countdown in Doto als Hero, UI-Texte in Space Grotesk, Zahlen/Labels in Space Mono ALL CAPS.
3. **Rot-Regel** — alle vier Tabs im Normalzustand enthalten null Rot; Overtime färbt Numerals und Balken rot.
4. **Countdown-Jitter** — Doto-Ziffern stehen während 60 s breit (kein horizontales Wackeln).
5. **Zero-Tap-Loop** — Ablegen startet den Set, Aufheben startet den Rest automatisch.
6. **Bottom-Nav** — vier Icons unterscheidbar, aktiver Tab am weißen Dot, Trefferflächen ausreichend.

**Ergebnis: ausstehend.** Wird der Checkpoint nicht bestätigt, bleibt Plan 06 offen und Phase 18 startet nicht.

## Next Phase Readiness

- Technisch ist Phase 17 abnahmebereit; es fehlt ausschließlich die menschliche Freigabe.
- Phase 18 (Instrumenten-Stage) startet erst nach dieser Freigabe. Light-Finalisierung bleibt Phase 21, Glas-Umbau bleibt Phase 20.

---
*Phase: 17-nothing-dark-contract-fonts, Plan: 06*
*Gate-Protokoll erstellt: 2026-10-19 — UAT-Freigabe offen*

## Self-Check: TEILWEISE PASSED

- Eliminierungs-Gates mit gemessenen Werten — FOUND
- Build-/Test-/Lint-Kette grün, Zahlen im Gate-Protokoll — FOUND
- Glas-Inventar 12 Aufrufe + 1 Definition gegen `cb43fe7` — FOUND
- Bottom-Nav Icon-only auf echtem Gerät verifiziert (Screenshots + Semantik-Dump) — FOUND
- **Menschliche UAT-Freigabe — AUSSTEHEND (Checkpoint nicht bestanden)**
