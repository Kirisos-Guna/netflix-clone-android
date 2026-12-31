plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Google Analytics activates only when the operator's Firebase config is placed at
// app/google-services.json. Without that file the app builds and runs normally with
// analytics inert (AppAnalytics checks FirebaseApp.getApps() before touching anything).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    logger.lifecycle("google-services.json found -> Google Analytics for Firebase enabled")
} else {
    logger.lifecycle("app/google-services.json not present -> Google Analytics inactive (drop your Firebase config file in app/ to enable)")
}

android {
    namespace = "com.netflix.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.netflix.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "1.2.7"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.extended)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.lottie.compose)
    debugImplementation(libs.compose.ui.tooling)

    // Measurement-only Google Analytics: active-user counts, no ad trackers.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
}

// Strip advertising-ID and Privacy Sandbox AdServices libraries that Firebase
// Analytics otherwise pulls in transitively. Active-user counting does not use them.
configurations.configureEach {
    exclude(group = "com.google.android.gms", module = "play-services-ads-identifier")
    exclude(group = "androidx.privacysandbox.ads")
}
