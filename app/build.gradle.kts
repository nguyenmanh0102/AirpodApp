import java.util.Properties

val appVersionName = rootProject.extra["appVersionName"] as String
val appVersionCode = rootProject.extra["appVersionCode"] as Int

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutLibraries)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.room3)
    alias(libs.plugins.protobuf)
//    alias(libs.plugins.hilt)
    id("kotlin-parcelize")
}

val localPropsFile = rootProject.file("local.properties")
val props = Properties().apply {
    if (localPropsFile.exists()) {
        load(localPropsFile.inputStream())
    }
}

val releaseSigningAvailable = listOf(
    "RELEASE_STORE_FILE",
    "RELEASE_STORE_PASSWORD",
    "RELEASE_KEY_ALIAS",
    "RELEASE_KEY_PASSWORD"
).all { props[it]?.toString()?.isNotBlank() == true }

room3 {
    schemaDirectory("$projectDir/schemas")
}

protobuf {
    protoc {
        artifact = libs.protobuf.protoc.get().toString()
    }

    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java")
                create("kotlin")
            }
        }
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "kotlin.uuid.ExperimentalUuidApi",
            "kotlinx.coroutines.FlowPreview",
            "kotlinx.serialization.ExperimentalSerializationApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "dev.chrisbanes.haze.ExperimentalHazeApi",
            "com.google.accompanist.permissions.ExperimentalPermissionsApi"
        )
    }
}

android {
    signingConfigs {
        // Fixed Pods signing key: every GitHub Actions build must use the
        // same certificate, otherwise Android refuses to install the new
        // APK over the old one. Passwords can be overridden from GitHub
        // Secrets (see README, "Chữ ký cố định"); the defaults match the
        // keystore committed at signing/pods.keystore.
        create("pods") {
            storeFile = rootProject.file("signing/pods.keystore")
            storePassword = System.getenv("PODS_STORE_PASSWORD")?.takeIf { it.isNotBlank() } ?: "PodsSigning-2026"
            keyAlias = System.getenv("PODS_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "pods"
            keyPassword = System.getenv("PODS_KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: "PodsSigning-2026"
        }
        if (releaseSigningAvailable) {
            create("release") {
                storeFile = file(props["RELEASE_STORE_FILE"] as String)
                storePassword = props["RELEASE_STORE_PASSWORD"] as String
                keyAlias = props["RELEASE_KEY_ALIAS"] as String
                keyPassword = props["RELEASE_KEY_PASSWORD"] as String
            }
        }
    }
    namespace = "com.vmtt.podsfake"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.vmtt.podsfake"
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
            externalNativeBuild {
                cmake {
                    arguments += "-DCMAKE_BUILD_TYPE=Release"
                }
            }
            signingConfig = if (releaseSigningAvailable) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("pods")
            }
            defaultConfig {
                minSdk = 33
            }
        }
        debug {
            signingConfig = if (releaseSigningAvailable) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("pods")
            }
            versionNameSuffix = "-debug"
            defaultConfig {
                minSdk = 33
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        aidl = true
        viewBinding = true
        buildConfig = true
    }
    androidResources {
        generateLocaleConfig = true
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    lint {
        checkDependencies = false
        checkGeneratedSources = false
    }

    ndkVersion = "30.0.14904198"

}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.accompanist.permissions)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.foundation.layout)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.annotations)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.haze.blur.materials)
    implementation(libs.haze.blur.material3)
    implementation(libs.haze.glass)
    implementation(libs.haze.glass.material3)
    implementation(libs.androidx.dynamicanimation)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.aboutlibraries.compose)
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.backdrop)
//    implementation(libs.hilt)
//    implementation(libs.hilt.compiler)
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigationevent)
    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)
    implementation(libs.kotlinx.serialization.cbor)
    implementation(libs.protobuf.kotlin)
//    compileOnly(files("../../../framework-classes.jar"))
    implementation(libs.androidx.healthconnect.client)
    implementation(libs.materialKolor.material3)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
}

aboutLibraries {
    export {
        prettyPrint = true
        excludeFields = listOf("generated")
        outputFile = file("src/main/res/raw/aboutlibraries.json")
    }
}

val releaseDir = rootProject.file("../release")

tasks.register<Copy>("collectReleaseArtifacts") {
    description = "Collects release APKs and AABs into a single directory."

    dependsOn(
        "assembleDebug",
        "assembleRelease",
        "bundleRelease"
    )

    into(releaseDir)

    from(layout.buildDirectory.dir("outputs/apk/release")) {
        include("*.apk")
        rename(
            ".*\\.apk",
            "Pods-v${appVersionName}-${appVersionCode}-release.apk"
        )
    }

    from(layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
        rename(
            ".*\\.apk",
            "Pods-v${appVersionName}-${appVersionCode}-debug.apk"
        )
    }

    from(layout.buildDirectory.dir("outputs/bundle/release")) {
        include("*.aab")
    }
}
