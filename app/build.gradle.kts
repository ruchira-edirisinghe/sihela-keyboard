import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing from keystore.properties (git-ignored). A release signed with any other key
// can't update installed copies (and the in-app updater refuses it), so building a release
// without it fails, unless you ask for a debug-signed one: -PdebugSignedRelease=true.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "lk.sihela.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "lk.sihela.keyboard"
        minSdk = 26
        // Keep targetSdk at 36. Android 17 holds plain OTP SMS back for 3 hours only from
        // apps that target API 37+ (compat change FILTER_GENERIC_OTP), so raising this
        // would break SMS OTP detection.
        targetSdk = 36
        versionCode = 15
        versionName = "1.6.0"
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
            signingConfig = signingConfigs.findByName("release")
                ?: if (project.findProperty("debugSignedRelease") == "true") signingConfigs.getByName("debug") else null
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
        // The render tests draw real views and read the bundled assets.
        unitTests.isIncludeAndroidResources = true
        // Robolectric's native runtime has no Windows ARM64 build: run the render tests (and the
        // other Robolectric tests, *RoboTest) with an x64 JDK (JAVA_HOME); on an ARM64 JDK they are skipped.
        unitTests.all { test ->
            val os = System.getProperty("os.name").orEmpty()
            if (os.startsWith("Windows") && System.getProperty("os.arch") == "aarch64") {
                test.exclude("**/*RenderTest*")
                test.exclude("**/*RoboTest*")
            }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

val releaseSigningOk = keystoreProps.isNotEmpty() || project.findProperty("debugSignedRelease") == "true"
tasks.configureEach {
    if (name == "packageRelease" && !releaseSigningOk) {
        doFirst {
            throw GradleException(
                "No keystore.properties: a release needs the release key. For a debug-signed test build, " +
                    "add -PdebugSignedRelease=true.",
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.customview) // ExploreByTouchHelper: TalkBack for the drawn keys
    // Inline autofill (Android 11+): the style of the password manager's chips in the top bar.
    implementation(libs.androidx.autofill)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    // On-device writing tools (Gemini Nano through Android AICore). Off until the user turns them on.
    implementation(libs.mlkit.genai.rewriting)
    implementation(libs.mlkit.genai.proofreading)
    implementation(libs.mlkit.genai.summarization)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
