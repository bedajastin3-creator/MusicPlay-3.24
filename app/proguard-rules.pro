# Keep crash stack trace line numbers readable in Google Play Console via R8 mapping file.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations, generics, and Kotlin metadata needed by Room, Retrofit, Moshi, and Play Core.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Android Room Database
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Standard Parcelable Creator preservation
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# OkHttp / Retrofit optional platform dependencies (prevents R8 missing-class warnings)
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**

# Google Play Core & Mobile Ads (libraries also supply their own consumer ProGuard rules)
-keep class com.google.android.gms.ads.identifier.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.android.play.core.**
