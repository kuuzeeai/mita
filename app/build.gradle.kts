plugins { id("com.android.application") }
android {
    namespace = "com.kuuzeeai.mita"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.kuuzeeai.mita"
        minSdk = 26
        targetSdk = 34
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "1.0"
    }
    signingConfigs {
        getByName("debug") {
            System.getenv("KEYSTORE_FILE")?.let {
                storeFile = file(it)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "mita"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("debug") } }
}
