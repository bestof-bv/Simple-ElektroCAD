import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// Windows (and Linux/macOS) desktop app. It compiles the Android app's screens, view model and
// AI code as they are (see sourceSets below) and adds only the platform seam in src/main/kotlin.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    // SimpleElektroCAD.exe: a small Windows launcher with the app jar inside; it runs on the Java installed
    // on the PC and, when there is none (17 or newer), offers the download page instead of bundling Java
    id("edu.sc.seis.launch4j")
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
        // the release jar (launcher) is shrunk: see rules.pro
        buildTypes.release.proguard {
            configurationFiles.from(project.file("rules.pro"))
            version.set("7.6.1")
            obfuscate.set(false)
            optimize.set(false)
        }
    }
}

version = (findProperty("versionName") as String?) ?: "dev"

/** Where the launcher sends the user when no Java 17+ is installed. */
val javaDownloadUrl = "https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21"

launch4j {
    mainClassName.set("com.simpleelektrocad.app.MainDesktopKt")
    outfile.set("SimpleElektroCAD.exe")
    headerType.set("gui")
    // the website logo: the exe, its desktop and Start-menu shortcuts and the taskbar show it
    icon.set(file("installer/app.ico").absolutePath)
    jreMinVersion.set("17")
    requires64Bit.set(true)
    downloadUrl.set(javaDownloadUrl)
    jvmOptions.set(setOf("-Xmx2g"))
    productName.set("Simple ElektroCAD")
    companyName.set("Simple ElektroCAD")
    fileDescription.set("Simple ElektroCAD")
    copyright.set("Simple ElektroCAD")
    val v = (findProperty("versionName") as String?)?.substringBefore('-') ?: "1.0.0"
    version.set("$v.0"); textVersion.set(v)
    // the uber jar holds every library: no lib/ folder beside the exe
    copyConfigurable.set(emptyList<Any>())
    messagesJreNotFoundError.set("Simple ElektroCAD heeft Java 17 of nieuwer nodig (gratis). De downloadpagina wordt geopend.")
}
tasks.withType<Jar> { manifest { attributes("Implementation-Version" to project.version) } }
dependencies {
    testImplementation(kotlin("test"))
    // screenshots for the user manual (ManualShots, run with -PmanualShots)
    testImplementation(compose.desktop.uiTestJUnit4)
}
tasks.test {
    useJUnitPlatform()
    systemProperty("manualShots", findProperty("manualShots")?.toString() ?: "")
    systemProperty("manualLang", findProperty("manualLang")?.toString() ?: "")
}

// the jar with every library inside (on the Windows runner: the Windows natives of Skia); Compose makes the task late
afterEvaluate { launch4j { setJarTask(tasks.getByName("packageReleaseUberJarForCurrentOS")) } }
