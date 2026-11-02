# Proguard rules for DuoDiet
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.duodiet.app.data.model.** { *; }
