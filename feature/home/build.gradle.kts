plugins {
    id("paper.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Image card variant renders note attachments via Coil.
            implementation(libs.coil.compose)
        }
    }
}

