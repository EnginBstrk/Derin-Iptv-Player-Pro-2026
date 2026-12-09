plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.deriniptv.playerpro"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.deriniptv.playerpro"
        minSdk = 21 // Mi Stick Android 9 (API 28) tam uyumlu
        targetSdk = 34
        versionCode = 1
        versionName = "2026.1.0"
    }

    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.material3:material3:1.2.1")
    implementation("androidx.compose.material:material-icons-extended:1.6.3")

    // Android TV Kumanda (D-Pad) Odaklanma Kütüphaneleri
    implementation("androidx.tv:tv-foundation:1.0.0-alpha10")
    implementation("androidx.tv:tv-material:1.0.0-alpha10")

    // Media3 ExoPlayer (Canlı TV & VOD)
    val media3Version = "1.3.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")

    // Xtream Codes API, JSON & DNS-over-HTTPS (İSS DNS Engeli Çözümü)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")

    // Mi Stick 1GB RAM Dostu Görsel Önbellekleme
    implementation("io.coil-kt:coil-compose:2.6.0")
}
