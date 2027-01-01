package com.nocte.tv.system

import android.Manifest
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.pm.PackageManager
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.notices.NoticeRules
import com.nocte.tv.notices.Notices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * An app that closed by itself under the household's eyes: Android says nothing of it on a TV, its home simply is there again.
 * The status corner says which it was, and OK opens it again. Android tells how an app of others ended only to who may read its
 * state (DUMP, [TvGrants]): NocteOS alone.
 */
object AppFalls {
    /** How an app's process ended: [reason], as ApplicationExitInfo names it, [seen] while it was on the screen, [at] when. */
    data class End(val reason: Int, val seen: Boolean, val at: Long)

    /** Android writes how it ended a moment after its home shows. */
    private const val WRITTEN_MS = 1_500L
    /** Longer ago, it is no news, and not why Nocte shows. */
    private const val NEWS_MS = 20_000L

    /** As Nocte comes back to the front: whether the app that was open fell. */
    suspend fun look(context: Context) {
        val app = context.applicationContext
        if (!Edition.HOME || app.checkSelfPermission(Manifest.permission.DUMP) != PackageManager.PERMISSION_GRANTED) return
        val (name, opened) = AppCatalog.lastOpened(app) ?: return
        val back = System.currentTimeMillis()
        delay(WRITTEN_MS)
        val fell = withContext(Dispatchers.IO) {
            runCatching {
                app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(name, 0, 4)
                    .map { End(it.reason, it.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE, it.timestamp) }
            }.getOrNull()?.let { fell(it, opened, back) } ?: false
        }
        if (!fell) return
        val label = runCatching { app.packageManager.run { getApplicationLabel(getApplicationInfo(name, 0)).toString() } }.getOrNull() ?: return
        Out.i("system: the app that was open closed by itself")
        Notices.offer(app, NoticeRules.fell(name, label, back / 1000))
    }

    /** Whether one of [ends] is a fall of what was on the screen, since it was [opened] and just before Nocte was [back]. Pure, tested. */
    internal fun fell(ends: List<End>, opened: Long, back: Long): Boolean =
        ends.any { it.reason in FALLS && it.seen && it.at >= opened && back - it.at < NEWS_MS }

    private val FALLS = setOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR)
}
