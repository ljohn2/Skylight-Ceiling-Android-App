import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.isFile) {
        propsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.example.skylight"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.skylight.rpkxqm"
        minSdk = 24
        targetSdk = 36
        versionCode = 21
        versionName = "16.0.1"
    }

    signingConfigs {
        create("release") {
            val keystorePath = keystoreProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
                ?: System.getenv("KEYSTORE_PATH")
            if (keystorePath != null) {
                storeFile = rootProject.file(keystorePath)
                storePassword = keystoreProps.getProperty("storePassword")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("STORE_PASSWORD")
                keyAlias = keystoreProps.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("KEY_ALIAS")
                    ?: "upload"
                keyPassword = keystoreProps.getProperty("keyPassword")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("KEY_PASSWORD")
                    ?: storePassword
            }
        }
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    // implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)

    // debugImplementation(libs.androidx.ui.tooling)
}
