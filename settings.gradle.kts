pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    // Убрали строгий режим запрета репозиториев в проектах,
    // чтобы можно было объявлять repositories в build.gradle.kts (buildscript).
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "InternetAvailabilityCheckerAndroidOnly"
include(":app")
