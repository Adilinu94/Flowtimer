# Feature Research

**Domain:** Workout-Rest-Timer / Habit- / Fitness-Apps — v1.1-Zuwachs: Workout Summary, Session-Historie, Streaks, Wochenziel, Onboarding, Dashboard
**Researched:** 2026-08-15
**Confidence:** MEDIUM-HIGH (Feature-Patterns über App-Store-Listings, offizielle Feature-/Hilfe-Seiten und UX-Forschung verifiziert; Strong/Hevy-Summary-Details teils nur über Listing + Community — als MEDIUM markiert. Code-Analyse der bestehenden TimerEngine: HIGH, direkt verifiziert.)

---

## Feature Landscape

### Table Stakes (Nutzer erwarten das)

Features, die Nutzer aus vergleichbaren Apps kennen. Fehlen sie, wirkt die App unvollständig — für Flowtimer v1.1 vor allem deshalb, weil das Kit-Design sie visuell verspricht.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Workout Summary direkt nach „Beenden“** | Jede Logging-App (Strong, Hevy) zeigt nach dem Workout eine Zusammenfassung; der Moment des Session-Endes ist der emotionalste Punkt der Session | LOW-MEDIUM | Daten liegen größtenteils im TimerEngine vor, aber **ohne Zeitstempel und ohne Set-Log** (s. Dependencies). Summary-Screen: Dauer, Sätze, Ø-Restzeit, Overtime-Bilanz |
| **Session-Historie als Liste** | Kernversprechen „Historie“: Datum, Dauer, Sätze pro Eintrag; Strong/Hevy machen Historie zum Zentrum der App | MEDIUM | Room 3 (s. STACK.md), Liste nach Datum absteigend, Gruppierung nach Monat. Eintrag: Datum, Dauer, Anzahl Sätze, Ø-Rest |
| **Historie-Detailansicht** | Nutzer wollen einzelne Sessions nachschlagen („Was habe ich letzte Woche gemacht?“); Hevy-Reviewer zitieren explizit den Wert der Historie | MEDIUM | Benötigt **per-Set-Log** (Ziel-Rest vs. Ist-Rest pro Satz). Detail: Kopf-Metriken + Set-für-Set-Liste |
| **Onboarding beim Erststart** | Standard für Apps mit nicht-offensichtlichem Interaktionsmodell; Kit gibt Layout vor (Page-Dots, „Get started“) | LOW | 3 Seiten, einmalig via DataStore-Flag, skippable. NN/g: Instructions gehören zu den 3 Kern-Bestandteilen von Onboarding |
| **Dashboard/Home mit Kern-Kennzahlen** | Kit-Referenz zeigt es; Nutzer fitness-affiner Apps erwarten eine Übersichtsseite als Anlaufstelle | MEDIUM | Begrüßung + Wochenziel-Ring + 2×2 Stat-Cards + Bottom-Navigation (Kit-Struktur) |
| **Empty States** | Neue Nutzer haben leere Historie/Stats; leere Screens wirken kaputt | LOW | Dashboard-Ring auf 0 + Einladung zur ersten Session; Historie: Illustration/Text + CTA „Session starten“ |
| **Session löschen können** | Nutzer erwarten Kontrolle über ihre Daten (falsch getriggerte Sessions entfernen) | LOW | Ganze Session löschen (Swipe/Menu) reicht in v1.1; kein Einzel-Set-Edit (s. Anti-Features) |
| **Bearbeitbares Wochenziel** | Ein Ziel, das niemand einstellen kann, fühlt sich vordefiniert an; Streaks-App & Habit-Apps machen Ziele konfigurierbar | LOW | Default 3 Sessions/Woche (Kraftsport-Norm 3er-Split), editierbar per Tap auf den Ring |

### Differentiators (Wettbewerbsvorteil)

