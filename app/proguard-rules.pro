-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**

-keep class io.github.muntashirakon.adb.** { *; }
-dontwarn io.github.muntashirakon.adb.**

-keep class com.hanzdev.zeroframe.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

-keep class com.hanzdev.zeroframe.data.model.** { *; }

-keep class com.google.firebase.messaging.** { *; }
-keep class com.hanzdev.zeroframe.system.ZeroFrameMessagingService { *; }
-dontwarn com.google.firebase.**

-keepclassmembers class android.app.ActivityOptions {
    public void setLaunchWindowingMode(int);
}
