-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.flowtap.app.model.**$$serializer { *; }
-keepclassmembers class com.flowtap.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.flowtap.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
