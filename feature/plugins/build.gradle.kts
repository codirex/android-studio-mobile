plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.feature.plugins"
}

dependencies {
    // The screen shows manifests and permissions; the app does the installing (ADR-0010).
    api(project(":domain:plugin"))

    implementation(project(":core:ui"))
}
