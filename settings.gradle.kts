// Windows-Workaround (Gradle #6164): AGP propagiert den Daemon-Wert von
// java.library.path unquotiert in die JVM-Kommandozeile der Test-Worker.
// Enthaelt der Wert Leerzeichen ("C:\Program Files\..."), zerlegt die JVM
// das Argument und meldet "ClassNotFoundException: Files". Das Settings-
// Script laeuft vor allen Plugins; hier gesetzter Wert wird uebernommen.
if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
    val systemRoot = System.getenv("SystemRoot") ?: "C:\\Windows"
    System.setProperty("java.library.path", "$systemRoot\\System32")
}

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Flowtimer"
include(":app")

// Gemeinsamer Trainings-Kern als Git-Submodule, eingebunden als gewoehnliches
// Subprojekt (Fusion CONTEXT.md Punkt 1, entschieden 2026-08-24). Das
// settings.gradle.kts im Submodule bleibt dabei wirkungslos; es versorgt nur
// dessen Standalone-CI. Die Kotlin-JVM-Plugin-Version liefert diese App
// (build.gradle.kts der Wurzel), weil der Kern selbst keine deklariert.
include(":training-core")
project(":training-core").projectDir = file("training-core")

include(":sensor-core")
project(":sensor-core").projectDir = file("sensor-core")

// audio-core — reine DSP-Logik der Rest-Musik (Waveform, Bass-Split,
// Drop-Erkennung). Wie :sensor-core pures Kotlin/JVM ohne Android-Bezug.
include(":audio-core")
project(":audio-core").projectDir = file("audio-core")
