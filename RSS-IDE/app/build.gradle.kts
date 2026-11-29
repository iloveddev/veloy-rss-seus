import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val debugKeystoreFile = file("debug.keystore")
val debugKeystoreB64File = file("debug.keystore.b64")
if (!debugKeystoreFile.exists() && debugKeystoreB64File.exists()) {
    val cleanedB64 = debugKeystoreB64File.readText().replace(Regex("\\s+"), "")
    debugKeystoreFile.writeBytes(Base64.getDecoder().decode(cleanedB64))
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    require(versionPropsFile.exists()) {
        "Missing version.properties at ${versionPropsFile.absolutePath}"
    }
    versionPropsFile.inputStream().use { load(it) }
}
val configuredVersionCode = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: error("Invalid or missing VERSION_CODE in version.properties")
val configuredVersionName = versionProps.getProperty("VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() }
    ?: error("Invalid or missing VERSION_NAME in version.properties")

android {
    namespace = "kg.fs.veylo.rss"
    compileSdk = 35

    defaultConfig {
        applicationId = "kg.fs.veylo.rss"
        minSdk = 26
        targetSdk = 35
        versionCode = configuredVersionCode
        versionName = configuredVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val storePath = keystoreProperties.getProperty("storeFile")
                ?: System.getenv("ANDROID_KEYSTORE_PATH")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = keystoreProperties.getProperty("storePassword")
                    ?: System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                    ?: System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                    ?: System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ""
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseConfig = signingConfigs.findByName("release")
            if (releaseConfig?.storeFile != null) {
                signingConfig = releaseConfig
            }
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
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        disable += listOf("GradleDependency", "NewerVersionAvailable")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.google.material)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.nimbus.jose.jwt)
    implementation(libs.jsoup)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.robolectric)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
}

tasks.register("printVersion") {
    group = "versioning"
    description = "Prints current persisted Veylo versionName, versionCode, and APK filename."
    doLast {
        println("VERSION_CODE=$configuredVersionCode")
        println("VERSION_NAME=$configuredVersionName")
        println("APK_NAME=Veylo-v$configuredVersionName.apk")
    }
}

tasks.register("bumpVersion") {
    group = "versioning"
    description = "Increments VERSION_CODE and last numeric segment of VERSION_NAME by +1 in version.properties."
    doLast {
        val currentProps = Properties().apply {
            versionPropsFile.inputStream().use { load(it) }
        }
        val oldCode = currentProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
            ?: error("Missing VERSION_CODE")
        val oldName = currentProps.getProperty("VERSION_NAME")?.trim()
            ?: error("Missing VERSION_NAME")
        val segments = oldName.removePrefix("v").removePrefix("V").split(".")
        require(segments.isNotEmpty() && segments.all { it.all(Char::isDigit) && it.isNotEmpty() }) {
            "Unsupported VERSION_NAME format: $oldName"
        }
        val newCode = oldCode + 1
        val updatedSegments = segments.dropLast(1) + (segments.last().toInt() + 1).toString()
        val newName = updatedSegments.joinToString(".")
        val updatedText = versionPropsFile.readText().lines().joinToString("\n") { line ->
            when {
                line.startsWith("VERSION_CODE=") -> "VERSION_CODE=$newCode"
                line.startsWith("VERSION_NAME=") -> "VERSION_NAME=$newName"
                else -> line
            }
        }
        versionPropsFile.writeText(updatedText.trimEnd() + "\n")
        println("Bumped Veylo version: $oldName ($oldCode) -> $newName ($newCode)")
    }
}

