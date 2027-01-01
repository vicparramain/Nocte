package com.nocte.tv.system

import android.content.Context
import android.content.pm.ApplicationInfo

/** What an app's own page of Android's settings does for it, from its menu in Todas las apps: closed for good, or taken off the TV. */
object AppCare {
    fun may(context: Context): Boolean = TvShell.ready(context)

    /** One the household put there: never the TV's own (YouTube, Netflix), which come back by themselves, nor Nocte. */
    fun removable(context: Context, app: String): Boolean = app != context.packageName && runCatching {
        context.packageManager.getApplicationInfo(app, 0).flags and ApplicationInfo.FLAG_SYSTEM == 0
    }.getOrDefault(false)

    suspend fun close(context: Context, app: String): Boolean =
        named(app) && TvShell.does(context, "an app closed", "am force-stop $app")

    suspend fun uninstall(context: Context, app: String): Boolean =
        named(app) && removable(context, app) && TvShell.does(context, "an app taken off", "pm uninstall --user 0 $app", says = "Success")

    /** Only a package's name goes to the shell, never anything it could read as more. Pure, tested. */
    internal fun named(app: String): Boolean = NAME.matches(app)

    private val NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
}
