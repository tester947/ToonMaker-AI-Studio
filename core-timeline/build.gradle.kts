plugins {
    alias(libs.plugins.toonmaker.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(projects.coreCommon)
    implementation(libs.kotlinx.serialization.json)
}
