plugins {
    id("paper.kmp.lib")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

android {
    namespace = "io.ak1.paper.core.ui"
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.ak1.paper.core.ui.generated.resources"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            api(project(":core:designsystem"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            // api: PaperIconButton/CustomAlertDialog expose DrawableResource/StringResource,
            // and consumers reference the generated public Res class.
            api(compose.components.resources)

            implementation(libs.coil.compose)
        }
        androidMain.dependencies {
            implementation(libs.coil.network.okhttp)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
