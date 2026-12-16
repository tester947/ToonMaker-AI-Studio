plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.editor"
}

dependencies {
    implementation(projects.coreTimeline)
    implementation(projects.coreDatabase)
    implementation(projects.coreMedia)
    implementation(libs.androidx.activity.compose)
}
