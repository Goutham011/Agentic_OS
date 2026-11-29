# R8 rules for Agentic OS

# Keep Room database classes
-keep class net.zetetic.** { *; }
-dontwarn net.zetetic.database.sqlcipher.SupportFactory
-keep class * extends androidx.room.RoomDatabase
-keep @interface room.Entity
-keep @interface room.Dao
-keep @interface room.TypeConverter
-keep class * extends androidx.hilt.workflow.WorkerManager
-keep class com.agenticos.agent.Hilt_AgenticOSApplication { *; }
-keep public class com.agenticos.agent.** { public *; }

# Keep Room entities and DAOs
-keep class com.agenticos.agent.models.** { *; }
-keep class com.agenticos.agent.data.** { *; }
-keep class com.agenticos.agent.utils.** { *; }

# Keep kotlinx.serialization classes
-keepclassmembers class kotlinx.serialization.internal.** {
    <fields>;
}
-keepclassmembers class kotlinx.serialization.descriptors.** {
    <fields>;
}
-keep @kotlinx.serialization.Serializable class *
-dontwarn kotlinx.serialization.**

# Keep Hilt generated classes
-keep class **\$HiltModules { *; }
-keep class **\$GeneratedDependency { *; }
-keep class dagger.hilt.** { *; }
-keep class **\$HiltViewModel { *; }
-keep class **\$Inject { *; }
-dontwarn dagger.hilt.**

# Keep Parcelable/Serializable classes
-keepclassmembers class * implements android.os.Parcelable {
    static ** CREATOR;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    !private <fields>;
    !private <methods>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Keep Kotlin companion objects
-keepclassmembers class * {
    companion object;
}

# Keep enum classes
-keepclassmembers enum * {
    public static **[] values();
    public static * valueOf(java.lang.String);
}

# Keep tool and model classes
-keep class com.agenticos.agent.tools.** { *; }
-keep class com.agenticos.agent.llm.** { *; }
-keep class com.agenticos.agent.accessibility.** { *; }
-keep class com.agenticos.agent.automation.** { *; }
-keep class com.agenticos.agent.voice.** { *; }

# Keep MediaPipe classes
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# Keep ML Kit classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Keep Porcupine classes
-keep class ai.picovoice.** { *; }
-dontwarn ai.picoviece.**

# Keep Jsoup classes
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Keep OkHttp
-keepattributes Signature
-keepattributes *Annotation*
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Keep Retrofit
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-dontwarn retrofit2.**

# Compile-time / AutoValue / JavaPoet types not present on Android runtime
-dontwarn javax.lang.model.**
-dontwarn com.google.auto.value.**
-dontwarn autovalue.shaded.**

# Allow network access for JSoup web scraping
-keep class okhttp3.OkHttpClient { *; }
-keep class okhttp3.Request { *; }
-keep class okhttp3.Response { *; }
