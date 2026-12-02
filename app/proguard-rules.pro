# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class app.rehla.** {
    *** Companion;
}
-keepclasseswithmembers class app.rehla.** {
    kotlinx.serialization.KSerializer serializer(...);
}
