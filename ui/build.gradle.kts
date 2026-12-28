import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Tumpuk UI: Compose Multiplatform design system, features, view models and navigation.
// Shared UI is written in commonMain; only the Android target is wired up today, iOS is added later
// without touching common code.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kmp.library)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.jetbrains.compose)
}

kotlin {
  android {
    namespace = "com.tumpuk.ui"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()
    minSdk = libs.versions.androidMinSdk.get().toInt()
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    androidResources { enable = true }
  }

  sourceSets {
    commonMain.dependencies {
      api(project(":core"))
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.ui)
      implementation(compose.animation)
      implementation(libs.compose.material3)
      implementation(libs.compose.material.icons.extended)
      implementation(libs.androidx.lifecycle.viewmodel)
      implementation(libs.androidx.lifecycle.viewmodel.compose)
      implementation(libs.androidx.lifecycle.runtime.compose)
      implementation(libs.androidx.navigation.compose)
      implementation(libs.kotlinx.coroutines.core)
      // BackHandler lives in the backhandler artifact; the compose plugin does not add it.
      implementation("org.jetbrains.compose.ui:ui-backhandler:1.9.1")
    }
  }
}
