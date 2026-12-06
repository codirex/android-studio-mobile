plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.feature.settings"
}

dependencies {
    // The screens store what AsmSettings names; the host app reads some of it at start-up.
    api(project(":core:preferences"))

    implementation(project(":core:ui"))

    implementation(libs.androidx.preference)

    testImplementation(libs.junit4)
}
