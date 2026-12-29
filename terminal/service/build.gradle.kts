plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.terminal.service"
}

dependencies {
    implementation(project(":core:fs"))
    implementation(project(":terminal:protocol"))
    implementation(project(":terminal:pty"))
    implementation(project(":terminal:bootstrap"))

    testImplementation(libs.junit4)
    // The unit tests' android.jar has only stubs of org.json.
    testImplementation("org.json:json:20240303")
}
