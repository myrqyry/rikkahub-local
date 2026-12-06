# Preserve static JNI symbol names in minified app builds.
-keepclasseswithmembernames class me.rerere.asr.providers.MicroVadNative {
    native <methods>;
}
