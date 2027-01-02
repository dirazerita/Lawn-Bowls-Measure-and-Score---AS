import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.baselineprofile)
}

// Firebase plugins need google-services.json. Without the file the app uses a no-op for analytics.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.crashlytics.get().pluginId)
}

// ---- Release values: local.properties first, then environment variables -----------------------------

val localValues = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull?.let { load(it.reader()) }
}

fun releaseValue(name: String): String =
    localValues.getProperty(name) ?: providers.environmentVariable(name).orNull ?: ""

object SampleAds {
    const val PUBLISHER = "ca-app-pub-3940256099942544"
    const val APP = "$PUBLISHER~3347511713"
    const val BANNER = "$PUBLISHER/9214589741"
    const val INTERSTITIAL = "$PUBLISHER/1033173712"
    const val NATIVE = "$PUBLISHER/2247696110"
    const val REWARDED = "$PUBLISHER/5224354917"
}

/** Name in local.properties or the environment, field in BuildConfig, and Google's sample for debug builds. */
val adIds = listOf(
    Triple("ADMOB_APP_ID", "AD_APP_ID", SampleAds.APP),
    Triple("ADMOB_BANNER_ID", "AD_BANNER_ID", SampleAds.BANNER),
    Triple("ADMOB_INTERSTITIAL_ID", "AD_INTERSTITIAL_ID", SampleAds.INTERSTITIAL),
    Triple("ADMOB_NATIVE_ID", "AD_NATIVE_ID", SampleAds.NATIVE),
    Triple("ADMOB_REWARDED_ID", "AD_REWARDED_ID", SampleAds.REWARDED),
)
val signingNames = listOf("RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD")
val storeFilePath = releaseValue("RELEASE_STORE_FILE")

android {
    namespace = "com.jodmdia.bowlsmeasure"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.jodmdia.bowlsmeasure"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (storeFilePath.isNotEmpty()) {
                storeFile = rootProject.file(storeFilePath)
                storePassword = releaseValue("RELEASE_STORE_PASSWORD")
                keyAlias = releaseValue("RELEASE_KEY_ALIAS")
                keyPassword = releaseValue("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Unit tests merge the manifest too, and onVariants below does not reach them.
            manifestPlaceholders["admobAppId"] = SampleAds.APP
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (storeFilePath.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        // To try the app on a phone before the owner has ad IDs and an upload key: the shrunk release code with
        // Google's test ads. Its own application ID lets it stand beside the version from Google Play.
        create("trial") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".trial"
            versionNameSuffix = "-trial.1"
            signingConfig = signingConfigs.getByName(if (storeFilePath.isNotEmpty()) "release" else "debug")
        }
    }

    sourceSets {
        named("trial") { baselineProfiles.directories.add("src/release/generated/baselineProfiles") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        localeFilters += listOf("en", "en-rGB", "en-rAU", "en-rNZ", "en-rZA", "en-rCA")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "3g"
            it.testLogging { showStandardStreams = true }
        }
    }

    lint {
        abortOnError = true
        checkDependencies = true
        // The build pins versions on purpose. PROGRESS.md says when each was checked.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // values-en and the regional folders hold only the words that differ. RulesTest checks them instead.
        disable += "MissingTranslation"
    }
}

/** Stops a release build with a plain message when something only the owner has is missing. */
abstract class CheckReleaseValues : DefaultTask() {
    @get:Input
    abstract val adValues: MapProperty<String, String>

    @get:Input
    abstract val signingValues: MapProperty<String, String>

    @get:Input
    abstract val samplePublisher: Property<String>

    @TaskAction
    fun check() {
        val problems = adValues.get().mapNotNull { (name, value) ->
            when {
                value.isBlank() -> "$name is missing"
                samplePublisher.get() in value -> "$name is still Google's sample ID"
                else -> null
            }
        } + signingValues.get().filterValues { it.isBlank() }.keys.map { "$it is missing" }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "Release build stopped. Add these to local.properties or to the environment:\n" +
                    problems.joinToString("\n") { "  - $it" } + "\nSee OPEN_IN_ANDROID_STUDIO.md. Debug builds do not need them.",
            )
        }
    }
}

val checkReleaseValues = tasks.register<CheckReleaseValues>("checkReleaseValues") {
    group = "verification"
    description = "Checks that release ad IDs and signing values are set and are not samples."
    adValues = adIds.associate { it.first to releaseValue(it.first) }
    signingValues = signingNames.associateWith { releaseValue(it) }
    samplePublisher = SampleAds.PUBLISHER
}

androidComponents {
    onVariants { variant ->
        val isRelease = variant.name == "release"
        for ((name, field, sample) in adIds) {
            val value = if (isRelease) releaseValue(name) else sample
            variant.buildConfigFields?.put(field, com.android.build.api.variant.BuildConfigField("String", "\"$value\"", null))
            if (name == "ADMOB_APP_ID") variant.manifestPlaceholders.put("admobAppId", value)
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseValues) }

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(project(":core:ads"))
    implementation(project(":core:ui"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.exifinterface)

    implementation(libs.play.review)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    testImplementation(testFixtures(project(":core:engine")))
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.androidx.datastore.preferences)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.compose.ui.test.junit4)
}
