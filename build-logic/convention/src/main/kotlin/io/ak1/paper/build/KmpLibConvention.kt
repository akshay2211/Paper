package io.ak1.paper.build

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Multiplatform library targeting Android + iOS + Desktop (JVM) + Web (js + wasmJs).
 * commonMain only by default; modules add target-specific sources when needed.
 *
 * Android goes through AGP 9's KMP library plugin (single-variant, built-in
 * Kotlin); the namespace is derived from the project path, so modules don't
 * declare an android block at all.
 */
class KmpLibConvention : Plugin<Project> {
    override fun apply(target: Project) = target.configureKmpLib(includeWeb = true)
}

/**
 * Multiplatform library targeting Android + iOS + Desktop (JVM) only.
 * For modules whose dependencies (Room, DataStore, SQLite) have no web support.
 */
class KmpNonWebLibConvention : Plugin<Project> {
    override fun apply(target: Project) = target.configureKmpLib(includeWeb = false)
}

private fun Project.configureKmpLib(includeWeb: Boolean) {
    with(pluginManager) {
        apply("org.jetbrains.kotlin.multiplatform")
        apply("com.android.kotlin.multiplatform.library")
    }

    // ":core:designsystem" -> "io.ak1.paper.core.designsystem"
    // (hyphenated path segments are squashed — they aren't valid Java identifiers)
    val derivedNamespace = "io.ak1.paper" + path.replace(":", ".").replace("-", "")

    extensions.configure<KotlinMultiplatformExtension> {
        (this as ExtensionAware).extensions
            .configure<KotlinMultiplatformAndroidLibraryTarget>("androidLibrary") {
                namespace = derivedNamespace
                compileSdk {
                    version = release(PaperCompileSdk) { minorApiLevel = PaperCompileSdkMinor }
                }
                minSdk = PaperMinSdk
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
                // Compose Multiplatform resources ride on Android resources/assets.
                androidResources { enable = true }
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

    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
