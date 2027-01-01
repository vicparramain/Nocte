package com.nocte.tv.bench

import android.os.Debug
import android.os.Process
import android.system.Os
import android.system.OsConstants
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import coil3.EventListener
import coil3.decode.DataSource
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * What a bench's walk made the app do, beside its frames ([FrameRecorder]): the pictures it asked for, where they came
 * from and what decoding them cost; the memory it allocated and the collections; the CPU each of its threads spent; and,
 * on a counted walk (a plan ending in ":count"), the composables composed after each key and the threads' stacks, read
 * every 20 ms ([Sampler]). Counting slows the app a little, so a counted walk's frames are not the plain walk's: the
 * bench runs them apart.
 */
object Work {
    @Volatile
    private var on = false
    private val asked = AtomicInteger()
    private val memory = AtomicInteger()
    private val disk = AtomicInteger()
    private val network = AtomicInteger()
    private val decoded = AtomicInteger()
    private val pixels = AtomicLong()
    private val decodeNs = AtomicLong()
    private val failed = AtomicInteger()
    private val cancelled = AtomicInteger()

    /** Coil's events for each picture, counted only while a walk records (NocteApp's image loader). */
    val pictures = EventListener.Factory { if (on) Counting() else EventListener.NONE }

    private class Counting : EventListener() {
        private var decodeAt = 0L

        override fun onStart(request: ImageRequest) {
            asked.incrementAndGet()
        }

        override fun fetchEnd(request: ImageRequest, fetcher: Fetcher, options: Options, result: FetchResult?) {
            when ((result as? SourceFetchResult)?.dataSource) {
                DataSource.NETWORK -> network.incrementAndGet()
                DataSource.DISK -> disk.incrementAndGet()
                else -> Unit
            }
        }

        override fun decodeStart(request: ImageRequest, decoder: Decoder, options: Options) {
            decodeAt = System.nanoTime()
        }

        override fun decodeEnd(request: ImageRequest, decoder: Decoder, options: Options, result: DecodeResult?) {
            if (decodeAt > 0) decodeNs.addAndGet(System.nanoTime() - decodeAt)
            decoded.incrementAndGet()
            result?.image?.let { pixels.addAndGet(it.width.toLong() * it.height) }
        }

        override fun onSuccess(request: ImageRequest, result: SuccessResult) {
            if (result.dataSource == DataSource.MEMORY_CACHE) memory.incrementAndGet()
        }

        override fun onError(request: ImageRequest, result: ErrorResult) {
            failed.incrementAndGet()
        }

        override fun onCancel(request: ImageRequest) {
            cancelled.incrementAndGet()
        }
    }

    /** The composables composed after each key of a counted walk, and how long composing them took. */
    @OptIn(InternalComposeTracingApi::class)
    private object Counter : CompositionTracer {
        val perKey = ArrayList<Int>()
        val nsPerKey = ArrayList<Long>()
        val names = HashMap<String, IntArray>()
        var count = 0
        var ns = 0L
        private var depth = 0
        private var startedAt = 0L

        fun reset() {
            perKey.clear()
            nsPerKey.clear()
            names.clear()
            count = 0
            ns = 0L
            depth = 0
        }

        /** A key was pressed: what was composed since the last one is that key's. */
        fun key() {
            perKey.add(count)
            nsPerKey.add(ns)
            count = 0
            ns = 0L
        }

        override fun isTraceInProgress(): Boolean = true

        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            if (depth++ == 0) startedAt = System.nanoTime()
            count++
            names.getOrPut(info) { IntArray(1) }[0]++
        }

