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

# The hidden API layer reaches framework classes that are not part of the
# public SDK.  They are there at runtime; R8 cannot see them, and these are
# the classes it reported as missing.
-dontwarn android.app.ActivityThread
-dontwarn android.app.ContentProviderHolder
-dontwarn android.app.ContextImpl
-dontwarn android.app.IActivityManager
-dontwarn android.app.IActivityManager$Stub
-dontwarn android.app.IApplicationThread
-dontwarn android.app.IProcessObserver
-dontwarn android.app.IProcessObserver$Stub
-dontwarn android.app.IUidObserver
-dontwarn android.app.IUidObserver$Stub
-dontwarn android.app.ProfilerInfo
-dontwarn android.content.IContentProvider
-dontwarn android.content.pm.ILauncherApps
-dontwarn android.content.pm.IPackageManager
-dontwarn android.content.pm.ParceledListSlice
-dontwarn android.content.pm.UserInfo
-dontwarn android.ddm.DdmHandleAppName
-dontwarn android.hardware.display.IDisplayManager
-dontwarn android.os.IBatteryPropertiesRegistrar
-dontwarn android.os.IDeviceIdleController
-dontwarn android.os.IUserManager
-dontwarn android.os.SELinux
-dontwarn android.os.ServiceManager
-dontwarn android.os.SystemProperties
-dontwarn android.permission.IPermissionManager
-dontwarn android.view.IWindowManager
-dontwarn com.android.internal.app.IAppOpsService
-dontwarn com.android.org.conscrypt.Conscrypt
