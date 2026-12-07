plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.feature.onboarding"
}

dependencies {
    // The plan and the progress are plain domain data (ADR-0043).
    api(project(":domain:setup"))

    implementation(project(":core:preferences"))
    implementation(project(":core:ui"))
    implementation(project(":terminal:protocol"))
    implementation(project(":terminal:view"))

    testImplementation(libs.junit4)
}
