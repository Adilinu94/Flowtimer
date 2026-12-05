# -*- coding: utf-8 -*-
"""Vereinheitlicht B-21 und alle von der Fusion-Design-Entscheidung abhaengigen Stellen.
Alle Textliterale verwenden bewusst keine typografischen Anfuehrungszeichen,
damit sie als Python-Strings fehlerfrei bleiben."""
import io

P = r"G:\AI Agentur\Flowtimer\docs\UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md"
doc = io.open(P, encoding="utf-8").read()

Q = chr(8222)  # low double quote
QE = chr(34)   # gerades Anfuehrungszeichen

def q(text):
    """Wandelt |...| Marker in typografische Anfuehrungszeichen."""
    return text.replace("|Q|", Q).replace("|E|", QE)

subs = []

subs.append((
"| B-21 | Fusion-UI wird nicht \u00fcbernommen | `SetEntryHero`, `CalibrationWizardScreen`, `SensorWaveform` | Nur die Logik wird portiert, die Darstellung folgt Flowtimers Designsystem. |",
"| B-21 | **Fusion-Design f\u00fcr die neuen Z\u00e4hler-Fl\u00e4chen \u00fcbernehmen** | `SetEntryHero`, `CalibrationWizardScreen`, `SensorWaveform`, `FlowRepComponents`, `Buttons`, `ProgressRing`, `CountUpText` | Nutzerentscheidung: Das Fusion-Design bleibt ma\u00dfgeblich. Die Chip-Fl\u00e4chen werden als geschlossene **Design-Insel** in Fusion-Optik realisiert (Poppins, Lime, Border-Karten, 16-dp-Radien, 24-dp-Padding); Flowtimers bestehende Bildschirme behalten das Nothing-Design. Details: `## Fusion-Design in Flowtimer: \u00dcbernahme der Oberfl\u00e4chensprache`. |"))

subs.append((
"| F-4.5 | `SetEntryHero.kt` \u00b7 `SetEntryHero`, `RepHeroSection`, `LiveCountHero`, `LiveCountStartRow`, `RepSourceLine` | UI des Rep-Heros: gro\u00dfe Zahl, Quellenzeile (`AUTO` / `MANUELL KORRIGIERT` / `MANUELL` / `SENSOR GETRENNT`), Start-/Stopp-Aktion, Begr\u00fcndungstexte, wenn keine Kalibrierung oder kein Chip vorhanden ist. | **anpassen** \u2014 s. B-21 (Fusion-UI wird nicht \u00fcbernommen) |",
"| F-4.5 | `SetEntryHero.kt` \u00b7 `SetEntryHero`, `RepHeroSection`, `LiveCountHero`, `LiveCountStartRow`, `RepSourceLine` | UI des Rep-Heros: gro\u00dfe Zahl, Quellenzeile (`AUTO` / `MANUELL KORRIGIERT` / `MANUELL` / `SENSOR GETRENNT`), Start-/Stopp-Aktion, Begr\u00fcndungstexte, wenn keine Kalibrierung oder kein Chip vorhanden ist. | **anpassen** \u2014 s. B-21 (Struktur und Optik werden in Fusion-Design \u00fcbernommen, s. FD-4.1) |"))

subs.append((
"| F-4.6 | `SetEntryHero.kt` \u00b7 `SensorHeaderRow` | Sensor-Kopfzeile: Verbindungszustand, Signalqualit\u00e4t, Fehlertext, Connect/Disconnect. | **anpassen** \u2014 s. B-21 |",
"| F-4.6 | `SetEntryHero.kt` \u00b7 `SensorHeaderRow` | Sensor-Kopfzeile: Verbindungszustand, Signalqualit\u00e4t, Fehlertext, Connect/Disconnect. | **anpassen** \u2014 s. B-21 (Fusion-Optik, aber umbenannt in Z\u00e4hler, s. FD-4.2) |"))

