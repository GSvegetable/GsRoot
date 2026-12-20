# The release package is shrunk, so the names that are looked up at runtime
# have to survive, and the framework classes that are not in the public SDK
# have to be left alone.

# The Shizuku service is started by name: the native starter runs
# rikka.shizuku.server.ShizukuService out of this package, and the starter
# itself is moe.shizuku.starter.ServiceStarter.  Renaming or removing either
# of them leaves the service without a way in.
-keep class rikka.shizuku.** { *; }
-keep interface rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class rikka.hidden.** { *; }
-keep class rikka.annotation.** { *; }

# The ADB client is called from the native side as well, and the native side
# looks the entry points up by name.
-keep class com.gongshui.timerrootassistant.adb.** { *; }

# The glass framework reads its own catalogue reflectively.
-keep class io.github.neoruaa.glasmio.** { *; }

# The exploit chain is launched from a shell, not from the app, so nothing
# here depends on the app's own classes by name.

# The hidden API layer calls framework classes that are not part of the
# public SDK: ActivityThread, ServiceManager, SystemProperties, the binder
# interfaces of PackageManager and the rest.  They are there at runtime, R8
# cannot see them, and R8 reports every one of them as missing.  The
# warnings are turned off for those packages; that says nothing about the
# app's own code, which compiles against the SDK.
-dontwarn android.**
-dontwarn com.android.internal.**
-dontwarn com.android.org.conscrypt.**
