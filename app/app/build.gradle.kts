plugins {
    id("com.android.application")
}

android {
    namespace = "com.rxhrxh.ndlw09root"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.rxhrxh.ndlw09root"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}