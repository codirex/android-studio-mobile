// A plugin for the IDE, built on its own. It reuses the IDE's build logic and version catalog, and
// compiles against the plugin API in core/plugin-api (ADR-0049).
pluginManagement {
    includeBuild("../../build-logic")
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
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "hello-plugin"

include(":plugin")
include(":plugin-api")
project(":plugin-api").projectDir = file("../../core/plugin-api")
