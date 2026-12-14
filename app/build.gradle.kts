import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Upload-key signing is read from keystore.properties (not committed) or, on CI, from
// LOLWUT_* environment variables. See README.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(key: String, env: String): String? =
    keystoreProperties.getProperty(key) ?: providers.environmentVariable(env).orNull?.takeIf { it.isNotEmpty() }

val releaseStoreFile = signingValue("storeFile", "LOLWUT_KEYSTORE_FILE")

// The release pipeline derives these from the git tag (-PappVersionName=1.2.3 -PappVersionCode=10203).
val appVersionName = providers.gradleProperty("appVersionName").orNull ?: "1.0"
val appVersionCode = providers.gradleProperty("appVersionCode").orNull?.toInt() ?: 4

android {
    namespace = "com.kammerath.LolwutPlayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kammerath.LolwutPlayer"
        minSdk = 29
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = signingValue("storePassword", "LOLWUT_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "LOLWUT_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "LOLWUT_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    val media3 = "1.8.0"
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.2")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    testImplementation("junit:junit:4.13.2")
}

// Play Console rejects unsigned uploads, so fail fast instead of producing an unsigned release.
gradle.taskGraph.whenReady {
    val buildsRelease = allTasks.any { it.project == project && it.name in setOf("bundleRelease", "assembleRelease") }
    if (buildsRelease && releaseStoreFile == null) {
        throw GradleException(
            "Release signing is not configured. Create keystore.properties in the project root " +
                "or set the LOLWUT_* environment variables (see README)."
        )
    }
}
