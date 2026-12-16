plugins {
    alias(libs.plugins.toonmaker.android.feature)
}

android {
    namespace = "com.toonmaker.feature.ads"
}

dependencies {
    implementation(libs.google.play.services.ads)
}
