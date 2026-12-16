plugins {
    alias(libs.plugins.toonmaker.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(projects.coreTimeline)
    api(projects.coreAnimation)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
}
