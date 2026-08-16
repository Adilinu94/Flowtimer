---
phase: 08-onboarding-permissions
plan: 01
completed: 2026-08-16T19:30:00Z
requirements: [ONB-01, ONB-02]
status: verified-live
verification: emulator-api35
---

# 08-01: Onboarding & Permission-Flow — Ergebnis

## Was gebaut wurde

1. **TimerPreferences** (`app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt`)
   - `ONBOARDING_DONE_KEY = booleanPreferencesKey("onboarding_done")`
   - `onboardingDone: Flow<Boolean>` (Default `false` — v1.0-Bestandsnutzer sehen das Onboarding einmalig, weil der Key bei ihnen nicht existiert)
   - `suspend fun saveOnboardingDone()`

2. **OnboardingScreen** (`app/src/main/java/com/flowtimer/app/ui/onboarding/OnboardingScreen.kt`)
   - 3 Seiten: Willkommen (Zero-Tap-Versprechen), „Ablegen = Set", „Aufheben = Rest" inkl. Notification-Nutzwert-Erklärung („…damit er auch bei gesperrtem Display durchkommt")
   - Eigener Glass-Kontext (LayerBackdrop + AmbientBackground, identisches Muster wie AppRoot — die aufgenommene Layer enthält nur den Gradienten, kein Rekursions-Risiko)
   - Phone-Glyph als Canvas: animierte Rotation (aufrecht → flach → aufrecht), Lime-Screen (Set) bzw. Lime-Countdown-Bogen (Rest)
   - Dots (3), Skip oben rechts, Button „Weiter" → „Los geht's", BackHandler geht eine Seite zurück
   - 8 neue Strings in `values/strings.xml` (deutsch)

3. **FlowtimerApp**: `completeOnboarding()` — persistiert das Flag im bestehenden appScope (IO)

4. **MainActivity**
   - `requestNotificationPermission()` aus `onCreate` ENTFERNT (kein Cold-Start-Spam mehr)
   - Gate: `onboardingDone == null` → leerer Frame (kein Flash der falschen Screen), `false` → OnboardingScreen, `true` → AppRoot
   - `onFinish` (sowohl „Los geht's" als auch „Überspringen"): Flag speichern + einmaliger Permission-Request

## Live-Verifikation (Emulator, API 35, 2026-08-16)

| # | Szenario | Ergebnis |
|---|----------|----------|
| 1 | `pm clear` + Kaltstart → Onboarding Seite 1 | ✅ Screenshot: Titel, Skip, Glyph im Glas-Kreis, Dot 1 aktiv, „Weiter" |
| 2 | „Weiter" → Seite 2 „Ablegen = Set" | ✅ Glyph liegt (−78°), Lime-Screen, Dot 2 |
| 3 | „Weiter" → Seite 3 „Aufheben = Rest" | ✅ Glyph aufrecht, Lime-Countdown-Bogen, Button „Los geht's" |
| 4 | „Los geht's" → Permission-Dialog | ✅ Systemdialog „Flowtimer darf Benachrichtigungen senden?", Zulassen → granted=true (USER_SET) |
| 5 | Danach AppRoot | ✅ Timer-Screen (00:00, Presets, „Sitzung starten") |
| 6 | Kaltstart danach | ✅ Direkt Timer-Screen, kein Onboarding, kein Permission-Re-Prompt, Permission bleibt granted |
| 7 | Skip-Pfad (`pm clear`, „Überspringen" auf Seite 1) | ✅ Permission-Dialog feuert auch vom Skip, Allow → Timer |
| 8 | Kaltstart nach Skip | ✅ Kein Onboarding mehr |
| 9 | Crash-Buffer über alle Szenarien | ✅ 0 Einträge |

## Requirements-Abdeckung

- **ONB-01** ✅ — 3-seitig, überspringbar (Skip live getestet), erklärt den Zero-Tap-Loop
- **ONB-02** ✅ — Permission genau einmal nach Onboarding (Cold-Start-Request entfernt), Nutzwert im Onboarding-Text erklärt; einmalig pro Installation (USER_SET, kein Re-Prompt)

## Hinweise

- Der Permission-Dialog erschien im zweiten Durchlauf auf Englisch — Emulator-Locale-Sideeffect nach `pm clear`, kein App-Verhalten (App-Strings sind deutsch, live verifiziert im ersten Durchlauf).
- UI-Automator-Dumps lieferten in dieser Session teils stale Trees (fremde App); verifiziert wurde per Screenshot + `ui_describe` + `dumpsys` (Focus/Permission) — jeweils Ground Truth.
