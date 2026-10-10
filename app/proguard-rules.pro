# Flowtimer — R8-Regeln für den Release-Build (design/V4-UMBAU.md §1.3)
#
# Die App war bis v2.0.0 ohne `buildTypes`-Block unterwegs, hatte also nie
# Minifizierung, Shrinking oder eine Mapping-Datei. Diese Datei hält genau die
# Typen, die R8 nicht selbst erschließen kann.
#
# Grundsatz: so wenig Keep-Regeln wie möglich. Jede Zeile hier kostet
# Optimierung. Die meisten Bibliotheken bringen Consumer-Rules mit.

# --------------------------------------------------------------------------
# Room 3 — generierter Code und Entitäten
# --------------------------------------------------------------------------
# Room generiert die Implementierungen über KSP; die DAOs werden per Reflection
# über `FlowtimerDatabase_Impl` aufgelöst, und Entitäten werden über ihre
# Konstruktoren/Felder rekonstruiert. Room liefert Consumer-Rules für seine
# eigenen Typen, kennt aber die App-Typen nicht.
-keep class com.flowtimer.app.entity.** { *; }
-keep class com.flowtimer.app.data.db.** { *; }
-keepclassmembers class com.flowtimer.app.data.db.** {
    @androidx.room3.* <methods>;
}

# --------------------------------------------------------------------------
# Kotlin Coroutines — ServiceLoader-Fabriken
# --------------------------------------------------------------------------
# Coroutines lädt die MainDispatcherFactory über META-INF/services. Ohne diese
# Regeln findet R8 die Implementierung nicht und `Dispatchers.Main` bricht zur
# Laufzeit mit "Module with the Main dispatcher had failed to initialize".
-keepclassmembers class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keepnames class kotlinx.coroutines.android.AndroidDispatcherFactory
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory

# --------------------------------------------------------------------------
# AndroidX Startup / DataStore / Lifecycle
# --------------------------------------------------------------------------
-keep class androidx.datastore.preferences.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# --------------------------------------------------------------------------
# Compose
# --------------------------------------------------------------------------
# Compose nutzt `@Composable`-Lambdas über invokedynamic-Klassen. Die
# Consumer-Rules des Compose-Runtime-Artefakts decken das ab; diese Zeile hält
# zusätzlich die generierten Lambda-Klassen für den Debugger lesbar.
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# --------------------------------------------------------------------------
# Kyant0 Backdrop (Liquid Glass)
# --------------------------------------------------------------------------
# Der RenderEffect-Pfad ruft AGSL-Shader über `RuntimeShader` auf und greift auf
# Kotlin-Default-Parameter zu. Default-Argument-Bridges werden von R8 sonst
# entfernt, was auf API 33+ zu NoSuchMethodError führt.
-keep class com.kyant.backdrop.** { *; }
-keepclassmembers class com.kyant.backdrop.** {
    synthetic <methods>;
}

# --------------------------------------------------------------------------
# App-Einstiegspunkte
# --------------------------------------------------------------------------
# Der Service wird über den Manifest-Namen gestartet, die Activity ebenso; AGP
# hält beide, solange sie im Manifest stehen. Explizit, damit ein künftiges
# Refactoring der Manifest-Verweise nicht still bricht.
-keep class com.flowtimer.app.MainActivity { *; }
-keep class com.flowtimer.app.service.TimerService { *; }
-keep class com.flowtimer.app.FlowtimerApp { *; }

# --------------------------------------------------------------------------
# Diagnose
# --------------------------------------------------------------------------
# Zeilennummern behalten, damit Crash-Reports auf die Originalquelle zeigen.
# Die Mapping-Datei wird zusätzlich archiviert und bei Bedarf hochgeladen.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Reflexions-Warnungen, die ausschließlich von ungenutzten Bibliothekspfaden
# stammen und im Release-Pfad nie erreicht werden.
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.debug.**
