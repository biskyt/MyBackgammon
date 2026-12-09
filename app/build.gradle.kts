plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.biskyt.mybackgammon"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.biskyt.mybackgammon"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    androidResources { localeFilters += listOf("en", "en-rGB") }

    signingConfigs {
        // A shared, public debug key, so builds from any machine (or CI) install over each other. For distribution,
        // set MYBACKGAMMON_KEYSTORE and MYBACKGAMMON_KEYSTORE_PASSWORD (MYBACKGAMMON_KEY_ALIAS defaults to
        // "mybackgammon" and MYBACKGAMMON_KEY_PASSWORD to the keystore password).
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val store = System.getenv("MYBACKGAMMON_KEYSTORE")
            if (store != null) {
                storeFile = file(store)
                storePassword = System.getenv("MYBACKGAMMON_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MYBACKGAMMON_KEY_ALIAS") ?: "mybackgammon"
                keyPassword = System.getenv("MYBACKGAMMON_KEY_PASSWORD") ?: storePassword
            } else {
                initWith(getByName("debug"))
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // A test JVM per two cores, up to 4 (each needs about 1 GB).
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            // The store listing's pictures (StoreAssetsTest) are made only when asked for: see store/README.md.
            if (project.hasProperty("storeAssets")) {
                it.systemProperty("roborazzi.test.record", "true")
                // The pictures are not the task's declared outputs: the test runs each time, never from Gradle's cache.
                it.outputs.upToDateWhen { false }
                it.outputs.cacheIf { false }
            } else {
                it.filter.excludeTestsMatching("*StoreAssetsTest")
            }
            // Robolectric downloads its Android image from Google's mirror of Maven Central, as Gradle does: Central
            // refuses busy cloud machines now and then (HTTP 429).
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

// Unit tests run against debug only: a release run would only repeat them.
androidComponents {
    beforeVariants(selector().withBuildType("release")) {
        it.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)

    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
