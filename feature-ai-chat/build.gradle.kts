plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.aichat"
}

dependencies {
    implementation(projects.coreAi)
    implementation(projects.coreDatabase)
    implementation(projects.coreMedia)
    implementation(projects.featureSpeech)
}
