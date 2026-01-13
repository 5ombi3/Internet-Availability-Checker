plugins {
    // Плагины верхнего уровня можно объявить здесь при необходимости.
    // В этом проекте основные плагины объявляются в модуле :app (см. app/build.gradle.kts).
}

buildscript {
    repositories {
        // Репозитории, из которых будут подтягиваться плагины Gradle (AGP, Kotlin и т.д.)
        google()
        mavenCentral()
    }
    dependencies {
        // Android Gradle Plugin
        classpath("com.android.tools.build:gradle:8.13.2")
        // Kotlin Gradle Plugin
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:1.9.24")
    }
}

// Глобальная конфигурация для подпроектов (если понадобится).
subprojects {
    // Пример:
    // tasks.withType<Test> {
    //     useJUnitPlatform()
    // }
}
