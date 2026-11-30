# Modbus Camera App ProGuard Rules

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class com.example.modbuscameraapp.**Hilt** { *; }

# Keep j2mod Modbus classes
-keep class com.ghgande.j2mod.** { *; }

# Keep ExoPlayer/Media3 classes
-keep class androidx.media3.** { *; }

# Keep Kotlin serialization
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}

# Keep DataStore
-keep class androidx.datastore.** { *; }

# Keep Coroutines
-keep class kotlinx.coroutines.** { *; }

# Keep OkHttp
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }

# Keep Hilt Entry Points
-keep class dagger.hilt.EntryPointAccessors { *; }

# Keep generated Hilt components
-keep class * implements dagger.hilt.internal.GeneratedComponent { *; }
-keep class * implements dagger.hilt.internal.GeneratedComponentManager { *; }

# Keep Room (if used later)
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Keep annotations
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod