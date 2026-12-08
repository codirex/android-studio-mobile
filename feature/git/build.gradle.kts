plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.feature.git"
}

dependencies {
    // The parsers and the command builders are plain domain code (ADR-0044).
    api(project(":domain:git"))

    implementation(project(":core:preferences"))
    implementation(project(":core:ui"))
    implementation(project(":terminal:protocol"))
    implementation(project(":terminal:view"))

    testImplementation(libs.junit4)
}
