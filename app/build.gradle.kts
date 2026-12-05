plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.demi.jarvis"
    compileSdk = 34
    defaultConfig { applicationId = "com.demi.jarvis"; minSdk = 26; targetSdk = 34; versionCode = 20; versionName = "2.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
