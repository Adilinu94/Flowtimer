# Milestones

## v1.0 MVP (Shipped: 2026-08-15)

**Phases completed:** 3 phases, 7 plans, 37 tasks

**Key accomplishments:**

- Installierbare Compose-App (AGP 9.3, Kotlin 2.4, Compose BOM 2026.06) mit Primary-Black-Dark-Theme, Lime-Kreis-Progress-Ring, Raleway-Typografie und manuellem Start/Pause/Reset-Timer.
- Overtime-Count-up in Lime, Skip/Next-Set/Reset-Steuerungen mit Set-Zähler, Preset-Auswahl (60/90/120 + frei) und DataStore-Persistenz des Presets.
- Der Timer läuft jetzt in einem Foreground Service weiter (Screen aus, Tasche) und ist als Lock-Screen-Notification mit rückwärts zählendem Chronometer sichtbar.
- Die Notification ist jetzt vom Sperrbildschirm aus steuerbar (Pause/Start, Skip, Nächster Satz) und signalisiert das Rest-Ende mit Vibration + Chime (nur über Bluetooth-Kopfhörer). Der Sound ist per Zahnrad-Picker wählbar.
- MotionDetector mit One-Shot-Trigger-Sensoren (STATIONARY_DETECT/PICK_UP_GESTURE) und Accelerometer-Fallback, Sensitivitäts- und Mindest-Set-Dauer-Einstellungen im neuen SettingsScreen hinter dem Zahnrad
- Pick-up startet den Rest-Timer automatisch: TimerEngine implementiert MotionDetector.Listener, onSetFinished komponiert nextSet()+start() — Zero-Tap-Loop funktional, Overtime pro Set auf allen Pfaden verifiziert
- „Session starten"/„Beenden"-Flow komplett: Engine finalisiert startSession/endSession mit MotionDetector-Steuerung und ACTION_STOP-Self-Stop, UI-Buttons über dem Set-Zähler, Clean-Shutdown im UAT verifiziert (Sensoren deregistriert, Service + Wake-Lock + Notification gestoppt)

**UAT:** 10/10 bestanden (Emulator, Sensor-Simulation). **Security:** 6/6 Bedrohungen geschlossen, threats_open: 0. **Bugfixes im UAT:** stopService-No-Op beim Session-Ende behoben (ACTION_STOP-Self-Stop-Pfad).

---
