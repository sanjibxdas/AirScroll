# MediaPipe Tasks Vision & Protobuf keep rules for R8 release builds
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class com.google.common.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.checkerframework.**
-dontwarn com.google.auto.value.**

# Glasmio Liquid Glass & native SDF / Kyant shapes keep rules
-keep class io.github.neoruaa.glasmio.** { *; }
-keep class com.kyant.** { *; }
-dontwarn io.github.neoruaa.glasmio.**
-dontwarn com.kyant.**
-dontwarn top.yukonga.miuix.**

# Keep JNI native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep CameraX, DataStore Preferences Protobuf, Coroutines & AirScroll models/services
-keep class androidx.camera.** { *; }
-keep class androidx.datastore.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class com.airscroll.app.service.** { *; }
-keep class com.airscroll.app.data.** { *; }
-keep class com.airscroll.app.tracking.EngineMode { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
