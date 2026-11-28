package io.ak1.paper.build

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibConvention : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        // Kotlin support is built into AGP 9 — no kotlin-android plugin.
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            configureAndroidCommon(this)
        }
    }
}
