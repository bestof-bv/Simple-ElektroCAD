plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.simpleelektrocad.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.simpleelektrocad.app"
        minSdk = 26
        targetSdk = 35
        // CI passes -PversionName=0.2.1 -PversionCode=<100 + run number>; each release must be higher than the last
        versionCode = (findProperty("versionCode") as String?)?.toIntOrNull() ?: 100
        versionName = (findProperty("versionName") as String?) ?: "0.2.1"

        // PRO AI service: set at build time (CI secrets PRO_AI_URL / PRO_AI_KEY), never typed by the user.
        // PRO_AI_URL: base URL of the PRO AI server (Anthropic-compatible); empty = api.anthropic.com.
        fun cfg(name: String): String =
            ((findProperty(name) as String?) ?: System.getenv(name) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "PRO_AI_URL", "\"${cfg("PRO_AI_URL")}\"")
        buildConfigField("String", "PRO_AI_KEY", "\"${cfg("PRO_AI_KEY")}\"")
    }

    signingConfigs {
        // Shared test key kept in the repository so that every build (local or CI) can update the
        // installed app. Not meant for Google Play: use a private upload key there.
        create("shared") {
            storeFile = file("signing/test.keystore")
            storePassword = "android"
            keyAlias = "simpleelektrocad"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            signingConfig = signingConfigs.getByName("shared")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/*.kotlin_module",
            )
        }
    }
}

dependencies {
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
