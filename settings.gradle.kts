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

// Calculation modules: pure Kotlin (no Android), each with its own tests.
//   :calc            the aliquot calculator (the first tool; also the iOS AliquotCalc framework)
//   :calc:common     units, parsing, formatting, suggestIntermediate()
//   :calc:cells      seeding, split, passage planner, doubling time
//   :calc:compounds  stock maker, C1V1, vehicle checks
//   :calc:protein    BSA standard curve + loading calculator (port of the workbook)
//   :calc:western    gel recipe, antibody dilution, buffer scaler
include(":calc")
include(":calc:common", ":calc:cells", ":calc:compounds", ":calc:protein", ":calc:western")

// :app is the Android UI. It needs the Android SDK; set INCLUDE_APP=false to
// build and test only the calc modules on a machine without one.
if (System.getenv("INCLUDE_APP") != "false") include(":app")
