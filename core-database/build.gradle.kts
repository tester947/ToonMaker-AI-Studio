plugins {
    alias(libs.plugins.toonmaker.android.library)
    alias(libs.plugins.toonmaker.hilt)
}

android {
    namespace = "com.toonmaker.core.database"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    api(projects.coreCommon)
    implementation(projects.coreTimeline)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
}
