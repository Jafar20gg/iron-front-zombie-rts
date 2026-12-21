# Keep attributes required for readable crash traces and Firebase reflection
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Keep Firestore data models and @Keep-annotated classes intact during R8 minification
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.game.data.CommanderProfile { *; }
-keep class com.example.game.data.BattleRecord { *; }

# Keep enum values used for safe Firestore serialization/deserialization
-keepclassmembers enum com.example.game.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
