plugins {
    id("asm.jvm.library")
}

dependencies {
    // Json: the one JSON reader of the domain layer (ADR-0049).
    implementation(project(":domain:lsp"))
    testImplementation(libs.junit4)
}
