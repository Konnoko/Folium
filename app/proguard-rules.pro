# Keep line numbers & source names for readable crash reports (filesDir/last_crash.txt)
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Room database entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }
-dontwarn androidx.room.paging.**

# PDFBox-Android (uses reflection for glyph lists, CMaps, fonts, and optional BouncyCastle crypto)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn com.tom_roush.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# DataStore & Kotlin coroutines
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn kotlinx.coroutines.**
-dontwarn org.jetbrains.annotations.**

# ML Kit / Firebase ComponentDiscovery (prevents R8 from stripping registrar constructors and internal lookup classes)
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
    *;
}
-keep class com.google.firebase.components.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.dynamite.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.firebase.**

