---
phase: 3
slug: motion-erkennung-session-polish
status: verified
threats_open: 0
asvs_level: 1
created: 2026-08-15
---

# Phase 3 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| App ↔ Sensor-HAL | SensorManager/Trigger-Sensoren liefern Beschleunigungsdaten | Motion-Rohdaten (Privacy-relevant, verbleiben in-process) |
| App ↔ SAF ContentProvider | Nutzer wählt eigene Sound-Datei (Ringtone-Picker / GetContent) | Audio-Datei (benutzerseitig autorisiert) |
| App ↔ Lokaler Speicher | DataStore-Präferenzen + filesDir/sounds | Nicht-sensible Settings (Ints, URI-Strings) |
| App ↔ System-Dienste | Foreground-Service, Notification, Wake-Lock | Timer-State (nur App-interne Intents) |

---

## Threat Register

| Threat ID | Category | Component | Disposition | Mitigation | Status |
|-----------|----------|-----------|-------------|------------|--------|
| T-03-01 | Information Disclosure | MotionDetector (Accelerometer-Rohdaten) | accept | Kein INTERNET-Permission im Manifest → Off-Device-Exfiltration strukturell unmöglich; keine Log-Ausgaben von Sensorwerten; Daten verbleiben im App-Prozess | closed |
| T-03-02 | Denial of Service (Akku/Ressourcen) | TimerService + Wake-Lock-Lifecycle | mitigate | endSession() stoppt Service via ACTION_STOP-Self-Stop-Pfad (Fix fe5db2c, UAT-verifiziert: Service gestoppt, Notification weg); Wake-Lock-Release bei phase != Running und in onDestroy; zusätzlich Idle-Timeout (10 min) als Fallback | closed |
| T-03-03 | Tampering (Path Traversal) | Custom-Sound-Import in SettingsScreen | mitigate | Ziel-Dateiname vollständig generiert (`custom_chime_<timestamp>`) — keine nutzerkontrollierten Pfadsegmente; Quelle ist SAF-geprüfte URI; Exceptions werden abgefangen | closed |
| T-03-04 | Information Disclosure | DataStore timer_prefs | accept | Werte nicht sensibel (Sensitivität 0-2, Preset, Sound-URI, Min-Dauer); Speicher in App-Sandbox (/data/user/0) | closed |
| T-03-05 | Spoofing / Elevation | TimerService-Intent-Schnittstelle | mitigate | `android:exported="false"` — externe Intent-Injektion unmöglich; alle PendingIntents FLAG_IMMUTABLE; onStartCommand filtert Actions via when (unbekannte = No-Op) | closed |
| T-03-06 | Denial of Service (Crash) | Sensor-Verfügbarkeit | mitigate | `getDefaultSensor(...) == null`-Checks für alle Sensortypen mit Accelerometer-Fallback; sensorManager null-safe; Re-Arm-Fehler degrade auf Fallback statt Crash | closed |

*Status: open · closed*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-1 | T-03-01 | Beschleunigungsdaten könnten theoretisch Aktivitätsmuster inferieren — verbleiben aber im Prozess, App besitzt kein INTERNET-Permission, keine Telemetrie | Security-Audit (inline) | 2026-08-15 |
| AR-2 | T-03-04 | `allowBackup="true"`: nicht-sensible Präferenzen landen in Android-Backups. Empfehlung für Release: `allowBackup="false"` setzen | Security-Audit (inline) | 2026-08-15 |
| AR-3 | — | Importierte Sound-Dateien akkumulieren in filesDir/sounds (kein Aufräumen alter Imports). Hygiene-Thema, kein Sicherheitsblocker | Security-Audit (inline) | 2026-08-15 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-08-15 | 6 | 6 | 0 | Retroactive-STRIDE inline audit (gsd-secure-phase, register_authored_at_plan_time: false) |

**Audit-Modus:** Retroactive-STRIDE — Phase-3-Pläne enthielten keinen `<threat_model>`-Block; Register wurde aus den Implementierungsdateien aufgebaut (MotionDetector.kt, TimerEngine.kt, TimerService.kt, TimerNotificationBuilder.kt, TimerScreen.kt, SettingsScreen.kt, AndroidManifest.xml) und anschließend per Quellcode-Verifikation geprüft.

**Verifikations-Evidenz:**
- Manifest: minimale Permissions (FOREGROUND_SERVICE, FGS_SPECIAL_USE, POST_NOTIFICATIONS, VIBRATE, BLUETOOTH_CONNECT, WAKE_LOCK — **kein INTERNET**)
- TimerService `exported=false` + `foregroundServiceType=specialUse` mit PROPERTY_SPECIAL_USE_FGS_SUBTYPE
- PendingIntent FLAG_IMMUTABLE (TimerNotificationBuilder.kt:88,98)
- Sound-Import: generierter Zielname (TimerScreen.kt:83)
- Wake-Lock-Release-Pfade (TimerService.kt:90,111)
- Sensor-Null-Safety (MotionDetector.kt start()/stop()/rearm*)

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-08-15
