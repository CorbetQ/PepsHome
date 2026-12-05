plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
    kotlin("kapt") version "2.2.0"
}

val homeApi = providers.gradleProperty("pepshome.api").orElse("").get()
require(homeApi.isEmpty() || Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?").matches(homeApi))

android {
    namespace = "fr.pepshome.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "fr.pepshome.app"
        minSdk = 26
        targetSdk = 35
        buildConfigField("String", "HOME_API", "\"$homeApi\"")
        versionCode = 1
        versionName = "0.1.0"
    }
    buildTypes { debug { applicationIdSuffix = ".debug" } }
    testOptions.unitTests.isIncludeAndroidResources = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}
kotlin { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    kapt("androidx.room:room-compiler:2.7.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
}