subs.append((
"| F-4.7 | `SetEntryHero.kt` \u00b7 `RecountSuggestionRow`, `PlausibilityHintRow`, `CountedZeroHint` | Hinweise zu Nachz\u00e4hlvorschlag, Plausibilit\u00e4t und Null-Reps-Fall. | **anpassen** \u2014 s. B-21 |",
"| F-4.7 | `SetEntryHero.kt` \u00b7 `RecountSuggestionRow`, `PlausibilityHintRow`, `CountedZeroHint` | Hinweise zu Nachz\u00e4hlvorschlag, Plausibilit\u00e4t und Null-Reps-Fall. | **anpassen** \u2014 s. B-21 (Fusion-Optik) |"))

subs.append((
"| F-4.10 | `PlausibilityHint.kt` \u00b7 `PlausibilityHint`, `toHintOrNull` | Anzeigeform der Autokorrelations-Zweitmeinung; nur `SUSPICIOUS` wird gezeigt, `null` bedeutet \u201ekeine Aussage\". | **anpassen** \u2014 s. B-21 |",
"| F-4.10 | `PlausibilityHint.kt` \u00b7 `PlausibilityHint`, `toHintOrNull` | Anzeigeform der Autokorrelations-Zweitmeinung; nur `SUSPICIOUS` wird gezeigt, `null` bedeutet \u201ekeine Aussage\". | **anpassen** \u2014 s. B-21 (Fusion-Optik) |"))

subs.append((
"| F-4.11 | `RecountSuggestion.kt` \u00b7 `RecountSuggestion`, `toSuggestionOrNull` | Nachz\u00e4hlvorschlag mit konkreter Zahl; nur bei `Confidence.HIGH` **und** Abweichung. | **anpassen** \u2014 s. B-21 |",
"| F-4.11 | `RecountSuggestion.kt` \u00b7 `RecountSuggestion`, `toSuggestionOrNull` | Nachz\u00e4hlvorschlag mit konkreter Zahl; nur bei `Confidence.HIGH` **und** Abweichung. | **anpassen** \u2014 s. B-21 (Fusion-Optik) |"))

subs.append((
"| F-4.14 | `SensorWaveform.kt` \u00b7 `SensorWaveform` | Rollierende Wellenform der Beschleunigungsmagnitude mit Peak-Blitz, feste Skala (Ruhe sieht nicht aus wie Bewegung). | **anpassen** \u2014 s. B-21 |",
"| F-4.14 | `SensorWaveform.kt` \u00b7 `SensorWaveform` | Rollierende Wellenform der Beschleunigungsmagnitude mit Peak-Blitz, feste Skala (Ruhe sieht nicht aus wie Bewegung). | **anpassen** \u2014 s. B-21 (1:1 in Fusion-Optik, s. FD-4.6) |"))

subs.append((
"| F-4.16 | `CalibrationWizardScreen.kt` \u00b7 `CalibrationWizardScreen` | Wizard-UI mit Stepper, Live-Signal, Review-Fakten, Stufenwiederholung und R\u00fccksprung. | **anpassen** \u2014 s. B-21 |",
"| F-4.16 | `CalibrationWizardScreen.kt` \u00b7 `CalibrationWizardScreen` | Wizard-UI mit Stepper, Live-Signal, Review-Fakten, Stufenwiederholung und R\u00fccksprung. | **anpassen** \u2014 s. B-21 (als Ganzes in Fusion-Optik, s. FD-4.3) |"))

subs.append((
"| F-4.20 | `TrainScreen.kt` \u00b7 `TrainScreen` | Bildschirm, der die Konsole rendert. | **nicht \u00fcbernehmen** \u2014 Flowtimer hat eigene B\u00fchne, s. B-21 |",
"| F-4.20 | `TrainScreen.kt` \u00b7 `TrainScreen` | Bildschirm, der die Konsole rendert. | **nicht \u00fcbernehmen** \u2014 Flowtimer hat eigene B\u00fchne; nur die Z\u00e4hler-Insel wird \u00fcbernommen (s. B-21, FD-4.1) |"))

