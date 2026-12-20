plugins {
    id("com.android.application")
}

android {
    namespace = "com.ditz.vkm"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ditz.vkm"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "2.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            // AGP 9.3+ unified optimization DSL: R8 code + resource shrinking.
            optimization {
                enable = true
            }
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = false
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core:1.16.0")
    implementation("com.google.android.material:material:1.13.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
