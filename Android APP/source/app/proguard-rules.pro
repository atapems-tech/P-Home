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

# Preserve line numbers for crash stack traces while hiding original source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Firestore POJOs & @Keep models
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.model.** { *; }

# Preserve Room entities & generated implementations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Preserve Firebase AI Logic / Credential Manager / Coroutines internals
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**
-keepclassmembers class kotlinx.coroutines.android.** { *; }
