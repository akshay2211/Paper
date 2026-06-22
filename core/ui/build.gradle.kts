plugins {
    id("paper.android.lib")
    id("paper.android.compose")
}

android {
    namespace = "io.ak1.paper.core.ui"
}

dependencies {
    api(project(":core:designsystem"))
    api(project(":domain"))

    implementation(libs.coil.compose)
}
