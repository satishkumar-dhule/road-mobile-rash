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

# Play Billing readiness for production release builds.
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

