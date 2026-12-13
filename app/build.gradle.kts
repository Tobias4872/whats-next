import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("jacoco")
}

// 0.8.13 filters the enum `getEntries()` method the Kotlin compiler generates,
// which would otherwise show as uncovered code with no source line to test.
jacoco {
    toolVersion = "0.8.13"
}

android {
    namespace = "com.dementia.whatsnext"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dementia.whatsnext"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric needs the merged manifest, resources and assets, so the
        // activity tests in src/test run the same code the APK ships.
        unitTests.isIncludeAndroidResources = true
    }
}

tasks.withType<Test>().configureEach {
    // Robolectric on JDK 17 reflects into JDK internals that are closed by
    // default; without these opens the sandbox class loader fails at start-up.
    jvmArgs(
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
        "--add-opens=java.base/java.net=ALL-UNNAMED",
        "--add-opens=java.base/java.security=ALL-UNNAMED",
        "--add-opens=java.base/java.text=ALL-UNNAMED",
        "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
        "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED"
    )
}

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

val debugClassDirectories = files(
    layout.buildDirectory.dir("tmp/kotlin-classes/debug"),
    layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")
).asFileTree.matching {
    exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.class")
}

val testDebug by tasks.registering(JacocoReport::class) {
    group = "verification"
    description = "Generates JaCoCo coverage for all local JVM-testable classes."
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    sourceDirectories.setFrom(files("src/main/java"))
    classDirectories.setFrom(debugClassDirectories)
    executionData.setFrom(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
}

val testCoverage by tasks.registering(JacocoReport::class) {
    group = "verification"
    description = "Generates JaCoCo coverage for the pure JVM-testable logic."
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    sourceDirectories.setFrom(files("src/main/java"))
    classDirectories.setFrom(
        debugClassDirectories.matching {
            // A unit whose source file does not `import android.` belongs in this
            // list: it is pure logic that a JVM test can cover. `CoverageScopeTest`
            // fails when one is missing, so a new pure unit cannot be forgotten
            // here. `DisplaySettings.class` is deliberately exact: the `*` form
            // would also pull in the `DisplaySettingsStore` adapter.
            include(
                "com/dementia/whatsnext/AdminBreadcrumb*.class",
                "com/dementia/whatsnext/AdminCrumb.class",
                "com/dementia/whatsnext/AdminPage.class",
                "com/dementia/whatsnext/AdminScreenState*.class",
                "com/dementia/whatsnext/AnnouncementBuilder*.class",
                "com/dementia/whatsnext/AnnouncementComposer*.class",
                "com/dementia/whatsnext/AnnouncementPlan*.class",
                "com/dementia/whatsnext/AnnouncementPlanner*.class",
                "com/dementia/whatsnext/AnnouncementRenderer*.class",
                "com/dementia/whatsnext/AppLanguage.class",
                "com/dementia/whatsnext/AppLanguage$*.class",
                "com/dementia/whatsnext/AppLanguageResolver*.class",
                "com/dementia/whatsnext/Appointment.class",
                "com/dementia/whatsnext/AppointmentDefaults*.class",
                "com/dementia/whatsnext/AppointmentJson*.class",
                "com/dementia/whatsnext/AppointmentKt*.class",
                "com/dementia/whatsnext/AppointmentLabels*.class",
                "com/dementia/whatsnext/AppointmentListOrder*.class",
                "com/dementia/whatsnext/AppointmentLoadResult*.class",
                "com/dementia/whatsnext/AppointmentMutation*.class",
                "com/dementia/whatsnext/AppointmentSchedule*.class",
                "com/dementia/whatsnext/AppointmentStore.class",
                "com/dementia/whatsnext/AppointmentStoreKt*.class",
                "com/dementia/whatsnext/AppointmentSummary*.class",
                "com/dementia/whatsnext/AppointmentTitle*.class",
                "com/dementia/whatsnext/AppointmentValidation*.class",
                "com/dementia/whatsnext/AppointmentWhen*.class",
                "com/dementia/whatsnext/AudioAudibility*.class",
                "com/dementia/whatsnext/BaseLanguagePack*.class",
                "com/dementia/whatsnext/BootPolicy*.class",
                "com/dementia/whatsnext/ButtonImageCatalog*.class",
                "com/dementia/whatsnext/ButtonImageChoice*.class",
                "com/dementia/whatsnext/PictureChoices*.class",
                "com/dementia/whatsnext/PictureId*.class",
                "com/dementia/whatsnext/PictureSource*.class",
                "com/dementia/whatsnext/ClockGeometry*.class",
                "com/dementia/whatsnext/ClockLayout*.class",
                "com/dementia/whatsnext/ClockText*.class",
                "com/dementia/whatsnext/DisplaySettings.class",
                "com/dementia/whatsnext/DurationChoices*.class",
                "com/dementia/whatsnext/EnglishLanguagePack*.class",
                "com/dementia/whatsnext/GermanLanguagePack*.class",
                "com/dementia/whatsnext/KioskCoordinator*.class",
                "com/dementia/whatsnext/KioskPolicy*.class",
                "com/dementia/whatsnext/KioskUiMode*.class",
                "com/dementia/whatsnext/KioskUiState*.class",
                "com/dementia/whatsnext/LanguagePack*.class",
                "com/dementia/whatsnext/MutationError*.class",
                "com/dementia/whatsnext/NightMode*.class",
                "com/dementia/whatsnext/NightWindow*.class",
                "com/dementia/whatsnext/PlannedAppointment*.class",
                "com/dementia/whatsnext/Recurrence*.class",
                "com/dementia/whatsnext/ScreenVisualPolicy*.class",
                "com/dementia/whatsnext/SpeechSettings.class",
                "com/dementia/whatsnext/SpeechSettings$*.class",
                "com/dementia/whatsnext/SpeechText*.class",
                "com/dementia/whatsnext/SpokenTemplateEngine*.class",
                "com/dementia/whatsnext/SpokenTemplateKey*.class",
                "com/dementia/whatsnext/SpokenTemplates*.class",
                "com/dementia/whatsnext/TapOutcome*.class",
                "com/dementia/whatsnext/TouchAction*.class",
                "com/dementia/whatsnext/TouchEvent*.class",
                "com/dementia/whatsnext/TouchGesture*.class",
                "com/dementia/whatsnext/TouchTracker*.class",
                "com/dementia/whatsnext/TtsInitGate*.class",
                "com/dementia/whatsnext/TtsTapPolicy*.class",
                "com/dementia/whatsnext/UtteranceState*.class",
                "com/dementia/whatsnext/VoiceInfo*.class",
                "com/dementia/whatsnext/VoiceRanking*.class"
            )
        }
    )
    executionData.setFrom(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")

    // Activity/UI tests run on the JVM through Robolectric. 4.14 is the
    // release tested against this project's Gradle/AGP line and supports API 35.
    testImplementation("org.robolectric:robolectric:4.14")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
