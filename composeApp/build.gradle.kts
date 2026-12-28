import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// Optional local-only modules may contribute a bridge source dir (their Koin
// wiring); without any, the committed no-op default in src/localDefault is
// compiled instead. See settings.gradle.kts.
val localModuleDirs = if (providers.gradleProperty("paper.localModules").orNull != "false") {
    rootDir.resolve("local-modules").listFiles()
        ?.filter { it.isDirectory && it.resolve("build.gradle.kts").exists() }
        ?.sortedBy { it.name }.orEmpty()
} else {
    emptyList()
}
val localBridgeDirs = localModuleDirs.map { it.resolve("bridge/composeApp/kotlin") }.filter { it.exists() }

kotlin {
    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    js {
        browser {
            commonWebpackConfig {
                outputFileName = "composeApp.js"
            }
        }
        binaries.executable()
    }

    @Suppress("OPT_IN_USAGE")
    wasmJs {
        browser {
            commonWebpackConfig {
                outputFileName = "composeApp.js"
            }
        }
        binaries.executable()
    }

    // No iosX64: Compose Multiplatform 1.10+ stopped publishing Intel-simulator artifacts.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain {
            if (localBridgeDirs.isEmpty()) {
                kotlin.srcDir("src/localDefault/kotlin")
            } else {
                localBridgeDirs.forEach { kotlin.srcDir(it) }
            }
        }
        commonMain.dependencies {
            localModuleDirs.forEach { implementation(project(":local-modules:${it.name}")) }
            implementation(project(":domain"))
            implementation(project(":core:ui"))
            implementation(project(":core:designsystem"))
            implementation(project(":feature:home"))
            implementation(project(":feature:note"))
            implementation(project(":feature:search"))
            implementation(project(":feature:settings"))

            // These pins must match what the composeMultiplatform plugin resolves —
            // see the warning block above `runtime` in libs.versions.toml.
            implementation(libs.runtime)
            implementation(libs.foundation)
            implementation(libs.material3)
            implementation(libs.ui)
            implementation(libs.components.resources)

            implementation(libs.jetbrains.lifecycle.viewmodel)
            implementation(libs.jetbrains.lifecycle.viewmodel.compose)
            implementation(libs.jetbrains.navigation.compose)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.core)
        }

        val desktopMain by getting {
            dependencies {
                implementation(project(":data"))
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
            }
        }

        iosMain.dependencies {
            implementation(project(":data"))
        }

        // webMain (js + wasmJs, from the default hierarchy) carries the shared
        // web data layer: Room/DataStore have no web targets, so notes and the
        // theme preference are persisted to localStorage as JSON instead.
        val webMain by getting {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "io.ak1.paper.MainKt"

        // drawbox/rang-vikalp ship Java 21 bytecode, so the desktop app must
        // RUN on Java 21 even though we compile to 17-compatible bytecode
        // (same reason the test JVMs are pinned to 21). Without this, loading
        // a DrawBox class at runtime throws UnsupportedClassVersionError on a
        // Java 17 launcher.
        javaHome = project.extensions.getByType<JavaToolchainService>()
            .launcherFor { languageVersion = JavaLanguageVersion.of(21) }
            .get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Paper"
            packageVersion = "1.0.2"
        }
    }
}
