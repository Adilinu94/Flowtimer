// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room3) apply false
    // :training-core deklariert das Plugin ohne Version — die App muss sie
    // liefern (sonst "plugin request ... must not include a version").
    alias(libs.plugins.kotlin.jvm) apply false
}
