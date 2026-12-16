plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.assets"
}

dependencies {
    implementation(projects.coreAnimation)
    implementation(projects.featureAds)
}
