plugins {
    id("paper.android.app")
    id("paper.android.compose")
}

android {
    namespace = "io.ak1.paper"

    defaultConfig {
        applicationId = "io.ak1.paper"
        versionCode = 3
        versionName = "1.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        // create("release") {
        //     val props = java.util.Properties().apply {
        //         load(java.io.FileInputStream(rootProject.file("../keys/paper.properties")))
        //     }
        //     storeFile = file(props["STORE_PATH"] as String)
        //     storePassword = props["STORE_PASSWORD"] as String
        //     keyAlias = props["KEY_ALIAS"] as String
        //     keyPassword = props["KEY_PASSWORD"] as String
        // }
    }

    buildTypes {
        // release {
        //     resValue("string", "app_name", "Paper")
        //     resValue("string", "paper_file_provider", "${'$'}{applicationId}.file_provider")
        //     isMinifyEnabled = true
        //     isShrinkResources = true
        //     signingConfig = signingConfigs.getByName("release")
        //     proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        // }
        debug {
            resValue("string", "app_name", "Paper Debug")
            applicationIdSuffix = ".debug"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(project(":feature:note"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.bundles.lifecycle)
    implementation(libs.bundles.room)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.navigation)

    // Koin (DI graph wiring lives here)
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
