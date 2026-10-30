// audio-core — reine DSP-Logik der Rest-Musik (Wellenform, Bandtrennung,
// Drop-Erkennung). Regel wie bei :sensor-core und :training-core: pures
// Kotlin/JVM, keine Android-Abhaengigkeiten, damit die Analyse auf der
// Host-JVM testbar bleibt. Dekodierung und Wiedergabe leben in :app.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.truth:truth:1.4.5")
}
