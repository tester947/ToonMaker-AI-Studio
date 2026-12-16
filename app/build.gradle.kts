plugins {
    alias(libs.plugins.toonmaker.android.application)
    alias(libs.plugins.toonmaker.android.compose)
    alias(libs.plugins.toonmaker.hilt)
}

android {
    namespace = "com.toonmaker.studio"

    defaultConfig {
        applicationId = "com.toonmaker.studio"
        versionCode = 1
        versionName = "0.1.0"
        // Google's public AdMob test app id. Replace with the real id for release builds.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(projects.coreCommon)
    implementation(projects.coreUi)
    implementation(projects.coreDatabase)
    implementation(projects.coreMedia)
    implementation(projects.featureHome)
    implementation(projects.featureProjects)
    implementation(projects.featureEditor)
    implementation(projects.featureAiChat)
    implementation(projects.featureAssets)
    implementation(projects.featureAnimation)
    implementation(projects.featureProfile)
    implementation(projects.featureSpeech)
    implementation(projects.featureBilling)
    implementation(projects.featureAds)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
}
