import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Optional release signing from keystore.properties (git-ignored). Without it the
// release build is signed with the debug key, which is fine for a sideloaded personal app.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "lk.singlish.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "lk.singlish.keyboard"
        minSdk = 26
        // Keep targetSdk at 36. Android 17 holds plain OTP SMS back for 3 hours only from
        // apps that target API 37+ (compat change FILTER_GENERIC_OTP), so raising this
        // would break SMS OTP detection.
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // The render test draws real views and reads the bundled assets.
        unitTests.isIncludeAndroidResources = true
        // Robolectric's native graphics has no Windows ARM64 build: run the render test
        // with an x64 JDK (JAVA_HOME) to get the PNGs; on an ARM64 JDK it is skipped.
        unitTests.all { test ->
            val os = System.getProperty("os.name").orEmpty()
            if (os.startsWith("Windows") && System.getProperty("os.arch") == "aarch64") {
                test.exclude("**/KeyboardRenderTest*")
            }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
