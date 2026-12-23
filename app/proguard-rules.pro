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

# Keep JNI native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep CameraX & Lifecycle service classes
-keep class androidx.camera.** { *; }
-keep class com.airscroll.app.service.** { *; }
