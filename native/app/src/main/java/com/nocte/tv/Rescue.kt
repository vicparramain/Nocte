package com.nocte.tv

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.annotation.RequiresApi
import java.util.UUID
import kotlin.system.exitProcess

/**
 * Nocte gets up by itself (roadmap.md, 7.6). When it fails while it shows, it starts again at once on the page the household
 * was on, without Android's «se ha detenido»; failing again soon, it starts on Inicio, in case the page was the reason; a
 * third time, it is Android's to say, never a loop. A failure nobody sees (a background service's) ends quietly. What no
 * handler hears (a game's core, a video decoder, a screen that no longer answered) Android tells at the next start, and the
 * page comes back too. What plays never starts by itself: it waits in Sigue donde estabas.
 */
object Rescue {
    private const val FILE = "rescue"
    private const val AT = "at"
    private const val FAILED = "failed"
    private const val HOW = "how"

    /** Failures this near one another are the same trouble. */
    private const val SOON_MS = 2 * 60_000L
    /** A start this long after a failure is no return from it: the household came back by itself, to Inicio. */
    private const val RETURN_MS = 60_000L
    /** The lines of a failure kept for the computer (dev/DevProvider's rescue): the places in the code, never its words. */
    private const val LINES = 8

    /** Where to start after a failure. */
    enum class Next { THERE, HOME, ANDROID }

    /** The page kept: a place of the dock, and the title's page open over it. */
    data class At(val place: String?, val title: UUID?) {
        fun written(): String = "${place.orEmpty()}|${title ?: ""}"

        companion object {
            fun read(text: String?): At? {
                val (place, title) = text?.split('|')?.takeIf { it.size == 2 } ?: return null
                val id = runCatching { UUID.fromString(title) }.getOrNull()
                return if (place.isEmpty() && id == null) null else At(place.ifEmpty { null }, id)
            }
        }
    }

    /** What to do at [now], [failed] being when it failed, this time included. */
    fun next(failed: List<Long>, now: Long): Next = when (recent(failed, now).size) {
        0, 1 -> Next.THERE
        2 -> Next.HOME
        else -> Next.ANDROID
    }

    /** How and when Android says the app's last run ended. */
    private class End(val reason: Int, val at: Long)

    @RequiresApi(Build.VERSION_CODES.R)
    private fun lastEnd(context: Context): End? = runCatching {
        context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName, 0, 4)
            .firstOrNull { it.processName == context.packageName }?.let { End(it.reason, it.timestamp) }
    }.getOrNull()

    /** The failures of the same trouble as one at [now]. */
    fun recent(failed: List<Long>, now: Long): List<Long> = failed.filter { now - it in 0..SOON_MS }

    /** Whether Android's [reason] for the last run's end is a failure its handler never heard. */
    fun unheard(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH_NATIVE || reason == ApplicationExitInfo.REASON_ANR

    /** Nocte shows (MainActivity's onStart and onStop). */
    @Volatile
    var showing = false

    private var kept: String? = null

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun failures(context: Context): List<Long> =
        prefs(context).getString(FAILED, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }

    /** From the app's start: a failure nobody else handles comes here before Android hears it (logcat has it already). */
    fun watch(app: Context) {
        val android = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            val next = runCatching { fail(app, failure) }.getOrDefault(Next.ANDROID)
            if (next == Next.ANDROID) {
                android?.uncaughtException(thread, failure)
            } else {
                if (showing) runCatching { app.startActivity(again(app)) }
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    private fun fail(app: Context, failure: Throwable): Next {
        val now = System.currentTimeMillis()
        val failed = recent(failures(app), now) + now
        // Written before the process ends (commit, not apply)
        prefs(app).edit().putString(FAILED, failed.joinToString(",")).putString(HOW, said(failure)).commit()
        return next(failed, now)
    }

    /** A failure as it may be kept: its kinds and where in the code, never its message (it may hold an address or a title). */
    fun said(failure: Throwable): String = generateSequence(failure) { it.cause }.take(3).joinToString("\n") { one ->
        (listOf(one.javaClass.name) + one.stackTrace.take(LINES).map { "  ${it.className}.${it.methodName}:${it.lineNumber}" })
            .joinToString("\n")
    }

    /** Nocte's start again: as the TV's home where it is (its own task), else as an app. */
    private fun again(app: Context): Intent {
        val home = Edition.HOME && com.nocte.tv.dev.DevProvider.homeEnabled(app.packageManager, app.packageName)
        val intent = if (home) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(app.packageName)
            else Intent(app, MainActivity::class.java)
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }

    /** The page on the screen now, kept for a start after a failure; null on Inicio. */
    fun at(context: Context, page: At?) {
        val text = page?.written()
        if (text == kept) return
        kept = text
        prefs(context).edit().putString(AT, text).apply()
    }

    /**
     * The page to come back to: the one kept, when the last run ended by a failure a moment ago. Asked once as Nocte's screen is
     * made; what was kept is let go, so that a later start is Inicio's.
     */
    fun back(context: Context): At? {
        val now = System.currentTimeMillis()
        val page = At.read(prefs(context).getString(AT, null))
        prefs(context).edit().remove(AT).apply()
        var failed = failures(context)
        // Android tells how an app's last run ended from Android 11 on; before, the failures Nocte heard itself are the ones kept
        val last = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) lastEnd(context) else null
        if (last != null && unheard(last.reason) && last.at !in failed) {
            failed = recent(failed, last.at) + last.at
            prefs(context).edit().putString(FAILED, failed.joinToString(",")).putString(HOW, "Android: ${last.reason}").apply()
        }
        val ended = failed.maxOrNull() ?: return null
        if (now - ended !in 0..RETURN_MS) return null
        val next = next(failed, ended)
        Out.i("rescue: up again after a failure ($next${if (page == null) ", from Inicio" else ""})")
        return page.takeIf { next == Next.THERE }
    }

    /** For the computer: how many failures are kept and how the last one was; "crash" fails on purpose, to see it get up. */
    fun call(context: Context, arg: String): String {
        if (arg == "crash") {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ error("rescue: on purpose") }, 500)
            return "failing in half a second"
        }
        val how = prefs(context).getString(HOW, null) ?: return "no failure kept"
        return "last ${(System.currentTimeMillis() - (failures(context).maxOrNull() ?: 0L)) / 60_000} min ago\n$how"
    }
}
