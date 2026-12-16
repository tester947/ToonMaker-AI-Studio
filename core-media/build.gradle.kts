plugins {
    alias(libs.plugins.toonmaker.android.library)
    alias(libs.plugins.toonmaker.hilt)
}

android {
    namespace = "com.toonmaker.core.media"
}

dependencies {
    api(projects.coreCommon)
    api(projects.coreTimeline)
    implementation(libs.androidx.core.ktx)
    api(libs.androidx.media3.exoplayer)
    api(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.common)
}
