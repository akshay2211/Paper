package io.ak1.paper.build

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal const val PaperMinSdk = 24
internal const val PaperTargetSdk = 36
internal const val PaperCompileSdk = 37

// Compose 1.13+ (BOM 2026.11) compiles against the 37.1 minor SDK release.
internal const val PaperCompileSdkMinor = 1

internal fun Project.configureAndroidCommon(
    commonExtension: CommonExtension,
) {
    commonExtension.apply {
        compileSdk = PaperCompileSdk
        compileSdkMinor = PaperCompileSdkMinor
        defaultConfig.minSdk = PaperMinSdk

        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 9 built-in Kotlin: the KGP android extension may be absent, so pin the
    // jvm target on the compile tasks directly.
    extensions.findByType(KotlinAndroidProjectExtension::class.java)?.compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
    tasks.withType(KotlinCompile::class.java).configureEach {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }

    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