# Matrixzeilen
matrix_new = {
"F-4.5": (
"| F-4.5 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCounterPanel` (neue Komponente) | **B-21**: Fusions Rep-Hero wird **nicht** \u00fcbernommen. In Flowtimers Nothing-B\u00fchne wird der Z\u00e4hler als eigener Block in der WORK-Ansicht realisiert: Zahl in der bestehenden Zahlrolle, Herkunft als Label-Zeile, Aktionen als bestehende Glas-Kreise. | TP-4.1, TP-6.8 |",
"| F-4.5 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCounterPanel` (neue Komponente, Fusion-Optik) | **B-21**: Fusions Rep-Hero wird **in Struktur und Optik \u00fcbernommen** (s. FD-4.1): gro\u00dfe Zahl in Poppins Bold 48 sp, Lime, tabellarisch, z\u00e4hlend; Wellenform darunter; Herkunftszeile darunter; Lime-Prim\u00e4raktion. Umgesetzt als Komponente der Fusion-Design-Insel. | TP-4.1, TP-6.8 |"),
"F-4.6": (
"| F-4.6 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorStatusRow` | **B-21**: Statuszeile (Verbindung, Qualit\u00e4t, Fehler) im Flowtimer-Stil; Fusion-Kopfzeile wird nicht \u00fcbernommen. | TP-4.1, TP-6.8 |",
"| F-4.6 | **anpassen** | `com.flowtimer.app.ui.sensor.RepCounterHeader` | **B-21**: Fusions Kopfzeile wird in der Insel \u00fcbernommen, aber **umbenannt**: das Wort Sensor bleibt in Flowtimer dem Handy-Sensor vorbehalten, der Chip hei\u00dft Z\u00e4hler (s. FD-4.2). | TP-4.1, TP-6.8 |"),
"F-4.7": (
"| F-4.7 | **anpassen** | `com.flowtimer.app.ui.sensor.RecountHint`, `PlausibilityHintRow`, `CountedZeroHint` | **B-21**: Inhalt identisch, Darstellung nach Flowtimer-Regeln (Mono-Label, `TextSecondary`, Hinweiszeile mit `liveRegion`). | TP-4.1, TP-6.8 |",
"| F-4.7 | **anpassen** | `com.flowtimer.app.ui.sensor.RecountHint`, `PlausibilityHintRow`, `CountedZeroHint` | **B-21**: Inhalt identisch, Darstellung in der Insel (Fusion-Optik); die `liveRegion`-Semantik wird unver\u00e4ndert \u00fcbernommen (Assertive, weil die Hinweise nur bis zum Loggen gelten). | TP-4.1, TP-6.8 |"),
"F-4.10": (
"| F-4.10 | **anpassen** | `com.flowtimer.app.ui.sensor.toHintOrNull()` | **B-21**: unver\u00e4ndert portieren (nur `SUSPICIOUS` sichtbar, `null` = keine Aussage). | TP-4.1 |",
"| F-4.10 | **anpassen** | `com.flowtimer.app.ui.sensor.toHintOrNull()` | **B-21**: unver\u00e4ndert portieren (nur `SUSPICIOUS` sichtbar, `null` = keine Aussage); Darstellung in der Insel. | TP-4.1 |"),
"F-4.11": (
"| F-4.11 | **anpassen** | `com.flowtimer.app.ui.sensor.toSuggestionOrNull()` | **B-21**: unver\u00e4ndert portieren. | TP-4.1 |",
"| F-4.11 | **anpassen** | `com.flowtimer.app.ui.sensor.toSuggestionOrNull()` | **B-21**: unver\u00e4ndert portieren; Darstellung in der Insel. | TP-4.1 |"),
"F-4.12": (
"| F-4.12 | **anpassen** | `com.flowtimer.app.ui.sensor.SetReportText` | **B-21**: Volltext f\u00fcr das Diagnose-Panel, knapper Text f\u00fcr einen Hinweisbalken. Flowtimer hat keine Snackbar-Infrastruktur im Stage-Kontext \u2192 der Satz-Report wird als **Zeile unter dem Z\u00e4hler** angezeigt. | TP-4.1, TP-6.5 |",
"| F-4.12 | **anpassen** | `com.flowtimer.app.ui.sensor.SetReportText` | **B-21**: Volltext f\u00fcr das Diagnose-Panel, knapper Text f\u00fcr einen Hinweisbalken. Flowtimer hat keine Snackbar-Infrastruktur im Stage-Kontext \u2192 der Satz-Report wird als **Zeile unter dem Z\u00e4hler** in der Insel angezeigt. | TP-4.1, TP-6.5 |"),
"F-4.14": (
"| F-4.14 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorWaveform` | **B-21**: Inhalt portieren (feste Skala, `drawWithCache`, `FloatArray`-Snapshot); Darstellung nach Flowtimer-Regeln (wei\u00dfes Signal, `TextDisplay`). | TP-4.1, TP-6.8 |",
"| F-4.14 | **anpassen** | `com.flowtimer.app.ui.sensor.SensorIslandWaveform` | **B-21**: **1:1 in Fusion-Optik \u00fcbernommen** (feste Skala 3 g, `drawWithCache`, `FloatArray`-Snapshot, Lime-Kurve) \u2014 s. FD-4.6. | TP-4.1, TP-6.8 |"),
"F-4.16": (
"| F-4.16 | **anpassen** | `com.flowtimer.app.ui.sensor.CalibrationWizardScreen` | **B-21**: Wizard-UI wird **neu in Flowtimers Sprache** gebaut (Stepper, Live-Signal, Review-Fakten), nicht \u00fcbernommen. | TP-4.2, TP-6.8 |",
"| F-4.16 | **anpassen** | `com.flowtimer.app.ui.sensor.CalibrationWizardScreen` (Fusion-Optik) | **B-21**: Wizard wird **als Ganzes in Fusion-Optik \u00fcbernommen** (Stepper, Live-Signal, Review-Fakten, Stufenwiederholung, R\u00fccksprung) \u2014 s. FD-4.3. | TP-4.2, TP-6.8 |"),
}

