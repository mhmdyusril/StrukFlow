# ProGuard / R8 rules for StrukFlow

# Keep Kotlinx Serialization models & serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.strukflow.**$$serializer { *; }
-keepclassmembers class com.strukflow.** {
    *** Companion;
}
-keepclasseswithmembers class com.strukflow.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Type-Safe Compose Navigation routes
-keep class com.strukflow.app.ui.navigation.** { *; }

# Keep WorkManager HiltWorker constructors & Glance AppWidgetReceiver
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class com.strukflow.app.widget.** { *; }

# OkHttp optional dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
