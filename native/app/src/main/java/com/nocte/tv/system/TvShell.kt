package com.nocte.tv.system

import android.content.Context
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.apps.AdbShell
import com.nocte.tv.apps.CastKeeper
import kotlinx.coroutines.CancellationException

/**
 * What only Android's shell may do on the TV, over Nocte's own adb ([CastKeeper.lend]): the household never goes to Android's
 * settings for it (docs/spike.md: Android invisible). NocteOS's alone, and only once the TV trusts Nocte's key ([ready]): what
 * needs it is not shown before. Each use is one the household asked for, but [TvGrants].
 */
object TvShell {
    fun ready(context: Context): Boolean = Edition.HOME && CastKeeper.lends(context)

    /** [work] over a connection of its own; null where none got through. Off the main thread. */
    suspend fun <W> use(context: Context, what: String, work: (AdbShell) -> W): W? {
        if (!ready(context)) return null
        return try {
            CastKeeper.lend(context, work)?.work.also { if (it == null) Out.w("system: $what: no way in") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Out.w("system: $what failed (${e.javaClass.simpleName})")
            null
        }
    }

    /** One [command], [what] it is for the log; whether Android did it: its exit code, and its [says] where it answers with one. */
    suspend fun does(context: Context, what: String, command: String, says: String? = null): Boolean {
        val answer = use(context, what) { it.run(command) }
        val done = answer != null && answer.ok && (says == null || says in answer.out)
        Out.i("system: $what ${if (done) "done" else "not done"}")
        return done
    }

    /** The TV started again. The connection goes with it, so its answer says nothing. */
    suspend fun restart(context: Context) {
        does(context, "the TV's restart", "svc power reboot")
    }
}
