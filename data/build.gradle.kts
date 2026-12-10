plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

// Room libraries and saved runs, DataStore global settings, seed data
// (module spec §0.3, §0.5, §3.0 "save assay runs and plate templates", §4.2 log).
// Owner: Data. DAO tests run on the JVM with Robolectric:
//   ./gradlew :data:testDebugUnitTest
android {
    namespace = "com.example.labtools.data"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

// Unit tests (Robolectric) run on the debug variant only: the Compose test
// manifest is a debug-only dependency, so release unit tests can't start an activity.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enableUnitTest = false }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

ksp {
    // Exported schemas are committed, so migrations can be tested.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Library types (Vessel, CellLine, Standard, BufferRecipe, …) come from calc.
    api(project(":calc:common"))
    api(project(":calc:cells"))
    api(project(":calc:compounds"))
    api(project(":calc:protein"))
    api(project(":calc:western"))

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.kotlinx.coroutines.test)
}
