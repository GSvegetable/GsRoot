package com.gongshui.timerrootassistant.splash

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup

class SplashInstaller : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return true
        app.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                private var done = false
                private var target: Activity? = null

                override fun onActivityCreated(a: Activity, state: Bundle?) {
                    if (done || state != null) return
                    // Only the launcher entry gets the opening; a permission
                    // request activity must not swallow it.
                    if (a.intent?.action != Intent.ACTION_MAIN) return
                    done = true
                    target = a
                }

                override fun onActivityStarted(a: Activity) {
                    if (a !== target) return
                    target = null
                    (a.window.decorView as ViewGroup).addView(
                        GsSplashView(a),
                        ViewGroup.LayoutParams(-1, -1),
                    )
                }

                override fun onActivityResumed(a: Activity) {}
                override fun onActivityPaused(a: Activity) {}
                override fun onActivityStopped(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, out: Bundle) {}
                override fun onActivityDestroyed(a: Activity) {}
            },
        )
        return true
    }

    override fun query(
        u: Uri,
        p: Array<String>?,
        s: String?,
        a: Array<String>?,
        o: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0

    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
