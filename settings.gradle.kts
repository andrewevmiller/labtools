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

// Android modules. They need the Android SDK; set INCLUDE_APP=false to
// build and test only the calc modules on a machine without one.
//   :core:ui   shared Compose components (SciNumberField, QuantityField, PlateGrid, …)
//   :data      Room libraries and runs, DataStore settings, seed data
//   :feature:* Compose screens + ViewModels per tool (the aliquot screens stay in :app)
//   :app       the app shell
if (System.getenv("INCLUDE_APP") != "false") {
    include(":core:ui", ":data")
    include(":feature:cells", ":feature:compounds", ":feature:protein", ":feature:western")
    include(":app")
}
