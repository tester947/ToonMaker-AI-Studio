plugins {
    alias(libs.plugins.toonmaker.android.library)
    alias(libs.plugins.toonmaker.hilt)
}

android {
    namespace = "com.toonmaker.feature.speech"
}

dependencies {
    api(projects.coreAi)
    implementation(projects.coreMedia)
}
