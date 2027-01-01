package com.nocte.tv.update

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import com.nocte.tv.BuildConfig
import com.nocte.tv.Edition
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.apps.CastKeeper
import com.nocte.tv.apps.HomeCheck
import com.nocte.tv.apps.SecureSettings
import com.nocte.tv.dev.DevProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.LocalDateTime

/**
 * Nocte's updates through GitHub, both editions (native/docs/roadmap.md, step 2; spike.md: Nocte: updates through
 * GitHub). Once a day ([UpdateJobs]) it asks GitHub's API for the latest release of the releases' repository
 * (BuildConfig.RELEASES_REPO, from the computer's .env: without one the updater is off), compares its version with this
 * one's, and downloads its edition's APK in the background: its SHA-256 must be the release's (SHA256SUMS, and GitHub's own
 * digest where it gives one), and the APK must be this app, the version its release says, signed as the installed app is.
 *
 * It installs only while nobody uses the TV ([Moment]): its screen asleep, nothing playing, best at night, never mid-film.
 * NocteOS installs silently through its own adb connection (Cast's keeper's, apps/CastKeeper.lend), which the household
 * allowed once; Android ends NocteOS's process as it replaces it, and the new version, as it starts ([start]), puts back
 * what the update may have dropped: Android's home and its key service ([afterCheck]). The shared Nocte installs through
 * Android's installer ([SessionInstall]), asking for no action of the household (Android 12's self-update): where Android
 * asks all the same, it asks, when the household says Instalar ahora (Ajustes › Actualizaciones, or Inicio's notice). Before
 * Android 12 it always asks, so a version waits for the household as soon as it is downloaded ([waitsFor]).
 *
 * The new version tells its release's notes once (Novedades, [novedades]); Ajustes opens them again. What the updater
 * knows lives in the app's files (update/), written whole. The log says versions, states and counts, never the repository,
 * an address or a token (it has none: it asks as nobody, [UpdateGuard]).
 */
object Updater {
    enum class Why { DAILY, HOUSEHOLD, COMPUTER }

    private const val DIR = "update"
    private const val STATE = "state.json"
    private const val NOTES = "notes"
    private const val NOVEDADES = "novedades"
    private const val ASKED = "asked"
    private const val FAKE = "fake-server"
    /** The repository's path while the computer's fake server stands in for a build that reads none. */
    private const val FAKE_REPO = "fake/releases"
    const val USER_AGENT = "Nocte (Android TV)"
    /** A look this recent is the day's: the daily job asks no more often, whatever wakes it. */
    const val DAY_MS = 20 * 3_600_000L
    /** A look that found no answer is tried again this much later. */
    const val RETRY_MS = 3 * 3_600_000L
    /** Installs tried for one version by themselves; past them only the household's Instalar ahora tries again. */
    const val MAX_TRIES = 3
    /** An install begun this long ago with this version still in place did not happen. */
    private const val LOST_MS = 15 * 60_000L
    /** Room left free besides the download: Android copies the APK again as it installs. */
    private const val SPARE_BYTES = 256L * 1024 * 1024
    /** The largest APK and SHA256SUMS taken. */
    private const val MOST_APK = 400L * 1024 * 1024
    private const val MOST_SUMS = 64 * 1024
    /** NocteOS after its update: Android's home and its key service looked at so long after it starts, three times. */
    val AFTER_MS = listOf(2_000L, 20_000L, 180_000L)
    /** Android's question for the shared Nocte shows only this soon after the household's Instalar ahora. */
    private const val HOUSEHOLD_MS = 120_000L
    /** Where an update waits for Android's question to the household (the shared Nocte). */
    private val HOUSEHOLDS = setOf(Phase.ASKING, Phase.PERMISSION)
    /** A version downloaded and checked: kept, whatever its install's fate so far. */
    private val KEEPS = setOf(Phase.READY, Phase.ASKING, Phase.PERMISSION, Phase.FAILED)

    private val installed: Version? = Version.parse(BuildConfig.VERSION_NAME)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val state = MutableStateFlow(UpdateView(Phase.NEVER, BuildConfig.VERSION_NAME))
    private val pending = MutableStateFlow<String?>(null)
    private val waiting = MutableStateFlow<String?>(null)
    @Volatile private var started = false
    @Volatile private var householdAt = 0L
    /** The installer's sessions the updater abandoned itself (Android asked, and nobody had asked for the install). */
    private val abandoned = java.util.Collections.synchronizedSet(mutableSetOf<Int>())
    /** The PC's shots: the notes a stand-in shows, with no file behind them; the view kept as the stand-in set it. */
    @Volatile private var notesStandIn: String? = null
    @Volatile private var standing = false

