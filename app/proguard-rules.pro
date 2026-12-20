# The release package is shrunk, so the names that are looked up at runtime
# have to survive.

# The Shizuku API reaches its service through a binder whose interface is
# found by name, and the service reads the provider the same way.  Renaming
# any of these classes breaks the handshake.
-keep class rikka.shizuku.** { *; }
-keep interface rikka.shizuku.** { *; }

# The ADB client is called from the native side as well, and the native side
# looks the entry points up by name.
-keep class com.gongshui.timerrootassistant.adb.** { *; }

# The glass framework reads its own catalogue reflectively.
-keep class io.github.neoruaa.glasmio.** { *; }

# The starter that the service runs is a native binary in the package; the
# class that starts it is looked up by name.
-keep class com.android.shizuku.** { *; }

# The exploit chain is launched from a shell, not from the app, so nothing
# here depends on the app's own classes by name.
