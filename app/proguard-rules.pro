# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.willykez.misale.**$$serializer { *; }
-keepclassmembers class com.willykez.misale.** {
    *** Companion;
}
-keepclasseswithmembers class com.willykez.misale.** {
    kotlinx.serialization.KSerializer serializer(...);
}
