plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.mdm3d.mausturbo"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.mdm3d.mausturbo"
        // Das Abfangen der Maus per Bedienungshilfe gibt es erst ab Android 14
        minSdk = 34
        targetSdk = 36
        versionCode = 9
        versionName = "1.8"
    }

    // Der Schlüssel entsteht beim Bauen aus dem Secret SIGNIERUNG und signing/zertifikat.pem
    val keyFile = System.getenv("KEY_FILE")
    val keyPass = System.getenv("KEY_PASS")
    signingConfigs {
        if (!keyFile.isNullOrEmpty()) {
            create("geheim") {
                storeFile = file(keyFile)
                storeType = "PKCS12"
                storePassword = keyPass
                keyAlias = "mausturbo"
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("geheim")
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
