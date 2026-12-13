# PyMob release rules.
#
# Python reaches the JVM through Chaquopy reflection, so the bridge class and
# its static entry points must survive R8 renaming and shrinking.
-keep class com.abuki.pyMob.PythonBridge {
    public static *;
}
-keep interface com.abuki.pyMob.PythonBridge$Listener { *; }
-keep class com.abuki.pyMob.model.** { public *; }

# Chaquopy's own consumer rules cover the interpreter and Python assets.
# Keep line numbers so Python tracebacks and Kotlin crash reports stay useful.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The CodeMirror bridge is invoked from JavaScript by method name.
-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Compose and AndroidX publish their required rules; these silence warnings
# about optional dependencies that are not part of this app.
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.debug.**
