# kotlinx.serialization: keep generated serializers for timeline documents and AI plans.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.toonmaker.** {
    *** Companion;
}
-keepclasseswithmembers class com.toonmaker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.toonmaker.**$$serializer { *; }
