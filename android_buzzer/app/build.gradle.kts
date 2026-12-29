plugins {
    id("com.android.application")
}

android {
    namespace = "gr.christmas.buzzer"
    compileSdk = 36

    defaultConfig {
        applicationId = "gr.christmas.buzzer"
        // BluetoothHidDevice (phone acting as a Bluetooth keyboard) exists since Android 9.
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
