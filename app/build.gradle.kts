import java.util.Properties

plugins {
    id("com.google.gms.google-services") apply false
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Your own services. Nothing here points at the official FPPuck servers.
// - Firebase (Google sign-in and push alerts): put your project's google-services.json in app/.
//   Without it the app builds with sign-in and alerts switched off.
// - Account server and news feed: set fppuck.accountApiBaseUrl and fppuck.newsBaseUrl in
//   ~/.gradle/gradle.properties (or pass -P...). Left empty, those features stay off.
val firebaseConfigured = file("google-services.json").isFile
if (firebaseConfigured) apply(plugin = "com.google.gms.google-services")
val accountApiBaseUrl = providers.gradleProperty("fppuck.accountApiBaseUrl").orElse("").get().trimEnd('/')
val newsBaseUrl = providers.gradleProperty("fppuck.newsBaseUrl").orElse("").get().trimEnd('/')

// Optional release signing: point FPPUCK_SIGNING_PROPERTIES at a private properties file
// (storeFile, storePassword, keyAlias, keyPassword). Never commit it or the keystore.
val uploadSigningFile = providers.environmentVariable("FPPUCK_SIGNING_PROPERTIES").orNull
val uploadSigning = Properties()
if (uploadSigningFile != null) {
    val propertiesFile = file(uploadSigningFile)
    require(propertiesFile.isFile) { "FPPUCK_SIGNING_PROPERTIES must point to an existing private file" }
    propertiesFile.inputStream().use { uploadSigning.load(it) }
    for (key in listOf("storeFile", "storePassword", "keyAlias", "keyPassword")) {
        require(!uploadSigning.getProperty(key).isNullOrBlank()) { "Missing upload signing property: $key" }
    }
    require(file(uploadSigning.getProperty("storeFile")).isFile) { "Upload keystore is missing" }
}

android {
    namespace = "org.fppuck.community"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "org.fppuck.community"
        minSdk = 26
        targetSdk = 37
        versionCode = 20
        versionName = "1.0.0"
        manifestPlaceholders["fppuckLabel"] = "@string/app_name"
        buildConfigField("boolean", "PUSH_ENABLED", firebaseConfigured.toString())
        buildConfigField("String", "ACCOUNT_API_BASE_URL", "\"$accountApiBaseUrl\"")
        buildConfigField("String", "NEWS_BASE_URL", "\"$newsBaseUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (uploadSigningFile != null) {
            create("upload") {
                storeFile = file(uploadSigning.getProperty("storeFile"))
                storeType = "PKCS12"
                storePassword = uploadSigning.getProperty("storePassword")
                keyAlias = uploadSigning.getProperty("keyAlias")
                keyPassword = uploadSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (uploadSigningFile != null) signingConfig = signingConfigs.getByName("upload")
            optimization {
                // Partial package optimization broke Kotlin superclass access in
                // the Play release (IllegalAccessError during Firebase startup).
                // Keep release bytecode intact until optimized builds have their
                // own device coverage. Debug tests cannot exercise this path.
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Last 34.x line supports this project's Kotlin 2.2 compiler. BoM 35
    // Auth uses Kotlin 2.4 metadata; do not suppress metadata validation.
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("org.jsoup:jsoup:1.23.2")
}
