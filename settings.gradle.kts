pluginManagement {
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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Use the mirror chosen for Robolectric's Android images for its Gradle artifacts too.
        providers.systemProperty("robolectric.dependency.repo.url").orNull?.let { mirror ->
            maven(mirror) { content { includeGroup("org.robolectric") } }
        }
        mavenCentral()
    }
}

rootProject.name = "Momentum"
include(":app")
