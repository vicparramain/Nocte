package com.nocte.tv.update

import org.json.JSONObject

/** Where Nocte's next version stands, as Ajustes › Actualizaciones tells it. */
enum class Phase {
    /** The build reads no releases' repository (none in the computer's .env when it was built): the updater is off. */
    OFF,
    /** Not looked yet. */
    NEVER,
    /** Looked: nothing newer than this version (or no release yet). */
    CURRENT,
    CHECKING,
    DOWNLOADING,
    /** Downloaded and checked: it installs at its moment ([Moment]). */
    READY,
    /** The shared Nocte: Android asks the household before it installs, its own question, from Instalar ahora. */
    ASKING,
    /** The shared Nocte: «Instalar apps desconocidas» is not allowed to it yet, in the TV's own settings. */
    PERMISSION,
    INSTALLING,
    FAILED,
}

/** Why the last step did not get through. */
enum class Failure {
    /** GitHub (or the computer's fake) did not answer as it should. */
    NETWORK,
    /** The release has no APK of this edition. */
    NO_APK,
    /** The release has no SHA-256 of it. */
    NO_SUM,
    /** The download's SHA-256 is not the release's: thrown away. */
    SHA,
    /** The download is not signed as the installed app is: thrown away. */
    SIGNATURE,
    /** The download is not this app, or not the version its release says. */
    PACKAGE,
    /** No room for it. */
    SPACE,
    /** NocteOS: its own adb connection did not get through (or was never allowed). */
    NO_WAY,
    /** Android refused the install. */
    INSTALL,
}

/**
 * What the updater keeps, in the app's files (update/state.json), written whole: the last look, where the next version
 * stands, its notes and file, and what the install found before it began, for the new version to put back ([wasHome],
 * [keys]). Pure (UpdaterTest).
 */
data class UpdateRecord(
    /** When GitHub was last asked (the wall clock), 0 never. */
    val checkedAt: Long = 0L,
    val phase: Phase = Phase.NEVER,
    val failure: Failure? = null,
    /** The newer version found, its notes, its file under update/ and its SHA-256. */
    val version: String? = null,
    val notes: String? = null,
    val apk: String? = null,
    val sha256: String? = null,
    /** When it was ready to install. */
    val readyAt: Long = 0L,
    /** The installs tried for [version]. */
    val tries: Int = 0,
    /**
     * When its install began, and whether NocteOS was the TV's home, its key service on and the computer's grant
     * (WRITE_SECURE_SETTINGS) there then: what the new version puts back should the update have dropped it.
     */
    val installingAt: Long = 0L,
    val wasHome: Boolean = false,
    val keys: Boolean = false,
    val grant: Boolean = false,
    /** NocteOS after its update: the checks still to come (Updater.AFTER_MS), and what each found, for the computer. */
    val after: Int = 0,
    val found: String? = null,
) {
    fun json(): String = JSONObject()
        .put("checkedAt", checkedAt)
        .put("phase", phase.name)
        .put("failure", failure?.name ?: JSONObject.NULL)
        .put("version", version ?: JSONObject.NULL)
        .put("notes", notes ?: JSONObject.NULL)
        .put("apk", apk ?: JSONObject.NULL)
        .put("sha256", sha256 ?: JSONObject.NULL)
        .put("readyAt", readyAt)
        .put("tries", tries)
        .put("installingAt", installingAt)
        .put("wasHome", wasHome)
        .put("keys", keys)
        .put("grant", grant)
        .put("after", after)
        .put("found", found ?: JSONObject.NULL)
        .toString()

    /** Nothing waiting: looked, and this version is the newest (or the look failed before anything came). */
    fun nothingWaiting(at: Long, phase: Phase, failure: Failure? = null) = UpdateRecord(checkedAt = at, phase = phase, failure = failure)

    companion object {
        fun parse(text: String): UpdateRecord {
            val json = JSONObject(text)
            fun string(name: String) = json.optString(name).takeIf { !json.isNull(name) && it.isNotEmpty() }
            return UpdateRecord(
                checkedAt = json.optLong("checkedAt"),
                phase = runCatching { Phase.valueOf(json.optString("phase")) }.getOrDefault(Phase.NEVER),
                failure = string("failure")?.let { name -> Failure.entries.firstOrNull { it.name == name } },
                version = string("version"),
                notes = string("notes"),
                apk = string("apk"),
                sha256 = string("sha256"),
                readyAt = json.optLong("readyAt"),
                tries = json.optInt("tries"),
                installingAt = json.optLong("installingAt"),
                wasHome = json.optBoolean("wasHome"),
                keys = json.optBoolean("keys"),
                grant = json.optBoolean("grant"),
                after = json.optInt("after"),
                found = string("found"),
            )
        }
    }
}

/**
 * Ajustes' view of the updater: the version installed, the last look, where the next one stands (its version, its
 * download's progress in percent, whether its file waits downloaded and checked), why the last step failed, and whether
 * the installed version's notes are known.
 */
data class UpdateView(
    val phase: Phase,
    val installed: String,
    val checkedAt: Long = 0L,
    val version: String? = null,
    val failure: Failure? = null,
    val progress: Int? = null,
    val notes: Boolean = false,
    val waiting: Boolean = false,
)
