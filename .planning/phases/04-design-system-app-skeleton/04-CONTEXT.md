# Phase 4: Design-System & App-Skeleton - Context

**Gathered:** 2026-08-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Kit-Tokens werden zur verbindlichen Design-Quelle (`design/BRAND-SYSTEM.md` komplett neu gefasst), alle bestehenden v1.0-Screens (Timer, Einstellungen) erscheinen im hellen Kit-Design, System-Bars/Edge-to-Edge und Notification-Akzent passen sich an. Die Bottom-Navigation (Timer ↔ Verlauf-Platzhalter) entsteht, plus Room-Gradle-Setup mit Smoke-Test als Fundament für Phase 5. **Layout-Umbauten gehören NICHT hierher**: der Timer-Screen behält sein v1.0-Layout (Kit-Layout kommt in Phase 6), Dashboard/Verlauf-Inhalt kommt in Phase 7, Onboarding in Phase 8.

Requirements: DESIGN-01, DESIGN-03.

</domain>

<decisions>
## Implementation Decisions

### Typografie
- **D-46:** **Satoshi ersetzt Raleway** als einzige Schriftfamilie (User-Wahl). Quelle: lokale OTF-Dateien in `satoshi/` (Indian Type Foundry / Fontshare, kostenlos für kommerzielle Nutzung — Bundling erlaubt). OTF ist für Android `res/font/` direkt nutzbar, **keine Formatkonvertierung nötig** — nur Umbenennung auf Kleinbuchstaben + Unterstriche (`satoshi_bold.otf` usw.). Quellen-/Lizenz-Hinweis kommt ins neue BRAND-SYSTEM.
- **D-47:** Es werden **4 Schnitte gebundelt**: Regular 400, Medium 500, Bold 700, Black 900 (kein Italic, kein Light; ~190 KB). Satoshi hat kein SemiBold 600 — **Medium übernimmt die bisherige SemiBold-Rolle, Black die Hero-Rolle von ExtraBold 800**.
- **D-48:** Die **Typo-Skala wird aus den Kit-Screens neu abgeleitet** und in Satoshi definiert (große fette Zahlen, luftige Labels) — nicht die v1.0-Skala (Hero 80sp …) beibehalten. Teil des BRAND-SYSTEM-Neubaus (DESIGN-03).
- **D-49:** **Feste Ziffernbreite** für Countdown- und Statistik-Werte: prüfen, ob Satoshi tabellarische Ziffern (tnum) liefert; falls nicht, feste Breite anders umsetzen — keine wackelnde Anzeige beim Sekundentick.
- **D-50:** Die **Raleway-TTFs werden aus `res/font/` entfernt**, sobald Satoshi eingebaut ist (~450 KB weniger, kein totes Asset).

### Dark-Mode-Strategie
- **D-51:** **Light-only für v1.1**: Die App ist immer im Kit-Light-Design, unabhängig von der Systemeinstellung. `android:forceDarkAllowed="false"` (bzw. äquivalenter Schutz) verhindert, dass Androids Force-Dark das Kit-Design verfälscht. Dark-Mode landet als v2-Idee im Backlog (siehe Deferred).

