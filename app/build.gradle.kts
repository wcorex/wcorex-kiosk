import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.wcorex.kiosk"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.wcorex.kiosk.pavo"   // v1.1: ilk (rastgele imzalı) sürümün yanına kurulabilsin diye yeni paket adı
        minSdk = 22          // Pavo Android cihazları (Android 5.1+)
        targetSdk = 34
        versionCode = 4
        versionName = "1.1.2"
        // Kiosk adresi — test sunucusu için: ./gradlew assembleRelease -PkioskUrl=https://test.wcorex.com/kiosk
        val url = (project.findProperty("kioskUrl") as String?) ?: "https://wcorex.com/kiosk"
        buildConfigField("String", "KIOSK_URL", "\"$url\"")
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        // İmza: keystore.properties (depoya KONMAZ). Yoksa release, debug anahtarıyla imzalanır (yalnız deneme için).
        val f = rootProject.file("keystore.properties")
        if (f.exists()) {
            val p = Properties().apply { f.inputStream().use { load(it) } }
            create("release") {
                storeFile = rootProject.file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
