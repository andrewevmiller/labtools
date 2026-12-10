pluginManagement {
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

rootProject.name = "CellAliquotCalculator"

// :calc is pure Kotlin (no Android) and holds all the math and its tests.
include(":calc")
// :app is the Android UI. It needs the Android SDK; set INCLUDE_APP=false to
// build and test only :calc on a machine without one.
if (System.getenv("INCLUDE_APP") != "false") include(":app")
