plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
android {
    namespace = "com.duxman.bingo.comun"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    api(project(":bingo:core"))
    api(platform(libs.compose.bom))
    api(libs.compose.material3)
    api(libs.compose.icons)
    api(libs.activity.compose)
    api(libs.core.ktx)
    implementation(libs.mlkit.texto)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.test.runner)
}
