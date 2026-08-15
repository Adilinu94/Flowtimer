# Phase 1 Research: App-Grundgerust & manueller Timer

**Erstellt:** 2026-08-15
**Zweck:** Technische Grundlagen fur die Planung von Phase 1

---

## 1. Android Project Scaffold (Kotlin + Compose)

### Empfohlene Versionen (Stand Mitte August 2026)

| Komponente | Version | Anmerkung |
|---|---|---|
| **Kotlin** | `2.4.0` | Neueste stabile Version (3. Juni 2026). 2.4.20-RC ist vorhanden, aber fur Produktion nicht empfohlen. |
| **AGP (Android Gradle Plugin)** | `9.3.0` | Neueste stabile Version (Juli 2026). AGP 9.0 brachte integriertes Kotlin-Support. |
| **Compose BOM** | `2026.06.01` | Mappt auf Compose Core 1.11.x. Alternativ `2026.04.01` fur 1.11.0. |
| **compileSdk** | `36` | Aktuellste stabile API-Ebene fur Android 16 (mid-2026). |
| **minSdk** | `26` | Per D-01 festgelegt (Android 8.0, Notification-Channels fur Phase 2). |
| **targetSdk** | `36` | Gleicht compileSdk. |
| **Gradle** | `8.12+` | Kompatibel mit AGP 9.3. |
| **JDK** | `21` | AGP 9.x erfordert JDK 21. |

