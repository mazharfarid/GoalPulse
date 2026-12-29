# GoalPulse ProGuard / R8 rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# Kotlinx Serialization (models + DTOs + Companion + $$serializer)
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keep @kotlinx.serialization.Serializable class com.goalpulse.app.** { *; }
-keep class com.goalpulse.app.**$$serializer { *; }
-keepclassmembers class com.goalpulse.app.** {
    public static ** INSTANCE;
    public static ** Companion;
}
-keep class com.goalpulse.app.core.model.** { *; }
-keep class com.goalpulse.app.data.remote.** { *; }

# Glance Widget & FCM Service entry points
-keep class com.goalpulse.app.widget.** { *; }
-keep class com.goalpulse.app.data.notifications.** { *; }

# Google AdMob, UMP & Billing safety
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.ads.** { public *; }
-keep public class com.google.android.ump.** { public *; }
-keep public class com.android.billingclient.** { public *; }

# Ktor / SLF4J / optional JVM warnings
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
-dontwarn javax.naming.**
-dontwarn org.codehaus.mojo.**
-dontwarn sun.misc.**
