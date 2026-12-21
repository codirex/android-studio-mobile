plugins {
    id("asm.android.library")
    // Needed in every module that contains an @AndroidEntryPoint class (ADR-0009).
    alias(libs.plugins.hilt)
}

android {
    namespace = "org.codirex.asm.feature.editor"
}

dependencies {
    // EditorFragment mentions ProjectName; Hilt-generated code in the app mentions the port.
    api(project(":domain:project"))
    api(project(":domain:editor"))
    implementation(project(":domain:common"))
    implementation(project(":domain:lsp"))
    implementation(project(":domain:xmlassist"))
    implementation(project(":domain:javaassist"))
    implementation(project(":domain:gradleassist"))

    implementation(project(":core:concurrency"))
    implementation(project(":core:preferences"))
    implementation(project(":core:ui"))
    // The terminal service runs the language server (ADR-0031, ADR-0025).
    implementation(project(":terminal:view"))

    implementation(libs.sora.editor)
    implementation(libs.sora.language.textmate)
    implementation(libs.sora.oniguruma.native)

    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler)

    testImplementation(libs.junit4)
}
