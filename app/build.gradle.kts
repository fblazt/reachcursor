plugins {
    id("com.android.application")
}

android {
    namespace = "com.reachcursor"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.reachcursor"
        minSdk = 34
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    val keystorePath = System.getenv("REACHCURSOR_KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("REACHCURSOR_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("REACHCURSOR_KEY_ALIAS")
                keyPassword = System.getenv("REACHCURSOR_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
