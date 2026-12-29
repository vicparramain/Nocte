package com.nocte.tv.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * The shared Nocte's install of its next version through Android's installer: a session of the whole APK, which asks for
 * no action of the household (PackageInstaller's USER_ACTION_NOT_REQUIRED: an app's update of itself from Android 12 on,
 * with UPDATE_PACKAGES_WITHOUT_USER_ACTION); where Android asks all the same («Instalar apps desconocidas» not yet allowed,
 * say), its answer says so ([InstallStatus], Updater.sessionResult). NocteOS goes by its own adb instead.
 */
object SessionInstall {
    /** The session's APK written into Android's installer and committed: its id. */
    @Throws(IOException::class)
    fun commit(context: Context, apk: File): Int {
        val app = context.applicationContext
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(apk.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    FileInputStream(apk).use { input -> input.copyTo(out, 64 * 1024) }
                    session.fsync(out)
                }
                val status = Intent(app, InstallStatus::class.java).setPackage(app.packageName)
                val answer = PendingIntent.getBroadcast(app, id, status, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(answer.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e as? IOException ?: IOException("session failed", e)
        }
        return id
    }
}

/**
 * Android's answer to the shared Nocte's install session (the session's own PendingIntent: not exported, declared in the
 * shared Nocte's manifest alone).
 */
class InstallStatus : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val session = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        // Android's own question for the household: its installer's window, shown only at their press (Updater)
        @Suppress("DEPRECATION")
        val confirm = if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) else null
        val pending = goAsync()
        Updater.sessionResult(context, status, session, message, confirm) { pending.finish() }
    }
}
