# Jetpack Compose
-keep class androidx.compose.** { *; }
-keepclasseswithmembernames class androidx.compose.** { *; }

# CameraX
-keep class androidx.camera.** { *; }
-keepclasseswithmembernames class androidx.camera.** { *; }

# Material3
-keep class androidx.compose.material3.** { *; }

# Kotlin
-keep class kotlin.** { *; }
-keepclassmembers class kotlin.** { *; }

# Keep application classes
-keep class com.lumicam.** { *; }
-keepclassmembers class com.lumicam.** { *; }

# Remove logging
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
