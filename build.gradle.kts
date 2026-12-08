import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.yarn
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

// Raise vulnerable transitive dependencies of the Gradle plugins (AGP, Dokka) on the build classpath.
// Constraints only set a minimum version for modules that are already in the graph; they add nothing.
buildscript {
    dependencies {
        constraints {
            libs.bundles.security.constraints.get().forEach { classpath(it) }
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlinx.serialization) apply false
    alias(libs.plugins.dagger.hilt.android) apply false
    alias(libs.plugins.binary.compatibility.validator)
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.maven) apply false
    alias(libs.plugins.dokka)
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.metro) apply false
}

val sampleModuleName = "sample"

apiValidation {
    val ci = System.getenv("CI_FLOW")
    if (ci == null || !ci.contains("Maven")) { // This block is only applicable on build that include the sample app
        println("ApiValidation is being ignored for module $sampleModuleName in local builds")
        ignoredProjects.addAll(listOf(sampleModuleName, "sampleComposeApp", "sampleAndroidApp"))
    }
    @OptIn(kotlinx.validation.ExperimentalBCVApi::class)
    klib {
        enabled = true
    }
    nonPublicMarkers.add("kotlin.PublishedApi")
}

// Security fixes for the JS tooling in kotlin-js-store/yarn.lock (webpack and the browser test runner, never shipped).
// The Kotlin Gradle plugin pins mocha 11 and karma-webpack 5, which pull vulnerable majors of these packages.
// Paths are nested so the glob 7 / minimatch 3 users (karma, rimraf) keep their compatible versions.
// Remove each line once the Kotlin Gradle plugin ships tooling that already depends on a fixed version.
// After changing these, regenerate the lockfile with: ./gradlew kotlinUpgradeYarnLock --rerun
plugins.withType<YarnPlugin> {
    yarn.apply {
        resolution("**/mocha/diff", "8.0.4")
        resolution("**/mocha/serialize-javascript", "7.1.4")
        resolution("**/mocha/glob", "14.0.8")
        resolution("**/mocha/minimatch", "11.0.10")
        resolution("**/karma-webpack/minimatch", "11.0.10")
    }
}

// Same minimum versions for the build tools' own configurations (AGP lint, Dokka, KSP/Hilt, Kotlin plugin internals)
// and the sample apps. Many of those configurations don't accept constraints, so this uses a resolution rule, which
// only raises versions below the minimum and doesn't change the dependencies published in the libraries' POM.
val securityMinimumVersions = libs.bundles.security.constraints.get().associate { "${it.group}:${it.name}" to it.version!! }

fun isOlderVersion(version: String, minimum: String): Boolean {
    fun parts(v: String) = Regex("\\d+").findAll(v).map { it.value.toInt() }.toList()
    val current = parts(version)
    val min = parts(minimum)
    for (i in 0 until maxOf(current.size, min.size)) {
        val diff = current.getOrElse(i) { 0 } - min.getOrElse(i) { 0 }
        if (diff != 0) return diff < 0
    }
    return false
}

allprojects {
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            val minimum = securityMinimumVersions["${requested.group}:${requested.name}"] ?: return@eachDependency
            val version = requested.version?.takeUnless { it.isEmpty() || it.any { c -> c in "[]()+," } } ?: return@eachDependency
            if (isOlderVersion(version, minimum)) {
                useVersion(minimum)
                because("Minimum version with security fixes")
            }
        }
    }
}

// Accept Gradle Terms of Use for test scans
extensions.findByName("develocity")?.withGroovyBuilder {
    getProperty("buildScan")?.withGroovyBuilder {
        setProperty("termsOfUseUrl", "https://gradle.com/help/legal-terms-of-use")
        setProperty("termsOfUseAgree", "yes")
    }
}

subprojects {
    /**
     * Enable Strict API to force the library modules to explicitly declare visibility of function and classes in the API
     */
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xexpect-actual-classes")
            if (!project.name.contains(sampleModuleName)) {
                freeCompilerArgs.add("-Xexplicit-api=strict")
            }
        }
    }
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        configure<KotlinProjectExtension> {
            if (!project.name.contains(sampleModuleName)) {
                explicitApi()
            }
        }
    }
}

// Must be afterEvaluate or else com.vanniktech.maven.publish will overwrite our
// dokka and version configuration.
afterEvaluate {
    dokka {
        dokkaPublications.configureEach {
            outputDirectory.set(layout.projectDirectory.dir("docs/api"))
        }
        dokkaSourceSets.configureEach {
            jdkVersion = 17
            skipDeprecated = true
        }
    }
}

// Maven publishing configuration
val mavenGroup: String by project
val defaultVersion: String by project
val currentVersion = System.getenv("PACKAGE_VERSION") ?: defaultVersion
val desc: String by project
val license: String by project
val creationYear: String by project
val githubRepo: String by project

group = mavenGroup
version = currentVersion

subprojects {
    if (!project.name.contains(sampleModuleName)) {
        plugins.withId("com.vanniktech.maven.publish.base") {
            configure<MavenPublishBaseExtension> {
                publishToMavenCentral(automaticRelease = true)
                signAllPublications()
                pom {
                    name = project.name
                    description = desc
                    inceptionYear = creationYear
                    url = "https://github.com/$githubRepo"
                    licenses {
                        license {
                            name = license
                            url = "https://github.com/sebaslogen/resaca/blob/main/LICENSE"
                        }
                    }
                    developers {
                        developer {
                            id = "sebaslogen"
                            name = "Sebastian Lobato Genco"
                            url = "https://github.com/sebaslogen/"
                        }
                    }
                    scm {
                        url = "https://github.com/$githubRepo.git"
                        connection = "scm:git:git://github.com/$githubRepo.git"
                        developerConnection = "scm:git:git://github.com/$githubRepo.git"
                    }
                    issueManagement {
                        url = "https://github.com/$githubRepo/issues"
                    }
                }
            }
        }
    }
}
