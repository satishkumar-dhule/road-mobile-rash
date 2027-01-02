import java.util.Properties
import org.gradle.api.GradleException

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

val defaultVersionCode = 1
val defaultVersionName = "1.0"
val appVersionCode = providers.gradleProperty("versionCode")
  .map { raw ->
    raw.trim().toIntOrNull()?.takeIf { it > 0 }
      ?: throw GradleException("Invalid -PversionCode='$raw': expected a positive integer.")
  }
  .orElse(defaultVersionCode)
  .get()
val appVersionName = providers.gradleProperty("versionName")
  .map { raw ->
    raw.trim().takeIf { it.isNotEmpty() }
      ?: throw GradleException("Invalid -PversionName='$raw': must not be blank.")
  }
  .orElse(defaultVersionName)
  .get()

val keystoreProperties = Properties().apply {
  val file = rootProject.file("keystore.properties")
  if (file.isFile) {
    file.inputStream().use { load(it) }
  }
}

fun signingProp(envName: String, propName: String): String? =
  System.getenv(envName)?.takeIf { it.isNotBlank() }
    ?: keystoreProperties.getProperty(propName)?.takeIf { it.isNotBlank() }

val releaseKeystorePath = signingProp("KEYSTORE_PATH", "storeFile")
val releaseKeystoreFile = releaseKeystorePath?.let { rootProject.file(it) }
val releaseStorePassword = signingProp("STORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingProp("KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingProp("KEY_PASSWORD", "keyPassword")
val hasReleaseSigning =
  releaseKeystoreFile != null &&
    releaseKeystoreFile.isFile &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null
val localDebugKeystore = rootProject.file("debug.keystore")

android {
  namespace = "com.satishkumardhule.apexrash"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.satishkumardhule.apexrash"
    minSdk = 24
    targetSdk = 36
    versionCode = appVersionCode
    versionName = appVersionName
    buildConfigField("boolean", "ENABLE_LIVE_MONETIZATION", "false")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
    if (localDebugKeystore.isFile) {
      create("debugConfig") {
        storeFile = localDebugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (hasReleaseSigning) {
        signingConfig = signingConfigs.getByName("release")
      } else {
        // Unsigned release artifacts are allowed for CI build verification when no upload keystore is present.
        // For Play Store uploads, provide KEYSTORE_PATH/STORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD or keystore.properties.
        logger.lifecycle("Road Slam: release signing credentials not configured; building unsigned release artifact.")
      }
    }
    debug {
      if (localDebugKeystore.isFile) {
        signingConfig = signingConfigs.getByName("debugConfig")
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all { test ->
        System.getProperty("robolectric.dependency.repo.url")?.let {
          test.systemProperty("robolectric.dependency.repo.url", it)
        }
        System.getProperty("robolectric.dependency.repo.id")?.let {
          test.systemProperty("robolectric.dependency.repo.id", it)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.play.review.ktx)
  implementation(libs.play.services.games.v2)
  implementation(libs.play.billing.ktx)
  implementation(libs.play.services.ads)
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.analytics)
  implementation(libs.firebase.crashlytics)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
