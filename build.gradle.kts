plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

// Local-only modules may add JS/Wasm npm dependencies; keep their yarn locks
// out of the committed ones so kotlin-js-store/ always describes the
// open-source build (what CI runs with -Ppaper.localModules=false).
val hasLocalModules = providers.gradleProperty("paper.localModules").orNull != "false" &&
    rootDir.resolve("local-modules").listFiles()?.any { it.resolve("build.gradle.kts").exists() } == true
if (hasLocalModules) {
    plugins.withType<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin> {
        extensions.configure<org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension> {
            lockFileDirectory = rootDir.resolve("local-modules/.kotlin-js-store")
        }
    }
    plugins.withType<org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnPlugin> {
        extensions.configure<org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnRootExtension> {
            lockFileDirectory = rootDir.resolve("local-modules/.kotlin-js-store/wasm")
        }
    }
}
