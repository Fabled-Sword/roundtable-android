# Keep the entry classes
-keep class com.fabledsword.roundtable.MainActivity { *; }
-keep class com.fabledsword.roundtable.RoundtableApplication { *; }

# kotlinx.serialization (from the kotlinx.serialization README)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Hilt
-keep class * extends androidx.lifecycle.ViewModel { *; }
