# MengiCall Release ProGuard / R8 Rules
# Preserves stack trace line numbers and protects reflection-based Android, Room,
# Telecom, Firebase, and Credential Manager classes if minification is enabled.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep Android Telecom services, BroadcastReceivers, and MainActivity
-keep class com.example.MainActivity { *; }
-keep class com.example.telecom.** { *; }
-keep class com.example.core.MengiBootReceiver { *; }
-keep class com.example.core.AppUpdateInstallReceiver { *; }

# Keep Room database entities, DAOs, and backup models
-keep class com.example.data.** { *; }
-keep class com.example.core.VaultBackupPayload { *; }
-keep class com.example.core.BackupRestoreSummary { *; }

# Keep AndroidX Credential Manager & Google Sign-In classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Firebase Auth & Firestore classes
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
}

# Suppress harmless R8 warnings from optional platform references
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn org.slf4j.**
