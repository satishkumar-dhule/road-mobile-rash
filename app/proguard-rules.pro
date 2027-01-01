# Preserve line numbers and obfuscated source attribute for readable crash stack traces
# when paired with the R8 mapping.txt uploaded to Google Play Console.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and generic signatures used by Kotlin and Compose runtime.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep enum entries/lookups safe if referenced reflectively.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Kotlin metadata methods for runtime inspection and diagnostics.
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# Suppress benign warnings from optional Kotlin/Compose tooling references.
-dontwarn kotlin.jvm.internal.**
-dontwarn androidx.compose.**

# Google Play Billing Library
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

# Google Play In-App Review
-keep class com.google.android.play.core.review.** { *; }
-dontwarn com.google.android.play.core.review.**

# Google Play Games Services v2
-keep class com.google.android.gms.games.** { *; }
-dontwarn com.google.android.gms.games.**

# Google Mobile Ads (AdMob)
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.ads.**

# Firebase Crashlytics & Analytics (ready when google-services.json is attached)
-keepattributes *Annotation*
-keep public class * extends java.lang.Exception
-dontwarn com.google.firebase.**

# MediaCodec / Replay export models
-keep class com.satishkumardhule.apexrash.rash.ReplayHighlight { *; }
-keep class com.satishkumardhule.apexrash.rash.ViralReplayExporter$ExportResult** { *; }
