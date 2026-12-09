plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// Permit offline testing before the real Firebase project is configured.
if (file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("PGT: app/google-services.json missing. Gmail authentication and AI are disabled until configured.")
}
android {
    namespace = "com.example.personalgoaltracker"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.personalgoaltracker.standalone"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    // Material 3 components (TextInputLayout, MaterialButton) for the auth screens.
    implementation("com.google.android.material:material:1.12.0")
    // Pinned versions compatible with the existing Android 35 / AGP 8.7 toolchain.
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-ai")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    releaseImplementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
