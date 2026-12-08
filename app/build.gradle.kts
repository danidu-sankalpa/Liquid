plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.compose")
}

android {
  namespace = "com.danidu.ytplayer"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.danidu.ytplayer"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "2.0"
  }

  // A fixed debug key (checked into the repo) so every CI build is signed the same way
  // and a new APK installs over the previous one instead of failing with "App not installed".
  signingConfigs {
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures { compose = true }
}

kotlin {
  compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
  implementation(platform("androidx.compose:compose-bom:2025.09.00"))
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.activity:activity-compose:1.10.1")
  implementation("androidx.webkit:webkit:1.12.1")
}
