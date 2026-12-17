# Keep Firestore model classes and enums for reflection/deserialization
-keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Credential Manager & Google Identity Services classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.firebase.ai.** { *; }
