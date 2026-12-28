# Keep the app's own classes; nothing here is obfuscated today (isMinifyEnabled = false).
# The file exists so enabling R8 later is a one-line change and the rules are already reviewed.

# Room generates implementations that are looked up by name at compile time only, but its
# annotation processor emits `_Impl` classes referenced from generated code — keep them if R8 runs.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomDatabase_Impl { *; }

# kotlinx.serialization: DTOs used by the backup format are serialized by generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.tumpuk.core.model.** {
  *** Companion;
}
-keepclasseswithmembers class com.tumpuk.core.model.** {
  kotlinx.serialization.KSerializer serializer(...);
}

# Compose keeps its own rules; these silence harmless notes from bundled dependencies.
-dontwarn org.jetbrains.annotations.**
