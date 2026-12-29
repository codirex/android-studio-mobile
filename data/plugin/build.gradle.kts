plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.data.plugin"
}

dependencies {
    api(project(":domain:plugin"))
    // The loader hands the plugin the API of core:plugin-api and checks the package with domain:plugin.
    api(project(":core:plugin-api"))

    implementation(project(":domain:lsp"))
    implementation(project(":domain:project"))
    api(project(":domain:template"))
    api(project(":domain:editor"))

    testImplementation(libs.junit4)
}
