pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "android-studio-mobile"

include(":app")
include(":core:common")
include(":core:concurrency")
include(":core:fs")
include(":core:preferences")
include(":core:ui")
include(":core:storage")
include(":core:plugin-api")
include(":data:project")
include(":data:template")
include(":data:environment")
include(":data:toolchain")
include(":data:sdk")
include(":data:plugin")
include(":domain:common")
include(":domain:editor")
include(":domain:filetree")
include(":domain:project")
include(":domain:template")
include(":domain:environment")
include(":domain:toolchain")
include(":domain:lsp")
include(":domain:palette")
include(":domain:xmlassist")
include(":domain:javaassist")
include(":domain:gradleassist")
include(":domain:layoutdesigner")
include(":domain:resmanager")
include(":domain:sdk")
include(":domain:setup")
include(":domain:git")
include(":domain:plugin")
include(":feature:build")
include(":feature:editor")
include(":feature:preview")
include(":feature:filetree")
include(":feature:project")
include(":feature:terminal")
include(":feature:environment")
include(":feature:toolchain")
include(":feature:sdk")
include(":feature:settings")
include(":feature:onboarding")
include(":feature:git")
include(":feature:plugins")
include(":terminal:bootstrap")
include(":terminal:emulator")
include(":terminal:protocol")
include(":terminal:pty")
include(":terminal:service")
include(":terminal:view")
