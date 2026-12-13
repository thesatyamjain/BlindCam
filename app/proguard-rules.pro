# ==========================================
# CameraX & Camera2 Hardware Interop Rules
# ==========================================
-keep class androidx.camera.core.** { *; }
-keep class androidx.camera.camera2.** { *; }
-keep class androidx.camera.video.** { *; }
-keep class androidx.camera.lifecycle.** { *; }
-keep class androidx.camera.view.** { *; }
-keepattributes *Annotation*
-keepclassmembers class * extends androidx.camera.core.CameraEffect { *; }

# ==========================================
# Kotlin Coroutines & Concurrent Primitives
# ==========================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keepclassmembernames class kotlinx.coroutines.** {
    volatile <fields>;
}

# ==========================================
# AndroidX Lifecycle & Jetpack Compose Rules
# ==========================================
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class * extends androidx.lifecycle.LifecycleService { *; }
-keep class com.blindcam.service.RecordingState** { *; }
-keep class com.blindcam.service.RecordingStateHolder { *; }

# Strip unnecessary logging in release
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Don't warn on missing optional vendor dependencies
-dontwarn sun.misc.Unsafe
-dontwarn java.lang.invoke.**
