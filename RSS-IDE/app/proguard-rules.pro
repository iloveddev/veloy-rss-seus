# RSS IDE ProGuard / R8 Rules

# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class kg.fs.veylo.rss.data.remote.**$$serializer { *; }
-keepclassmembers class kg.fs.veylo.rss.data.remote.** {
    *** Companion;
}
-keep,includedescriptorclasses class kg.fs.veylo.rss.update.**$$serializer { *; }
-keepclassmembers class kg.fs.veylo.rss.update.** {
    *** Companion;
}

# Room entities and database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Nimbus JOSE JWT
-keep class com.nimbusds.** { *; }
-dontwarn com.nimbusds.**
-dontwarn net.jcip.annotations.**
-dontwarn org.bouncycastle.**

# Jsoup
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Strip verbose debug logs in release
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