    /** Ajustes › Actualizaciones. */
    val view: StateFlow<UpdateView> = state.asStateFlow()

    /** The version whose notes Novedades tells once, from its first start after its update until the household saw them. */
    val novedades: StateFlow<String?> = pending.asStateFlow()

    /** The shared Nocte: the version that waits for the household's OK (Android asks), until its notice was seen once. */
    val asking: StateFlow<String?> = waiting.asStateFlow()

    // ----- the start -------------------------------------------------------------------------------------------------

    /**
     * Nocte's process started (NocteApp), whatever started it: a version that came by the updater is taken in (its notes
     * for Novedades, its files gone, NocteOS's checks after it), and the jobs are scheduled.
     */
    fun start(context: Context) {
        val app = context.applicationContext
        if (started) return
        started = true
        scope.launch {
            try {
                lock.withLock {
                    arrival(app)
                    allowedSince(app, load(app))
                }
                pending.value = File(dir(app), NOVEDADES).takeIf { it.isFile }?.readText()?.trim()
                    ?.takeIf { it == BuildConfig.VERSION_NAME }
                publish(app)
                UpdateJobs.schedule(app, on = repo(app) != null, soon = soonDue(load(app)))
                if (Deliveries.start(app)) UpdateJobs.soon(app, Deliveries.SOON_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("updates: start", e)
            }
        }
    }

    /** What the last start found: this version came by the updater, or one it waited for is already here. */
    private fun arrival(app: Context) {
        val record = load(app)
        val installed = installed ?: return
        val version = Version.parse(record.version) ?: return
        when {
            record.phase == Phase.INSTALLING && version == installed -> {
                record.notes?.takeIf { it.isNotBlank() }?.let { keepNotes(app, installed, it) }
                File(dir(app), NOVEDADES).writeText(installed.name)
                clearFiles(app)
                save(app, UpdateRecord(checkedAt = record.checkedAt, phase = Phase.CURRENT, installingAt = record.installingAt,
                    wasHome = record.wasHome, keys = record.keys, grant = record.grant))
                Out.i("updates: ${installed.name} arrived (try ${record.tries})")
                if (Edition.OS) UpdateJobs.after(app, AFTER_MS[0])
            }
            // The computer installed it, or a newer one: nothing waits any more
            version <= installed -> {
                clearFiles(app)
                save(app, UpdateRecord(checkedAt = record.checkedAt, phase = Phase.CURRENT))
            }
            record.phase == Phase.INSTALLING && System.currentTimeMillis() - record.installingAt > LOST_MS -> {
                save(app, record.copy(phase = if (record.tries >= MAX_TRIES) Phase.FAILED else Phase.READY, failure = Failure.INSTALL))
                Out.w("updates: the install of ${record.version} did not happen (try ${record.tries})")
                if (record.tries < MAX_TRIES) UpdateJobs.install(app, Moment.AGAIN_MS)
            }
            record.phase == Phase.READY -> UpdateJobs.install(app, 0L)
        }
    }

    /** A first look soon after a fresh install, and after a look that found no answer. */
    private fun soonDue(record: UpdateRecord): Boolean =
        record.checkedAt == 0L || record.failure == Failure.NETWORK || System.currentTimeMillis() - record.checkedAt > 26 * 3_600_000L

    // ----- the look --------------------------------------------------------------------------------------------------

    /** GitHub asked for the latest release, its APK downloaded and checked when it is newer: where it stands after. */
    suspend fun check(context: Context, why: Why): Phase {
        val app = context.applicationContext
        val repo = repo(app) ?: return Phase.OFF.also { publish(app) }
        return lock.withLock {
            val start = allowedSince(app, load(app))
            val recent = System.currentTimeMillis() - start.checkedAt < DAY_MS && start.failure != Failure.NETWORK
            if (start.phase == Phase.INSTALLING || (why == Why.DAILY && recent)) return@withLock start.phase
            publish(app, start, Phase.CHECKING)
            val next = withContext(Dispatchers.IO) {
                try {
                    look(app, repo, start, fake(app))
                } catch (e: IOException) {
                    // Its words without an address: a release's links carry the repository's owner
                    val words = e.message?.replace(Regex("""[A-Za-z][A-Za-z0-9+.-]*://\S*"""), "<url>")?.take(120)
                    Out.i("updates: no answer (${e.javaClass.simpleName}${words?.let { ": $it" } ?: ""})")
                    start.copy(checkedAt = System.currentTimeMillis(), phase = Phase.FAILED, failure = Failure.NETWORK)
                }
            }
            save(app, next)
            publish(app, next)
            when {
                next.phase == Phase.READY -> UpdateJobs.install(app, 0L)
                next.failure == Failure.NETWORK -> UpdateJobs.soon(app, RETRY_MS)
            }
            next.phase
        }
    }

    private fun look(app: Context, repo: String, start: UpdateRecord, fake: HttpUrl?): UpdateRecord {
        val now = System.currentTimeMillis()
        val installed = installed ?: return start.nothingWaiting(now, Phase.CURRENT)
        val client = UpdateGuard.client(NocteApp.of(app).http, fake)
        val base = fake?.toString()?.trimEnd('/') ?: UpdateGuard.API
        val latest = Request.Builder().url("$base/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", USER_AGENT)
            .build()
        val release = client.newCall(latest).execute().use { response ->
            when {
                // No release yet
                response.code == 404 -> null
                !response.isSuccessful -> throw IOException("latest release: HTTP ${response.code}")
                else -> Release.parse(response.body?.string() ?: throw IOException("latest release: no body"))
            }
        }
        if (release == null) {
            clearFiles(app)
            Out.i("updates: no release yet")
            return start.nothingWaiting(now, Phase.CURRENT)
        }
        if (release.version == installed && release.notes.isNotBlank()) keepNotes(app, installed, release.notes)
        if (release.version <= installed) {
            clearFiles(app)
            Out.i("updates: ${installed.name} is the newest (the latest release is ${release.version.name})")
            return start.nothingWaiting(now, Phase.CURRENT)
        }
        val name = release.version.name
        val kept = start.apk?.let { File(dir(app), it) }
        if (start.version == name && kept != null && kept.isFile && start.phase in KEEPS) {
            return start.copy(checkedAt = now, notes = release.notes)
        }
        clearFiles(app)
        fun failed(failure: Failure): UpdateRecord {
            Out.w("updates: $name not taken (${failure.name.lowercase()})")
            return UpdateRecord(checkedAt = now, phase = Phase.FAILED, failure = failure, version = name, notes = release.notes)
        }
        val asset = release.apk(Edition.OS) ?: return failed(Failure.NO_APK)
        if (asset.size > MOST_APK) return failed(Failure.PACKAGE)
        val listed = release.sums?.let { sums -> Release.sums(text(client, sums.url))[asset.name] }
        val github = asset.digest
        if (listed != null && github != null && listed != github) return failed(Failure.SHA)
        val expected = listed ?: github ?: return failed(Failure.NO_SUM)
        if (dir(app).usableSpace < asset.size.coerceAtLeast(0L) + SPARE_BYTES) return failed(Failure.SPACE)
        val waitingRecord = start.copy(version = name)
        publish(app, waitingRecord, Phase.DOWNLOADING, 0)
        val file = download(app, client, asset, expected, waitingRecord) ?: return failed(Failure.SHA)
        val wrong = verify(app, file, release.version)
        if (wrong != null) {
            file.delete()
            return failed(wrong)
        }
        Out.i("updates: $name downloaded and checked (${file.length() / 1_048_576} MB), ready")
        return UpdateRecord(checkedAt = now, phase = waitsFor(app), version = name, notes = release.notes, apk = file.name,
            sha256 = expected, readyAt = now)
    }

    /** A short text file of the release (SHA256SUMS). */
    private fun text(client: OkHttpClient, url: String): String = String(bytes(client, url, MOST_SUMS), Charsets.UTF_8)

    /** A small file of a release, [most] bytes at most. */
    internal fun bytes(client: OkHttpClient, url: String, most: Int): ByteArray {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("a small file: HTTP ${response.code}")
            val body = response.body ?: throw IOException("a small file: no body")
            body.byteStream().use { atMost(it, most) }
        }
    }

