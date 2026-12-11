import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kover)
}

// Pure Kotlin, no Android. commonMain may use only the Kotlin standard library
// (no java.*, no String.format): the iOS targets compile the same code.
// Local check (no Xcode needed):
//   ./gradlew :calc:cells:jvmTest :calc:cells:compileCommonMainKotlinMetadata
kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        testRuns["test"].executionTask.configure { useJUnitPlatform() }
    }
    // iOS targets build only on a Mac with Xcode; elsewhere Gradle skips them.
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":calc:common"))
            // Seeding reuses the aliquot calculator's Concentrate path (planAliquots).
            implementation(project(":calc"))
        }
        // kotlin.test runs on JUnit 5 on the JVM.
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
