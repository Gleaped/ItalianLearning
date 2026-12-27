# ---- kotlinx.serialization ----
# The library ships consumer rules; these cover our own @Serializable models,
# including the hand-written JsonContentPolymorphicSerializer for exercises.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.gleaped.italianlearning.**$$serializer { *; }
-keepclassmembers class com.gleaped.italianlearning.** {
    *** Companion;
}
-keepclasseswithmembers class com.gleaped.italianlearning.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.gleaped.italianlearning.content.** { *; }

# ---- Room ----
# Room ships consumer rules; keep the generated database implementation and
# entities/DAOs explicitly as a belt-and-braces measure.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# ---- Broadcast receivers referenced from the manifest are kept by AAPT rules ----

# ---- Whisper JNI bridge: the native side looks these methods up by name ----
-keep class com.gleaped.italianlearning.speech.WhisperNative { *; }

# ---- ONNX Runtime bridge of "Che c'è scritto?": found by name from the native side ----
-keep class com.gleaped.italianlearning.vision.EyesNative { *; }

# ---- sherpa-onnx (Parakeet): the JNI library reads these classes' fields and methods by name ----
-keep class com.k2fsa.sherpa.onnx.** { *; }

# ---- commons-compress: only the bzip2 and tar readers are used; its optional codecs are absent ----
-dontwarn org.tukaani.xz.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
-dontwarn org.osgi.**
-dontwarn io.airlift.compress.**

# ---- LiteRT-LM: its JNI library calls back into these classes by name ----
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
