plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Версия берётся из тега релиза (v1.2.3 -> 1.2.3), который передаёт сборка на GitHub.
// «v.0.1.2», «V0.1.2», «0.1.2» → «0.1.2»
val appVersionName: String = ((project.findProperty("versionName") as String?) ?: "0.1.1")
    .let { raw -> Regex("\\d+").findAll(raw).map { it.value.toInt().toString() }.take(3).joinToString(".") }
    .ifEmpty { "0.1.0" }
val appVersionCode: Int = appVersionName.split(".").map { it.filter(Char::isDigit).ifEmpty { "0" }.toInt() }
    .let { p -> (p.getOrElse(0) { 0 } * 10000) + (p.getOrElse(1) { 0 } * 100) + p.getOrElse(2) { 0 } }
    .coerceAtLeast(1)

// Тестовая сборка 0.1.0-test3 младше выпуска 0.1.0, поэтому с неё телефон сам обновится на выпуск.
val testBuild: Int = (project.findProperty("testBuild") as String?)?.toIntOrNull() ?: 0

android {
    namespace = "com.vladislavvest.pumpky"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vladislavvest.pumpky"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode * 100 + if (testBuild > 0) testBuild.coerceAtMost(98) else 99
        versionName = if (testBuild > 0) "$appVersionName-test$testBuild" else appVersionName
        buildConfigField("String", "GITHUB_REPO", "\"VladislavVest/pumpky-android\"")
    }

    // github — обычная версия с обновлением из GitHub Releases; rustore — для RuStore, обновляет сам магазин
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "true")
            buildConfigField("String", "STORE", "\"github\"")
        }
        create("rustore") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "false")
            buildConfigField("String", "STORE", "\"rustore\"")
        }
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("PUMPKY_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("PUMPKY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PUMPKY_KEY_ALIAS") ?: "crowbox"
                keyPassword = System.getenv("PUMPKY_KEY_PASSWORD") ?: storePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val rel = signingConfigs.getByName("release")
            signingConfig = if (rel.storeFile != null) rel else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
