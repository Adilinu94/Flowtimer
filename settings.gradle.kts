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
