# Keep kotlinx.serialization metadata for export/import models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.ryang.ironlog.** { kotlinx.serialization.KSerializer serializer(...); }
