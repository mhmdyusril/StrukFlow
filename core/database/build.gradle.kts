import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun propOrEmpty(key: String): String =
    localProps.getProperty(key, "").trim().replace("\"", "\\\"")

android {
    namespace = "com.strukflow.core.database"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "DEFAULT_SUPABASE_URL", "\"${propOrEmpty("SUPABASE_URL")}\"")
        buildConfigField("String", "DEFAULT_SUPABASE_ANON_KEY", "\"${propOrEmpty("SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "DEFAULT_GEMINI_API_KEY", "\"${propOrEmpty("GEMINI_API_KEY")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
}
