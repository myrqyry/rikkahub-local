import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
}

// Scylla links the same LiteRT 2.3.0 native runtime as app and CompiledModel.
// Micro VAD is an explicit prebuilt JNI opt-in; no model or runtime download.
val microVadJniDir = providers.gradleProperty("microVadJniDir").orNull?.let { path ->
    file(path).also { dir ->
        require(listOf("arm64-v8a", "x86_64").all {
            dir.resolve("$it/libmicro_vad_jni.so").isFile
        }) { "microVadJniDir must contain both Micro VAD ABI libraries" }
    }
}

// Exact official statically-linked Sherpa JNI distribution. Do not replace
// the app's shared ONNX Runtime 1.25 dependency with Sherpa's newer ORT.
val supertonicJniDir = providers.gradleProperty("supertonicJniDir").orNull?.let { path ->
    file(path).also { dir ->
        val hashes = mapOf(
            "arm64-v8a" to "98d8000a40d5593fe0d1d9f513d6ef383c10a912a000a2158fd0869058d981bd",
            "x86_64" to "65f8f33f2631888a35a740fed1fb7f1ef561eca5e40288d0fcc799f77be91a61",
        )
        hashes.forEach { (abi, expected) ->
            val library = dir.resolve("$abi/libsherpa-onnx-jni.so")
            require(library.isFile) { "Missing Supertonic JNI $abi" }
            require(dir.resolve(abi).listFiles()?.map { it.name } == listOf("libsherpa-onnx-jni.so")) { "Supertonic JNI staging must contain only the pinned library for $abi" }
            val sha = MessageDigest.getInstance("SHA-256").digest(library.readBytes()).joinToString("") { "%02x".format(it.toInt() and 255) }
            require(sha == expected) { "Unqualified Supertonic JNI $abi" }
        }
        require(dir.list()?.toSet() == hashes.keys) { "Stage only the two supported ABIs" }
    }
}


android {
    namespace = "me.rerere.speech"
    ndkVersion = "28.2.13676358"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        externalNativeBuild {
            cmake {

            }
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    externalNativeBuild {
        cmake { path = file("src/main/cpp/CMakeLists.txt") }
    }
    sourceSets {
        microVadJniDir?.let { getByName("main").jniLibs.srcDir(it) }
        supertonicJniDir?.let { getByName("main").jniLibs.srcDir(it) }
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
    buildFeatures {
        compose = true
    }
    packaging {
        jniLibs {
            pickFirsts += setOf(
                "**/libc++_shared.so",
                "**/libLiteRtClGlAccelerator.so",
                "**/libtensorflowlite_jni.so",
                "**/libtensorflowlite_gpu_jni.so",
            )
        }
    }
    androidResources {
        noCompress += listOf("json", "npy", "npz", "tflite", "txt")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        compilerOptions.optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        compilerOptions.optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        compilerOptions.optIn.add("androidx.compose.animation.ExperimentalAnimationApi")
        compilerOptions.optIn.add("androidx.compose.animation.ExperimentalSharedTransitionApi")
        compilerOptions.optIn.add("androidx.compose.foundation.ExperimentalFoundationApi")
        compilerOptions.optIn.add("androidx.compose.foundation.layout.ExperimentalLayoutApi")
        compilerOptions.optIn.add("kotlin.uuid.ExperimentalUuidApi")
        compilerOptions.optIn.add("kotlin.time.ExperimentalTime")
        compilerOptions.optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi")
    }
}

dependencies {
    implementation(project(":common"))
    implementation(project(":local-llm"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.okhttp)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.onnxruntime.android)
    implementation("com.google.ai.edge.litert:litert:2.3.0")
    implementation("com.google.mediapipe:tasks-audio:1.2.2")

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.material3)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

// The shared SDK is staged by :app; no second LiteRT binary is packaged.
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.contains("JniLibFolders") ||
        name.contains("NativeLibs")) {
        dependsOn(":app:stageLiteRtSdk")
    }
}

// The standalone instrumentation APK has the same LiteRT runtime as :app.
// Match the app's existing exclusions only for the test configurations.
configurations.matching { it.name.contains("AndroidTest", ignoreCase = true) }.configureEach {
    exclude(group = "org.tensorflow", module = "tensorflow-lite")
    exclude(group = "org.tensorflow", module = "tensorflow-lite-api")
}
