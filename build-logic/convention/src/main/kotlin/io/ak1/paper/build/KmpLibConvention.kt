package io.ak1.paper.build

import com.android.build.gradle.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Multiplatform library targeting Android + iOS + Desktop (JVM) + Web (js + wasmJs).
 * commonMain only by default; modules add target-specific sources when needed.
 */
class KmpLibConvention : Plugin<Project> {
    override fun apply(target: Project) = target.configureKmpLib(includeWeb = true)
}

/**
 * Multiplatform library targeting Android + iOS + Desktop (JVM) only.
 * For modules whose dependencies (Room, DataStore, SQLite) have no wasmJs support.
 */
class KmpNonWebLibConvention : Plugin<Project> {
    override fun apply(target: Project) = target.configureKmpLib(includeWeb = false)
}

private fun Project.configureKmpLib(includeWeb: Boolean) {
    with(pluginManager) {
        apply("org.jetbrains.kotlin.multiplatform")
        apply("com.android.library")
    }

    extensions.configure<KotlinMultiplatformExtension> {
        androidTarget {
            compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        }
        // No iosX64: Compose Multiplatform 1.10+ stopped publishing Intel-simulator artifacts.
        iosArm64()
        iosSimulatorArm64()
        jvm("desktop") {
            compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        }
        if (includeWeb) {
            @Suppress("OPT_IN_USAGE")
            wasmJs {
                browser()
            }
            js {
                browser()
            }
        }
    }

    extensions.configure<LibraryExtension> {
        compileSdk = PaperCompileSdk
        defaultConfig.minSdk = PaperMinSdk
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }

    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
