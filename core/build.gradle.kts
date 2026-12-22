import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The Light Line rules engine. Plain Kotlin with no Android or XR code, so it builds and tests on any computer.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

dependencies {
    // Only its reader for plain JSON is used, so the serialization compiler plugin isn't needed.
    implementation(libs.kotlinx.serialization.json)
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation(libs.junit.jupiter.engine)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// The app reads its councils from the corrected packs. Haiku's raw answers next to them are never built in.
tasks.named<ProcessResources>("processResources") {
    from(rootProject.file("rulepacks/corrected")) {
        include("*.json")
        into("lightline/rulepacks")
    }
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}
