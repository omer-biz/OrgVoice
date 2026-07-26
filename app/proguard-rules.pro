# OrgVoice ProGuard Rules

# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.orgvoice.app.**$$serializer { *; }
-keepclassmembers class com.orgvoice.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.orgvoice.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Google GenAI SDK
-keep class com.google.genai.** { *; }

# Keep Media3
-keep class androidx.media3.** { *; }

# Keep Glance
-keep class androidx.glance.** { *; }
