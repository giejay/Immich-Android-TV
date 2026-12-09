# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep line numbers so Crashlytics release crash reports are still readable after obfuscation.
-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# API models and services serialized via kotlinx.serialization or reflected by Retrofit.
-keep class nl.giejay.android.tv.immich.api.model.** { *; }
-keep class nl.giejay.android.tv.immich.api.service.** { *; }

# MediaSliderView swaps this field in by name via reflection to control slide animation speed.
-keepclassmembers class androidx.viewpager.widget.ViewPager {
    android.widget.Scroller mScroller;
}

# Pref/PrefScreen objects are enumerated via Kotlin sealedSubclasses reflection, their class
# simple names double as SharedPreferences keys (see Pref.key()), and MetaDataScreen is resolved
# by fully-qualified name from nav_graph.xml's argType -- all of this breaks silently under R8
# renaming/shrinking without keeping the whole package intact.
-keep class nl.giejay.android.tv.immich.shared.prefs.** { *; }

# Keep jxl-coder JNI entry points and custom exception classes raised from native code.
-keep class com.awxkee.jxlcoder.** { *; }