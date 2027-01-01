package com.nocte.tv.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import com.nocte.tv.Out
import com.nocte.tv.apps.TvListings

/**
 * Every permission Nocte uses, given at once by its own adb, so Android asks the household none of them, one by one, as each
 * part first needs it (docs/spike.md: Android invisible). Each is given once: one the household takes back in Android's
 * settings stays taken back.
 */
object TvGrants {
    private const val FILE = "grants"
    private const val GIVEN = "given"
    /** All files access is an app-op, not a permission: Juegos' folder and Tus fotos. */
    private const val FILES = "MANAGE_EXTERNAL_STORAGE"

    private val USED = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.RECORD_AUDIO,
        Manifest.permission.POST_NOTIFICATIONS, TvListings.PERMISSION, Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.WRITE_SECURE_SETTINGS, Manifest.permission.DUMP, FILES)

    /** Of what Nocte [used], what it does not hold and was never [given]. Pure, tested. */
    internal fun due(used: List<String>, given: Set<String>, held: (String) -> Boolean): List<String> =
        used.filter { it !in given && !held(it) }

    suspend fun run(context: Context) {
        val app = context.applicationContext
        if (!TvShell.ready(app)) return
        val prefs = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val given = prefs.getStringSet(GIVEN, null).orEmpty()
        val due = due(USED, given) {
            if (it == FILES) Environment.isExternalStorageManager() else app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        if (due.isEmpty()) return
        val done = TvShell.use(app, "the permissions") { shell ->
            due.filter { shell.run(if (it == FILES) "appops set ${app.packageName} $FILES allow" else "pm grant ${app.packageName} $it").ok }
        } ?: return
        prefs.edit().putStringSet(GIVEN, given + done).apply()
        Out.i("system: ${done.size} of ${due.size} permissions given (${done.joinToString { it.substringAfterLast('.').lowercase() }})")
    }
}
