import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kover)
}

// Pure Kotlin, shared by both apps:
//   - jvm(): consumed by the Android app and used to run the unit tests
//   - ios*(): packaged as the AliquotCalc framework for the iOS app
// The iOS targets build only on macOS; elsewhere Gradle skips them.
kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "AliquotCalc"
            isStatic = true
        }
    }

    sourceSets {
        // kotlin.test: the same tests run on the JVM (JUnit) and on iOS.
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
