plugins {
    // Lets Gradle download the Java version the build asks for if it isn't installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

rootProject.name = "light-line"

// core: the planning rules engine, plain Kotlin. The headset app module comes next.
include("core")
