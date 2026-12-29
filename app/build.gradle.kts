plugins {
    id("paper.android.app")
    id("paper.android.compose")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Optional local-only modules may contribute a bridge source dir (their Koin
// wiring); without any, the committed no-op default in src/localDefault is
// compiled instead. See settings.gradle.kts.
val localModuleDirs = if (providers.gradleProperty("paper.localModules").orNull != "false") {
    rootDir.resolve("local-modules").listFiles()
        ?.filter { it.isDirectory && it.resolve("build.gradle.kts").exists() }
        ?.sortedBy { it.name }.orEmpty()
} else {
    emptyList()
}
val localBridgeDirs = localModuleDirs.map { it.resolve("bridge/app/kotlin") }.filter { it.exists() }

android {
    namespace = "io.ak1.paper"

    sourceSets.getByName("main").kotlin {
        if (localBridgeDirs.isEmpty()) {
            directories.add("src/localDefault/kotlin")
        } else {
            // Paths resolve against the module dir, so bridge dirs that live
            // under the repo root need their full path.
            localBridgeDirs.forEach { directories.add(it.absolutePath) }
        }
    }

    buildFeatures {
        // AGP 9 default is off; the debug build type injects app_name via resValue.
        resValues = true
    }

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

    testOptions {
        unitTests {
            // Robolectric-hosted compose tests need real resources.
            isIncludeAndroidResources = true
        }
    }
}

// rang-vikalp ships Java 21 bytecode; Robolectric runs it on a real JVM,
// so unit tests need a 21+ launcher even though the build itself targets 17.
val toolchains = project.extensions.getByType<JavaToolchainService>()
tasks.withType<Test>().configureEach {
    javaLauncher = toolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    localModuleDirs.forEach { implementation(project(":local-modules:${it.name}")) }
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
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)

    // Koin (DI graph wiring lives here)
    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)

    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Robolectric-hosted compose + screenshot tests
    testImplementation(libs.robolectric)
    testImplementation(libs.coil.core)
    testImplementation(libs.coil.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.koin.test)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
