plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

// Official Google Android Test AdMob IDs (safe defaults for development and unconfigured builds).
val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdMobBannerUnitId = "ca-app-pub-3940256099942544/9214589741"
val testAdMobRewardedUnitId = "ca-app-pub-3940256099942544/5224354917"
val testAdMobInterstitialUnitId = "ca-app-pub-3940256099942544/1033173712"

// Production AdMob ID hook: set ADMOB_PROD_* as Gradle properties or environment variables
// when cutting a production release. Falls back to official Google test IDs if unset.
fun resolveReleaseAdId(propName: String, fallbackTestId: String): String =
  (project.findProperty(propName) as? String)?.takeIf { it.isNotBlank() }
    ?: System.getenv(propName)?.takeIf { it.isNotBlank() }
    ?: fallbackTestId

android {
  namespace = "com.cnpstar.framesafe"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.cnpstar.framesafe"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Attach release signing only when the keystore file and credentials are provided.
  val releaseKeystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
  val releaseKeystoreFile = file(releaseKeystorePath)
  val releaseStorePassword = System.getenv("STORE_PASSWORD")?.takeIf { it.isNotBlank() }
  val releaseKeyPassword = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() }
  val hasReleaseSigning =
    releaseKeystoreFile.exists() && releaseStorePassword != null && releaseKeyPassword != null

  if (hasReleaseSigning) {
    signingConfigs {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = releaseStorePassword
        keyAlias = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "upload"
        keyPassword = releaseKeyPassword
      }
    }
  }

  buildTypes {
    debug {
      manifestPlaceholders["ADMOB_APP_ID"] = testAdMobAppId
      buildConfigField("String", "ADMOB_BANNER_UNIT_ID", "\"$testAdMobBannerUnitId\"")
      buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$testAdMobRewardedUnitId\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", "\"$testAdMobInterstitialUnitId\"")
    }
    release {
      isMinifyEnabled = false
      isShrinkResources = false
      isCrunchPngs = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

      manifestPlaceholders["ADMOB_APP_ID"] =
        resolveReleaseAdId("ADMOB_PROD_APP_ID", testAdMobAppId)
      buildConfigField(
        "String",
        "ADMOB_BANNER_UNIT_ID",
        "\"${resolveReleaseAdId("ADMOB_PROD_BANNER_UNIT_ID", testAdMobBannerUnitId)}\"",
      )
      buildConfigField(
        "String",
        "ADMOB_REWARDED_UNIT_ID",
        "\"${resolveReleaseAdId("ADMOB_PROD_REWARDED_UNIT_ID", testAdMobRewardedUnitId)}\"",
      )
      buildConfigField(
        "String",
        "ADMOB_INTERSTITIAL_UNIT_ID",
        "\"${resolveReleaseAdId("ADMOB_PROD_INTERSTITIAL_UNIT_ID", testAdMobInterstitialUnitId)}\"",
      )

      if (hasReleaseSigning) {
        signingConfig = signingConfigs.getByName("release")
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
  lint {
    checkReleaseBuilds = false
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all { test ->
        // Prevent Turkish-locale dotless-i ("wındows") crash inside Conscrypt native loader under Robolectric.
        test.systemProperty("user.language", "en")
        test.systemProperty("user.country", "US")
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
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.coil.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)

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
