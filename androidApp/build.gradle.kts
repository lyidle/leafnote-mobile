plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appAssets by
    tasks.registering(Sync::class) {
        from(rootProject.files("LICENSE", "THIRD-PARTY.txt", "plugins/catalog.tsv"))
        into(layout.buildDirectory.dir("generated/appAssets"))
    }

tasks.named("preBuild").configure { dependsOn(appAssets) }

android {
    namespace = "org.leafnote.mobile"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.leafnote.mobile"
        minSdk = 26
        targetSdk = 36
        versionCode = 103
        versionName = "0.1.0"
    }
    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/appAssets"))
    buildTypes.getByName("debug") {
        applicationIdSuffix = ".dev"
        versionNameSuffix = "-dev"
    }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Keep Chinese, English and Japanese library strings, plus the default resources.
    androidResources.localeFilters += listOf("zh", "zh-rCN", "zh-rHK", "zh-rTW", "en", "ja")
    // The universal APK embeds four tiny graphics libraries. Extract just the active ABI.
    packaging.jniLibs.useLegacyPackaging = true
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation(kotlin("test"))
}
