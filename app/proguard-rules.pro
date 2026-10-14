# Release builds are shrunk and obfuscated by R8 (full mode). Library rules for Room, WorkManager, Coil, OkHttp, DataStore
# and Compose ship with their artifacts; these are the ones this app needs on top.

# Readable crash reports: keep file names and line numbers, hide the real file name. Play uses the mapping file in the bundle.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: the export/import models are looked up by their generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class com.naryzach.ironlog.** { kotlinx.serialization.KSerializer serializer(...); }
-keepclassmembers @kotlinx.serialization.Serializable class com.naryzach.ironlog.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# The exercise library is parsed from assets/exercise_library.json by name.
-keepclassmembers class com.naryzach.ironlog.data.ExerciseLibrary$* { *; }
