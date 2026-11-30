# Add project specific ProGuard rules here.

# Aggressive code obfuscation, package flattening, and bytecode optimizations
-repackageclasses ''
-allowaccessmodification
-renamesourcefileattribute ''
-overloadaggressively

# Strip debugging and source file attributes, keeping only essential runtime annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room database & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.dentarune.player.data.db.** { *; }

# Media3 / ExoPlayer service & session components
-keep class com.dentarune.player.service.PlaybackService { public <init>(); }
-keep class com.dentarune.player.ui.components.QuickConnectHceService { public <init>(); }
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# WorkManager workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**

# Coil
-dontwarn coil.**

# TagLib JNI (io.github.kyant0:taglib)
-keep class com.kyant.taglib.** {
    native <methods>;
    <fields>;
}


