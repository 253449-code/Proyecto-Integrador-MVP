    plugins {
        alias(libs.plugins.android.application)
        alias(libs.plugins.kotlin.android)
        alias(libs.plugins.kotlin.compose)
        alias(libs.plugins.kotlin.serialization)
        alias(libs.plugins.ksp)
        alias(libs.plugins.hilt.android)
    }

    if (file("google-services.json").exists()) {
        apply(plugin = "com.google.gms.google-services")
    }

    android {
        namespace = "com.upchiapas.misprestamos"
        compileSdk = 35

        defaultConfig {
            applicationId = "com.upchiapas.misprestamos"
            minSdk = 26
            targetSdk = 35
            versionCode = 1
            versionName = "1.0.0"

            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            val apiBaseUrl = (project.findProperty("API_BASE_URL") as? String)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "https://proyecto-integrador-mvp.onrender.com/api/v1/"
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        }

        buildTypes {
            release {
                isMinifyEnabled = false
                proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            }
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }

        buildFeatures {
            compose = true
            buildConfig = true
        }
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    dependencies {
        implementation(platform(libs.androidx.compose.bom))
        implementation(libs.androidx.activity.compose)
        implementation(libs.androidx.compose.material3)
        implementation(libs.androidx.compose.ui)
        implementation(libs.androidx.compose.ui.graphics)
        implementation(libs.androidx.compose.ui.tooling.preview)
        implementation(libs.androidx.core.ktx)
        implementation(libs.androidx.lifecycle.runtime.ktx)
        implementation(libs.androidx.lifecycle.runtime.compose)
        implementation(libs.androidx.lifecycle.viewmodel.compose)
        implementation(libs.androidx.compose.ui.text.google.fonts)
        implementation(libs.androidx.compose.material.icons.extended)
        implementation(libs.androidx.navigation.compose)

        implementation(libs.retrofit)
        implementation(libs.retrofit.converter.kotlinx.serialization)
        implementation(libs.okhttp)
        implementation(libs.okhttp.logging.interceptor)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.kotlinx.coroutines.android)

        implementation(libs.androidx.room.runtime)
        implementation(libs.androidx.room.ktx)
        ksp(libs.androidx.room.compiler)

        implementation(libs.androidx.datastore.preferences)
        implementation(libs.coil.compose)

        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.messaging)

        implementation(libs.hilt.android)
        implementation(libs.androidx.hilt.compose)
        ksp(libs.hilt.compiler)

        testImplementation(libs.junit)
        testImplementation(libs.kotlinx.coroutines.test)

        androidTestImplementation(platform(libs.androidx.compose.bom))
        androidTestImplementation(libs.androidx.compose.ui.test.junit4)
        androidTestImplementation(libs.androidx.espresso.core)
        androidTestImplementation(libs.androidx.junit)
        androidTestImplementation(libs.hilt.android.testing)
        kspAndroidTest(libs.hilt.compiler)
        debugImplementation(libs.androidx.compose.ui.test.manifest)
        debugImplementation(libs.androidx.compose.ui.tooling)
    }
