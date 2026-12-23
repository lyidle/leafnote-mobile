plugins { kotlin("multiplatform") }

kotlin {
    ohosArm64 {
        binaries.staticLib {
            baseName = "appcore"
            binaryOption("smallBinary", "true")
        }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir("../../shared/src/commonMain/kotlin")
        }
    }
}
