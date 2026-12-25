# Retrofit / OkHttp / Kotlinx Serialization keep rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.tempmail.app.data.api.**$$serializer { *; }
-keepclassmembers class com.tempmail.app.data.api.** {
    *** Companion;
}
-keepclasseswithmembers class com.tempmail.app.data.api.** {
    kotlinx.serialization.KSerializer serializer(...);
}
