# Preserve stack trace line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# TDLib (JNI native bindings called from libtdjni.so)
-keep class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# NexaCloud domain models, Room entities, and backup DTOs
-keep class com.hmashik.nexacloud.domain.model.** { *; }
-keep class com.hmashik.nexacloud.data.local.** { *; }
-keep class com.hmashik.nexacloud.data.repository.BackupFolderRecord { *; }
-keep class com.hmashik.nexacloud.data.repository.BackupFileRecord { *; }
-keep class com.hmashik.nexacloud.data.repository.BackupRuleRecord { *; }
-keep class com.hmashik.nexacloud.data.repository.NexaMetadataBackupSnapshot { *; }
-keep class com.hmashik.nexacloud.workers.** { *; }
-keep class com.hmashik.nexacloud.media.** { *; }

# Kotlinx Serialization
-keepclassmembers class * {
    static ** Companion;
}
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
-keepclasseswithmembers class * {
    public static ** serializer(...);
}
-keep,includedescriptorclasses class com.hmashik.nexacloud.**$$serializer { *; }

# Firebase RTDB & Auth
-keepattributes Signature
-keepclassmembers class com.hmashik.nexacloud.firebase.** { *; }
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-dontwarn com.google.firebase.**

# Credential Manager & Google Sign-In
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# CameraX
-keep class androidx.camera.** { *; }

# Room & Hilt / WorkManager
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Material / Compose graphics & reflection helpers
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn java.lang.invoke.**
