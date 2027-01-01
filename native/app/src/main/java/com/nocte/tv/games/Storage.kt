package com.nocte.tv.games

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import com.nocte.tv.Out

/**
 * Android's leave to read Juegos' folder, and how the household gives it. From Android 11 on it is All files access, a page of
 * Android's settings (NocteOS has it from the computer). Before, it is the storage's own permission, which Android asks in a
 * window over Nocte: the shared Nocte's Android 9 and 10 (src/plus/AndroidManifest.xml, with Android 10's legacy storage).
 */
object Storage {
    /** Android asks in a window of its own over Nocte, rather than on a page of its settings. */
    val ASKED_OVER: Boolean get() = Build.VERSION.SDK_INT in Build.VERSION_CODES.M until Build.VERSION_CODES.R

    private const val PREFS = "games"
    private const val ASKED = "storage_asked"
    private const val REQUEST = 7302

    fun mayRead(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** The question, over Nocte or on Android's page, as this Android asks it; Nocte's own page of Android's settings at the least. */
    fun ask(context: Context) {
        val activity = activityOf(context)
        if (ASKED_OVER && activity != null && question(activity)) return
        val app = Uri.parse("package:" + context.packageName)
        val pages = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) add(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, app))
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        }
        for (page in pages) {
            if (runCatching { context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
        Out.i("games: no page for Juegos' permission")
    }

    /**
     * Android's question over Nocte; false once the household said never again, when Android answers for them and shows
     * nothing: its settings' page is the way then.
     */
    private fun question(activity: Activity): Boolean {
        val wanted = Manifest.permission.WRITE_EXTERNAL_STORAGE
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(ASKED, false) && !activity.shouldShowRequestPermissionRationale(wanted)) return false
        prefs.edit().putBoolean(ASKED, true).apply()
        activity.requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, wanted), REQUEST)
        return true
    }

    private fun activityOf(context: Context): Activity? {
        var at: Context? = context
        while (at is ContextWrapper && at !is Activity) at = at.baseContext
        return at as? Activity
    }
}
