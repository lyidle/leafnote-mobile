plugins { kotlin("multiplatform") }

kotlin {
    jvm()
    jvmToolchain(17)

    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "LeafCore"
            isStatic = true
        }
    }

    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
    sourceSets.jvmTest {
        kotlin.srcDir("../harmony/core/src/commonMain/kotlin")
        resources.srcDir("../plugins")
    }
}
