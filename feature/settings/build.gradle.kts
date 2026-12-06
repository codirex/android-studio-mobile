plugins {
    id("asm.android.library")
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

    testImplementation(libs.junit4)
}
