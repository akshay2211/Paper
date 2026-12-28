plugins {
    id("paper.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.coil.compose)
            implementation(libs.drawbox)
            implementation(libs.rang.vikalp)
            implementation(libs.richeditor.compose)
            implementation(libs.kotlinx.serialization.json)
        }

        androidMain.dependencies {
            // Camera capture + permissions are Android-only concerns behind
            // the platform seam (Platform.android.kt / ImageScreen).
            implementation(libs.bundles.accompanist)
            implementation(libs.androidx.activity.compose)
        }

        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// drawbox/rang-vikalp ship Java 21 bytecode; the desktop test JVM must match
// even though the build itself targets 17 (same arrangement as :app's tests).
val toolchains = project.extensions.getByType<JavaToolchainService>()
tasks.withType<Test>().configureEach {
    javaLauncher = toolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(21)
    }
}