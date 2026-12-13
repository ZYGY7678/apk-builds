# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep AppCompat classes
-keep class androidx.appcompat.** { *; }
-keep interface androidx.appcompat.** { *; }

# Keep support library classes
-keep class android.support.** { *; }
-keep interface android.support.** { *; }

# Keep our application classes
-keep class com.example.musicorganizer.** { *; }

# General rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
