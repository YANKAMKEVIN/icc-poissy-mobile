import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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

// Publication (docs/publication-android.md) : la CI fournit le numéro de version et la clé d'envoi.
// Sans eux, le build reste possible en local : versionCode 1 et bundle de publication non signé.
val iccVersionCode = providers.gradleProperty("iccVersionCode").orNull?.toInt() ?: 1
val iccVersionName = providers.gradleProperty("iccVersionName").orNull ?: "1.0"
val uploadKeystore = providers.environmentVariable("ICC_KEYSTORE_FILE").orNull

android {
    namespace = "com.kevin.icc.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        // Identifiant définitif sur Google Play (décision de Kevin du 26/12/2026) : il ne se change plus
        // après le premier envoi. Les paquets Kotlin gardent com.kevin.icc, sans effet pour l'utilisateur.
        applicationId = "fr.iccpoissy.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = iccVersionCode
        versionName = iccVersionName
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
        }
        create("prod") {
            dimension = "environment"
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (uploadKeystore != null) {
            create("release") {
                storeFile = file(uploadKeystore)
                storePassword = providers.environmentVariable("ICC_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("ICC_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("ICC_KEY_PASSWORD").get()
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
