import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

plugins {
    id("asm.android.application")
}

android {
    namespace = "org.codirex.asm.sample.hello"

    defaultConfig {
        applicationId = "org.codirex.asm.sample.hello"
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        // The plugin has no use for the generated binding classes, and they would pull a library into it.
        viewBinding = false
    }
}

dependencies {
    // The IDE has these classes already; compileOnly keeps them out of the plugin's own code.
    compileOnly(project(":plugin-api"))
}

/**
 * Packs the debug build into the `.asmext` the IDE installs: plugin.json, the code (classes.dex) and
 * the whole APK as the plugin's resources.
 */
abstract class PackAsmext : DefaultTask() {
    @get:InputDirectory
    abstract val apkDirectory: DirectoryProperty

    @get:InputFile
    abstract val manifest: RegularFileProperty

    @get:InputDirectory
    abstract val templates: DirectoryProperty

    @get:InputDirectory
    abstract val themes: DirectoryProperty

    @get:InputDirectory
    abstract val languages: DirectoryProperty

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun pack() {
        val apk = apkDirectory.get().asFile.listFiles { file -> file.extension == "apk" }?.singleOrNull()
            ?: error("expected one APK in ${apkDirectory.get().asFile}")
        val target = output.get().asFile
        target.parentFile.mkdirs()
        ZipOutputStream(target.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("plugin.json"))
            zip.write(manifest.get().asFile.readBytes())
            zip.closeEntry()

            val root = templates.get().asFile
            root.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach {
                zip.putNextEntry(ZipEntry("templates/" + it.relativeTo(root).invariantSeparatorsPath))
                zip.write(it.readBytes())
                zip.closeEntry()
            }

            val themeRoot = themes.get().asFile
            themeRoot.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach {
                zip.putNextEntry(ZipEntry("themes/" + it.relativeTo(themeRoot).invariantSeparatorsPath))
                zip.write(it.readBytes())
                zip.closeEntry()
            }

            val languageRoot = languages.get().asFile
            languageRoot.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach {
                zip.putNextEntry(ZipEntry("languages/" + it.relativeTo(languageRoot).invariantSeparatorsPath))
                zip.write(it.readBytes())
                zip.closeEntry()
            }

            zip.putNextEntry(ZipEntry("res/plugin.apk"))
            zip.write(apk.readBytes())
            zip.closeEntry()

            // The APK may hold several dex files (classes.dex, classes2.dex, ...); the IDE loads them all.
            ZipFile(apk).use { apkZip ->
                val dexFiles = apkZip.entries().asSequence()
                    .filter { Regex("classes\\d*\\.dex").matches(it.name) }
                    .toList()
                if (dexFiles.none { it.name == "classes.dex" }) error("the APK has no classes.dex")
                for (dex in dexFiles) {
                    zip.putNextEntry(ZipEntry(dex.name))
                    apkZip.getInputStream(dex).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }
}

tasks.register<PackAsmext>("asmext") {
    group = "plugin"
    description = "Builds build/asmext/hello.asmext"
    dependsOn("assembleDebug")
    apkDirectory.set(layout.buildDirectory.dir("outputs/apk/debug"))
    manifest.set(layout.projectDirectory.file("plugin.json"))
    templates.set(layout.projectDirectory.dir("templates"))
    themes.set(layout.projectDirectory.dir("themes"))
    languages.set(layout.projectDirectory.dir("languages"))
    output.set(layout.buildDirectory.file("asmext/hello.asmext"))
}
