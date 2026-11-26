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
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Paper"

include(":app")
include(":domain")
include(":data")
include(":core:designsystem")
include(":core:ui")
include(":feature:home")
include(":feature:search")
include(":feature:settings")
include(":feature:note")
