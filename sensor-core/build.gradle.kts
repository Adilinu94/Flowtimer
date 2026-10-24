// sensor-core — reine JVM-Zaehl-Pipeline (Flowtimer-Gegenstueck zu Fusion :domain:sensor).
// Regel wie bei :training-core: pures Kotlin/JVM, keine Android-Abhaengigkeiten.
// Beide Apps kompilieren diesen Quelltext als gewoehnliches Subprojekt.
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
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.truth:truth:1.4.5")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}
