# Preserve static JNI symbol names in minified app builds.
-keepclasseswithmembernames class me.rerere.asr.providers.MicroVadNative {
    native <methods>;
}

# Sherpa JNI reads exact Kotlin config fields and class names.
-keep class com.k2fsa.sherpa.onnx.** { *; }
