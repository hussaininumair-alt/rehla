# ---- kotlinx.serialization (API models, navigation routes, cached timings) ----
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.rehla.**$$serializer { *; }
# Type-safe navigation looks routes up by class.
-keep @kotlinx.serialization.Serializable class app.rehla.ui.nav.** { *; }

# ---- WorkManager stores worker class names in its database: keep them stable across updates ----
-keepnames class * extends androidx.work.ListenableWorker

# ---- Glance instantiates widget action callbacks by name ----
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# ---- Adhan (pure Java, no reflection) and OkHttp ship their own rules ----
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
