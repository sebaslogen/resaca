plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.jetbrains.compose)
}

android {
    namespace = "com.sebaslogen.resacaapp.samplecmp"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.sebaslogen.resacaapp.cmp"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    packaging {
        resources {
            excludes += setOf(
                // Exclude consumer proguard files
                "META-INF/proguard/*",
                // Exclude the Firebase/Fabric/other random properties files
                "/*.properties",
                "fabric/*.properties",
                "META-INF/*.properties",
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/INDEX.LIST",
            )
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Depend on the KMP shared module
    implementation(project(":samplecmp:sampleComposeApp"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.jetbrains.compose.runtime)
    implementation(libs.jetbrains.compose.foundation)
    implementation(libs.jetbrains.compose.material)
    implementation(libs.jetbrains.compose.ui)
    implementation(libs.jetbrains.compose.ui.tooling.preview)

    // Test dependencies
    androidTestImplementation(libs.compose.ui.test.junit)
    debugImplementation(libs.androidx.tracing)
    debugImplementation(libs.compose.ui.test.manifest)
    debugImplementation(libs.jetbrains.compose.ui.tooling)

    // AGP resolves the androidTest classpath consistently with the app runtime classpath, turning
    // every version on the latter into a strict constraint on the former. The Compose UI test libs
    // need a newer concurrent-futures than the app pulls in. Raise it on the app classpath too.
    constraints {
        implementation(libs.androidx.concurrent.futures)
    }
}
