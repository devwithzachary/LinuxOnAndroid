import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val isPlayStoreBuild = (project.findProperty("playStoreBuild") as? String)?.toBoolean() ?: false

android {
    namespace = "com.devwithzachary.completelinuxinstaller"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    ndkVersion = "28.2.13676358"
    defaultConfig {
        applicationId = "com.devwithzachary.completelinuxinstaller"
        minSdk = 24
        targetSdk = 36
        versionCode = 23
        versionName = "1.10.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("boolean", "IS_PLAY_STORE", isPlayStoreBuild.toString())

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    sourceSets {
        getByName("main") {
            val variantSrcDir = if (isPlayStoreBuild) "src/playstore/java" else "src/foss/java"
            java.directories.add(variantSrcDir)
            kotlin.directories.add(variantSrcDir)
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        create("release") {
            val keyPropertiesFile = rootProject.file("key.properties")
            if (keyPropertiesFile.exists()) {
                val properties = Properties()
                properties.load(keyPropertiesFile.inputStream())
                val storePath = properties.getProperty("storeFile", "release.keystore")
                val keystoreFile = file(storePath)
                if (keystoreFile.exists()) {
                    storeFile = keystoreFile
                    storePassword = properties.getProperty("storePassword")
                    keyAlias = properties.getProperty("keyAlias")
                    keyPassword = properties.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { releaseConfig ->
                if (releaseConfig.storeFile != null && releaseConfig.storeFile!!.exists()) {
                    signingConfig = releaseConfig
                }
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    packaging {
      resources {
        excludes += setOf(
          "META-INF/{AL2.0,LGPL2.1}",
          "/META-INF/{AL2.0,LGPL2.1}",
          "META-INF/*.version",
          "META-INF/**/*.version",
          "/META-INF/*.version",
          "/META-INF/**/*.version",
          "META-INF/**/LICENSE*",
          "META-INF/**/license*",
          "/META-INF/**/LICENSE*",
          "/META-INF/**/license*",
          "META-INF/**/NOTICE*",
          "META-INF/**/notice*",
          "/META-INF/**/NOTICE*",
          "/META-INF/**/notice*",
          "META-INF/ASL2.0",
          "/META-INF/ASL2.0",
          "META-INF/version-control-info.textproto",
          "/META-INF/version-control-info.textproto",
          "META-INF/com/android/build/gradle/app-metadata.properties",
          "/META-INF/com/android/build/gradle/app-metadata.properties",
          "**/app-metadata.properties"
        )
      }
      jniLibs {
        useLegacyPackaging = true
      }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(project(":x11"))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation("androidx.compose.material:material-icons-extended")

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation("androidx.compose.ui:ui-test-manifest")

  // Android Instrumentation & Compose UI Tests
  androidTestImplementation("androidx.test.ext:junit:1.2.1")
  androidTestImplementation("androidx.test:runner:1.6.2")
  androidTestImplementation("androidx.test:rules:1.6.1")
  androidTestImplementation("androidx.test:core-ktx:1.6.1")
  androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")

  // Local tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation("org.json:json:20240303")

  // XZ Archive Decompression
  implementation("org.tukaani:xz:1.10")

  // Unix Crypt for shadow password verification
  implementation("commons-codec:commons-codec:1.17.1")

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Google Play Billing (Play Store builds only; omitted from F-Droid/FOSS builds)
  if (isPlayStoreBuild) {
    implementation("com.android.billingclient:billing-ktx:7.1.1")
  }
}
