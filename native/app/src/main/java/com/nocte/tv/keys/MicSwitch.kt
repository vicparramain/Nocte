package com.nocte.tv.keys

import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.system.TvShell

/**
 * Whether the remote's microphone is Nocte's (Ajustes › Ajustes de Android): Android gives that button to the TV's assistant before any
 * app hears of it, so Nocte takes the assistant's place, and the button opens it listening (MainActivity's hear). The one before is
 * kept, and comes back with the switch off. Only Android's shell may change it ([TvShell]): NocteOS's alone, elsewhere the switch is
 * not there. The words are still heard by the TV's own speech service, which needs no such place.
 */
object MicSwitch {
    private const val FILE = "mic"
    private const val BEFORE = "before"
    private const val ROLE = "android.app.role.ASSISTANT"
    /** Google's, on every Google TV: what comes back where none was kept. */
    private const val GOOGLE = "com.google.android.katniss"

    fun may(context: Context): Boolean = Edition.HOME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && TvShell.ready(context) &&
        roles(context)?.isRoleAvailable(ROLE) == true

    private fun roles(context: Context): RoleManager? = context.getSystemService(RoleManager::class.java)

    fun on(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && roles(context)?.isRoleHeld(ROLE) == true

    /** Switches it; what is so after. */
    suspend fun set(context: Context, on: Boolean): Boolean {
        if (!may(context) || on == on(context)) return on(context)
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (on) {
            val now = TvShell.use(context, "the TV's assistant") { it.run("cmd role get-role-holders $ROLE") }?.out
            holder(now, context.packageName)?.let { prefs.edit().putString(BEFORE, it).apply() }
            TvShell.does(context, "the remote's microphone to Nocte", "cmd role add-role-holder $ROLE ${context.packageName}")
        } else {
            TvShell.does(context, "the remote's microphone back", "cmd role add-role-holder $ROLE ${prefs.getString(BEFORE, null) ?: GOOGLE}")
        }
        return on(context).also { Out.i("mic: ${if (it) "Nocte's" else "the TV's assistant's"}") }
    }

    /** The assistant there was, of what the shell [said]: a package's name and none of Nocte's [own]. Pure, tested. */
    fun holder(said: String?, own: String): String? =
        said.orEmpty().split(';', ',', '\n').map { it.trim() }.firstOrNull { it != own && NAME.matches(it) }

    private val NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")
}