### Gradle-Setup (build.gradle.kts, Projekt-Ebene)

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // Hilt erst bei Bedarf; Phase 1 kann manuell starten
}
```

Empfehlung: **Version Catalog** (`libs.versions.toml`) nutzen fur konsistentes Dependency-Management.

### Gradle-Setup (build.gradle.kts, App-Modul)

```kotlin
android {
    namespace = "com.flowtimer.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.flowtimer.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        compose = true
    }

    kotlinOptions {
        jvmTarget = "21"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
```

### Architecture-Entscheidung: Single Screen, Keine Navigation

Per D-16 gibt es nur einen einzigen Timer-Screen. Daher:

- **Single `MainActivity`** mit einem Root-Composable (`TimerScreen`).
- **Kein Jetpack Navigation Component** -- unnutiger Overhead fur einen Screen.
- Wenn in spateren Phasen weitere Screens hinzukommen (Einstellungen, Workout Summary), kann `NavController`/`NavHost` hinzugefugt werden, ohne die Activity-Struktur zu andern.

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FlowtimerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FlowtimerTheme.colors.background
                ) {
                    TimerScreen()
                }
            }
        }
    }
}
```

### Portrait-Lock (D-02)

In `AndroidManifest.xml`:
```xml
<activity
    android:name=".MainActivity"
    android:screenOrientation="portrait"
    android:exported="true">
```

### Gotchas

- **AGP 9.x Breaking Change:** AGP 9.0 entfernte die Notwendigkeit des separaten `kotlin-android` Plugins in bestimmten Konfigurationen. Die `kotlin-compose` Compiler-Plugin-IDs mussen korrekt konfiguriert sein. `kotlin("plugin.compose")` in der Plugin-Section.
- **Compose Compiler ist jetzt Teil des Kotlin-Compilers** seit Kotlin 2.0+. Kein separates `compose-compiler` Dependency mehr.
- **JDK 21 ist Pflicht** fur AGP 9.x. Vorherige JDK-Versionen funktionieren nicht.

---

## 2. Compose Timer UI: Kreis-Progress-Countdown

### Ansatz: Custom Canvas (keine externe Library)

Externe Libraries fur Circular Progress sind fur diesen Anwendungsfall nicht empfohlen:
- Sie erzeugen unnutige Dependencies.
- Das benotigte Verhalten (Countdown-basierte Animation, Spring Motion, Count-up nach 0) ist zu spezifisch.
- Custom Canvas ist fully kontrollierbar und performant.

### Kernmuster: `drawArc` auf `Canvas`

```kotlin
@Composable
fun CountdownRing(
    progress: Float,         // 0.0 = abgelaufen, 1.0 = volles Zeit
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,
    backgroundColor: Color = Color(0x1AFFFFFF),  // Sehr dezenter Track
    foregroundColor: Color = FlowtimerColors.SignatureLime,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ring-progress"
    )

    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        // Background-Track: voller Kreis
        drawArc(
            color = backgroundColor,
            startAngle = -90f,           // Start oben (12-Uhr-Position)
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Foreground-Progress: abnehmender Bogen
        val sweep = animatedProgress * 360f
        drawArc(
            color = foregroundColor,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
```

**Schlussel-Design-Entscheidungen:**
- `startAngle = -90f` startet den Bogen oben (12-Uhr), das ist der naturliche Startpunkt fur einen Timer.
- `sweepAngle = progress * 360f` — wenn progress von 1.0 auf 0.0 abfallt, schrumpft der Bogen.
- `StrokeCap.Round` fur abgerundete Enden (matches das Premium-Feeling).
- `spring()` Animation mit `DampingRatioNoBouncy` fur smooth, aber nicht ubertrieben bounce-y Verhalten. Fur die Brand-Motion ("Smooth Spring Animation") passt `stiffness = MediumLow`.

### Hero-Zahl im Zentrum

```kotlin
@Composable
fun TimerDisplay(
    seconds: Int,
    isOvertime: Boolean,
    modifier: Modifier = Modifier
) {
    val displayText = if (isOvertime) {
        "+${formatTime(seconds)}"
    } else {
        formatTime(seconds)
    }

    Text(
        text = displayText,
        style = FlowtimerTheme.typography.hero,
        color = if (isOvertime) {
            FlowtimerColors.SignatureLime  // Lime bei Overtime
        } else {
            Color.White
        },
        modifier = modifier
    )
}
```

### Großer Ring mit zentraler Zahl — Layout

```kotlin
@Composable
fun TimerRingSection(
    progress: Float,
    seconds: Int,
    isOvertime: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(280.dp)
    ) {
        CountdownRing(progress = progress)
        TimerDisplay(
            seconds = seconds,
            isOvertime = isOvertime
        )
    }
}
```

### Animation-Strategie

| Element | Animation | Spec |
|---|---|---|
| Progress Ring | `animateFloatAsState` mit `spring()` | `DampingRatioNoBouncy, StiffnessMediumLow` |
| Zahlenwechsel | `AnimatedContent` mit `slideInVertically`/`slideOutVertically` | 300ms, `easeInOut` |
| Overtime-Umschaltung | Farbanimation mit `animateColorAsState` | `spring()` |
| Button-Presse | Scale-Animation | 250ms ease per Brand-System |

### Gotchas

- **`animateFloatAsState` re-compose Problem:** Wenn `progress` jede Sekunde springt (1.0, 0.983, 0.967, ...), interpoliert `animateFloatAsState` flussig dazwischen. Bei sehr schnellen Updates (< 16ms) kann es zu Uberlastung kommen, aber bei 1s-Intervallen ist das kein Problem.
- **Canvas Recomposition:** `Canvas` ist ein "smart" Composable — es recomposed nur, wenn sich Parameter andern. `Modifier.size()` und `strokeWidth` sollten als `remember`-werte oder Konstanten gehalten werden.
- **Große Schrift + Overtime-Pluszeichen:** Die Hero-Typografie (72-96dp) muss gescalt werden. `"+0:07"` ist breiter als `"1:30"`. Mit `maxLines = 1` und `softWrap = false` und einem fixierten `Box`-Container losen.

---

## 3. Timer State Management

### Architektur: ViewModel + StateFlow + Coroutines

```
MainActivity
  -> FlowtimerTheme
    -> TimerScreen (Composable)
      -> TimerViewModel (ViewModel, injected oder manuell)
        -> TimerState (StateFlow<TimerUiState>)
        -> TimerRepository (optional, fur Persistenz)
```

### TimerUiState

```kotlin
data class TimerUiState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingSeconds: Int = 0,
    val overtimeSeconds: Int = 0,
    val selectedPreset: Int = 90,     // Default 90s
    val currentSet: Int = 1,
    val totalSets: Int = 0,           // 0 = unbegrenzt
)

enum class TimerPhase {
    Idle,        // Vor dem ersten Start
    Running,     // Countdown lauft
    Paused,      // Angehalten
    Overtime,    // Uber 0 hinaus gezahlt
}
```

### TimerViewModel Kern-Struktur

```kotlin
class TimerViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    fun start() {
        val state = _uiState.value
        if (state.phase == TimerPhase.Idle || state.phase == TimerPhase.Paused) {
            _uiState.update { it.copy(phase = TimerPhase.Running) }
            startCountdown()
        }
    }

    fun pause() {
        countdownJob?.cancel()
        _uiState.update { it.copy(phase = TimerPhase.Paused) }
    }

    fun reset() {
        countdownJob?.cancel()
        _uiState.update { current ->
            current.copy(
                phase = TimerPhase.Idle,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0
            )
        }
    }

    fun skip() {
        countdownJob?.cancel()
        nextSet()
    }

    fun nextSet() {
        _uiState.update { current ->
            current.copy(
                currentSet = current.currentSet + 1,
                remainingSeconds = current.selectedPreset,
                overtimeSeconds = 0,
                phase = TimerPhase.Idle
            )
        }
    }

    fun selectPreset(seconds: Int) {
        _uiState.update { current ->
            current.copy(
                selectedPreset = seconds,
                remainingSeconds = if (current.phase == TimerPhase.Idle) seconds else seconds
            )
        }
        // D-11: Live-Wechsel wahrend laufendem Timer
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)  // 1 Sekunde pro Tick
                _uiState.update { current ->
                    if (current.remainingSeconds > 0) {
                        current.copy(remainingSeconds = current.remainingSeconds - 1)
                    } else {
                        // D-05: Count-up nach Erreichen von 0
                        current.copy(
                            phase = TimerPhase.Overtime,
                            overtimeSeconds = current.overtimeSeconds + 1
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
    }
}
```

### Countdown-Up-Ubergang (D-05)

Wenn `remainingSeconds` 0 erreicht:
1. `phase` wechselt zu `TimerPhase.Overtime`.
2. `overtimeSeconds` startet bei 0 und inkrementiert jede Sekunde.
3. Die UI zeigt `"+0:01"`, `"+0:02"`, usw.
4. Der Progress Ring bleibt bei 0 (oder kann optional einen zweiten "Uberlauf"-Ring anzeigen).

### Set-Zahler (D-07)

- `currentSet` startet bei 1 und wird bei `nextSet()` inkrementiert.
- Angezeigt als "Set 3 · 90 s" auf dem Screen (D-18).
- Es gibt kein Limit (`totalSets = 0` = unbegrenzt), aber die UI zeigt die aktuelle Set-Nummer.

### Persistenz: DataStore Preferences (D-10)

```kotlin
class TimerPreferences(private val context: Context) {
    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
        name = "timer_prefs"
    )

    companion object {
        val SELECTED_PRESET_KEY = intPreferencesKey("selected_preset")
    }

    val selectedPreset: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_PRESET_KEY] ?: 90  // Default
    }

    suspend fun saveSelectedPreset(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_PRESET_KEY] = seconds
        }
    }
}
```

**Integration ins ViewModel:**
```kotlin
// Im ViewModel Konstruktor:
init {
    viewModelScope.launch {
        timerPreferences.selectedPreset.collect { preset ->
            _uiState.update { it.copy(selectedPreset = preset, remainingSeconds = preset) }
        }
    }
}

// Beim Preset-Wechsel:
fun selectPreset(seconds: Int) {
    viewModelScope.launch {
        timerPreferences.saveSelectedPreset(seconds)
    }
    _uiState.update { ... }
}
```

### DI-Entscheidung (Claude's Discretion)

**Empfehlung fur Phase 1: Manuelle DI, kein Hilt.**

Begrundung:
- Eine einzige Activity mit einem ViewModel und einer Preferences-Klasse.
- Hilt fugt Boot-Overhead und komplextat hinzu, die in Phase 1 nicht needed ist.
- `TimerPreferences` kann per `context.dataStore` einfach erstellt werden.
- Wenn Phase 2 den Foreground Service und Phase 3 Sensoren hinzufugt, kann Hilt eingefuhrt werden — die Umstellung ist incremental moglich.

**Alternativ:** `viewModelFactory` manuell definieren, falls `TimerPreferences` in den ViewModel-Konstruktor injiziert werden soll:
```kotlin
val viewModel: TimerViewModel by viewModels {
    TimerViewModelFactory((application as FlowtimerApp).timerPreferences)
}
```

### Gotchas

- **`delay(1000L)` Drift:** `delay` ist nicht exakt 1000ms — es driftet uber lange Zeitrume. Fur einen Fitness-Timer ist das akzeptabel (Abweichung < 1% uber Minuten). Fur exakte Zeiterfassung (Phase 3) sollte man `System.currentTimeMillis()` als Referenz verwenden und `delay` nur fur UI-Updates nutzen.
- **Job-Cancellation bei Process Death:** Wenn der Prozess vom System getotet wird, geht der Timer-Stand verloren. Das ist in Phase 1 in Ordnung (kein Foreground Service). Phase 2 lost dies.
- **ViewModel-Factory:** Ohne Hilt muss eine custom `ViewModelProvider.Factory` erstellt werden, wenn der ViewModel Konstruktor-Parameter hat. Alternativ kann `TimerPreferences` als Singleton in der Application-Klasse gehalten werden und der ViewModel holt es sich dort.

---

## 4. Design System Implementation in Compose

### Color-Objekt

```kotlin
object FlowtimerColors {
    val PrimaryBlack = Color(0xFF0D0D0D)
    val PureWhite = Color(0xFFFFFFFF)
    val SignatureLime = Color(0xFFDFFF2F)
    val SoftGray = Color(0xFFF5F5F5)
    val BorderGray = Color(0xFFEAEAEA)
    val NeutralTextGray = Color(0xFF6B6B6B)

    // Abgeleitete Farben
    val Background = PrimaryBlack          // D-14
    val OnBackground = PureWhite
    val Primary = SignatureLime             // Primary CTA
    val OnPrimary = PrimaryBlack
    val Secondary = PrimaryBlack           // Secondary Button
    val OnSecondary = PureWhite
    val Surface = Color(0xFF1A1A1A)         // Card-Hintergrund auf Dark
    val OnSurface = PureWhite
    val TextPrimary = PureWhite
    val TextSecondary = NeutralTextGray
}
```

**Hinweis:** Kein Material3-Theme-Override der `colorScheme` — stattdessen ein eigenes `FlowtimerTheme`-Objekt, das die Farben als einfache Properties exponiert. Das ist sauberer und vermeidet Konflikte mit Material-Defaults.

### Theme-Struktur

```kotlin
object FlowtimerTheme {
    val colors = FlowtimerColors
    val typography = FlowtimerTypography
    val spacing = FlowtimerSpacing
    val radius = FlowtimerRadius
}

// In der Composable:
FlowtimerTheme.colors.background
FlowtimerTheme.typography.hero
FlowtimerTheme.spacing.lg
FlowtimerTheme.radius.pill
```

### Typografie: Raleway

**Entscheidung: Gebundene `.ttf` Dateien (nicht Google Fonts Provider).**

Begrundung:
- Offline-Nutzung ist fur einen Fitness-Timer wichtig (Gym ohne WLAN).
- Der Downloadable-Font-Provider erfordert Netzwerk beim ersten Start.
- Raleway `.ttf` Dateien sind klein (~100KB pro Gewicht).

**Einbindung:**

1. Raleway `.ttf` Dateien von Google Fonts herunterladen (Gewichte: 400, 600, 700, 800).
2. Platzieren in `app/src/main/res/font/`:
   - `raleway_regular.ttf` (400)
   - `raleway_semibold.ttf` (600)
   - `raleway_bold.ttf` (700)
   - `raleway_extrabold.ttf` (800)
3. Res-Font-Familie in `res/font/raleway_family.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<font-family xmlns:android="http://schemas.android.com/apk/res/android">
    <font android:fontStyle="normal" android:fontWeight="400"
          android:font="@font/raleway_regular"/>
    <font android:fontStyle="normal" android:fontWeight="600"
          android:font="@font/raleway_semibold"/>
    <font android:fontStyle="normal" android:fontWeight="700"
          android:font="@font/raleway_bold"/>
    <font android:fontStyle="normal" android:fontWeight="800"
          android:font="@font/raleway_extrabold"/>
</font-family>
```

4. Compose FontFamily:
```kotlin
val Raleway = FontFamily(
    Font(R.font.raleway_regular, FontWeight.Normal),
    Font(R.font.raleway_semibold, FontWeight.SemiBold),
    Font(R.font.raleway_bold, FontWeight.Bold),
    Font(R.font.raleway_extrabold, FontWeight.ExtraBold),
)
```

### Typografie-Scale

```kotlin
object FlowtimerTypography {
    val hero = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.ExtraBold,    // 800
        fontSize = 80.sp,                   // Innerhalb der 72-96 Range
        lineHeight = 80.sp,                // ~95% von fontSize
        letterSpacing = (-2).sp,             // Tracking -2%
    )

    val h1 = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Bold,        // 700
        fontSize = 56.sp,
    )

    val h2 = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
    )

    val h3 = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.SemiBold,   // 600
        fontSize = 32.sp,
    )

    val h4 = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
    )

    val bodyLarge = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Medium,      // 500
        fontSize = 18.sp,
        lineHeight = 26.sp,                 // Luftig
    )

    val body = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Normal,     // 400
        fontSize = 16.sp,
        lineHeight = 24.sp,
    )

    val caption = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
    )

    val smallLabel = TextStyle(
        fontFamily = Raleway,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
    )
}
```

### Spacing-System

```kotlin
object FlowtimerSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp
    val huge = 80.dp
    val massive = 96.dp
    val ultra = 120.dp
}
```

### Border Radius

```kotlin
object FlowtimerRadius {
    val pill = RoundedCornerShape(999.dp)   // Buttons
    val card = RoundedCornerShape(24.dp)    // Cards
    val floating = RoundedCornerShape(40.dp) // Floating Components
}
```

### Button-Styles

```kotlin
// Primary CTA (Lime)
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = FlowtimerColors.SignatureLime,
            contentColor = FlowtimerColors.PrimaryBlack
        ),
        contentPadding = PaddingValues(horizontal = 32.dp)
    ) {
        Text(
            text = text,
            style = FlowtimerTypography.body.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        )
    }
}

// Ghost Button (weiß auf dunkel)
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = FlowtimerRadius.pill,
        border = BorderStroke(1.5.dp, FlowtimerColors.PureWhite),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = FlowtimerColors.PureWhite
        )
    ) {
        Text(text = text, style = FlowtimerTypography.caption)
    }
}
```

### Gotchas

- **Compose Preview + Custom Fonts:** Custom Fonts aus `res/font/` werden in Android Studio Compose Preview nicht immer korrekt gerendert (bekanntes Issue). Auf dem Device funktioniert es. Workaround: `@Preview(showBackground = true, font = ...)` oder Live Preview auf einem Emulator nutzen.
- **Dichte-unabhangige Spacing:** Alle Werte in `dp`, nicht in `px`. Das Brand-System definiert px-Werte fur Web — in Compose alles in `dp` umsetzen.
- **Lime auf Schwarz:** Die Lime-Farbe `#DFFF2F` hat sehr hohe Luminanz. Auf Schwarz ist der Kontrast extrem hoch, was gut ist. Aber auf kleinen Texten kann es "blenden". Lime nur fur accentuierte Elemente nutzen (CTA, Progress, Highlights), nie fur langen Body-Text.

---

## 5. Walking Skeleton: Dunster End-to-End Slice

### Definition

Das Walking Skeleton ist die minimale lauffahige App, die den gesamten Technologie-Stack durchspannt — vom Gradle-Build bis zur echten Benutzerinteraktion.

### Schritt-fur-Schritt Aufbau

#### Step 1: Gradle Scaffold
- Neues Projekt mit Android Studio (Empty Compose Activity).
- `build.gradle.kts` mit den obigen Dependencies konfigurieren.
- Version Catalog (`libs.versions.toml`) einrichten.
- **Verification:** Projekt compiliert und deployed auf Emulator/Device.

#### Step 2: Theme + Custom Colors
- `FlowtimerTheme`-Objekt mit `FlowtimerColors`, `FlowtimerTypography`, `FlowtimerSpacing`, `FlowtimerRadius`.
- Raleway `.ttf` Dateien in `res/font/`.
- `MainActivity` setzt `FlowtimerTheme` und Hintergrund auf `PrimaryBlack`.
- **Verification:** App startet mit schwarzem Hintergrund. Raleway-Font wird in einer Platzhalter-Text-Composable gerendert.

#### Step 3: TimerViewModel mit minimalem State
- `TimerUiState` data class.
- `TimerViewModel` mit `start()` und `reset()`.
- `StateFlow` exponiert `remainingSeconds` und `phase`.
- Keine Persistenz noch.
- **Verification:** ViewModel erstellt State, aber keine UI.

#### Step 4: Einfacher Timer-Screen
- `TimerScreen` Composable sammelt `uiState` vom ViewModel.
- Zeigt `remainingSeconds` als großen Text.
- Eine "Start" Button und eine "Reset" Button.
- **Verification:** Tippe auf "Start" — die Zahl zahlt jede Sekunde herunter. "Reset" setzt zuruck.

#### Step 5: Countdown Ring hinzufugen
- `CountdownRing` Canvas-Composable implementiert.
- Ring um den Timer-Text herum.
- `progress = remainingSeconds.toFloat() / selectedPreset.toFloat()`.
- **Verification:** Ring schrumpft smooth waehrend der Countdown lauft.

#### Step 6: Preset-Auswahl
- Drei Pill-Buttons: 60s / 90s / 120s.
- `selectPreset(seconds)` im ViewModel.
- **Verification:** Preset-Auswahl andert die Timer-Dauer.

#### Step 7: Pause / Resume
- Primary-Button toggelt zwischen "Start" und "Pause" basierend auf `phase`.
- **Verification:** Pause halt den Countdown an, Resume macht an der gleichen Stelle weiter (D-08).

#### Step 8: Skip / Next Set
- "Skip" Button ruft `skip()` auf.
- "Next Set" Button ruft `nextSet()` auf.
- Set-Zahler-Anzeige "Set N · Xs s".
- **Verification:** Skip resettet, Next Set inkrementiert den Zahler.

#### Step 9: Overtime (Count-Up)
- Nach `remainingSeconds == 0` wechselt zu Overtime.
- Anzeige wechselt zu `"+0:XX"` in Lime.
- **Verification:** Timer zahlt nach 0 weiter hoch.

#### Step 10: DataStore Persistenz
- `TimerPreferences` mit DataStore.
- Beim App-Start: letztes Preset laden.
- Bei Preset-Wechsel: speichern.
- **Verification:** App schlieen und offnen — letztes Preset ist noch ausgewahlt.

### Geschätzter Aufbau-Index

| Step | Beschreibung | Komplexitat |
|------|-------------|-------------|
| 1 | Gradle Scaffold | Niedrig |
| 2 | Theme + Colors + Font | Mittel |
| 3 | ViewModel State | Niedrig |
| 4 | Timer Screen (Start/Reset) | Mittel |
| 5 | Countdown Ring Canvas | Mittel-Hoch |
| 6 | Preset-Auswahl | Niedrig |
| 7 | Pause/Resume Toggle | Niedrig |
| 8 | Skip + Next Set | Niedrig |
| 9 | Overtime Count-Up | Niedrig |
| 10 | DataStore Persistenz | Niedrig |

### Dauer-Einschatzung

- **Steps 1-4:** ~2-3 Stunden (Scaffold + erste Interaktion)
- **Steps 5-8:** ~2-3 Stunden (Ring + Controls)
- **Steps 9-10:** ~1 Stunde (Overtime + Persistenz)
- **Gesamt Walking Skeleton:** ~5-7 Stunden fur einen erfahrenen Android/Compose-Entwickler.

---

## Referenzen

### Version-Tracking
- [Compose BOM Mapping Table](https://developer.android.com/develop/ui/compose/bom/bom-mapping?hl=zh-cn) — Offizielle BOM-Versionen
- [AGP 9.3.0 Release Notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes) — Neueste stabile AGP
- [Kotlin Release Process](https://kotlinlang.org/docs/releases.html) — Kotlin Release-Schedule
- [DataStore Releases](https://developer.android.com/jetpack/androidx/releases/datastore) — DataStore-Versionen

### Pattern-Referenzen
- [Countdown Timer with Coroutines Flow (ProAndroidDev)](https://proandroiddev.com/count-down-timer-with-kotlin-coroutines-flow-a59c36167247) — Timer-Implementierung mit Flow
- [Building a Stopwatch MVVM+Flow (Medium)](https://readmedium.com/android-system-design-building-a-stopwatch-from-handlers-to-coroutines-mvvm-flow-df3f99eada41) — Vollstandiges MVVM-Timer-Muster
- [Circular Progress Canvas (Dev.to)](https://dev.to/agusioma/a-custom-circular-progress-indicator-using-the-canvas-and-animation-2pcb) — Canvas drawArc Pattern
- [Work with Fonts (Android Developers)](https://developer.android.com/develop/ui/compose/text/fonts) — Offizielle Compose Font-Doku
- [Guide to App Architecture (Android Developers)](https://developer.android.com/topic/architecture) — Single-Activity-Architektur

---

*Research erstellt: 2026-08-15*
*Phase: 1 — App-Grundgerust & manueller Timer*
