// AURORA NOTIFICATION â€” mÃ³dulo app (F1)
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.auroranotification.ring"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.auroranotification.ring"
        minSdk = 31
        targetSdk = 36
        versionCode = 4
        versionName = "0.3.1"
    }

    // F19: firma de release para la beta. La configuración vive en
    // keystore/keystore.properties (NO se sube a git — ver .gitignore).
    // Si no existe, se firma con la clave debug para no romper el build.
    val keystoreProps = rootProject.file("keystore/keystore.properties")
    val propsMap: Map<String, String> =
        if (keystoreProps.exists()) {
            keystoreProps.readLines()
                .filter { it.contains("=") && !it.trim().startsWith("#") }
                .associate {
                    val parts = it.split("=", limit = 2)
                    parts[0].trim() to parts[1].trim()
                }
        } else {
            emptyMap()
        }
    val releaseSigning =
        if (propsMap.isNotEmpty()) {
            signingConfigs.create("release") {
                storeFile = rootProject.file(propsMap.getValue("storeFile"))
                storePassword = propsMap["storePassword"]
                keyAlias = propsMap["keyAlias"]
                keyPassword = propsMap["keyPassword"]
            }
        } else {
            null
        }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = releaseSigning ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // R3: Shizuku (opcional) — ocultar los iconos nativos de la barra de estado
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    // IShizukuService/IRemoteProcess (método newProcess del servicio)
    implementation(libs.shizuku.aidl)
}