        override fun traceEventEnd() {
            if (depth == 0) return
            if (--depth == 0) ns += System.nanoTime() - startedAt
        }
    }

    /**
     * The app's Java threads, their stacks read every [EVERY_MS] through a counted walk: what each kind of thread is busy
     * with (a thread in native code reads as running, so one waiting there for its next message or a socket is left out).
     * The names are the build's: R8's in a release, the source's in the plain variant.
     */
    private class Sampler : Thread("nocte-sampler") {
        @Volatile
        var running = true
        private val stacks = HashMap<String, HashMap<String, Int>>()
        private val busy = HashMap<String, Int>()
        private var samples = 0

        override fun run() {
            while (running) {
                val all = runCatching { getAllStackTraces() }.getOrNull().orEmpty()
                samples++
                for ((thread, frames) in all) {
                    if (thread === this || thread.state != State.RUNNABLE || frames.isEmpty()) continue
                    if (frames[0].methodName in IDLE) continue
                    // A thread's name without the address in it: OkHttp names its calls' threads after their URL, a host
                    val named = thread.name.substringBefore("://")
                    val group = named.trimEnd { it.isDigit() || it == '-' || it == ' ' }.ifEmpty { named }
                    busy[group] = (busy[group] ?: 0) + 1
                    val stack = frames.asSequence().take(DEPTH).joinToString(" < ") { "${it.className}.${it.methodName}" }
                    val byStack = stacks.getOrPut(group) { HashMap() }
                    byStack[stack] = (byStack[stack] ?: 0) + 1
                }
                try {
                    sleep(EVERY_MS)
                } catch (e: InterruptedException) {
                    return
                }
            }
        }

        /** The busiest kinds of thread, each with its commonest stacks ("samples stack"), after [running] went off. */
        fun json(): JSONObject {
            val out = JSONObject().put("samples", samples).put("every_ms", EVERY_MS)
            busy.entries.sortedByDescending { it.value }.take(GROUPS).forEach { (group, seen) ->
                val list = JSONArray()
                stacks[group].orEmpty().entries.sortedByDescending { it.value }.take(STACKS).forEach { (stack, n) ->
                    list.put("$n $stack")
                }
                out.put(group, JSONObject().put("busy", seen).put("stacks", list))
            }
            return out
        }

        companion object {
            const val EVERY_MS = 20L
            const val DEPTH = 14
            const val GROUPS = 5
            const val STACKS = 8
            /** Where a thread waits in native code. */
            val IDLE = setOf("nativePollOnce", "socketRead0", "poll", "recvfrom", "accept", "socketAccept", "nativeWait")
        }
    }

    private var sampler: Sampler? = null
    private var counting = false
    private var startedMs = 0L
    private var cpuMs = 0L
    private var allocated = 0L
    private var gcs = 0L
    private var gcMs = 0L
    private var blocking = 0L
    private var threadTicks: Map<Int, Pair<String, Long>> = emptyMap()

    /** A walk starts recording (the main thread, between frames); [count]: its composables counted per key. */
    @OptIn(InternalComposeTracingApi::class)
    fun start(count: Boolean) {
        listOf(asked, memory, disk, network, decoded, failed, cancelled).forEach { it.set(0) }
        pixels.set(0)
        decodeNs.set(0)
        startedMs = System.currentTimeMillis()
        cpuMs = Process.getElapsedCpuTime()
        allocated = stat("art.gc.bytes-allocated")
        gcs = stat("art.gc.gc-count")
        gcMs = stat("art.gc.gc-time")
        blocking = stat("art.gc.blocking-gc-count")
        threadTicks = threads()
        counting = count
        if (count) {
            Counter.reset()
            Composer.setTracer(Counter)
            sampler = Sampler().also {
                it.isDaemon = true
                it.start()
            }
        }
        on = true
    }

    /** A key of the walk goes down (the autopilot's): a counted walk closes the last key's composables. */
    fun key() {
        if (counting) Counter.key()
    }

    /** The walk is over: what it did, as the bench's result has it ("work"). */
    @OptIn(InternalComposeTracingApi::class)
    fun stop(keys: Int): JSONObject {
        on = false
        val ms = (System.currentTimeMillis() - startedMs).coerceAtLeast(1)
        val tick = runCatching { Os.sysconf(OsConstants._SC_CLK_TCK) }.getOrDefault(100L).coerceAtLeast(1)
        val before = threadTicks
        val byName = HashMap<String, Long>()
        val pid = Process.myPid()
        for ((tid, now) in threads()) {
            val spent = now.second - (before[tid]?.second ?: 0L)
            if (spent <= 0) continue
            val name = if (tid == pid) "main" else now.first.trimEnd { it.isDigit() || it == '-' || it == ' ' }.ifEmpty { now.first }
            byName[name] = (byName[name] ?: 0L) + spent
        }
        val threads = JSONObject()
        byName.entries.sortedByDescending { it.value }.take(8).forEach { threads.put(it.key, it.value * 1000 / tick) }
        val cpu = Process.getElapsedCpuTime() - cpuMs
        val bytes = stat("art.gc.bytes-allocated") - allocated
        val work = JSONObject()
            .put("ms", ms)
            .put("cpu_ms", cpu)
            .put("cpu_pct", round(100.0 * cpu / ms))
            .put("threads_ms", threads)
            .put("alloc_kb", bytes / 1024)
            .put("alloc_kb_per_key", if (keys > 0) bytes / 1024 / keys else 0)
            .put("gc", stat("art.gc.gc-count") - gcs)
            .put("gc_ms", stat("art.gc.gc-time") - gcMs)
            .put("blocking_gc", stat("art.gc.blocking-gc-count") - blocking)
            .put("pictures", JSONObject()
                .put("asked", asked.get())
                .put("memory", memory.get())
                .put("disk", disk.get())
                .put("network", network.get())
                .put("decoded", decoded.get())
                .put("decoded_mpx", round(pixels.get() / 1e6))
                .put("decode_ms", round(decodeNs.get() / 1e6))
                .put("failed", failed.get())
                .put("cancelled", cancelled.get()))
        if (counting) {
            Composer.setTracer(null)
            counting = false
            Counter.key()
            // The first bucket is what came before the first key (nothing, or the walk's start)
            val counts = Counter.perKey.drop(1).map { it.toLong() }.sorted()
            val nanos = Counter.nsPerKey.drop(1).sorted()
            val pressed = counts.size.coerceAtLeast(1)
            val top = JSONArray()
            Counter.names.entries.sortedByDescending { it.value[0] }.take(16).forEach { (name, calls) ->
                top.put("${round(calls[0].toDouble() / pressed)} ${name.substringBefore(" (")}")
            }
            work.put("compose", JSONObject()
                .put("per_key_p50", nth(counts, 50.0))
                .put("per_key_p90", nth(counts, 90.0))
                .put("per_key_max", counts.lastOrNull() ?: 0L)
                .put("per_key_mean", round(counts.sum().toDouble() / pressed))
                .put("ms_per_key_p50", round(nth(nanos, 50.0) / 1e6))
                .put("ms_per_key_p90", round(nth(nanos, 90.0) / 1e6))
                .put("ms_per_key_max", round((nanos.lastOrNull() ?: 0L) / 1e6))
                .put("ms_total", round(nanos.sum() / 1e6))
                .put("top_per_key", top))
            Counter.reset()
        }
        sampler?.let {
            it.running = false
            it.interrupt()
            runCatching { it.join(JOIN_MS) }
            work.put("stacks", it.json())
        }
        sampler = null
        return work
    }

    /** The nearest-rank percentile [p] of [sorted] (0 when empty). */
    private fun nth(sorted: List<Long>, p: Double): Long {
        if (sorted.isEmpty()) return 0L
        val rank = kotlin.math.ceil(p / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    private fun stat(name: String): Long = runCatching { Debug.getRuntimeStat(name)?.toLongOrNull() }.getOrNull() ?: 0L

    /** Each thread of the app, its name and the CPU it has spent (user and system), in clock ticks. */
    private fun threads(): Map<Int, Pair<String, Long>> {
        val tasks = File("/proc/self/task").listFiles() ?: return emptyMap()
        val out = HashMap<Int, Pair<String, Long>>(tasks.size * 2)
        for (task in tasks) {
            val tid = task.name.toIntOrNull() ?: continue
            val text = runCatching { File(task, "stat").readText() }.getOrNull() ?: continue
            val open = text.indexOf('(')
            val close = text.lastIndexOf(')')
            if (open < 0 || close < open) continue
            val fields = text.substring(close + 2).split(' ')
            // After the name: the state (field 3), so utime (14) and stime (15) are the 12th and 13th
            val ticks = (fields.getOrNull(11)?.toLongOrNull() ?: 0L) + (fields.getOrNull(12)?.toLongOrNull() ?: 0L)
            out[tid] = text.substring(open + 1, close) to ticks
        }
        return out
    }

    private fun round(value: Double) = Math.round(value * 100.0) / 100.0

    /** How long the walk's end waits for the sampler's last read. */
    private const val JOIN_MS = 500L
}