Features, die Flowtimer vom Rest-Timer-/Logging-Feld abheben. Nicht erwartet, aber wertvoll — und sie spielen genau auf die Core Value (Zero-Tap + Rest-Disziplin) ein.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| **Overtime-Bilanz als Qualitäts-Metrik** | Kein analysierter Wettbewerber bewirbt Rest-Overtime als Summary-/Stat-Metrik (verifiziert über Strong-, Hevy-, Metric-, Gym-Timer-Feature-Seiten) — Flowtimer trackt das bereits live und kann es als *einzige* App in Summary/Dashboard zeigen: „Du hast heute 2:30 über deiner Ziel-Restzeit gelegen“ | LOW | `overtimeSeconds` existiert im TimerEngine, muss nur noch aufsummiert/gespeichert werden statt pro Set zurückgesetzt zu verlieren. Stärkster Kosten-Nutzen-Hebel in v1.1 |
| **Ziel-vs-Ist-Rest pro Set** | Rest-Timer-Apps zeigen nur die countdown-Zeit; niemand zeigt nachträglich, ob man sich an die eigene Vorgabe gehalten hat. Für Rest-Disziplin ist genau das der Lern-Nutzen | MEDIUM | Braucht per-Set-Log (targetRest, actualRest, overtime). Im Detail-View als kompakte Set-Liste, im Summary als Ø |
| **Zero-Tap-Anteil** (automatische vs. manuelle Sets) | Macht die Kerninnovation messbar: „83 % deiner Sätze liefen ohne einen einzigen Tipp“ — kein Wettbewerber kann das aussagen | MEDIUM | TimerEngine muss die Trigger-Quelle pro Set (motion vs. manual) loggen. Auch nützlich, um Sensitivitäts-Probleme auf Realgeräten zu erkennen (v1.2-Tuning-Datengrundlage) |
| **Onboarding mit interaktivem Zero-Tap-Demo** | Gesture-/sensorbasierte Interaktion muss gezeigt, nicht erzählt werden (Smashing/NN/g: animierte Hints statt Textwände); ein „probier es jetzt“-Moment (Telefon hinlegen/aufheben) erzeugt den Aha-Effekt sicherer als jede Erklärungsseite | MEDIUM-HIGH | Kann in v1.1 als animierte Illustration (MEDIUM) gebaut werden; echtes Live-Demo mit Sensor-Feedback ist der stärkere, aber teurere Variant (HIGH) — Viewport: v1.1 Illustration, Live-Demo später |
| **Trainingsgerechte Streak-Regeln** | Habit-Apps bestrafen Ruhetage (All-or-Nothing-Effekt, dokumentiert in Habit-Communitys); eine auf Trainingsrealität (3–5×/Woche) abgestimmte Streak-Semantik ist differenzierend und nutzerfreundlich | MEDIUM | S. Streak-Regeln unten — Empfehlung: Tages-Streak mit „valid session“-Schwelle, entschärft durch Wochenring; keine Freezes |
| **100 % lokal, kein Account, kein INTERNET-Permission** | Wettbewerber (Strong, Hevy) drängen in Cloud-/Account-Modelle; Privacy als bewusstes Positioning | entfällt (bereits da) | In v1.1 nur kommunizierbar halten (kein Sync-Teaser im UI) |

### Anti-Features (oft gefordert, aber problematisch)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| **Streak-Freezes / Schilde (Duolingo-Modell)** | Angst vor Streak-Verlust; Duolingo beweist die Retentions-Wirkung | Freeze-Logik ist komplex (im Voraus ausrüsten, automatischer Konsum, Inventory-UI) und erzeugt Gamification-Druck, der zu einem *Rest-Timer* nicht passt. Duolingo braucht Freezes wegen täglichem Übungsdruck — Training hat planbare Ruhetage | Wochenziel-Ring entschärft den Druck strukturell; Streak-Reset bei verpasstem Tag ist fair und transparent |
| **Übungs-/Gewichts-Logging (Strong-/Hevy-Klon)** | „Könnt ihr nicht auch Sätze & Gewichte loggen?“ | Anderer Produktkategorie-Kern: Flowtimer hat keine Weight-Eingabe im Zero-Tap-Loop; Logging-UI würde den Timer-first-Ansatz zerstören, Datenmodell explodiert | Per-Set-Rest-Log ist das Flowtimer-Äquivalent: Satz-Verlauf ohne Eingabe-Aufwand |
| **Cloud-Sync / Accounts / Backup-Export in v1.1** | Gerätewechsel-Sorge | Widerspricht der no-INTERNET-Permission und dem lokalen Positioning; sync-Konfliktauflösung ist ein eigener Milestone | `allowBackup=false` bewusst; Export-Funktion ggf. v2 (CSV/JSON lokal) |
| **Notification-Bell / Reminders aus dem Kit** | Kit-Design enthält Bell-Icon | Keine Push-Infrastruktur (und soll keine geben); Erinnerungen an Training sind ein anderes Produktversprechen | Header ohne Bell (KIT-ANALYSE.md führt Bell bereits unter „bewusst nicht übernommen“) |
| **Volume-/Kalorien-/PR-Metriken** | Strong/Hevy zeigen Volumen & PRs prominent | Flowtimer hat keine Gewicht-/Reps-Daten — solche Metriken wären Fake-Daten oder erzwängen Eingaben | Ehrliche Metriken: Dauer, Sätze, Ø-Rest, Overtime — die unique Story |
| **Einzelne historische Sets editieren** | Korrektheits-Obsession | Edit-UI + DB-Patch-Logik für Minimalnutzen; Stats müssten alle revalidiert werden (Streaks!) | Ganze Session löschen; Korrektheit über saubere Aufzeichnung, nicht über Nachbearbeitung |
| **Langes Multi-Screen-Onboarding / Registrierung** | „Mehr erklären“ | Onboarding-Abbrüche steigen mit Länge (Pendo/NN/g); Flowtimer hat keinen Account — es gibt nichts zu registrieren | 3 Seiten, skipbar, Rest erklärt der Timer-Screen selbst (Progress-Labels) |

