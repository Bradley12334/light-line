pluginManagement {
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
        // PICO's public repository for the Spatial SDK
        maven { url = uri("https://artifact.bytedance.com/repository/Volcengine") }
    }
}

rootProject.name = "light-line"

// core: the planning rules engine, plain Kotlin
// reader: turns council guides into rule packs, runs on a computer
// app: the PICO headset app, built on core
include("core", "reader")
// The reader needs no Android tools, so -PwithoutApp=true leaves the app out
if (!providers.gradleProperty("withoutApp").isPresent) include("app")
