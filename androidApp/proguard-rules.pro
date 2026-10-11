# --- kotlinx.serialization ---
# The library ships consumer rules for @Serializable classes; keep the generated serializers'
# companion lookups for our own models explicitly as a safety net (body<T>() resolves them reflectively).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class com.kevin.icc.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kevin.icc.**$$serializer { *; }

# --- Ktor ---
-dontwarn org.slf4j.**
-dontwarn io.ktor.util.debug.**
-dontwarn java.lang.management.**

# --- MapLibre (JNI callbacks into Java classes) ---
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
