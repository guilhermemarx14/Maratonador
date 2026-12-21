import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties().apply {
    val content = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText
        .orNull
    if (content != null) {
        load(StringReader(content))
    }
}

val tmdbBearerToken = (localProperties.getProperty("TMDB_BEARER_TOKEN")
    ?: System.getenv("TMDB_BEARER_TOKEN")
    ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val traktClientId = (localProperties.getProperty("TRAKT_CLIENT_ID")
    ?: System.getenv("TRAKT_CLIENT_ID")
    ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val traktClientSecret = (localProperties.getProperty("TRAKT_CLIENT_SECRET")
    ?: System.getenv("TRAKT_CLIENT_SECRET")
    ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.example.maratonador"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.maratonador"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "TMDB_BEARER_TOKEN", "\"$tmdbBearerToken\"")
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"$traktClientId\"")
        buildConfigField("String", "TRAKT_CLIENT_SECRET", "\"$traktClientSecret\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.coil)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.material)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.youtube.player)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}