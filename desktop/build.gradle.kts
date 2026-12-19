import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// Windows (and Linux/macOS) desktop app. It compiles the Android app's screens, view model and
// AI code as they are (see sourceSets below) and adds only the platform seam in src/main/kotlin.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

sourceSets.main {
    kotlin.srcDir("../app/src/main/java")
    kotlin.include(
        "com/simpleelektrocad/app/ui/**",
        "com/simpleelektrocad/app/ai/AiEngine.kt",
        "com/simpleelektrocad/app/ai/ClaudeEngine.kt",
        "com/simpleelektrocad/app/AppViewModel.kt",
        "com/simpleelektrocad/app/App.kt",
        "com/simpleelektrocad/app/PlatformUi.kt",
        "com/simpleelektrocad/app/Exports.kt",
        // desktop's own files
        "com/simpleelektrocad/app/desktop/**",
        "com/simpleelektrocad/app/*Desktop*.kt",
    )
}

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    // PDF export: the sheets are drawn with Java2D into OpenPDF (Skia on the desktop has no PDF backend)
    implementation("com.github.librepdf:openpdf:1.4.4")
}

compose.desktop {
    application {
        mainClass = "com.simpleelektrocad.app.MainDesktopKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "SimpleElektroCAD"
            packageVersion = (findProperty("versionName") as String?)?.substringBefore('-') ?: "1.0.0"
            vendor = "Simple ElektroCAD"
            description = "Eendraadschema en bordaanzicht volgens AREI"
            modules("java.instrument", "java.net.http", "java.prefs", "java.sql", "jdk.unsupported", "jdk.crypto.ec")
            windows {
                menu = true
                shortcut = true
                dirChooser = true
                menuGroup = "Simple ElektroCAD"
                upgradeUuid = "6b1d4f0e-5c43-4b9e-9a77-2f3e8c1d7a51"
            }
        }
    }
}

version = (findProperty("versionName") as String?) ?: "dev"
tasks.withType<Jar> { manifest { attributes("Implementation-Version" to project.version) } }
dependencies { testImplementation(kotlin("test")) }
tasks.test { useJUnitPlatform() }