---

## Streak-Regeln & Wochenziel — konkrete Semantik-Empfehlungen

Aus der Research (Habitify-Doku, Duolingo-Help-Center, Streaks-App, Habit-Tracker-Design-Guides) ergeben sich folgende konkrete Entscheidungen, die die Roadmap direkt braucht:

**Was zählt als „Tag“?**
- **Lokaler Kalendertag** (Zeitzone des Geräts!), nicht rollierende 24 h — alle untersuchten Habit-Apps bucketen auf Kalendertage. In der DB UTC-Epoch speichern, für Streak/Wochen-Bucketing in lokale Zeitzone konvertieren (klassische Fehlerquelle: UTC-Day-Bucketing verschiebt Abendsessions um eine Zone).
- Training um 23:50 Uhr beendet → zählt für den Tag des Session-**Beginns** (Empfehlung: Bucket nach Start-Zeitstempel, sonst spaltet ein Session-Ende nach Mitternacht den Tag).

**Was zählt als „gültige Session“ (Streak-Tag)?**
- Empfehlung: **≥ 2 abgeschlossene Sätze**. Verhindert, dass versehentliche Sensor-Trigger (Handy kurz abgelegt) Streak-Tage „gratis“ erzeugen. Schwelle als Konstante, nicht konfigurierbar (v1.1 schlank halten).
- Duolingos „freeze muss vorher gekauft werden“-Modell entfällt komplett: einfache, transparente Regel „kein Trainingstag = Streak zurück auf 0“.

**Grace Days?**
- **Nein in v1.1.** Es gibt zwei etablierte Muster — (a) Duolingo-Freezes (komplex, gamified) und (b) Noon-Grace-Period (nur ein Einzelnachweis in einer Nischen-App, LOW confidence). Für eine Trainings-App mit erwarteten Ruhetagen ist der richtige Hebel nicht Grace, sondern die **Strecke der Wochenring daneben**. Grace-Days kommen erst wieder auf den Tisch, wenn Realgerät-Feedback zeigt, dass Sessions wegen Sensor-Fehlern verloren gehen.

**Wochenziel-Semantik:**
- Kit zeigt „24/30“ — das passt auf keine 7-Tage-Woche (vermutlich generischer Task-Counter des Kits). Flowtimer mappt auf **Sessions pro Kalenderwoche** (z. B. 2/3).
- **Kalenderwoche ISO 8601, Wochenstart Montag** — deutsche Konvention, passt zur Zielgruppe; nicht rollierende 7-Tage-Fenster (die verstehen Nutzer nicht intuitiv).
- Ziel-Höhe: Default **3** (Kraftsport-3er-Split als Common Sense), editierbar 1–7. „Current streak“/„Best streak“ bleiben Tages-Streaks (passt zum Kit-Format „5 days / 8 days“).
- Consistency-Pattern aus der Habit-Research: Tages-Streak (streng) + Wochenring (erreichbar) kombiniert — der Ring liefert Erfolgserlebnisse an Ruhetagen, der Streak die langfristige Kette. Genau die Kit-Kombination ist also verhaltenspsychologisch sinnvoll, nicht nur hübsch.

---

## Onboarding — Best Practices für Sensor-/Gesture-Apps

Verifiziert über NN/g (maßgebliche UX-Studie), Smashing Magazine, VWO, Sendbird, Pendo:

