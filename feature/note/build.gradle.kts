plugins {
    id("paper.feature")
}

android {
    namespace = "io.ak1.paper.feature.note"
}

dependencies {
    implementation(libs.coil.compose)
    implementation(libs.drawbox)
    implementation(libs.rang.vikalp)
    implementation(libs.gson)
    implementation(libs.snapper)
    implementation(libs.bundles.accompanist)
    implementation(libs.richeditor.compose)
    implementation(libs.androidx.compose.runtime.livedata)
}
