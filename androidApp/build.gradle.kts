import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

/**
 * Version and signing come from the environment when CI builds a release, and fall back to the
 * checked-in defaults for local debug builds (AGENT.md 10: reproducible local build).
 *
 *  * VERSION_NAME / VERSION_CODE  — set by the release workflow from the chosen SemVer bump
 *  * TUMPUK_KEYSTORE               — path to a JKS/PKCS12 used to sign release builds
 *  * TUMPUK_KEYSTORE_PASSWORD      — its store password
 *  * TUMPUK_KEY_ALIAS              — key alias (defaults to `tumpuk`)
 *  * TUMPUK_KEY_PASSWORD           — key password (defaults to the store password)
 *
 * A release build without a keystore fails loudly instead of silently shipping a debug-signed APK:
 * a different certificate breaks in-place updates.
 */
val releaseVersionName: String = System.getenv("VERSION_NAME") ?: "0.1.0"
val releaseVersionCode: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

// Names are prefixed so they cannot be shadowed by the SigningConfig properties of the same name
// inside `signingConfigs.create { ... }` — `keyPassword = keyPassword` silently assigns null.
val releaseKeystorePath: String? = System.getenv("TUMPUK_KEYSTORE")?.takeIf { it.isNotBlank() }
val releaseStorePassword: String? = System.getenv("TUMPUK_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias: String =
  System.getenv("TUMPUK_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "tumpuk"
// `?: fallback` is not enough: an env var set to an empty string (a workflow input bound to a
// missing secret) returns "" rather than null, and an empty key password fails PKCS12 decryption.
val releaseKeyPassword: String =
  System.getenv("TUMPUK_KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: releaseStorePassword.orEmpty()

val buildingRelease = gradle.startParameter.taskNames.any { it.substringAfterLast(':').endsWith("Release") }
val hasSigningConfig = !releaseKeystorePath.isNullOrBlank() && !releaseStorePassword.isNullOrBlank()
if (buildingRelease && !hasSigningConfig) {
  throw GradleException(
    "Release builds need a signing key. Set TUMPUK_KEYSTORE, TUMPUK_KEYSTORE_PASSWORD, " +
      "TUMPUK_KEY_ALIAS (and optionally TUMPUK_KEY_PASSWORD), or run a debug build.",
  )
}

android {
  namespace = "com.tumpuk.app"
  compileSdk = libs.versions.androidCompileSdk.get().toInt()

  defaultConfig {
    applicationId = "com.tumpuk.app"
    minSdk = libs.versions.androidMinSdk.get().toInt()
    targetSdk = libs.versions.androidTargetSdk.get().toInt()
    versionCode = releaseVersionCode
    versionName = releaseVersionName
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }

  buildTypes {
    debug {
      applicationIdSuffix = ".debug"
      versionNameSuffix = "-debug"
      // A debug build must never be mistaken for a release: separate id, separate label.
      resValue("string", "app_name", "Tumpuk Debug")
    }
    release {
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (hasSigningConfig) {
        signingConfig = signingConfigs.create("release") {
          storeFile = file(releaseKeystorePath!!)
          storePassword = releaseStorePassword
          keyAlias = releaseKeyAlias
          keyPassword = releaseKeyPassword
        }
      }
    }
  }

  packaging {
    resources {
      excludes += setOf(
        "/META-INF/{AL2.0,LGPL2.1}",
        "META-INF/*.kotlin_module",
      )
    }
  }

  // One APK for every ABI: the app ships no native code of its own (SQLite ships per-ABI .so files
  // and a universal APK keeps the download link simple for a small personal app).
  splits {
    abi {
      isEnable = false
      isUniversalApk = true
    }
  }
}

kotlin {
  compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
  implementation(project(":ui"))
  implementation(project(":core"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.sqlite.bundled)
  implementation(libs.kotlinx.serialization.json)
}