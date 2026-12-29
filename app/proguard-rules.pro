# === TEKBAS COCKPIT PRO - R8 KOD KORUMASI VE PAKET GIZLEME ===
-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,EnclosingMethod,AnnotationDefault,*Annotation*

# Uretim surumunden debug/verbose log izlerini temizle
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Harita, Medya, Android Auto ve DataStore calisma zamani yansima korumasi
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-dontwarn org.apache.**
-dontwarn javax.**
-dontwarn java.beans.**
-dontwarn sun.misc.**

-keep class androidx.car.app.** { *; }
-dontwarn androidx.car.app.**

-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

-dontwarn com.google.common.**
-dontwarn com.google.errorprone.**
-dontwarn com.google.j2objc.**
-dontwarn org.checkerframework.**
-dontwarn kotlin.reflect.**

# Sistem giris noktalari
-keep class com.example.MainActivity { *; }
-keep class com.example.auto.** { *; }
-keep class * extends android.service.notification.NotificationListenerService { *; }

# WebView YouTube Ses Hakemi (@JavascriptInterface) R8 Korumasi
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
