plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

// CI passes the run number as the version code so every build installs as an update over the
// last one. Local builds use 1.
val appVersionCode = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull() ?: 1
val appVersionName = providers.gradleProperty("appVersionName").get()

// Where Settings > Send feedback emails go. CI passes it from the FEEDBACK_EMAIL repository
// variable (or secret); local builds leave it empty and the email opens with no recipient.
val feedbackEmail = providers.environmentVariable("FEEDBACK_EMAIL").orNull?.trim().orEmpty()

// CI decodes the fixed signing key from repository secrets and passes its path here. Without it
// (local builds, or before the secrets exist) the usual per-machine debug key is used.
val signingKeystore = providers.environmentVariable("SIGNING_KEYSTORE_PATH").orNull
val signingPassword = providers.environmentVariable("SIGNING_PASSWORD").orNull
val signingKeyAlias = providers.environmentVariable("SIGNING_KEY_ALIAS").orNull ?: "notification-storage"

android {
    namespace = "io.github.unknownkade.notificationstorage"
    // Compose 1.13 needs the Android 17 minor SDK release (37.1) to compile against.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.unknownkade.notificationstorage"
        minSdk = 36
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "FEEDBACK_EMAIL", "\"${feedbackEmail.replace("\\", "").replace("\"", "")}\"")
    }

    signingConfigs {
        if (signingKeystore != null && signingPassword != null) {
            create("fixed") {
                storeFile = file(signingKeystore)
                storePassword = signingPassword
                keyAlias = signingKeyAlias
                keyPassword = signingPassword
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("fixed")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher.android)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
}
