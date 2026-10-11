import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Dev-only test account, read from the untracked local.properties (icc.dev.login / icc.dev.password).
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localProp(key: String): String = (localProps.getProperty(key) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    kotlin("android")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(projects.shared)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
    debugImplementation(libs.compose.uiTestManifest)
}

android {
    namespace = "com.kevin.icc.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.kevin.icc"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    buildFeatures {
        buildConfig = true
    }
    // dev  = commodités de dev (creds préremplis + onglet Navette), installable côte à côte (.dev)
    // prod = comportement production (aucun prefill, Navette masquée)
    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField("String", "DEV_LOGIN", "\"${localProp("icc.dev.login")}\"")
            buildConfigField("String", "DEV_PASSWORD", "\"${localProp("icc.dev.password")}\"")
        }
        create("prod") {
            dimension = "environment"
            // Always empty in prod: no credential can ever ship in a prod binary.
            buildConfigField("String", "DEV_LOGIN", "\"\"")
            buildConfigField("String", "DEV_PASSWORD", "\"\"")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            // R8: shrink + optimize (Compose, Ktor, MapLibre, ML Kit ship unshrunk otherwise).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