1. **Benefit-first, nicht Feature-first** (Sendbird: „Don't talk features“): Seite 1 = „Nie wieder tippen“-Versprechen, nicht „Wir nutzen Accelerometer-Trigger“.
2. **Show, don't tell** (NN/g + Smashing): Der Zero-Tap-Loop ist ein *inverses* Interaktionsmodell (ablegen = Set läuft, aufheben = Rest startet) — das ist der Haupt-Punkt, wo Nutzer ohne Erklärung verwirrt sind. Animierter Telefon-Hinlegen/Aufheben-Illustration statt Textwall. Eine ganze Onboarding-Seite nur für dieses eine Konzept.
3. **Skippable & kurz** (Pendo: Länge begrenzen): 3 Seiten max — (1) Benefit/Brand, (2) Zero-Tap-Loop erklärt, (3) „Get started“ mit ggf. Notification-Permission.
4. **Permission-Auskunft zum richtigen Zeitpunkt**: Sensoren (Accelerometer, STATIONARY_DETECT) sind Normal-Permissions — **kein Runtime-Dialog nötig**. Aber **POST_NOTIFICATIONS (Android 13+) braucht einen Runtime-Ask**, und die Lock-Screen-Steuerung ist ein v1.0-Kernfeature: der Onboarding-Abschluss ist der richtige Ort, *nach* dem die Value erklärt wurde (Best Practice: erst Nutzen zeigen, dann fragen).
5. **Einmaligkeit**: DataStore-Flag `onboardingCompleted`; erneutes Anzeigen optional über Settings (nice-to-have, P3).
6. **Progressive Disclosure**: Details (Sensitivität, Presets, Sound) erklärt der Timer-/Settings-Screen selbst zur Nutzungszeit — nicht ins Onboarding stopfen.

---

## Feature Dependencies

```
[UI-Kit-Tokens / BRAND-SYSTEM.md neu]            (Design-Phase, allem UI vorgelagert)
    └──requires──> [Timer-Screen-Redesign, Dashboard, Historie, Onboarding-UI]

[TimerEngine: Session- & Set-Recording]           ★ Kern-Enabler, existiert NOCH NICHT
    │   (benötigt: sessionStartTs/sessionEndTs Wall-Clock,
    │    pro Set: targetRest, actualRest, overtime, triggerSource)
    └──requires──> [Room-DB (SessionEntity + SetEntity)]
                       ├──requires──> [Workout Summary]  (liest die gerade beendete Session)
                       ├──requires──> [Session-Historie Liste] ──> [Detailansicht per-Set]
                       ├──requires──> [Streak-Berechnung]  (Session-Daten, lokale Zeitzone)
                       └──requires──> [Wochenziel-Ring]     (Session-Daten, ISO-Woche)

[Workout Summary] ──enhances──> [Dashboard]  (gleiche Aggregation, zweiter Consumer)
[Streaks + Wochenziel] ──requires──> [Dashboard Stat-Cards] (2×2: Sessions, Trainingszeit, Current, Best)

[Onboarding]  (unabhängig — nur DataStore-Flag + POST_NOTIFICATIONS-Ask)
[Bottom-Navigation Timer ↔ Verlauf] ──requires──> [Historie] (Nav-Ziel muss existieren)
```

### Dependency Notes

- **★ TimerEngine-Recording ist der kritische Pfad:** Die Code-Analyse zeigt, dass `TimerState` zwar `overtimeSeconds`, `currentSet`, `selectedPreset` führt, diese Werte aber bei jedem Set-Wechsel **resettet** und **nirgends persistiert** — es gibt keinen Zeitstempel der Session und kein Set-Log. Ohne Recording-Layer (Set-Events sammeln + bei „Beenden“ als SessionEntity wegschreiben) sind Summary, Historie, Streaks und Dashboard **alle** nicht möglich. Er muss **vor** allen Consumer-Screens gebaut werden → frühe Phase.
- **Summary braucht Historie-DB:** Auch wenn die Summary nur die *gerade beendete* Session zeigt, ist die saubere Architektur, die Session erst in Room zu schreiben und die Summary über die Entity zu rendern — sonst entsteht eine zweite Datenhaltung im ViewModel, die auseinanderläuft.
- **Streaks/Wochenziel brauchen lokale Zeitzone:** Aggregation darf nicht auf UTC-Tagen rechnen (s. o.) — dieser Hinweis gehört in die Phase, die Streak-Logik baut.
- **Onboarding konfliktfrei parallelisierbar:** Keine Abhängigkeit zu DB/Recording — gut als parallel laufender Strang neben der Design-/DB-Phase.
- **Design-Tokens vor Screens:** Alle v1.1-Screens hängen am neuen Token-Set (KIT-ANALYSE.md „Offen“-Punkte 1–3) — Design-Fixierung ist Phase 1.

---

## MVP Definition

### Launch With (v1.1)

Adaptiert auf den Milestone — das ist der v1.1-Sollzustand:

- [ ] TimerEngine-Recording (Session-Zeitstempel + per-Set-Log inkl. Trigger-Quelle) — Fundament für alles andere
- [ ] Room-DB + Persistierung bei Session-Ende — ohne DB keine Historie/Stats
- [ ] Workout Summary (Dauer, Sätze, Ø-Rest, Overtime-Bilanz) — emotionale Belohnung des Session-Endes
- [ ] Session-Historie Liste + Detailansicht (per-Set Ziel/Ist) + Session-Löschen
- [ ] Dashboard/Home: Wochenziel-Ring (editierbar, Default 3) + 2×2 Stat-Cards + Empty State
- [ ] Streaks (Tages-Streak mit ≥2-Sets-Schwelle, aktuelle/beste)
- [ ] Onboarding (3 Seiten, Page-Dots, „Get started“, skippable, POST_NOTIFICATIONS-Ask)
- [ ] Bottom-Navigation Timer ↔ Verlauf
- [ ] Kit-Redesign aller Screens + Release-Polish (Projekt-Anforderung, nicht verhandelt)

### Add After Validation (v1.x)

- [ ] Zero-Tap-Anteil im Dashboard/Summary — sobald Trigger-Quellen-Daten eine Weile liegen (und Realgerät-Verfügbarkeit besteht, sonst ist die Zahl emulator-verzerrt)
- [ ] Weekly-Ring-Historie („letzte 8 Wochen“-Mini-Chart) — Trigger: Nutzer fragen nach Trend
- [ ] Onboarding-Replay über Settings — Trigger: Nutzer frågen „wie funktionierte das nochmal?“
- [ ] Interaktives Live-Onboarding-Demo (Sensor-Feedback im Onboarding) — Trigger: Verwirrung über Zero-Tap im Feedback

### Future Consideration (v2+)

- [ ] Daten-Export (lokal, CSV/JSON) — Gerätewechsel-Sorge ohne Cloud adressieren
- [ ] Grace-Days/Freezes — nur falls Realgerät-Feedback Session-Verluste durch Sensor-Fehler zeigt
- [ ] Übungs-/Gewichts-Logging — wäre ein neues Produkt; nur bei klarer Nutzerbasis-Entscheidung

---

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| TimerEngine-Recording-Layer | indirekt hoch (Enabler) | MEDIUM | P1 |
| Room-DB + Session-Persistierung | indirekt hoch (Enabler) | MEDIUM | P1 |
| Workout Summary | HIGH | LOW (nach Recording) | P1 |
| Session-Historie Liste + Detail | HIGH | MEDIUM | P1 |
| Dashboard (Ring + Cards + Empty States) | HIGH | MEDIUM | P1 |
| Streaks | MEDIUM-HIGH | LOW (nach DB, reine Aggregation) | P1 |
| Onboarding | HIGH (Zero-Tap-Verständnis = Aktivierung) | LOW-MEDIUM | P1 |
| Bottom-Navigation | MEDIUM | LOW | P1 |
| Wochenziel editierbar | MEDIUM | LOW | P2 |
| Zero-Tap-Anteil (Stat) | MEDIUM | LOW-MEDIUM | P2 |
| Session löschen | MEDIUM | LOW | P2 |
| Onboarding-Replay in Settings | LOW | LOW | P3 |
| Wochen-Historie-Chart | LOW-MEDIUM | MEDIUM | P3 |

**Priority key:**
- P1: Muss in v1.1
- P2: Soll in v1.1, wenn Budget da ist
- P3: Später

---

## Competitor Feature Analysis

| Feature | Strong (3M+ Nutzer) | Hevy | Gym Timer (iOS) | Flowtimer v1.1-Ansatz |
|---------|---------------------|------|-----------------|------------------------|
| Rest-Timer | auto-start nach Set-Log (tap) | auto-start nach Set-Log (tap) | manuell: Sets+Rest voreinstellen | **sensorbasiert zero-tap** (einzigartig) |
| Post-Workout-Summary | Dauer, Volumen, PRs | Dauer, Volumen, Muskel-Statistiken | minimal (Sessions + Rest getrackt) | Dauer, Sätze, **Ø-Rest + Overtime-Bilanz** (ohne Gewichtseingabe) |
| Historie | volle Workout-Log-Historie | Historie + „previous values“-Fokus | Session-Tracking | lokale Session-Liste + per-Set-Rest-Detail (ohne Account) |
| Streaks | — | — (nicht als Kern-Metrik beworben) | — | Tages-Streak + Wochenziel-Ring |
| Account/Cloud | Account + Cloud-Sync | Account + Cloud-Sync | keiner | **kein Account, kein INTERNET-Permission** |
| Datenmodell | Übungen × Sätze × Gewicht | Übungen × Sätze × Gewicht | Sets × Rest | Session × Sets × Rest-Zeiten (schlank, passt zum Zero-Tap-Selbstverständnis) |

*(Strong-/Hevy-Spalten: MEDIUM confidence — App-Store-Listings, offizielle Feature-Seiten und Community-Beiträge; keine produktnutzende Verifikation.)*

**Wichtigste Erkenntnis für die Roadmap:** Im Rest-Timer-Segment (Gym Timer & Co.) sind Historie und Stats dünn; im Logging-Segment (Strong/Hevy) sind sie stark, aber an Übungsdaten gebunden. Flowtimers Lücke: **Rest-Disziplin-Metriken** (Ø-Rest, Overtime, Ziel-vs-Ist) — dort ist der Platz an der Sonne, und die Daten fallen im Zero-Tap-Loop kostenlos an.

---

## Sources

- [Hevy — Workout Rest Timer Feature-Page](https://hevyapp.com/features/workout-rest-timer/) (offiziell; Historie/Stats-Features) — MEDIUM/HIGH
- [Strong App — offizielle Präsenz + App-Store-Listing](https://www.strong.app/) (Summary-Metriken Dauer/Volumen/PRs) — MEDIUM
- [Metric.coach — Building a Workout (Docs)](https://metric.coach/docs/building-a-workout) (Dual-Rest-Timer-Pattern) — MEDIUM
- [Gym Timer — App Store Listing](https://apps.apple.com/us/app/gym-timer-timer-for-rest-time/id1146409173) — MEDIUM
- [Rest Timer App Comparison — resttimerscience.com](https://resttimerscience.com/blog/best-rest-timer-app-comparison) — LOW-MEDIUM
- [NN/g — Mobile-App Onboarding: Components and Guidelines](https://www.nngroup.com/articles/mobile-app-onboarding/) — HIGH (maßgebliche UX-Forschung)
- [Smashing Magazine — Mobile Onboarding: A Beginner's Guide](https://www.smashingmagazine.com/2014/08/mobile-onboarding-beginners-guide/) (Gesture-Erklärung) — MEDIUM
- [Pendo — Onboarding Best Practices](https://www.pendo.io/pendo-blog/how-to-create-in-app-onboarding-to-delight-your-mobile-users/), [Sendbird](https://www.sendbird.com/blog/mobile-app-onboarding), [VWO](https://vwo.com/blog/mobile-app-onboarding-guide/) — MEDIUM
- [Duolingo Help Center — What is a streak](https://www.duolingo.com/help/what-is-a-streak) (Freeze-Mechanik) — HIGH
- [Habitify — Learn about streak](https://intercom.help/habitify-app/en/articles/6113621-learn-about-streak-in-habitify) (Tages- vs. Wochenziel-Streaks) — MEDIUM-HIGH
- [Deconstructor of Fun — Duolingo Streaks Analysis](https://duolingo.deconstructoroffun.com/mechanics/streaks) — MEDIUM
- [The Sweet Setup — Streaks App](https://thesweetsetup.com/how-to-track-your-habits-using-streaks/) (Days-per-Week-Ziele) — MEDIUM
- [Apple Support — Activity Summary in Fitness](https://support.apple.com/guide/iphone/see-your-activity-summary-iph4c34a8a95/ios) (Tages-Ring-/Trends-Pattern) — HIGH
- Code-Inspektion `app/src/main/java/com/flowtimer/app/service/TimerState.kt` + `TimerEngine.kt` (Recording-Gap-Analyse) — HIGH (direkt verifiziert)
- `design/figma/KIT-ANALYSE.md` (Screen-/Funktions-Mapping des Kits) — projektaußen

---
*Feature research for: Workout-Rest-Timer-App (v1.1 — Dashboard, Historie, Onboarding, Redesign)*
*Researched: 2026-08-15*
