import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "cl.duoc.mastermartini"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.duoc.mastermartini"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Dirección del backend (gateway de la web). Se cambia con -PmmApiUrl=https://tu-dominio/
        // o con mmApiUrl=... en gradle.properties. 10.0.2.2 es el computador visto desde el emulador.
        val apiUrl = (project.findProperty("mmApiUrl") as String?) ?: "http://10.0.2.2:8095/"
        buildConfigField("String", "API_BASE_URL", "\"${apiUrl.trimEnd('/')}/\"")
    }

    // Firma del APK: los datos de la llave se leen de keystore.properties (raíz del proyecto),
    // que NO se sube a GitHub. Ver README → "Generar el APK firmado".
    val keystoreFile = rootProject.file("keystore.properties")
    val firma = if (keystoreFile.exists()) {
        val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Sin keystore.properties se genera app-release-unsigned.apk (sin firmar).
            signingConfig = firma
        }
        // Igual que release (firmado, sin depuración) pero acepta http hacia el backend local
        // (10.0.2.2): sirve para la presentación con el backend en Docker en el mismo computador.
        create("demo") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            signingConfig = firma
        }
    }
    sourceSets {
        // demo usa la configuración de red de debug (permite http solo hacia 10.0.2.2 y localhost).
        getByName("demo").res.srcDirs("src/debug/res")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose + Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Navegación
    implementation(libs.androidx.navigation.compose)

    // Video local
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)

    // Conexión con el backend de Master Martini (API REST con JWT)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    // Fotos de productos desde el servidor
    implementation(libs.coil.compose)
    // Traducción al español en el dispositivo (recetas de la API externa TheMealDB)
    implementation(libs.mlkit.translate)

    // Persistencia local
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
