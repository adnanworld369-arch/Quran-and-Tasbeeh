# Keep WebView JavaScript interface methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep MainActivity bridge
-keep class com.adnanworld.gloriouspurpose.MainActivity$AndroidBridge { *; }
-keep class com.adnanworld.gloriouspurpose.MainActivity { *; }
