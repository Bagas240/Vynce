# Vynce R8 Full-Mode Hardening, Obfuscation & Shrinking Rules

# 1. Flatten all obfuscated classes into the root default package, allow access
#    widening for maximal inlining/shrinking, merge interfaces, and overload
#    obfuscated member names aggressively to impede reverse engineering.
-repackageclasses ''
-allowaccessmodification
-mergeinterfacesaggressively
-overloadaggressively

# 2. Scrub original Kotlin/Java source file names from DEX metadata
-renamesourcefileattribute V
-keepattributes RuntimeVisibleAnnotations,InnerClasses

# 3. Strip debug logs, stdout/stderr prints, stack traces, and coroutine probes
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}
-assumenosideeffects class java.io.PrintStream {
    public void println(...);
    public void print(...);
    public void printf(...);
    public java.io.PrintStream format(...);
}
-assumenosideeffects class java.io.PrintWriter {
    public void println(...);
    public void print(...);
}
-assumenosideeffects class kotlin.io.ConsoleKt {
    public static void println(...);
    public static void print(...);
}
-assumenosideeffects class java.lang.Throwable {
    public void printStackTrace(...);
}
-assumenosideeffects class kotlinx.coroutines.DebugProbesKt {
    public static void probeCoroutineCreated(...);
    public static void probeCoroutineResumed(...);
    public static void probeCoroutineSuspended(...);
}

# 4. Eliminate Kotlin Intrinsics parameter/expression null-check calls that bake
#    plaintext variable and parameter names into the DEX string pool.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String);
}

# 5. Precision kotlinx.serialization keeps scoped ONLY to @Serializable types,
#    allowing R8 to shrink and obfuscate all non-serialized classes/Companions.
-dontnote kotlinx.serialization.SerializationKt
-if @kotlinx.serialization.Serializable class **
-keep,allowobfuscation,includedescriptorclasses class <1>$$serializer { *; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers,allowobfuscation class <1> {
    static final <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers,allowobfuscation class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# 6. Precision Room Database keeps (preserves _Impl lookup while obfuscating internals)
-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keep,allowobfuscation @androidx.room.Entity class * {
    <init>(...);
}
-keep,allowobfuscation @androidx.room.Dao interface *

# 7. Keep GitHub release payload models intact for kotlinx.serialization
-keep,allowobfuscation class com.example.data.update.GitHubLatestReleasePayload { *; }
-keep,allowobfuscation class com.example.data.update.GitHubReleaseAssetPayload { *; }
-keep,allowobfuscation class com.example.data.update.GitHubLatestReleasePayload$Companion { *; }
-keep,allowobfuscation class com.example.data.update.GitHubReleaseAssetPayload$Companion { *; }