    private fun atMost(input: InputStream, most: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > most) throw IOException("too long")
        }
        return out.toByteArray()
    }

    /** The APK into update/, its SHA-256 counted as it comes; null (and nothing kept) when it is not [expected]. */
    private fun download(app: Context, client: OkHttpClient, asset: Release.Asset, expected: String, record: UpdateRecord): File? {
        val part = File(dir(app), asset.name + ".part")
        val target = File(dir(app), asset.name)
        val digest = MessageDigest.getInstance("SHA-256")
        val request = Request.Builder().url(asset.url).header("User-Agent", USER_AGENT)
            .header("Accept", "application/octet-stream").build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("download: HTTP ${response.code}")
                val body = response.body ?: throw IOException("download: no body")
                val total = body.contentLength().takeIf { it > 0 } ?: asset.size
                var done = 0L
                var shown = -1
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            done += read
                            if (done > MOST_APK) throw IOException("download: too big")
                            val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1
                            if (percent != shown) {
                                shown = percent
                                publish(app, record, Phase.DOWNLOADING, percent.takeIf { it >= 0 })
                            }
                        }
                        output.fd.sync()
                    }
                }
            }
        } catch (e: IOException) {
            part.delete()
            throw e
        }
        if (hex(digest.digest()) != expected) {
            part.delete()
            Out.w("updates: the download's SHA-256 is not the release's: thrown away")
            return null
        }
        target.delete()
        if (!part.renameTo(target)) throw IOException("download: not moved into place")
        return target
    }

    /** Null when [file] is this app at [version], signed as the installed app is; else why not. */
    private fun verify(app: Context, file: File, version: Version): Failure? {
        val pm = app.packageManager
        // Android 9 and 10 read a file's signers only where the old flag asks for them too
        @Suppress("DEPRECATION")
        val signers = PackageManager.GET_SIGNING_CERTIFICATES or
            (if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) PackageManager.GET_SIGNATURES else 0)
        val apk = pm.getPackageArchiveInfo(file.path, signers) ?: return Failure.PACKAGE
        if (apk.packageName != app.packageName || apk.longVersionCode != version.code || apk.versionName != version.name) {
            return Failure.PACKAGE
        }
        val mine = pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        return if (Signers.alike(Signers.current(mine.signingInfo), Signers.proven(apk.signingInfo))) null else Failure.SIGNATURE
    }

    // ----- the install -----------------------------------------------------------------------------------------------

    /**
     * The version downloaded installed, at its moment ([Moment]: the daily job's and the computer's; the household's
     * Instalar ahora is its own moment). Its outcome as a word for the computer and the log.
     */
    suspend fun install(context: Context, why: Why): String {
        val app = context.applicationContext
        if (repo(app) == null) return "off"
        if (why == Why.HOUSEHOLD) householdAt = SystemClock.elapsedRealtime()
        return lock.withLock { installNow(app, why) }
    }

    private suspend fun installNow(app: Context, why: Why): String {
        val record = load(app)
        val mayTry = record.phase == Phase.READY || (why != Why.DAILY && record.phase in KEEPS)
        val file = record.apk?.let { File(dir(app), it) }
        if (!mayTry || file == null || !file.isFile || record.version == null) return "nothing"
        if (why != Why.HOUSEHOLD) {
            val plan = Moment.plan(LocalDateTime.now(), System.currentTimeMillis() - record.readyAt, Moment.nobody(app),
                anyHour = why == Why.COMPUTER)
            if (!plan.now) {
                if (why == Why.DAILY) UpdateJobs.install(app, plan.laterMs)
                Out.i("updates: ${record.version} waits for its moment (${plan.laterMs / 60_000} min)")
                return "later"
            }
        }
        if (why == Why.DAILY && record.tries >= MAX_TRIES) {
            save(app, record.copy(phase = Phase.FAILED, failure = Failure.INSTALL))
            publish(app)
            return "failed"
        }
        if (withContext(Dispatchers.IO) { sha256(file) } != record.sha256) {
            file.delete()
            val next = record.copy(phase = Phase.FAILED, failure = Failure.SHA, apk = null)
            save(app, next)
            publish(app, next)
            Out.w("updates: ${record.version}'s file changed since its check: thrown away")
            return "sha"
        }
        return if (Edition.OS) installByAdb(app, record, file, why) else installBySession(app, record, file, why)
    }

    /**
     * NocteOS: the APK streamed to Android's package manager over Nocte's own adb (Cast's keeper's way in, under its
     * lock), after one more look at what plays, by the shell this time (a film in another app). Android ends this process
     * as it replaces the app: what comes back here is a refusal, or a connection that did not get through.
     */
    private suspend fun installByAdb(app: Context, record: UpdateRecord, file: File, why: Why): String {
        val tries = record.tries + 1
        val before = record.copy(phase = Phase.INSTALLING, failure = null, tries = tries, installingAt = System.currentTimeMillis(),
            wasHome = HomeCheck.state(app).home, keys = SecureSettings.hasService(app, SecureSettings.keyService(app)),
            grant = SecureSettings.mayWrite(app), after = 0, found = null)
        save(app, before)
        publish(app, before)
        Out.i("updates: installing ${record.version} by Nocte's own adb (try $tries)")
        val run = CastKeeper.lend(app) { shell ->
            val playing = why != Why.HOUSEHOLD &&
                Moment.playingByShell(shell.run(Moment.SESSIONS).out, shell.run(Moment.PLAYERS).out)
            if (playing) null else shell.install(file)
        }
        val result = run?.work
        val (next, word) = when {
            run == null -> record.copy(phase = Phase.FAILED, failure = Failure.NO_WAY, tries = tries) to "no_way"
            run.via == null -> record.copy(phase = Phase.READY, failure = Failure.NO_WAY, tries = tries) to
                ("no_way_" + (run.failure?.name?.lowercase() ?: "?"))
            run.failure != null -> record.copy(phase = Phase.READY, failure = Failure.INSTALL, tries = tries) to "connection"
            result == null -> record.copy(phase = Phase.READY) to "playing"
            result.exit == 0 -> before to "installed"
            else -> record.copy(phase = if (tries >= MAX_TRIES) Phase.FAILED else Phase.READY, failure = Failure.INSTALL,
                tries = tries) to "refused"
        }
        save(app, next)
        publish(app, next)
        when (word) {
            "installed" -> Out.i("updates: installed: Android starts the new version")
            "refused" -> Out.w("updates: Android refused the install: ${result?.out?.lineSequence()?.firstOrNull()?.take(160)}")
            else -> Out.i("updates: not installed ($word)")
        }
        if (next.phase == Phase.READY && why == Why.DAILY) UpdateJobs.install(app, if (word == "playing") Moment.AGAIN_MS else 3 * Moment.AGAIN_MS)
        return word
    }

    /**
     * The shared Nocte: a session of Android's installer, asking for no action of the household (an app's update of
     * itself, Android 12 on): Android's answer comes to [sessionResult].
     */
    private fun installBySession(app: Context, record: UpdateRecord, file: File, why: Why): String {
        val tries = record.tries + 1
        val before = record.copy(phase = Phase.INSTALLING, failure = null, tries = tries, installingAt = System.currentTimeMillis())
        save(app, before)
        publish(app, before)
        return try {
            SessionInstall.commit(app, file)
            Out.i("updates: installing ${record.version} through Android's installer (try $tries${if (why == Why.HOUSEHOLD) ", the household's" else ""})")
            "committed"
        } catch (e: Exception) {
            Out.failure("updates: the installer's session", e)
            val next = record.copy(phase = Phase.FAILED, failure = Failure.INSTALL, tries = tries)
            save(app, next)
            publish(app, next)
            "refused"
        }
    }

    /**
     * Android's answer to the shared Nocte's session (SessionInstall's receiver). Android asking the household shows its
     * question only when they asked for the install a moment ago; otherwise the update waits for them ([asking]).
     */
    fun sessionResult(context: Context, status: Int, session: Int, message: String?, confirm: Intent?, done: () -> Unit) {
        val app = context.applicationContext
        scope.launch {
            try {
                lock.withLock {
                    val record = load(app)
                    when (status) {
                        PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                            val household = householdAt != 0L && SystemClock.elapsedRealtime() - householdAt < HOUSEHOLD_MS
                            val shown = household && confirm != null &&
                                runCatching { app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
                            if (shown) {
                                Out.i("updates: Android asks the household")
                            } else {
                                // Its own abandon comes back as an abort: not the household's
                                abandoned += session
                                runCatching { app.packageManager.packageInstaller.abandonSession(session) }
                                save(app, record.copy(phase = householdPhase(app)))
                                Out.i("updates: Android wants the household's OK (${householdPhase(app).name.lowercase()})")
                            }
                        }
                        // The new version's start takes it from here
                        PackageInstaller.STATUS_SUCCESS -> Out.i("updates: installed")
                        PackageInstaller.STATUS_FAILURE_ABORTED -> if (!abandoned.remove(session)) {
                            // Android's question closed without the install (Cancelar; or its Ajustes, where «Instalar
                            // apps desconocidas» was allowed, as the emulator's Android TV 14 does): allowed, the version
                            // goes back to its moment, which installs it without a question
                            val next = if (app.packageManager.canRequestPackageInstalls()) waitsFor(app) else Phase.PERMISSION
                            save(app, record.copy(phase = next))
                            if (next == Phase.READY) UpdateJobs.install(app, Moment.AGAIN_MS)
                            Out.i("updates: not installed: Android's question closed (${next.name.lowercase()})")
                        }
                        else -> {
                            save(app, record.copy(phase = Phase.FAILED, failure = Failure.INSTALL))
                            Out.w("updates: Android refused the install (status $status${message?.let { ": " + it.take(160) } ?: ""})")
                        }
                    }
                    publish(app)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("updates: the installer's answer", e)
            } finally {
                done()
            }
        }
    }

    /**
     * What a version downloaded and checked waits for: its moment, where Android installs it by itself; else the household,
     * whom Android always asks (the shared Nocte before Android 12).
     */
    private fun waitsFor(app: Context): Phase = if (alone) Phase.READY else householdPhase(app)

    /** Whether Nocte updates by itself: NocteOS always, the shared one where Android lets it ([SessionInstall.SILENT]). */
    val alone: Boolean get() = Edition.OS || SessionInstall.SILENT

    /** The shared Nocte's update waiting for the household: Android's own question, or «Instalar apps desconocidas» first. */
    private fun householdPhase(app: Context): Phase =
        if (app.packageManager.canRequestPackageInstalls()) Phase.ASKING else Phase.PERMISSION

    /**
     * The shared Nocte: «Instalar apps desconocidas» allowed since the version waited for it ([Phase.PERMISSION]), in the
     * TV's own settings: the version goes back to its moment, which installs it without a question (or, before Android 12,
     * waits for Instalar ahora). The record after.
     */
    private fun allowedSince(app: Context, record: UpdateRecord): UpdateRecord {
        if (Edition.OS || record.phase != Phase.PERMISSION || !app.packageManager.canRequestPackageInstalls()) return record
        val next = record.copy(phase = waitsFor(app))
        save(app, next)
        if (next.phase == Phase.READY) UpdateJobs.install(app, 0L)
        Out.i("updates: «Instalar apps desconocidas» allowed: ${record.version} waits for " +
            if (next.phase == Phase.READY) "its moment again" else "the household's Instalar ahora")
        return next
    }

    /** The shared Nocte: whether «Instalar apps desconocidas» is allowed to it (always, for NocteOS: it needs none). */
    fun mayInstall(context: Context): Boolean = Edition.OS || context.packageManager.canRequestPackageInstalls()

    // ----- after NocteOS's update ------------------------------------------------------------------------------------

    /**
     * NocteOS after its update, three times ([AFTER_MS]): Android's home and its key service as they were before the
     * install, the computer's grant too. What Android kept by itself is only looked at; what it dropped is put back (the
     * key service by the grant, the rest by Nocte's own adb). Its findings as words for the computer and the log.
     */
    suspend fun afterCheck(context: Context): String {
        val app = context.applicationContext
        if (!Edition.OS) return "none"
        return lock.withLock {
            val record = load(app)
            if (record.after >= AFTER_MS.size || record.installingAt == 0L) return@withLock "done"
            val word = withContext(Dispatchers.IO) { putBack(app, record) }
            val count = record.after + 1
            save(app, record.copy(after = count, found = listOfNotNull(record.found, "$count:$word").joinToString(" ")))
            Out.i("updates: after the update, look $count of ${AFTER_MS.size}: $word")
            if (count < AFTER_MS.size) UpdateJobs.after(app, AFTER_MS[count] - AFTER_MS[count - 1])
            word
        }
    }

    private suspend fun putBack(app: Context, record: UpdateRecord): String {
        val words = mutableListOf<String>()
        if (record.wasHome && !HomeCheck.state(app).home) {
            runCatching {
                app.packageManager.setComponentEnabledSetting(ComponentName(app.packageName, DevProvider.HOME_ALIAS),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            }
            words += "alias_back"
        }
        val grantGone = record.grant && !SecureSettings.mayWrite(app)
        val homeGone = record.wasHome && !homeResolved(app)
        if (grantGone || homeGone) {
            val run = CastKeeper.lend(app) { shell ->
                if (grantGone) shell.run("pm grant ${app.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}")
                if (homeGone) shell.run("cmd package set-home-activity --user 0 ${app.packageName}/${DevProvider.HOME_ALIAS}")
                Unit
            }
            val through = run?.via != null && run.failure == null
            if (grantGone) words += if (through && SecureSettings.mayWrite(app)) "grant_back" else "grant_gone"
            if (homeGone) words += if (through && homeResolved(app)) "home_back" else "home_gone"
        } else if (record.wasHome) {
            words += "home_kept"
        }
        if (record.keys) {
            val key = SecureSettings.keyService(app)
            words += when {
                SecureSettings.hasService(app, key) -> "keys_on"
                SecureSettings.mayWrite(app) && SecureSettings.ensureService(app, key) -> "keys_back"
                else -> "keys_off"
            }
        }
        return words.joinToString(",").ifEmpty { "nothing" }
    }

    /**
     * Whether Android's home is NocteOS: the HOME role its own (what set-home-activity sets), or its alias the HOME
     * activity Android resolves (the TV, launcherx off). The emulator's launcherx, on and of a higher priority, wins
     * the resolving while the role stays Nocte's, so the resolving alone said "home_gone" there.
     */
    private fun homeResolved(app: Context): Boolean {
        val role = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && runCatching {
            val roles = app.getSystemService(RoleManager::class.java)
            roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && roles.isRoleHeld(RoleManager.ROLE_HOME)
        }.getOrDefault(false)
        return role || runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            @Suppress("DEPRECATION")
            app.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == app.packageName
        }.getOrDefault(false)
    }

    // ----- Novedades -------------------------------------------------------------------------------------------------

    /** The notes of [version] as its release gave them; null when not known. */
    fun notes(context: Context, version: String = BuildConfig.VERSION_NAME): String? = notesStandIn
        ?: runCatching { File(File(dir(context.applicationContext), NOTES), "$version.txt").readText() }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Novedades seen: it shows no more by itself (Ajustes opens the notes again). */
    fun novedadesSeen(context: Context) {
        pending.value = null
        scope.launch { runCatching { File(dir(context.applicationContext), NOVEDADES).delete() } }
    }

    /** The shared Nocte's notice of an update waiting for the household seen: once a version. */
    fun askingSeen(context: Context, version: String) {
        waiting.value = null
        scope.launch { runCatching { File(dir(context.applicationContext), ASKED).writeText(version) } }
    }

    private fun keepNotes(app: Context, version: Version, notes: String) {
        val folder = File(dir(app), NOTES)
        folder.mkdirs()
        File(folder, "${version.name}.txt").writeText(notes)
    }

    // ----- Ajustes ---------------------------------------------------------------------------------------------------

    /** Ajustes' Buscar ahora: a look now, whatever the day's was. */
    fun checkNow(context: Context) {
        val app = context.applicationContext
        scope.launch {
            try {
                check(app, Why.HOUSEHOLD)
                Deliveries.look(app, Why.HOUSEHOLD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("updates: look now", e)
            }
        }
    }

    /** Ajustes' (or Inicio's notice's) Instalar ahora. */
    fun installNow(context: Context) {
        val app = context.applicationContext
        scope.launch {
            try {
                install(app, Why.HOUSEHOLD)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("updates: install now", e)
            }
        }
    }

    /**
     * Ajustes' look as its pane shows, and again as the TV's own page gives Nocte back («Instalar apps desconocidas»
     * allowed there: [allowedSince]); a look or a download under way already holds the record, and leaves it as it is.
     */
    suspend fun refresh(context: Context) {
        val app = context.applicationContext
        if (lock.tryLock()) {
            try {
                allowedSince(app, load(app))
            } finally {
                lock.unlock()
            }
        }
        publish(app)
    }

    /** The PC's shots: a view of the updater's, and its notes, with no file or job behind them. */
    fun standIn(view: UpdateView, novedades: String? = null, notes: String? = null) {
        standing = true
        state.value = view
        pending.value = novedades
        notesStandIn = notes
    }

    // ----- the computer's way in -------------------------------------------------------------------------------------

    /**
     * The dev provider's "updates" (adb only): status; server:<http://private address:port/> (the computer's fake release
     * server, on a debug build or the emulator alone; "server:" forgets it); check (a look now); install (at once if
     * nobody uses the TV, any hour: the answer comes before the install's); after (NocteOS's look after its update, now);
     * novedades (shown again); forget (all the updater knows). States, versions and counts: never the repository.
     */
    fun call(context: Context, arg: String): Bundle {
        val app = context.applicationContext
        val out = Bundle()
        when {
            arg == "" || arg == "status" -> Unit
            arg.startsWith("server:") -> {
                val given = arg.removePrefix("server:")
                if (!fakeAllowed()) return out.apply { putString("error", "a fake server on a debug build or the emulator alone") }
                if (given.isNotEmpty() && FakeName.base(given) == null) return out.apply { putString("error", "http://<private address>:<port>/ alone") }
                val file = File(dir(app), FAKE)
                if (given.isEmpty()) file.delete() else file.writeText(given)
                Out.i("updates: the computer's fake release server ${if (given.isEmpty()) "forgotten" else "set"}")
                UpdateJobs.schedule(app, on = repo(app) != null, soon = false)
                publish(app)
            }
            arg == "check" -> {
                out.putString("check", runBlocking { check(app, Why.COMPUTER) }.name.lowercase())
                out.putString("delivery", runBlocking { Deliveries.look(app, Why.COMPUTER) })
            }
            arg == "install" -> {
                scope.launch { runCatching { install(app, Why.COMPUTER) }.onFailure { Out.failure("updates: the computer's install", it) } }
                out.putString("install", "started")
            }
            arg == "after" -> out.putString("after", runBlocking { afterCheck(app) })
            arg == "novedades" -> {
                File(dir(app), NOVEDADES).writeText(BuildConfig.VERSION_NAME)
                pending.value = BuildConfig.VERSION_NAME
            }
            arg == "forget" -> runBlocking {
                lock.withLock {
                    UpdateJobs.cancel(app)
                    dir(app).deleteRecursively()
                    pending.value = null
                    waiting.value = null
                }
                UpdateJobs.schedule(app, on = repo(app) != null, soon = false)
                publish(app)
                Out.i("updates: forgotten")
            }
            else -> return out.apply { putString("error", "unknown updates $arg") }
        }
        val record = load(app)
        out.putString("phase", state.value.phase.name.lowercase())
        out.putString("failure", record.failure?.name?.lowercase() ?: "")
        out.putString("installed", BuildConfig.VERSION_NAME)
        out.putLong("installed_code", BuildConfig.VERSION_CODE.toLong())
        out.putString("version", record.version ?: "")
        out.putInt("tries", record.tries)
        out.putBoolean("repo", BuildConfig.RELEASES_REPO.isNotEmpty())
        out.putBoolean("fake", fake(app) != null)
        if (record.checkedAt > 0) out.putLong("checked_ago_s", ((System.currentTimeMillis() - record.checkedAt) / 1000).coerceAtLeast(0L))
        out.putBoolean("novedades", pending.value != null)
        out.putBoolean("notes", notes(app) != null)
        out.putBoolean("may_install", mayInstall(app))
        out.putInt("after", record.after)
        out.putString("found", record.found ?: "")
        if (Edition.OS) {
            out.putBoolean("home", HomeCheck.state(app).home)
            out.putBoolean("home_default", homeResolved(app))
            out.putBoolean("keys", SecureSettings.hasService(app, SecureSettings.keyService(app)))
            out.putBoolean("grant", SecureSettings.mayWrite(app))
        }
        return out
    }

    private fun fakeAllowed(): Boolean = BuildConfig.DEBUG || Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish"

    /** The computer's fake release server, as the updater asks it ([FakeName]); null without one, or where none may be. */
    internal fun fake(app: Context): HttpUrl? {
        if (!fakeAllowed()) return null
        val given = runCatching { File(dir(app), FAKE).readText() }.getOrNull() ?: return null
        return FakeName.base(given)
    }

    /** The releases' repository this build reads (the computer's .env, at build time), the fake's stand-in, or none: off. */
    internal fun repo(app: Context): String? =
        BuildConfig.RELEASES_REPO.takeIf { it.isNotEmpty() } ?: FAKE_REPO.takeIf { fake(app) != null }

    // ----- the record ------------------------------------------------------------------------------------------------

    private fun publish(app: Context, record: UpdateRecord = load(app), phase: Phase? = null, progress: Int? = null) {
        if (standing) return
        val on = repo(app) != null
        val file = record.apk?.let { File(dir(app), it) }
        state.value = UpdateView(phase = if (!on) Phase.OFF else phase ?: record.phase, installed = BuildConfig.VERSION_NAME,
            checkedAt = record.checkedAt, version = record.version, failure = record.failure, progress = progress,
            notes = notes(app) != null, waiting = on && record.phase in KEEPS && file != null && file.isFile)
        val asked = runCatching { File(dir(app), ASKED).readText().trim() }.getOrNull()
        waiting.value = record.version?.takeIf { !Edition.OS && record.phase in HOUSEHOLDS && it != asked }
    }

    internal fun dir(app: Context): File = File(app.filesDir, DIR).apply { mkdirs() }

    /** The downloads gone (the record, the notes and the markers kept). */
    private fun clearFiles(app: Context) {
        dir(app).listFiles()?.filter { it.isFile && (it.name.endsWith(".apk") || it.name.endsWith(".part")) }?.forEach { it.delete() }
    }

    private fun load(app: Context): UpdateRecord =
        runCatching { UpdateRecord.parse(File(dir(app), STATE).readText()) }.getOrDefault(UpdateRecord())

    /** Written whole, then renamed over the last: a write cut short leaves the last record. */
    private fun save(app: Context, record: UpdateRecord) {
        val target = File(dir(app), STATE)
        val incoming = File(dir(app), "$STATE.new")
        runCatching {
            incoming.writeText(record.json())
            check(incoming.renameTo(target)) { "not renamed" }
        }.onFailure { Out.w("updates: record not saved (${it.javaClass.simpleName})") }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return hex(digest.digest())
    }

    fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

/**
 * An APK's signers as SHA-256s of their certificates: the installed app's current ones, and those a download proves
 * (its current ones and, signed by one key, its rotation's history). A download is the installed app's when it proves
 * them all ([alike], UpdaterTest).
 */
object Signers {
    fun current(info: SigningInfo?): Set<String> =
        info?.apkContentsSigners.orEmpty().map { Updater.hex(digest(it.toByteArray())) }.toSet()

    fun proven(info: SigningInfo?): Set<String> {
        info ?: return emptySet()
        val history = if (info.hasMultipleSigners()) emptyList() else info.signingCertificateHistory.orEmpty().toList()
        return (info.apkContentsSigners.orEmpty().toList() + history).map { Updater.hex(digest(it.toByteArray())) }.toSet()
    }

    fun alike(installed: Set<String>, download: Set<String>): Boolean = installed.isNotEmpty() && download.containsAll(installed)

    private fun digest(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}
