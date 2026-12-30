import java.util.Properties

plugins { id("com.android.application") }

// La firma de las versiones publicadas vive fuera del repo. Sin ella se firma con la clave de desarrollo de cada uno.
val firma = file(System.getenv("FIXVOX_FIRMA") ?: "${System.getProperty("user.home")}/.config/fixvox-android/firma.properties")
    .takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

android {
    namespace = "dev.jpsala.fixvox"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "dev.jpsala.fixvox.android"
        minSdk = 31 // Android 12.
        targetSdk = 36
        versionCode = 4
        versionName = "0.5.0-prueba"
    }
    buildFeatures { buildConfig = true }
    // Compilación reproducible: sin bloques cifrados ni datos del checkout dentro del APK.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    signingConfigs {
        firma?.let {
            create("publica") {
                storeFile = file(it.getProperty("archivo"))
                storePassword = it.getProperty("clave")
                keyAlias = "fixvox"
                keyPassword = it.getProperty("clave")
            }
        }
    }
    buildTypes {
        // Sólo la variante de prueba puede apuntar a un servidor simulado: -Pservidor=http://10.0.2.2:8098
        debug { buildConfigField("String", "SERVIDOR", "\"${findProperty("servidor") ?: "https://api.groq.com/openai"}\"") }
        release {
            vcsInfo.include = false
            buildConfigField("String", "SERVIDOR", "\"https://api.groq.com/openai\"")
            signingConfig = signingConfigs.findByName("publica") ?: signingConfigs.getByName("debug")
        }
    }
}
