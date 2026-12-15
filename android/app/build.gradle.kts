plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

val releaseOidcIssuerUrl = providers.gradleProperty("lumaOidcIssuerUrl").orElse("").get()
val releaseApiBaseUrl = providers.gradleProperty("lumaApiBaseUrl").orElse("").get()

android {
    namespace = "co.edu.fup.innovatech.luma"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "co.edu.fup.innovatech.luma"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        manifestPlaceholders["appAuthRedirectScheme"] = "co.edu.fup.innovatech.luma"
    }
    buildTypes {
        debug {
            buildConfigField(
                "String",
                "LUMA_OIDC_ISSUER_URL",
                "\"http://localhost:8080/realms/luma\"",
            )
            buildConfigField("String", "LUMA_API_BASE_URL", "\"http://localhost:8000/\"")
            buildConfigField("boolean", "LUMA_ALLOW_LOCAL_HTTP_ISSUER", "true")
        }
        release {
            buildConfigField("String", "LUMA_OIDC_ISSUER_URL", "\"$releaseOidcIssuerUrl\"")
            buildConfigField("String", "LUMA_API_BASE_URL", "\"$releaseApiBaseUrl\"")
            buildConfigField("boolean", "LUMA_ALLOW_LOCAL_HTTP_ISSUER", "false")
        }
        // Igual que debug (entorno local por adb reverse y la misma pantalla de inicio), pero no
        // depurable: MindSpore Lite 2.9.0 falla con la verificación JNI que Android activa en las
        // compilaciones depurables. Usar esta variante para probar el modelo en el celular.
        create("qa") {
            initWith(getByName("debug"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
        }
    }
    sourceSets {
        getByName("qa") {
            java.directories.add("src/debug/java")
            manifest.srcFile("src/debug/AndroidManifest.xml")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources { noCompress += "ms" }
}

// Fija el bytecode de Kotlin en 17 para que coincida con Java sin depender del JDK instalado.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // AAR de MindSpore Lite: se copia a app/libs (ver libs/README.md)
    implementation(fileTree("libs") { include("*.aar") })

    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.navigation.compose)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.work.runtime)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.sqlcipher.android)
    implementation(libs.sqlite)
    implementation(libs.appauth)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.lifecycle.runtime.ktx)
    add("kapt", libs.room.compiler)
    add("kapt", libs.kotlin.metadata)
    testImplementation(libs.junit)
}
