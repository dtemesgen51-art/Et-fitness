# Keep Android entry points and entire app package so release R8 shrinking never strips classes needed at runtime
-keep class com.example.EthioFitnessApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.core.EthioAlarmReceiver { *; }
-keep class com.example.** { *; }
-keepclassmembers class com.example.** { *; }
-keepclassmembers class com.example.ui.components.EthioPlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable,Exceptions
-keep class kotlin.Metadata { *; }

# Keep Firebase, Firestore, Auth, AI, App Check, gRPC, Protobuf, Ktor, and OkHttp
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-keep class io.grpc.** { *; }
-keepclassmembers class io.grpc.** { *; }
-keep class io.ktor.** { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class org.json.** { *; }

# Keep AndroidX Startup, Emoji2, Lifecycle, Credentials, Google Identity, and Coroutines
-keep class androidx.startup.** { *; }
-keep class androidx.emoji2.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class * implements java.io.Serializable { *; }
-keepnames class * implements java.util.ServiceLoader

# Suppress harmless missing optional annotation warnings
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**
-dontwarn io.grpc.**
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**
