pluginManagement {
    val kotlinOhos = "2.2.21-1.3.0"
    repositories {
        maven("https://maven.eazytec-cloud.com/nexus/repository/maven-releases/") {
            content { includeGroupByRegex("org\\.jetbrains\\.kotlin.*") }
        }
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy.eachPlugin {
        if (requested.id.id == "org.jetbrains.kotlin.multiplatform") {
            useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinOhos")
        }
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://maven.eazytec-cloud.com/nexus/repository/maven-releases/") {
            content { includeGroupByRegex("org\\.jetbrains\\.kotlin.*") }
        }
        mavenCentral()
    }
}

rootProject.name = "leafnote-ohos"
