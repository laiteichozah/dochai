pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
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

rootProject.name = "dochai"

// include(":app")
include(":core:domain")
// include(":core:data")
// include(":core:designsystem")
include(":core:testing")
// include(":feature:assistant")
// include(":feature:settings")