subs.append((
"| N-3 | Kein Wechsel des UI-Systems | Flowtimer bleibt in der Nothing-Dark-Sprache (Doto/Space Grotesk/Space Mono, Wei\u00df als Signal, `#D71921` nur f\u00fcr Alarm/\u00dcberzeit/Destruktiv). Fusions Oberfl\u00e4chen werden **nicht** \u00fcbernommen, nur ihre Logik. |",
"| N-3 | Kein Wechsel des UI-Systems **au\u00dferhalb der neuen Z\u00e4hler-Fl\u00e4chen** | Flowtimers bestehende Bildschirme bleiben in der Nothing-Dark-Sprache (Doto/Space Grotesk/Space Mono, Wei\u00df als Signal, `#D71921` nur f\u00fcr Alarm/\u00dcberzeit/Destruktiv). Die **neuen Chip-Fl\u00e4chen** werden als geschlossene Design-Insel in Fusion-Optik realisiert (Nutzerentscheidung, s. `## Fusion-Design in Flowtimer`). |"))

subs.append((
"3. **Ehrlichkeit \u00fcber den Evidenzstand.** Was auf synthetischen Signalen belegt ist, wird als solches gekennzeichnet; was auf echter Hardware unbest\u00e4tigt ist, wird als offener Nachweis gef\u00fchrt (`## Blocker und offene Nachweise`).",
"3. **Ehrlichkeit \u00fcber den Evidenzstand.** Was auf synthetischen Signalen belegt ist, wird als solches gekennzeichnet; was auf echter Hardware unbest\u00e4tigt ist, wird als offener Nachweis gef\u00fchrt (`## Blocker und offene Nachweise`).\n5. **Ein Designsystem pro Bildschirm.** Die Chip-Fl\u00e4chen folgen dem Fusion-Design (Nutzerentscheidung), der Rest der App dem Nothing-Contract. Beide Systeme sind in sich geschlossen; die Grenze liegt an genau einer Stelle (dem Z\u00e4hlerblock in der B\u00fchne). Details: `## Fusion-Design in Flowtimer: \u00dcbernahme der Oberfl\u00e4chensprache`."))

applied = 0
for a, b in subs:
    if a not in doc:
        print("NICHT GEFUNDEN:", a[:100].replace("\n", " "))
        continue
    doc = doc.replace(a, b, 1)
    applied += 1

for k, (a, b) in matrix_new.items():
    if a not in doc:
        print("MATRIX NICHT GEFUNDEN:", k)
        continue
    doc = doc.replace(a, b, 1)
    applied += 1

io.open(P, "w", encoding="utf-8", newline="").write(doc)
print("Ersetzungen:", applied, "von", len(subs) + len(matrix_new))
