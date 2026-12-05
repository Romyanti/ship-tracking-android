import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties()
val propertiesFile = rootProject.file("local.properties")

if (propertiesFile.exists()) {
    propertiesFile.inputStream().use { stream ->
        localProperties.load(stream)
    }
}

fun escapeBuildConfigString(value: String): String {
    return value.replace("\\", "\\\\").replace("\"", "\\\"").trim()
}

val mapTilerApiKey = escapeBuildConfigString(
    localProperties.getProperty("MAPTILER_API_KEY", "")
)

val shipGroupKey = escapeBuildConfigString(
    localProperties.getProperty("SHIP_GROUP_KEY", "")
)

android {
    namespace = "com.example.shiptracking"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.shiptracking"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "MAPTILER_API_KEY",
            "\"$mapTilerApiKey\""
        )

        buildConfigField(
            "String",
            "SHIP_GROUP_KEY",
            "\"$shipGroupKey\""
        )
    }

    buildFeatures {
        buildConfig = true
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    implementation("org.maplibre.gl:android-sdk:11.11.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}