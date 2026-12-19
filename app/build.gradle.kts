import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}


// Decode the prebuilt native library blobs so the project builds even without an installed NDK.
val preparePrebuiltNative by tasks.registering {
    val b64Dir = file("src/main/cpp/prebuilt")
    val jniDir = file("src/main/jniLibs")
    inputs.dir(b64Dir)
    outputs.dir(jniDir)
    doLast {
        for (abi in listOf("arm64-v8a", "armeabi-v7a")) {
            val src = File(b64Dir, "$abi.b64")
            if (src.exists()) {
                val out = File(jniDir, "$abi/libfastfill.so")
                out.parentFile.mkdirs()
                out.writeBytes(Base64.getMimeDecoder().decode(src.readText()))
            }
        }
    }
}
tasks.named("preBuild") { dependsOn(preparePrebuiltNative) }

android {
    namespace = "com.memexpand.full"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.memexpand.full"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "2.1.0"
    }

    // Release signing is read from environment variables so no key material lives in the repo.
    // MEMEXPAND_KEYSTORE / MEMEXPAND_STORE_PASSWORD / MEMEXPAND_KEY_ALIAS / MEMEXPAND_KEY_PASSWORD
    val keystorePath = System.getenv("MEMEXPAND_KEYSTORE")
    signingConfigs {
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("MEMEXPAND_STORE_PASSWORD") ?: ""
                keyAlias = System.getenv("MEMEXPAND_KEY_ALIAS") ?: "memexpand"
                keyPassword = System.getenv("MEMEXPAND_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.runtime:runtime-saveable")
}
