# OSMDroid rules
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep GPS classes
-keep class android.location.** { *; }

# Keep the app
-keep class com.gpsoffline.app.** { *; }
