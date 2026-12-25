// Puts the Android Gradle plugin on the classpath once; the modules apply it through build-logic.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
}
