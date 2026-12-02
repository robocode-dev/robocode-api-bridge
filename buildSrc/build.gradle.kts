import org.jetbrains.kotlin.gradle.dsl.JvmTarget

description = "Robocode API bridge build sources"

plugins {
    alias(libs.plugins.kotlin.jvm)
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(gradleApi())
    implementation(libs.json)

    testImplementation(platform(testLibs.junit.bom))
    testImplementation(testLibs.bundles.junit)
}

java {
    toolchain {
        // The build helpers run inside Gradle, which needs JDK 17-21; JUnit 6 needs Java 17 for the tests.
        languageVersion = JavaLanguageVersion.of(17)
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

tasks.test {
    useJUnitPlatform()
}