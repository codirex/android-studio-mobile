plugins {
    id("asm.jvm.library")
}

dependencies {
    implementation(project(":domain:common"))
    testImplementation(libs.junit4)
}
