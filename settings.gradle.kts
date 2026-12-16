pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ToonMakerAIStudio"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")

// Pure Kotlin (JVM) modules: no Android dependency, fully unit-testable.
include(":core-common")
include(":core-timeline")
include(":core-ai")
include(":core-animation")

// Android core modules.
include(":core-ui")
include(":core-database")
include(":core-media")

// Feature modules.
include(":feature-home")
include(":feature-projects")
include(":feature-editor")
include(":feature-ai-chat")
include(":feature-assets")
include(":feature-animation")
include(":feature-profile")
include(":feature-speech")
include(":feature-billing")
include(":feature-ads")
