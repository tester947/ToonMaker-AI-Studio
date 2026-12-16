plugins {
    alias(libs.plugins.toonmaker.android.library)
    alias(libs.plugins.toonmaker.hilt)
}

android {
    namespace = "com.toonmaker.feature.billing"
}

dependencies {
    api(projects.coreCommon)
    implementation(libs.google.play.billing)
}
