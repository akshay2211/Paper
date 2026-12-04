pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

plugins {
    // Auto-provisions JDKs requested via toolchains (unit tests need 21+).
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    // PREFER_SETTINGS (not FAIL): the Kotlin/JS plugin force-adds Node/Yarn
    // download repos at project level; this ignores those instead of failing,
    // and the ivy repos below serve the same artifacts with content filtering.
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        // Kotlin/JS + Wasm toolchain downloads (Node.js, Yarn, Binaryen). With
        // FAIL_ON_PROJECT_REPOS the Kotlin plugin can't add these itself, so they
        // are declared here, each locked to exactly the artifacts it serves.
        ivy("https://nodejs.org/dist") {
            name = "Node Distributions at $url"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }
        ivy("https://github.com/yarnpkg/yarn/releases/download") {
            name = "Yarn Distributions at $url"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }
        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
            name = "Binaryen Distributions at $url"
            patternLayout { artifact("version_[revision]/[module]-version_[revision]-[classifier].[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.github.webassembly", "binaryen") }
        }
    }
}
rootProject.name = "Paper"

include(":app")
include(":composeApp")
include(":domain")
include(":data")
include(":core:designsystem")
include(":core:ui")
include(":feature:home")
include(":feature:search")
include(":feature:settings")
include(":feature:note")

// Optional local-only modules: any Gradle module placed under local-modules/
// is included automatically. The directory is not part of the open-source
// repository — a plain clone builds the complete app without it. Disable with
// -Ppaper.localModules=false to reproduce the open configuration exactly.
if (providers.gradleProperty("paper.localModules").orNull != "false") {
    rootDir.resolve("local-modules").listFiles()
        ?.filter { it.isDirectory && it.resolve("build.gradle.kts").exists() }
        ?.sortedBy { it.name }
        ?.forEach { include(":local-modules:${it.name}") }
}
