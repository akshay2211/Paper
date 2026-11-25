package io.ak1.paper.build

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Shorthand for a Compose Multiplatform feature module. Applies the KMP library
 * + compose conventions and wires the standard feature deps (domain interfaces,
 * core ui/designsystem, compose runtime stack, koin + multiplatform viewmodel).
 */
class KmpFeatureConvention : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        with(pluginManager) {
            apply("paper.kmp.lib")
            apply("org.jetbrains.kotlin.plugin.compose")
            apply("org.jetbrains.compose")
        }
        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        val compose = extensions.getByType<ComposeExtension>().dependencies
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":domain"))
                implementation(project(":core:ui"))
                implementation(project(":core:designsystem"))

                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)

                implementation(libs.findLibrary("jetbrains-lifecycle-viewmodel").get())
                implementation(libs.findLibrary("jetbrains-lifecycle-viewmodel-compose").get())
                implementation(libs.findLibrary("koin-compose").get())
                implementation(libs.findLibrary("koin-compose-viewmodel").get())
                implementation(libs.findLibrary("kotlinx-coroutines-core").get())
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(kotlin("test"))
                implementation(libs.findLibrary("kotlinx-coroutines-test").get())
            }
        }
    }
}
