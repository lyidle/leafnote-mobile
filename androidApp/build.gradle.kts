import java.security.MessageDigest

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appAssets by
    tasks.registering(Sync::class) {
        from(rootProject.files("LICENSE", "THIRD-PARTY.txt", "plugins/catalog.tsv"))
        val fonts = rootProject.file("fonts")
        val mochi = fonts.resolve("MochiMono-Regular.br")
        val wenKai = fonts.resolve("LXGWWenKai-Regular.br")
        val notices = listOf(fonts.resolve("OFL.txt"), fonts.resolve("OFL-LXGW.txt"))
        from(notices)
        from(listOf(wenKai, mochi))
        doFirst {
            check(notices.all { it.length() > 0 }) { "缺少字体 OFL 许可" }
            fun verify(file: File, bytes: Long, sha256: String) {
                check(file.length() == bytes && MessageDigest.getInstance("SHA-256")
                    .digest(file.readBytes()).joinToString("") { "%02X".format(it) } == sha256
                ) { "请检查内置字体原件 " + file.name }
            }
            verify(wenKai, 9_312_314, "FEDEF43B620CA061FC51E17853BE9F5394706F79639BCE2BB289E82BA3FC966B")
            verify(mochi, 3_481_564, "8B19852C22D62339ABC0EB97AEE4B044CFD4041FC445DB886F9A95A730918933")
        }
        into(layout.buildDirectory.dir("generated/appAssets"))
    }

tasks.named("preBuild").configure { dependsOn(appAssets) }

android {
    namespace = "org.leafnote.mobile"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.leafnote.mobile"
        testInstrumentationRunner = "org.leafnote.mobile.data.LibraryChecks"
        minSdk = 26
        targetSdk = 36
        versionCode = 106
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
    androidResources.noCompress += "br"
    androidResources.localeFilters += listOf("zh", "zh-rCN", "zh-rHK", "zh-rTW", "en", "ja")
    // The universal APK embeds four tiny graphics libraries. Extract just the active ABI.
    packaging.jniLibs.useLegacyPackaging = true
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation("org.brotli:dec:0.1.2")
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation(kotlin("test"))
}