### Notification-Optik
- **D-52:** Die **Overtime-Lime-Vollfläche bleibt** der eine laute Alarm-Moment: `setColorized(true)` mit Lime-Hintergrund in der Overtime-Phase, `setColor` = Kit-Lime `#DFFE24` konsistent zur App.
- **D-53:** **System-Rendering akzeptieren**: Der Notification-Hintergrund folgt dem Gerät-Theme (Standard-Android-Verhalten) — kein Custom-RemoteViews-Layout. **Kein Channel-ID-Wechsel nötig**, denn Farben hängen am Notification-Builder, nicht am Channel (`timer_channel` mit seinen Einstellungen bleibt unverändert). Phase-Kriterium 2 („Notification-Farben passen zum hellen Theme") bedeutet konkret: Lime-Akzent konsistent zur App, Overtime-Vollfläche erhalten, Hintergrund folgt System.

### Bestands-Screens & Verlauf-Platzhalter
- **D-54:** **Timer-Screen Interim = Voll-Restyle bei erhaltenem Layout**: Alle Flächen, Ziffern und Buttons laufen auf Kit-Tokens — hellblauer Timer-Hintergrund (`#B7D0F9`), Satoshi, Lime-CTAs mit schwarzem Text, Near-Black-Kontrastkarten, neue Radien. Das v1.0-Layout (Kreis, Presets, Steuerungen) bleibt; Phase 6 baut dann nur noch das Layout um.
- **D-55:** **Settings-Screen bekommt in Phase 4 direkt seinen finalen Kit-Look** (helle Card-/Listen-Optik, Satoshi, Lime-Akzente) — keine spätere Phase der Roadmap baut Settings um; kein Doppelarbeit-/Inkonsistenz-Risiko.
- **D-56:** **Verlauf-Platzhalter = Kit-Empty-State**: Der zweite Tab zeigt sofort das finale Empty-State-Design (Icon + „Noch keine Sessions") in der Kit-Design-Sprache — Phase 7 baut die echte Liste darauf auf, kein Wegwerf-Interim.

### Fortschrittskreis
- **D-57:** Der **Fortschrittskreis ist das Statement-Piece des Timer-Screens**: ein dicker Kreis rund um den Countdown, der den aktuellen Countdown-Stand anzeigt — **Design wie `design/figma/design_screen_2.png`** (User-Referenz: dicker Lime-Ring `#DFFE24`). Wirkt schon im Phase-4-Interim (Stroke-/Token-Anpassung des bestehenden `CountdownRing`) und final im Phase-6-Layout.
- **D-58:** Hinter dem Lime-Fortschrittsbogen läuft ein **dezenter heller Track-Kreis** (Blau-Grau-Tonalität der Kit-Flächen) — der Ring ist auch bei wenig Fortschritt als voller Kreis sichtbar, wie im Kit-Screenshot.

### Claude's Discretion
- Konkreter Satoshi-Einbau (Font-Family-XML vs. direkte `Font()`-Refs, exaktes Umbenennungsschema, Weight-Mapping im Code).
- Exakte Ring-Geometrie (Strichstärke relativ zum Kreis, Kappen-Stil) — Maß aus `design_screen_2.png` ableiten; aktueller `CountdownRing` nutzt 12 dp Stroke mit `StrokeCap.Round`.
- Bottom-Nav-Umsetzung im Detail: state-basiert ohne Navigation-Library, `enum AppTab { Timer, History }`, M3 `NavigationBar` (aus Research); Icon-/Label-Details; wo der Gear-Zugang zu Settings sitzt (bleibt auf dem Timer-Screen, über den Tabs).
- Room/KSP-Versions-Pinning (Research: Room 3.0.1 stable + KSP 2.3.11 + Room-Gradle-Plugin; dokumentierter Fallback 2.8.4) und die konkrete Form des Smoke-Tests (z. B. Debug-DB-Inspektion oder trivialer DAO-Roundtrip).
- System-Bars-/Edge-to-Edge-Umsetzung im hellen Theme (Statusbar-Farben, dunkle Icons).
- Ob neben den bestehenden CompositionLocals ein M3 `lightColorScheme` abgeleitet wird (empfohlen, siehe Integration Points — M3-Komponenten wie NavigationBar brauchen es).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Design (verbindliche Quelle)
- `design/figma/KIT-ANALYSE.md` — Gemessene Design-Tokens, Screen-Strukturen, Funktions-Mapping Kit→Flowtimer. Phase 4 schließt dessen Offenpunkte: #2 Typografie (→ Satoshi D-46), #3 Token-Set/BRAND-SYSTEM-Neubau, #4 Dark-Mode (→ Light-only D-51). Offenpunkt #1 (Screen-3-Texte verbatim) bleibt Aufgabe dieser Phase gemäß DESIGN-03.
- `design/figma/design_screen_2.png` — **User-Referenz für den Fortschrittskreis** (D-57/D-58): dicker Lime-Ring, helles Umfeld.
- `design/figma/design_screen_3.png` + `design/figma/design_screen_1.png` — Timer-Screen-Struktur (hellblauer Hintergrund) bzw. Onboarding (Gradient, für TOKEN-Ableitung; UI-Bau erst Phase 8).
- `design/figma/kit-preview.webp` — Gesamt-Referenz aller 3 Screens.
- `design/BRAND-SYSTEM.md` — Alte Fassung (Lime/Black/Raleway), wird in dieser Phase komplett neu gefasst; neue Fassung ist ab dann die verbindliche Token-Quelle (DESIGN-03).
- `satoshi/` — Lokale OTF-Font-Quelle (10 Dateien, 4 werden gebundelt); ITF/Fontshare-Lizenz erlaubt kommerzielle Nutzung/Bundling.

### Planning & Research
- `.planning/REQUIREMENTS.md` — REQ-IDs dieser Phase: DESIGN-01, DESIGN-03.
- `.planning/ROADMAP.md` § Phase 4 — Goal + 5 Success Criteria.
- `.planning/research/STACK.md` — Room 3.0.1/KSP 2.3.11/Room-Gradle-Plugin-Pinning + Fallback 2.8.4.
- `.planning/research/SUMMARY.md` — Research-Flags für Phase 4 (Typografie-Verifikation, Room-Smoke-Test als Kriterium) und Pitfall-Mapping (Notification-Channel, Zero-Tap-Regression).

### Prior Phases (v1.0-Archiv)
- `.planning/milestones/v1.0-phases/01-app-grundger-st-manueller-timer/01-CONTEXT.md` — D-01..D-19; D-13/D-14/D-15 (Dark/Lime/Raleway) werden durch D-46..D-58 abgelöst.
- `.planning/milestones/v1.0-phases/02-foreground-service-lock-screen-notification/02-CONTEXT.md` — D-20..D-37 (Notification-Verhalten bleibt unverändert relevant).
- `.planning/milestones/v1.0-phases/03-motion-erkennung-session-polish/03-CONTEXT.md` — D-38..D-45 (Session-Lifecycle, „Set läuft"-Zustand).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/com/flowtimer/app/ui/theme/` — `FlowtimerColors`, `FlowtimerTypography`, `FlowtimerTheme` (mit `FlowtimerRadius`/`FlowtimerSpacing`): Custom-CompositionLocal-Theme. Wird auf Kit-Tokens umgeschrieben; das CompositionLocal-Muster kann bleiben.
- `app/src/main/java/com/flowtimer/app/ui/components/CountdownRing.kt` — Canvas-Ring mit `strokeWidth = 12.dp`, `StrokeCap.Round`, Progress-Arc. Basis für D-57/D-58 (Kit-Maß + Track-Kreis).
- `app/src/main/java/com/flowtimer/app/ui/components/` (`PrimaryButton`, `GhostButton`, `PresetSelector`, `SensitivitySelector`, `SettingsScreen`) — Restyle-Kandidaten für D-54/D-55.
- `app/src/main/java/com/flowtimer/app/service/TimerNotificationBuilder.kt` — `setColor(LIME)` + `setColorized(true)` in Overtime (D-52/D-53 greifen hier an; nur Lime-Konstante → `#DFFE24`, kein Channel-Eingriff).
- `app/src/main/res/font/` — Raleway-TTFs (4 Dateien) + `raleway_family.xml`: werden durch 4 umbenannte Satoshi-OTFs ersetzt (D-46/D-47/D-50).

### Established Patterns
- Manuelle DI ohne Hilt: `FlowtimerApp` hält Singletons, ViewModels via Factory.
- Single Activity + Portrait-Lock; ein Screen-Baum direkt in `MainActivity.setContent`.
- **Theme ist CompositionLocal-only — es existiert KEIN Material3 colorScheme.** M3-Komponenten, die `MaterialTheme.colorScheme` lesen (die geplante `NavigationBar`!), brauchen ein ergänzendes M3 `lightColorScheme` abgeleitet aus Kit-Tokens.
- DataStore-Persistenz in `data/TimerPreferences.kt` (Muster für kommende Keys, Phase 4 fügt keine neuen hinzu).

### Integration Points
- `MainActivity.setContent` — hier hängt die hardcoded `FlowtimerColors.PrimaryBlack`-Surface; hier entsteht das Light-Fundament + Bottom-Nav-Scaffold mit `enum AppTab { Timer, History }`.
- `app/build.gradle.kts` + `gradle/libs.versions.toml` — Room/KSP/Room-Gradle-Plugin-Setup + Smoke-Test (Kotlin 2.4.0, AGP 9.3.0, compileSdk 37, targetSdk 36, minSdk 26).
- `AndroidManifest.xml` — `android:forceDarkAllowed="false"` ergänzen (D-51); `allowBackup` bleibt unangetastet (POL-01, Phase 9).
- **Zero-Tap-Regression:** TimerEngine/TimerService/MotionDetector sind für Layout-/Theme-Änderungen blacklisted; nach dem Austausch läuft der manuelle UAT (Kern-Loop ablegen/aufheben) erneut — Kriterium 3 der Phase. Es existieren keine automatisierten Tests (`app/src` hat nur `main`); „Regressionstest" = der manuelle UAT aus v1.0.

</code_context>

<specifics>
## Specific Ideas

- **User-Zitat Fortschrittskreis:** „Ein dicker Kreis der rund um den Countdown geht, der den aktuellen Stand vom Countdown anzeigt. Design wie im Screenshot design_screen_2.png" — das Ring-Design ist dem Nutzer besonders wichtig, wichtiger als durchschnittliche Restyling-Details.
- Satoshi kam als explizite User-Vornahme mit eigenem lokalem Font-Ordner (`satoshi/`) — kein Zufalls-Pick aus einer Liste.

</specifics>

<deferred>
## Deferred Ideas

- **Dark-Mode / System-Follow mit abgeleiteter dunkler Palette** — v2-Backlog (D-51); Kit liefert keine Dark-Referenz, Ableitung wäre frei erfunden.
- **Notification-Small-Icon-Redesign** — gehört zu POL-03 (Phase 9, App-Icon/Monochrome-Layer); aktuell nutzt die Notification `ic_launcher_foreground`.

</deferred>

---

*Phase: 4-Design-System & App-Skeleton*
*Context gathered: 2026-08-15*
