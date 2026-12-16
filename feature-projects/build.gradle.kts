plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.projects"
}

dependencies {
    implementation(projects.coreDatabase)
}
