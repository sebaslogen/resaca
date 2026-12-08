plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.dagger.hilt.android)
    alias(libs.plugins.kover)
    alias(libs.plugins.kovergate)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.metro)
}

android {
    namespace = "com.sebaslogen.resacaapp.sample"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        applicationId = "com.sebaslogen.resacaapp"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }
    buildFeatures { // Enables Jetpack Compose for this module
        compose = true
        buildConfig = true
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles("proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
    lint {
        baseline = file("lint-baseline.xml")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":resacahilt"))
    implementation(project(":resacakoin"))
    implementation(project(":resacametro"))

    implementation(libs.coroutines.android)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.android.material)
    debugImplementation(libs.leakcanary.android)

    // Hilt dependencies
    implementation(libs.dagger.hilt)
    ksp(libs.dagger.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)

    implementation(libs.koin.android)

    // Test dependencies

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlin.coroutines.test)
    // Test rules and transitive dependencies:
    testImplementation(libs.compose.ui.test.junit)
    // Needed for createComposeRule, but not createAndroidComposeRule:
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.dagger.hilt.android.testing)
    kspTest(libs.dagger.hilt.android.compiler)
    testImplementation(libs.koin.android.test)
    // Espresso dependencies for Activity recreation tests
    androidTestImplementation(libs.espresso)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.androidx.junit.ktx)
    androidTestImplementation(libs.compose.ui.test.junit)
    androidTestImplementation(libs.koin.android.test)


    // Compose dependencies and integration libs

    implementation(libs.androidx.activity.compose)
    // Compose integration with ViewModels
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation.compose)

    // Compose dependencies
    implementation(libs.jetbrains.compose.runtime)
    implementation(libs.jetbrains.compose.ui)
    // Tooling support (Previews, etc.)
    implementation(libs.compose.ui.toolingPreview)
    // Foundation (Border, Background, Box, Image, Scroll, shapes, animations, etc.)
    implementation(libs.jetbrains.compose.foundation)
    // Material Design
    implementation(libs.jetbrains.compose.material)
    implementation(libs.androidx.material.icons.extended)
    // Navigation 3 libs
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    // AGP resolves the androidTest classpath consistently with the app runtime classpath, turning
    // every version on the latter into a strict constraint on the former. Espresso needs newer
    // versions of these two transitive dependencies than the app pulls in (via profileinstaller and
    // material), which makes that consistent resolution fail. Raise them on the app classpath too.
    constraints {
        implementation(libs.androidx.concurrent.futures)
        implementation(libs.errorprone.annotations)
    }
}

tasks.withType<AbstractTestTask> {
    // Add test output to gradle console
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent == null) { // will match the outermost suite
                println("Results: ${result.resultType} (${result.testCount} tests, ${result.successfulTestCount} successes, ${result.failedTestCount} failures, ${result.skippedTestCount} skipped)")
            }
        }
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
    })

    // Disable unit tests for release build type (Robolectric limitations)
    if (name.contains("testReleaseUnitTest")) {
        enabled = false
    }
}


/*
 * Kover code coverage configs for library modules
 */
dependencies {
    kover(project(":resaca"))
    kover(project(":resacahilt"))
    kover(project(":resacakoin"))
    kover(project(":resacametro"))
}

kover {
    reports {
        // filters for all report types of all build variants
        filters {
            excludes {
                androidGeneratedClasses()
                annotatedBy("androidx.compose.ui.tooling.preview.Preview") // Exclude Previews from code coverage
                packages("com.sebaslogen.resacaapp.sample.ui.main")
            }
        }
        variant("debug") {
            filters {
                excludes {
                    androidGeneratedClasses()
                    classes(
                        "*Fragment",
                        "*Fragment\$*",
                        "*Activity",
                        "*Activity\$*",
                        "*.databinding.*",
                        "*.BuildConfig",
                        "*ComposableSingletons\$*",
                        "*ColorKt*",
                        "*ThemeKt*",
                        "*TypeKt*",
                        "hilt_aggregated_deps.*",
                        "*dagger.hilt.internal.aggregatedroot.codegen*",
                        "*com.sebaslogen.resacaapp.sample*", // Ignore sample code
                        "*com.sebaslogen.resaca.ViewModelNewInstanceFactory*", // Skip class that is not used in code but used as backup for ViewModelFactory
                    )
                }
            }

            verify {
                rule {
                    minBound(90)
                }
            }
        }
    }
}

koverGate {
    minLineCoverage.set(90)
    minBranchCoverage.set(60)
    minInstructionCoverage.set(80)
    minMethodCoverage.set(80)
    minClassCoverage.set(70)
    prettyPrintJson.set(true)
    // Kover XML report task to wire to. Required for Android projects. Defaults to auto-detecting koverXmlReportJvm or koverXmlReport.
//    xmlReportTask.set("koverXmlReportDebug")
}
