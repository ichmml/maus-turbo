plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.mdm3d.mausturbo"
    compileSdk = 34

    defaultConfig {
        applicationId = "de.mdm3d.mausturbo"
        // Das Abfangen der Maus per Bedienungshilfe gibt es erst ab Android 14
        minSdk = 34
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // Fester Schlüssel im Repo, damit Updates einfach drüberinstalliert werden können
    signingConfigs {
        create("fest") {
            storeFile = rootProject.file("keystore/maus-turbo.jks")
            storePassword = "mausturbo123"
            keyAlias = "mausturbo"
            keyPassword = "mausturbo123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fest")
        }
        debug {
            signingConfig = signingConfigs.getByName("fest")
        }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
