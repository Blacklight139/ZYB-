# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# If you keep the kotlin source files, uncomment the following line to
# preserve their original file names (without extension) in the release APK.
# -keepattributes SourceFile,LineNumberTable
# -renamesourcefileattribute SourceFile

# Keep Compose runtime metadata
-keep class androidx.compose.** { *; }

# Keep DeviceState data classes used via reflection in later modules
-keep class com.pad.devtools.detect.** { *; }

# Kotlin metadata
-keep class kotlin.Metadata { *; }
