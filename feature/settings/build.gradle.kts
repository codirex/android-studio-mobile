plugins {
    id("asm.android.library")
    // EditorSettingsFragment is an @AndroidEntryPoint (ADR-0009).
    alias(libs.plugins.hilt)
}

android {
    namespace = "org.codirex.asm.feature.settings"
}

dependencies {
    // The screens store what AsmSettings names; the host app reads some of it at start-up.
    api(project(":core:preferences"))
    // The pages extend PreferenceFragmentCompat, so the app needs it on its compile classpath.
    api(libs.androidx.preference)

    implementation(project(":core:ui"))
    implementation(project(":core:concurrency"))
    // The editor page lists the added editor themes.
    implementation(project(":domain:editor"))

    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler)

    testImplementation(libs.junit4)
}
