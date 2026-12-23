plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.core.pluginapi"
}

dependencies {
    // A panel is a Fragment, so the API exposes the androidx types a plugin builds it from.
    api(libs.material)
}
