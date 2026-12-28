import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Tumpuk core: domain models, use cases, repositories, Room database and storage contracts.
// Pure Kotlin — no Compose, no Android framework types — so it can be tested on the JVM and reused
// by future targets (see docs/decisions/0002-module-boundaries.md).
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kmp.library)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

ksp {
  // Schema JSON is exported so every migration can be diffed and tested.
  arg("room.schemaLocation", "$projectDir/schemas")
  arg("room.generateKotlin", "true")
}

kotlin {
  android {
    namespace = "com.tumpuk.core"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()
    minSdk = libs.versions.androidMinSdk.get().toInt()
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    withHostTest { }
  }

  jvm()

  sourceSets {
    commonMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.serialization.json)
      implementation(libs.androidx.room.runtime)
      implementation(libs.androidx.sqlite.bundled)
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
      implementation(libs.kotlinx.coroutines.test)
    }
    jvmTest.dependencies {
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}

dependencies {
  add("kspAndroid", libs.androidx.room.compiler)
  add("kspJvm", libs.androidx.room.compiler)
}

/**
 * JVM tests. `-Dtumpuk.live=true` (on the Gradle command line) enables the opt-in network test that
 * checks the real GitHub release feed. Without this wiring the system property would only reach the
 * Gradle daemon, not the test JVM, and the test would silently pass without doing anything.
 */
tasks.withType<Test>().configureEach {
  systemProperty("tumpuk.live", System.getProperty("tumpuk.live") ?: "false")
  testLogging {
    events("failed")
    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
  }
}
