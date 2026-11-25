plugins {
    `kotlin-dsl`
}

group = "io.ak1.paper.build"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    // Only what the convention plugin source code references directly.
    // KSP / Compose Compiler are applied by plugin-id at runtime, no compile-time reference needed.
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.multiplatform.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("paperAndroidApp") {
            id = "paper.android.app"
            implementationClass = "io.ak1.paper.build.AndroidAppConvention"
        }
        register("paperAndroidLib") {
            id = "paper.android.lib"
            implementationClass = "io.ak1.paper.build.AndroidLibConvention"
        }
        register("paperComposeLib") {
            id = "paper.android.compose"
            implementationClass = "io.ak1.paper.build.AndroidComposeConvention"
        }
        register("paperKotlinLib") {
            id = "paper.kotlin.lib"
            implementationClass = "io.ak1.paper.build.KotlinLibConvention"
        }
        register("paperFeature") {
            id = "paper.feature"
            implementationClass = "io.ak1.paper.build.FeatureConvention"
        }
        register("paperKmpLib") {
            id = "paper.kmp.lib"
            implementationClass = "io.ak1.paper.build.KmpLibConvention"
        }
        register("paperKmpNonWebLib") {
            id = "paper.kmp.lib.nonweb"
            implementationClass = "io.ak1.paper.build.KmpNonWebLibConvention"
        }
        register("paperKmpFeature") {
            id = "paper.kmp.feature"
            implementationClass = "io.ak1.paper.build.KmpFeatureConvention"
        }
    }
}
