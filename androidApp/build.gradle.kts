plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jlleitschuh.gradle.ktlint")
}
android {
    namespace = "jp.desktime.android"
    compileSdk = 36
    defaultConfig {
        applicationId = "jp.desktime.app"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    signingConfigs {
        // Play Store 用アップロード鍵。~/.gradle/gradle.properties (または環境変数) から読む。
        // プロパティ未設定 (CI 等) の場合は署名なし Release になり、bundleRelease も失敗しない。
        val storeFilePath: String? =
            System.getenv("DESKTIME_UPLOAD_STORE_FILE")
                ?: (project.findProperty("DESKTIME_UPLOAD_STORE_FILE") as String?)
        if (storeFilePath != null) {
            create("upload") {
                storeFile = File(storeFilePath)
                storePassword = System.getenv("DESKTIME_UPLOAD_STORE_PASSWORD")
                    ?: (project.findProperty("DESKTIME_UPLOAD_STORE_PASSWORD") as String?)
                keyAlias = System.getenv("DESKTIME_UPLOAD_KEY_ALIAS")
                    ?: (project.findProperty("DESKTIME_UPLOAD_KEY_ALIAS") as String?)
                keyPassword = System.getenv("DESKTIME_UPLOAD_KEY_PASSWORD")
                    ?: (project.findProperty("DESKTIME_UPLOAD_KEY_PASSWORD") as String?)
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (signingConfigs.findByName("upload") != null) {
                signingConfig = signingConfigs.getByName("upload")
            }
        }
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.compose.ui:ui:1.11.4")
    implementation("androidx.compose.foundation:foundation:1.11.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
