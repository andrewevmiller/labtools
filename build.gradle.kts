plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kover)
}

// Coverage across every calculation module (Gate 1: at least 90 % of lines).
//   ./gradlew koverHtmlReport    report in build/reports/kover/html
//   ./gradlew koverVerify        fails below 90 %
dependencies {
    kover(project(":calc"))
    kover(project(":calc:common"))
    kover(project(":calc:cells"))
    kover(project(":calc:compounds"))
    kover(project(":calc:protein"))
    kover(project(":calc:western"))
}

kover {
    reports {
        verify {
            rule { minBound(90) }
        }
    }
}

// On a Mac with only the Command Line Tools (no full Xcode), iOS frameworks
// can't be linked and the simulator tests can't run. Skip those tasks there
// so `./gradlew build` still checks everything else. CI's macOS job, which has
// Xcode, runs them. Other OSes skip iOS targets on their own.
val isMac = System.getProperty("os.name").startsWith("Mac")
val hasXcode = isMac && providers.exec {
    commandLine("xcode-select", "-p")
    isIgnoreExitValue = true
}.standardOutput.asText.get().contains("Xcode.app")
if (isMac && !hasXcode) {
    logger.lifecycle("No Xcode found: skipping iOS link and simulator test tasks.")
    allprojects {
        tasks.configureEach {
            val iosLink = name.startsWith("link") && name.contains("Ios")
            val iosTest = name.startsWith("ios") && name.endsWith("Test")
            // onlyIf, not enabled = false: the Kotlin plugin sets `enabled` itself later.
            if (iosLink || iosTest) onlyIf("Xcode is not installed") { false }
        }
    }
}
