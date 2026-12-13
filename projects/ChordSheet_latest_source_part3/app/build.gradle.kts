import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ---- Downloads the Hebrew model during the build, so the source ZIP stays tiny ----
// "-PbundleModels=false" builds the light APK: no models inside (they come from the model-pack zip, see ModelPack.kt).
val bundleModels = (project.findProperty("bundleModels") as String?) != "false"
val MODEL_BASE_URL = "https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he/resolve/ee769a2a13b887f91572eec349458bfb0fe79e7a/sherpa-onnx"

fun fetch(url: String, dest: File) {
    if (dest.exists() && dest.length() > 0) return
    dest.parentFile.mkdirs()
    val tmp = File(dest.path + ".part")
    try {
        val conn = URL(url).openConnection()
        conn.setRequestProperty("User-Agent", "Mozilla/5.0")
        conn.connectTimeout = 30000
        conn.readTimeout = 180000
        conn.getInputStream().use { Files.copy(it, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
    } catch (e: Exception) {
        tmp.delete()
        throw GradleException("Download failed: " + url + " -> " + e.message)
    }
}

if (bundleModels) {
    listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt").forEach {
        fetch(MODEL_BASE_URL + "/" + it, file("src/main/assets/model/" + it))
    }
}

android {
    namespace = "com.chordsheet.app"
    compileSdk = 34
    ndkVersion = "25.2.9519653" // last NDK that supports API 19
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }

    defaultConfig {
        applicationId = "com.chordsheet.app"
        minSdk = 19
        targetSdk = 34
        versionCode = 15
        versionName = "3.8"
        ndk { abiFilters += listOf("armeabi-v7a") }
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_static" } }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += listOf("onnx") }
}

