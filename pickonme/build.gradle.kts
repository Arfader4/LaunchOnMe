// PickOnMe — sprzątanie galerii zdjęć gestami kart (ZOSTAW / USUŃ). Osobna aplikacja z rodziny OnMe
// (własny APK, pakiet pl.rafal.pickonme, własna numeracja od 1.0.0), jak StickOnMe — launcher od niej nie zależy.
// Wcześniej osobny projekt „GaleriaCleaner”; przeniesiony tu, żeby cała rodzina OnMe była w jednym repo.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "pl.rafal.pickonme"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "pl.rafal.pickonme"
        minSdk = 29
        targetSdk = 36
        // Własna numeracja PickOnMe: X·10000 + Y·100 + Z.
        versionCode = 10000
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            optimization {
                enable = false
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
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // Ładowanie miniatur zdjęć.
    implementation(libs.coil.compose)
    // Room — zapamiętuje przejrzane zdjęcia między uruchomieniami.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
}
