plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.home"
}

dependencies {
    implementation(projects.coreDatabase)
    implementation(projects.featureAds)
}
