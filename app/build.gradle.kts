plugins {
    alias(libs.plugins.android.application)
}

android {

    namespace = "com.example.object_detection"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.object_detection"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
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

// VERY IMPORTANT FOR TFLITE MODELS
    packaging {
        resources {
            excludes += "META-INF/*"
        }
    }

// Prevent TensorFlow model compression
    aaptOptions {
        noCompress += "tflite"
    }

}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

// TensorFlow Lite runtime
    implementation("org.tensorflow:tensorflow-lite:2.16.1")

}
