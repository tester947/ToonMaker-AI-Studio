plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.animation"
}

dependencies {
    implementation(projects.coreAnimation)
}
