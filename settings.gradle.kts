pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "LawnBowlsMeasure"

include(":app")
include(":core:engine")
include(":core:data")
include(":core:ads")
include(":core:ui")
include(":baselineprofile")
