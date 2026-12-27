plugins {
    alias(libs.plugins.android.application) apply false
    // Jamais appliqué : aligne le Kotlin intégré à AGP sur la version du catalogue.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
