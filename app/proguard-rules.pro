# FitVault Public v1 R8/ProGuard Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.fitvault.app.**$$serializer { *; }
-keepclassmembers class com.fitvault.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.fitvault.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}

# Models, Room Entities, Weather & Domain DTOs
-keep class com.fitvault.app.data.remote.** { *; }
-keep class com.fitvault.app.domain.model.** { *; }
-keep class com.fitvault.app.data.local.db.** { *; }

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Google ML Kit, MediaPipe, LiteRT & GMS
-keep class com.google.mlkit.** { *; }
-keep class com.google.mediapipe.** { *; }
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.mediapipe.**
-dontwarn org.tensorflow.lite.**
-dontwarn com.google.ai.edge.**
-dontwarn com.google.android.gms.**

# EncryptedSharedPreferences & Tink
-dontwarn com.google.crypto.tink.**

# Optional Firebase Analytics reflection hook
-keep class com.google.firebase.analytics.FirebaseAnalytics {
    public static *** getInstance(android.content.Context);
    public void logEvent(java.lang.String, android.os.Bundle);
}
-dontwarn com.google.firebase.**
