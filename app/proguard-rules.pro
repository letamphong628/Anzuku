# Anzuku ProGuard / R8 Release Rules

# Shizuku API, Provider & Anzuku Shizuku UserService AIDL
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-keep class moe.shizuku.** { *; }
-dontwarn moe.shizuku.**
-keep class com.anzuku.toolkit.core.shell.ShizukuShellUserService { *; }
-keep class com.anzuku.toolkit.core.shell.IShellService** { *; }

# HiddenApiBypass
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn org.lsposed.hiddenapibypass.**
-dontwarn sun.misc.Unsafe

# Termux Terminal Emulator & View (JNI & TerminalSession callbacks)
-keep class com.termux.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn com.termux.**

# Giữ nguyên thư viện concurrent futures & profile installer
-keep class androidx.concurrent.futures.** { *; }
-keep class androidx.profileinstaller.** { *; }
-dontwarn androidx.concurrent.futures.**
-dontwarn androidx.profileinstaller.**

# (Nếu có dùng Shizuku/LibSU, giữ nguyên các luật trước đó)
-keep class rikka.shizuku.** { *; }
-keep class dev.rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Kotlinx Serialization & Domain Models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.anzuku.toolkit.domain.model.** { *; }
-keep,includedescriptorclasses class com.anzuku.toolkit.**$$serializer { *; }
-keepclassmembers class com.anzuku.toolkit.** {
    *** Companion;
}
-keepclasseswithmembers class com.anzuku.toolkit.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve Parcelable & Compose UI stability metadata
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
