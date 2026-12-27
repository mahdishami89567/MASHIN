// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

// Myket releases have their own version sequence, starting with the first store upload.
project(":app") {
    val app = this
    pluginManager.withPlugin("com.android.application") {
        app.extensions.getByType(com.android.build.api.variant.ApplicationAndroidComponentsExtension::class.java)
            .finalizeDsl { android ->
                android.defaultConfig.versionCode = 4
                android.defaultConfig.versionName = "1.3"
            }
    }
}
