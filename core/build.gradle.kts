plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Official Anthropic SDK (Kotlin uses the Java SDK) — optional online AI assistant.
    api("com.anthropic:anthropic-java:3.19.0")

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
