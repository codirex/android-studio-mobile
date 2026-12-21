plugins {
    id("asm.android.library")
}

android {
    namespace = "org.codirex.asm.terminal.pty"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    testOptions {
        unitTests.all { test ->
            // CI builds libasm_pty.so for the host with gcc and names its folder here, so the
            // JNI tests of PtyProcess run on a plain JVM. Without it they are skipped.
            val library = System.getenv("ASM_PTY_LIB")
            if (!library.isNullOrEmpty()) {
                test.jvmArgs("-Djava.library.path=$library")
            }
        }
    }
}

dependencies {
    testImplementation(libs.junit4)
}
