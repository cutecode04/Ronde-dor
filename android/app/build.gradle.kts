plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.bernadine.rondedor"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.bernadine.rondedor"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Appels a l'API Flask (comme dans le labo REST)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    // ViewModel pour Compose (garde l'etat pendant une rotation)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    // Navigation entre les ecrans
    implementation("androidx.navigation:navigation-compose:2.9.0")
    // Stockage du jeton sur l'appareil
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    // Rappels en arriere-plan (notifications)
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    // Icones Material (comme dans GenerateurDeCouleurs)
    implementation("androidx.compose.material:material-icons-extended")
    // Deverrouillage par empreinte digitale (BiometricPrompt)
    implementation("androidx.biometric:biometric:1.1.0")
    // FragmentActivity recente (requise par BiometricPrompt)
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    // QR code de l'ecran Inviter
    implementation("com.google.zxing:core:3.5.3")
    // Connexion avec Google (Credential Manager)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}