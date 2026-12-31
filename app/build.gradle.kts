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

    // Two products from one code base:
    //  - claude: the main app, AI through the Anthropic API with the user's key;
    //  - nano:   "ElektroCAD Nano", AI with Gemini Nano on the phone (ML Kit GenAI, Android AICore), no key.
    // They have different application ids, so both can be installed side by side.
    flavorDimensions += "ai"
    productFlavors {
        create("claude") {
            dimension = "ai"
        }
        create("nano") {
            dimension = "ai"
            applicationIdSuffix = ".nano"
            versionNameSuffix = "-nano"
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

    // Gemini Nano on the device (Nano app only)
    "nanoImplementation"("com.google.mlkit:genai-prompt:1.0.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
