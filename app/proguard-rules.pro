-keepattributes *Annotation*
-keepattributes Signature
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
-keep class com.nira.assistant.data.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
