plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "com.flowtimer.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.flowtimer.app"
        minSdk = 26
        // API 37 (Android 17): the orientation/resizability opt-out that API 36
        // still allowed is gone here, so large screens are always resizable.
        // The app is built for that: the session survives reconfiguration via
        // SessionViewModel, and the layout adapts on >= 600 dp (see
        // design/V4-UMBAU.md §1.1/§3.9). Play requires API 37 from 08/2027.
        targetSdk = 37
        versionCode = 2
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // English is the resource default (values/), German the only shipped
        // translation (values-de/) — see design/V4-UMBAU.md §2.4. The filter is
        // what keeps the ~230 unused-library locales out of the APK.
        resourceConfigurations += listOf("de")
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    /**
     * Release signing. Credentials live in local.properties (gitignored) or the
     * environment — never in the repository. When no keystore is configured the
     * container stays empty, so `assembleRelease` still produces an unsigned
     * artifact instead of failing for contributors.
     *
     * Must be declared before [buildTypes] reads it below.
     */
    signingConfigs {
        val keystorePath = (findProperty("FLOWTIMER_KEYSTORE") as String?)
            ?: System.getenv("FLOWTIMER_KEYSTORE")
        if (!keystorePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = (findProperty("FLOWTIMER_KEYSTORE_PASSWORD") as String?)
                    ?: System.getenv("FLOWTIMER_KEYSTORE_PASSWORD")
                keyAlias = (findProperty("FLOWTIMER_KEY_ALIAS") as String?)
                    ?: System.getenv("FLOWTIMER_KEY_ALIAS")
                keyPassword = (findProperty("FLOWTIMER_KEY_PASSWORD") as String?)
                    ?: System.getenv("FLOWTIMER_KEY_PASSWORD")
            }
        }
    }

    /**
     * Release is the build that actually ships. Without this block the app had
     * no minification, no resource shrinking and no mapping file — 2.0.0 would
     * have shipped debug-shaped code (design/V4-UMBAU.md §1.3).
     */
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signing comes from the environment/local.properties, never from
            // the repository. Absent config leaves the artifact unsigned
            // instead of failing the build for contributors.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }


    // Third-party license/notice files duplicate each other across artifacts.
    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/*.version",
        )
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

dependencies {
    implementation(project(":training-core"))
    implementation(project(":sensor-core"))
    implementation(project(":audio-core"))
    // ExoPlayer for the rest music: exact seek into local files and a
    // documented focus hand-off. Only -exoplayer, no -session (no lock-screen
    // transport) and no -ui. 1.11.0 is in the Gradle cache, --offline works.
    implementation(libs.androidx.media3.exoplayer)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)
    implementation(libs.kyant0.backdrop)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Compose UI tests on the JVM (V4 §2.8). Robolectric supplies the
    // ComponentActivity that createComposeRule() needs — supplied through
    // ui-test-manifest above, which is why that has to be on the debug variant
    // and not only on androidTest.
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    // Android-coupled layer on the JVM (V4 §2.8): Room DAOs, DataStore
    // preferences, notifications and the session controller. Robolectric keeps
    // the migration and preference tests off the emulator, where they were
    // effectively never run.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room3.testing)
    testImplementation(libs.androidx.sqlite.bundled)
    testImplementation(libs.kotlinx.coroutines.test)

    // Instrumented tests stay for what genuinely needs a device: the Room
    // migration chain (MigrationTest). Compose UI tests moved to `test` and run
    // under Robolectric — they need no emulator, so they run in every build.
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.androidx.room3.testing)
    androidTestImplementation(libs.androidx.sqlite.bundled)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // ui-test-junit4-accessibility is still unused and stays out: an
    // accessibility assertion nobody calls is a dependency that only makes
    // `lint` build a classpath it does not need.
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
