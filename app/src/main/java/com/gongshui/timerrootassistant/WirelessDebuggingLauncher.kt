package com.gongshui.timerrootassistant

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Finds the wireless debugging page of the build that is running.
 *
 * On the stock settings app the page is a fragment, and the settings app
 * keeps it: the fragment is not an activity, the activity that hosts it is
 * not exported, and the list of fragments a third party may ask for does not
 * hold it either.  There is no address that is guaranteed to work.
 *
 * Rom builders relax that in their own ways.  Some of them publish the page
 * under an action of their own, some of them ship it as an activity of the
 * settings app with a telling name.  The launcher asks the package manager
 * instead of assuming, and falls back to the developer options list, which
 * every build has.
 */
object WirelessDebuggingLauncher {

    /** Where the request ended up. */
    enum class Route {
        /** The wireless debugging page itself. */
        PAGE,

        /** The developer options list; the entry sits inside it. */
        DEVELOPER_OPTIONS,

        /** Nothing answered. */
        NONE,
    }

    /** The route that was taken, and what the build answered on the way. */
    class Outcome(val route: Route, val detail: String)

    /** Actions that some builds publish for the page. */
    private val ACTIONS = listOf(
        "android.settings.WIRELESS_DEBUGGING_SETTINGS",
        "android.settings.WIRELESS_DEBUGGING",
        "com.android.settings.WIRELESS_DEBUGGING_SETTINGS",
    )

    /** The name an activity of the settings app carries when it holds the page. */
    private val PAGE_ACTIVITY = Regex("wirelessdebug", RegexOption.IGNORE_CASE)

    private const val SETTINGS_PACKAGE = "com.android.settings"

    /**
     * Opens the wireless debugging page, or the closest thing the build has.
     *
     * The outcome is reported instead of guessed, so the caller can tell the
     * reader where the entry really is.
     */
    fun open(context: Context): Outcome {
        val notes = ArrayList<String>()
        for (action in ACTIONS) {
            val intent = Intent(action)
            val target = resolve(context, intent)
            if (target == null) {
                notes.add(action + "：未公开")
                continue
            }
            if (isDeveloperOptions(target)) {
                notes.add(action + "：指向开发者选项")
                continue
            }
            if (start(context, intent)) {
                notes.add(action + "：直达成功")
                return Outcome(Route.PAGE, notes.joinToString("；"))
            }
            notes.add(action + "：启动被拒绝")
        }
        val activity = pageActivity(context)
        if (activity != null) {
            val intent = Intent().setClassName(SETTINGS_PACKAGE, activity)
            if (start(context, intent)) {
                notes.add(activity + "：直达成功")
                return Outcome(Route.PAGE, notes.joinToString("；"))
            }
            notes.add(activity + "：启动被拒绝")
        }
        if (start(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) {
            notes.add("仅开发者选项可直达")
            return Outcome(Route.DEVELOPER_OPTIONS, notes.joinToString("；"))
        }
        notes.add("设置未响应")
        return Outcome(Route.NONE, notes.joinToString("；"))
    }

    /** The activity of the settings app that would hold the page, if any. */
    private fun pageActivity(context: Context): String? {
        val activities = runCatching {
            context.packageManager.getPackageInfo(SETTINGS_PACKAGE, PackageManager.GET_ACTIVITIES)
        }.getOrNull()?.activities ?: return null
        return activities
            .filter { it.exported && PAGE_ACTIVITY.containsMatchIn(it.name) }
            .sortedWith(
                compareByDescending<ActivityInfo> { it.name.contains("Activity") }
                    .thenBy { it.name.length },
            )
            .firstOrNull()
            ?.name
    }

    /** The activity an action would open, or null when nothing answers. */
    private fun resolve(context: Context, intent: Intent): String? = runCatching {
        context.packageManager.resolveActivity(intent, 0)?.activityInfo?.name
    }.getOrNull()

    private fun isDeveloperOptions(name: String): Boolean =
        name.contains("Development", ignoreCase = true)

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
