# HisabNest release (R8) rules — M12.
# Release builds run with minify + shrinkResources on. The rules
# below keep the reflection/JNI-reached pieces intact; everything
# else is free to shrink and obfuscate.

# SQLCipher native/JNI classes must keep their names.
-keep class net.zetetic.** { *; }
-dontwarn net.zetetic.**

# Room: generated database/DAO implementations are reached through
# the database class. No reflection over entity fields anywhere in
# the app, so entities shrink/rename like normal classes (Room's
# own consumer rules cover the generated code).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.**

# Hilt/Dagger: consumer rules shipped with hilt-android cover the
# generated components; only the reflective entry points below need
# explicit keeps. (A blanket -keep dagger.hilt.** { *; } blocked
# shrinking of the whole DI runtime.)
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keep @dagger.hilt.android.lifecycle.HiltViewModel class * { <init>(...); }
-dontwarn dagger.hilt.**
-dontwarn javax.inject.**

# Kotlinx serialization (navigation route arguments are @Serializable
# and their serializers are looked up reflectively).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hisabnest.app.**$$serializer { *; }
# NOTE: no blanket "keep every app Companion" rule — the
# @Serializable rule above already keeps the companions the
# serializer lookup needs (routes, RecordSnapshot). A blanket keep
# blocked R8 from shrinking every other companion object in the app.

# Navigation Compose type-safe routes.
-keep class com.hisabnest.app.ui.*Route { *; }
-keep class com.hisabnest.app.ui.*Route$* { *; }

# Firebase / Play services (optional at build time; classes ship in
# the APK but stay dormant without google-services.json). Both ship
# consumer R8 rules for their reflective entry points, so no broad
# keeps here — blanket -keep rules previously blocked shrinking of
# the entire Firebase + GMS surface, the single biggest release-size
# cost. App components are kept by name below.
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Coroutines: keep the Android dispatcher factory and exception
# handler service entries.
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# App components named from the manifest / widget XML.
-keep class com.hisabnest.app.HisabNestApp { *; }
-keep class com.hisabnest.app.MainActivity { *; }
-keep class com.hisabnest.app.CrashActivity { *; }
-keep class com.hisabnest.app.cloud.HisabMessagingService { *; }
-keep class com.hisabnest.app.automation.PayTrackListenerService { *; }
-keep class com.hisabnest.app.notifications.* { *; }
-keep class com.hisabnest.app.widgets.* { *; }

# Loyalty scan: CameraX / ML Kit / ZXing ship consumer rules; these
# only silence missing-class notes for optional platform pieces.
-dontwarn androidx.camera.**
-dontwarn com.google.mlkit.**
-dontwarn com.google.zxing.**

# Enum constant names are persisted (DataStore theme mode, bill
# frequency / interest type columns, cloud settings profile) and
# read back with valueOf(), including values written by a debug
# build or another device. Renaming them would silently reset
# those settings, so app enum names stay stable. (Library enums
# keep their own consumer rules.)
-keepclassmembers enum com.hisabnest.app.** {
    <fields>;
}

# Source file / line numbers in crash stack traces (no user data).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
