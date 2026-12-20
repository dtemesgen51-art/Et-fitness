# Keep Android entry points so release R8 shrinking never strips Application/Activity/Receiver
-keep class com.example.EthioFitnessApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.core.EthioAlarmReceiver { *; }

# Keep Firestore model classes, core helpers, and enums for reflection/deserialization
-keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** { *; }
-keep class com.example.core.** { *; }
-keep class com.example.ui.components.EthioPlayerBridge { *; }
-keepclassmembers class com.example.ui.components.EthioPlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keep class kotlin.Metadata { *; }

# Keep Firebase Firestore, Auth, AI, App Check, and Timestamp classes
-keep class com.google.firebase.FirebaseApp { *; }
-keep class com.google.firebase.FirebaseOptions { *; }
-keep class com.google.firebase.FirebaseOptions$Builder { *; }
-keep class com.google.firebase.provider.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.Timestamp { *; }
-keep class com.google.firebase.components.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class org.json.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Keep Credential Manager & Google Identity Services classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class * implements java.io.Serializable { *; }
