---
phase: 08-onboarding-permissions
reviewed: 2026-08-16T19:35:00Z
depth: standard
files_reviewed: 4
files_reviewed_list:
  - app/src/main/java/com/flowtimer/app/data/TimerPreferences.kt
  - app/src/main/java/com/flowtimer/app/ui/onboarding/OnboardingScreen.kt
  - app/src/main/java/com/flowtimer/app/MainActivity.kt
  - app/src/main/java/com/flowtimer/app/FlowtimerApp.kt
findings:
  critical: 0
  warning: 0
  info: 3
  total: 3
status: clean
---

# Phase 8: Code Review Report

**Status:** clean (0 Critical, 0 Warning, 3 Info — **APPROVED**)

## Summary

Kleiner, sauber abgegrenzter Slice: ein DataStore-Flag, eine eigenständige Screen, ein Umleitung in MainActivity. Keine Engine-/Recorder-/Service-Berührung — Kern-Loop-Risiko null. Permission-Diff leer (weiterhin exakt 6 Permissions, kein INTERNET). `allowBackup` unangetastet (Phase 9 / POL-01). Alle neuen Branches live ausgeführt (null/false/true-Gate, Skip vs. Los geht's, page±1, BackHandler).

## Findings

### I-08-1 — Permission-Deny ist endgültig für die Session (info)
Lehnt der Nutzer den Dialog ab, zeigt das Onboarding nie wieder und der Request feuert nie erneut (D-25: kein Blockieren, kein Spam). Der Timer funktioniert trotzdem; Notification-Feedback erst nach manueller Gewährung in den System-Settings. Bewusste D-25-Fortführung.

### I-08-2 — completeOnboarding fire-and-forget (info)
`appScope.launch { saveOnboardingDone() }` ohne Acknowledge. Stirbt der Prozess in der Millisekunde vor dem Write, erscheint das Onboarding beim nächsten Start erneut — idempotent, harmlos (Poll der Permission bleibt korrekt, da grant-state beim System liegt).

### I-08-3 — Onboarding über recovered Session (info)
Theoretischer Upgrade-Pfad: v1.0-Nutzer mit laufender Rest-Phase installiert v1.1 → nächster Start zeigt Onboarding, während der Engine-Timer weiterläuft. Kein Funktionsverlust (FGS startet beim Backgrounding wie in 06-03 bewiesen); rein theoretisch, da Updates den laufenden Rest praktisch nie überleben.

## Entscheidung

**APPROVED** — Phase 8 abgeschlossen. Alle 3 Info-Findings sind bewusste Trade-offs ohne Handlungsbedarf.
