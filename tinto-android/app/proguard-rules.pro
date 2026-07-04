# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.tinto.android.** {
    *** Companion;
}
-keepclasseswithmembers class com.tinto.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}
