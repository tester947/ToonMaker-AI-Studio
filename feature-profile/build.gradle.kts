plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.profile"
}

dependencies {
    implementation(projects.coreMedia)
    implementation(projects.featureBilling)
    implementation(projects.featureAds)
}
