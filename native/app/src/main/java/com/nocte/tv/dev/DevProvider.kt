package com.nocte.tv.dev

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import com.nocte.tv.BuildConfig
import com.nocte.tv.Edition
import com.nocte.tv.Out
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.CastKeeper
import com.nocte.tv.services.KodyfinImport
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The computer's way in over adb, for tools/tvspike.py. It answers the shell and root users only
 * (adb's own), so no app on the TV can use it. Its authority is the edition's: com.nocte.os.dev, as below, for
 * NocteOS, com.nocte.tv.dev for the shared Nocte.
 *
 * - `content write --uri content://com.nocte.os.dev/config < config.json`: the Jellyfin config, read
 *   from adb's stdin, so the token is never in a command line or a log;
 * - `content write --uri content://com.nocte.os.dev/import/<name> < <name>`: one of Kodyfin's records
 *   (mylist.json, elsewhere.json, ratings.json, dismissed.json, approw.json) as Kodi stops being
 *   used, for Kodyfin's tools/vesper_import.py ([KodyfinImport]; run on 8 December 2026, gone with Kodi);
 * - `content write --uri content://com.nocte.os.dev/import < export.json`: the household's move ([Move]): everything the
 *   household set that Jellyfin doesn't keep, as the old app's export (or another Nocte's) brings it, from adb's stdin down a
 *   pipe, never a file: taken whole or not at all, then Nocte starts again; `content read --uri .../export` this Nocte's
 *   own, the same way. Either holds the household's sign-ins: the log counts parts alone;
 * - `content call --uri content://com.nocte.os.dev --method <m> [--arg <a>]`: status, home on|off
 *   (the HOME alias), run <plan> (a bench on the screen on show), mark start|stop, clear (the config),
 *   imports (what Nocte holds of Kodyfin's records, counts only), cast status|connect|fix|forget (Cast's
 *   keeper, [com.nocte.tv.apps.CastKeeper]: its state and counts; its first adb connection, which waits up to
 *   90 s for the household's answer on the TV; a look and the ritual now; its key forgotten), music probe|clean
 *   (YouTube Music's pages as the account sees them, read only, kept on the TV for adb pull: [MusicProbe]), tuning
 *   <parts|none> (the bench's switches, [com.nocte.tv.Tuning], taken by the next screen composed), move status|forget
 *   (the last move's outcome in counts, once a move just written is taken; the household's stores forgotten, the move's
 *   undo).
 */
class DevProvider : ContentProvider() {

    /** Kodyfin's records written and not yet taken: "imports" waits for them. */
    private val importing = AtomicInteger()

    /** Where those records are taken, off the main thread. */
    private val importer: Handler by lazy { Handler(HandlerThread("kodyfin-import").apply { start() }.looper) }

    /** The household's move written and not yet taken: "move" waits for it. */
    private val moving = AtomicInteger()

    /** Where the move is read and taken, off the main thread. */
    private val mover: Handler by lazy { Handler(HandlerThread("nocte-move").apply { start() }.looper) }

    override fun onCreate(): Boolean = true

    private fun requireShell() {
        val uid = Binder.getCallingUid()
        if (uid != Process.SHELL_UID && uid != Process.ROOT_UID) {
            throw SecurityException("Nocte's dev provider answers adb only")
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        requireShell()
        val context = context ?: throw FileNotFoundException("no context")
        val segments = uri.pathSegments
        if (segments.size == 2 && segments[0] == "import" && mode.contains('w')) return importFile(context, segments[1])
        if (segments == listOf(IMPORT) && mode.contains('w')) return moveIn(context)
        if (segments == listOf(EXPORT) && mode == "r") return moveOut(context)
        if (uri.lastPathSegment != "config" || !mode.contains('w')) throw FileNotFoundException("config only, written")
        val target = ConfigStore.file(context)
        val incoming = File(target.parentFile, target.name + ".new")
        // Taken only once whole and valid: a broken write leaves the old config in place
        return ParcelFileDescriptor.open(incoming, WRITE, Handler(Looper.getMainLooper())) { error ->
            val text = runCatching { incoming.readText() }.getOrDefault("")
            val config = Config.parse(text)
            if (error == null && config != null && incoming.renameTo(target)) {
                Out.i("config: received (${config.masked}, client ${config.client})")
            } else {
                incoming.delete()
                Out.w("config: refused (incomplete or not JSON)")
            }
        }
    }

    /**
     * One of Kodyfin's records, written whole before it is taken, as the config is: a write cut short, or a
     * file not in Kodyfin's format, changes nothing ([KodyfinImport.receive]). The log counts its entries.
     */
    private fun importFile(context: android.content.Context, name: String): ParcelFileDescriptor {
        if (name !in KodyfinImport.NAMES) throw FileNotFoundException("not one of Kodyfin's records")
        val incoming = KodyfinImport.incoming(context, name)
        importing.incrementAndGet()
        return try {
            ParcelFileDescriptor.open(incoming, WRITE, importer) { error ->
                try {
                    val outcome = if (error == null) KodyfinImport.receive(context, name, incoming)
                        else KodyfinImport.brokenOff(context, name, incoming)
                    Out.i("kodyfin import: $outcome")
                } finally {
                    importing.decrementAndGet()
                }
            }
        } catch (failed: Exception) {
            importing.decrementAndGet()
            throw failed
        }
    }

    /**
     * The household's move coming in ([Move.receive]): the shell's `content write` writes the export down a pipe whose
     * other end is read here to its close, in memory alone. A pipe closed before the end (adb cut, the shell stopped)
     * says so as it closes ([ParcelFileDescriptor.checkError]), and nothing is taken.
     */
    private fun moveIn(context: android.content.Context): ParcelFileDescriptor {
        val (read, write) = ParcelFileDescriptor.createReliablePipe()
        moving.incrementAndGet()
        try {
            mover.post {
                try {
                    val bytes = readWhole(read)
                    when {
                        bytes == null -> Move.cutShort(context, "longer than any household's stores")
                        !closedWell(read) -> Move.cutShort(context, "cut short")
                        else -> Move.receive(context, bytes)
                    }
                } catch (e: java.io.IOException) {
                    Move.cutShort(context, "cut short (${e.javaClass.simpleName})")
                } finally {
                    runCatching { read.close() }
                    moving.decrementAndGet()
                }
            }
        } catch (failed: Exception) {
            moving.decrementAndGet()
            throw failed
        }
        return write
    }

    /** All the pipe brings to its end; null past [Move.MOST_BYTES]. */
    private fun readWhole(read: ParcelFileDescriptor): ByteArray? {
        val input = java.io.FileInputStream(read.fileDescriptor)
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) return out.toByteArray()
            out.write(chunk, 0, n)
            if (out.size() > Move.MOST_BYTES) return null
        }
    }

    /** Whether the writer closed its end as it meant to: a writer that died, or closed it with an error, did not. */
    private fun closedWell(read: ParcelFileDescriptor): Boolean = try {
        read.checkError()
        true
    } catch (e: java.io.IOException) {
        false
    }

    /** This Nocte's own stores as one JSON ([Move.export]), down a pipe the shell's `content read` reads to its end. */
    private fun moveOut(context: android.content.Context): ParcelFileDescriptor {
        val made = Move.export(Move.OnDevice(context), context.packageName, BuildConfig.FLAVOR)
        val (read, write) = ParcelFileDescriptor.createPipe()
        Thread({
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(write).use { it.write(made.bytes) }
                Out.i("move: the export read ($made)")
            } catch (e: java.io.IOException) {
                Out.w("move: the export not read to its end (${e.javaClass.simpleName})")
            }
        }, "nocte-move-out").apply { isDaemon = true }.start()
        return read
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        requireShell()
        val context = context ?: return Bundle()
        val app = NocteApp.of(context)
        val out = Bundle()
        when (method) {
            "status" -> {
                val config = ConfigStore.load(context)
                out.putBoolean("configured", config != null)
                // The wizard's Ahora no: Inicio with the apps alone (setup/AppsOnly)
                out.putBoolean("apps_only", com.nocte.tv.setup.AppsOnly.load(context))
                out.putString("client", config?.client ?: "")
                // The shared Nocte has no HomeAlias nor KeyService (Edition.HOME): asked of Android, a missing
                // component throws
                out.putBoolean("home", Edition.HOME && homeEnabled(context.packageManager, context.packageName))
                out.putBoolean("keys", Edition.HOME && keysEnabled(context))
                out.putString("edition", BuildConfig.FLAVOR)
                out.putBoolean("screen", app.bench.host != null)
                out.putBoolean("dryrun", DryRun.on)
                out.putBoolean("trakt", app.trakt.session.connected())
                // Buscar subtítulos shows with OpenSubtitles' key (subs/); yes or no, never the key
                out.putBoolean("opensubtitles", config?.openSubtitlesKey != null)
                // Ponme al día, Elegidas para ti and the themed rows show with Gemini's key; TMDb's brings the services'
                // titles: yes or no, never a key
                out.putBoolean("gemini", config?.geminiKey != null)
                out.putBoolean("tmdb", config?.tmdbKey != null)
            }
            "home" -> if (Edition.HOME) {
                val on = arg == "on"
                val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                context.packageManager.setComponentEnabledSetting(
                    ComponentName(context.packageName, HOME_ALIAS), state, PackageManager.DONT_KILL_APP,
                )
                out.putBoolean("home", homeEnabled(context.packageManager, context.packageName))
                Out.i("home alias: ${if (on) "on" else "off"}")
            } else out.putString("error", "this Nocte is never the TV's home")
            "run" -> out.putString("run", onMain { app.bench.host?.run(arg.orEmpty())?.let { if (it) "started" else "busy" } ?: "no screen" })
            "mark" -> out.putString("mark", onMain { app.bench.host?.mark(arg.orEmpty()) ?: "no screen" })
            // As a first start: no config, and the wizard's Ahora no forgotten (setup/AppsOnly), so the wizard shows again
            "clear" -> out.putBoolean("cleared", ConfigStore.clear(context).also { com.nocte.tv.setup.AppsOnly.end(context) })
            // The PC's emulator: "on" keeps every write to Jellyfin here (DryRun), "off" lets them go again
            "dryrun" -> {
                if (arg == "on" || arg == "off") DryRun.set(context, arg == "on")
                out.putBoolean("dryrun", DryRun.on)
                Out.i("dry run: ${if (DryRun.on) "on" else "off"}")
            }
            // The bench's switches (com.nocte.tv.Tuning): as they are, or as [arg] sets them ("none": all on). A screen takes
            // them as it is next composed, so no restart of the one on show (a restart's recomposition once met a fault in
            // ART's collector on the TV, 14 December 2026)
            "tuning" -> {
                if (arg != null) com.nocte.tv.Tuning.take(if (arg == "none") "" else arg)
                out.putString("off", com.nocte.tv.Tuning.off.sorted().joinToString(","))
            }
            // Cast's keeper and the soundbar are NocteOS's alone (Edition)
            "cast" -> if (Edition.HOME) out.putAll(CastKeeper.call(context, arg.orEmpty())) else out.putString("error", "not in this edition")
            // Nocte's updates through GitHub (update/Updater.kt): states and versions, never the repository; a fake release
            // server on the computer for the emulator's tests
            "updates" -> out.putAll(com.nocte.tv.update.Updater.call(context, arg.orEmpty()))
            // The last failure Nocte got up from (Rescue.kt); "crash" fails on purpose
            "rescue" -> out.putString("rescue", com.nocte.tv.Rescue.call(context, arg.orEmpty()))
            // The soundbar, for the TV's checks (spike.md: Sonos): states and counts, never the speaker's address or name
            "sonos" -> if (Edition.SOUNDBAR) out.putAll(app.soundbar.call(arg.orEmpty())) else out.putString("error", "not in this edition")
            // YouTube Music's pages as the account sees them, for the PC to study: sizes alone here, the pages on the TV
            "music" -> out.putAll(MusicProbe.call(context, arg.orEmpty()))
            // Trakt, for the TV's checks (spike.md: Trakt): what is kept, as counts and yes or no alone, never a name or a
            // token; "look" asks for the look at once
            "trakt" -> {
                val trakt = app.trakt
                if (arg == "look") {
                    trakt.start()
                    trakt.nudges.trySend(Unit)
                }
                for ((key, value) in trakt.counts()) out.putString(key, value)
            }
            "imports" -> {
                // A record adb has just written is taken a moment after it closes: wait for it first
                val until = SystemClock.uptimeMillis() + IMPORT_WAIT_MS
                while (importing.get() > 0 && SystemClock.uptimeMillis() < until) Thread.sleep(50)
                out.putInt("pending", importing.get())
                for ((key, value) in KodyfinImport.counts(context)) {
                    when (value) {
                        is Int -> out.putInt(key, value)
                        is Long -> out.putLong(key, value)
                        else -> out.putString(key, value.toString())
                    }
                }
            }
            // The household's move (Move): the last outcome, once one just written is taken; or its undo
            "move" -> when (arg) {
                null, "", "status" -> {
                    val until = SystemClock.uptimeMillis() + MOVE_WAIT_MS
                    while (moving.get() > 0 && SystemClock.uptimeMillis() < until) Thread.sleep(50)
                    out.putInt("pending", moving.get())
                    out.putAll(Move.status(context))
                }
                "forget" -> out.putAll(Move.forget(context))
                else -> out.putString("error", "move status|forget")
            }
            else -> out.putString("error", "unknown method $method")
        }
        return out
    }

    /** Runs [block] on the main thread and waits for its answer (benches and screens live there). */
    private fun onMain(block: () -> String): String {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        var answer = "timeout"
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            answer = runCatching(block).getOrElse { "error ${it.javaClass.simpleName}" }
            done.countDown()
        }
        done.await(5, TimeUnit.SECONDS)
        return answer
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?,
                       sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        const val HOME_ALIAS = "com.nocte.tv.HomeAlias"
        private val WRITE = ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or
            ParcelFileDescriptor.MODE_TRUNCATE
        private const val IMPORT_WAIT_MS = 5000L
        /** The household's move: its export in (Move) and this Nocte's own out. */
        private const val IMPORT = "import"
        private const val EXPORT = "export"
        /** A move's export, a few megabytes, is taken in seconds: "move" waits this long for it. */
        private const val MOVE_WAIT_MS = 30_000L

        fun homeEnabled(pm: PackageManager, pkg: String): Boolean =
            pm.getComponentEnabledSetting(ComponentName(pkg, HOME_ALIAS)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED

        /** Whether this edition's own KeyService is on: another app's of the same name (the old app's, beside NocteOS
         *  while the household moves) is not. */
        fun keysEnabled(context: android.content.Context): Boolean =
            com.nocte.tv.apps.SecureSettings.hasService(context, com.nocte.tv.apps.SecureSettings.keyService(context))
    }
}
