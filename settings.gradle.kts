pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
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
