plugins {
    id("paper.feature")
}

android {
    namespace = "io.ak1.paper.feature.settings"
}

dependencies {
    implementation(project(":data"))
    implementation(libs.androidx.datastore.preferences)
}
