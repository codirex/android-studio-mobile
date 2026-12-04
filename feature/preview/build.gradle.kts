plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.feature.preview"

    buildFeatures {
        aidl = true
    }
}

dependencies {
    // The order of the views of a layout, shared with the process that renders it (ADR-0040).
    api(project(":domain:layoutdesigner"))
    // aapt2 runs in the terminal service (ADR-0025).
    implementation(project(":terminal:view"))
    implementation(project(":terminal:protocol"))

    testImplementation(libs.junit4)
}
