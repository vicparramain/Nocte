package com.nocte.tv.bench

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent

/**
 * A bench's walk: the D-pad keys it presses and how. "walk:rows:120:tap" presses the rows plan's keys
 * 120 ms apart, each a short press; "hold" sends a run of the same key as one held key (repeats every
 * interval, as Android repeats a held remote key), the "moving fast" case. A fifth part, "count", counts
 * the composables each key composes as well ([Work]), which slows composition a little.
 */
data class Plan(val name: String, val keys: List<Int>, val intervalMs: Long, val hold: Boolean, val count: Boolean = false) {
    companion object {
        private const val R = KeyEvent.KEYCODE_DPAD_RIGHT
        private const val L = KeyEvent.KEYCODE_DPAD_LEFT
        private const val D = KeyEvent.KEYCODE_DPAD_DOWN
        private const val U = KeyEvent.KEYCODE_DPAD_UP

        /** Buscar's Rights from its first key to its results. */
        private const val SEARCH_KEYS_ACROSS = 7

        /** "walk:<plan>:<interval ms>:<tap|hold>[:count]", the defaults filled in; null when unknown. */
        fun parse(text: String, rows: Int = 5): Plan? {
            val parts = text.split(':')
            if (parts.firstOrNull() != "walk") return null
            val name = parts.getOrNull(1) ?: "rows"
            val interval = parts.getOrNull(2)?.toLongOrNull()?.coerceIn(30L, 2000L) ?: 120L
            val hold = parts.getOrNull(3) == "hold"
            return Plan(name, keys(name, rows) ?: return null, interval, hold, count = parts.getOrNull(4) == "count")
        }

        /**
         * The keys of a plan: Inicio's rows, its column, the glass grid, the player's buttons; and the pages' (the bench
         * opens them first, MainActivity's "place"): a grid's posters (Películas), its column held, shorter rows (Mi
         * lista, Directo's shelves), Buscar's results from its keys, Ajustes' sections. Arrows only, and never Left or
         * Right in Ajustes, whose choices change with them.
         */
        fun keys(name: String, rows: Int): List<Int>? = when (name) {
            // Along each row to its 13th card and back to its start, then down; at the end, up again
            "rows" -> buildList {
                repeat(rows) {
                    repeat(12) { add(R) }
                    repeat(12) { add(L) }
                    add(D)
                }
                repeat(rows) { add(U) }
            }
            "column" -> buildList { repeat(3) { repeat(rows) { add(D) }; repeat(rows) { add(U) } } }
            "right" -> buildList { repeat(rows) { repeat(20) { add(R) }; add(D) }; repeat(rows) { add(U) } }
            "osd" -> buildList { repeat(4) { repeat(5) { add(R) }; repeat(5) { add(L) } } }
            // A grid of five posters to a line: along a line and down, back along the next and down; then up to the top.
            // Never Left from the first column (the letters, the rail)
            "grid" -> buildList {
                repeat(rows) {
                    repeat(4) { add(R) }
                    add(D)
                    repeat(4) { add(L) }
                    add(D)
                }
                repeat(2 * rows) { add(U) }
            }
            "gridcolumn" -> buildList { repeat(2) { repeat(3 * rows) { add(D) }; repeat(3 * rows) { add(U) } } }
            "shelves" -> buildList {
                repeat(rows) {
                    repeat(6) { add(R) }
                    repeat(6) { add(L) }
                    add(D)
                }
                repeat(rows) { add(U) }
            }
            // Buscar: across its keys to the results, then along their rows
            "results" -> buildList {
                repeat(SEARCH_KEYS_ACROSS) { add(R) }
                repeat(3) {
                    repeat(6) { add(R) }
                    repeat(6) { add(L) }
                    add(D)
                }
                repeat(3) { add(U) }
            }
            "sections" -> buildList { repeat(2) { repeat(2 * rows) { add(D) }; repeat(2 * rows) { add(U) } } }
            else -> null
        }
    }
}

/**
 * Presses a plan's keys into the activity as the remote would reach it (Activity.dispatchKeyEvent:
 * the window, then Compose's focus), from the main thread, at the plan's pace. What it skips is
 * only the trip through Android's input dispatcher.
 */
class Autopilot(private val activity: Activity) {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile
    var running = false
        private set

    /** Walks [plan]; [onKey] hears each key go down (a held key's repeats too), [done] the end. */
    fun run(plan: Plan, onKey: () -> Unit = {}, done: (keys: Int, ms: Long) -> Unit) {
        running = true
        val started = SystemClock.uptimeMillis()
        val steps = steps(plan)
        var index = 0
        val tick = object : Runnable {
            override fun run() {
                if (!running) return
                if (index >= steps.size) {
                    running = false
                    done(plan.keys.size, SystemClock.uptimeMillis() - started)
                    return
                }
                val step = steps[index++]
                if (step.action == KeyEvent.ACTION_DOWN) onKey()
                send(step.code, step.action, step.repeat, step.downTime(started))
                handler.postAtTime(this, started + steps.getOrNull(index)?.at.let { it ?: step.at + plan.intervalMs })
            }
        }
        handler.post(tick)
    }

    fun cancel() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private class Step(val at: Long, val code: Int, val action: Int, val repeat: Int, val pressAt: Long) {
        fun downTime(started: Long) = started + pressAt
    }

    /** Taps: down, then up 40 ms later. Holds: one down per interval with a growing repeat count, one up. */
    private fun steps(plan: Plan): List<Step> {
        val steps = ArrayList<Step>()
        var at = 0L
        var index = 0
        val keys = plan.keys
        while (index < keys.size) {
            val code = keys[index]
            if (!plan.hold) {
                steps.add(Step(at, code, KeyEvent.ACTION_DOWN, 0, at))
                steps.add(Step(at + minOf(40L, plan.intervalMs / 2), code, KeyEvent.ACTION_UP, 0, at))
                at += plan.intervalMs
                index++
                continue
            }
            var run = 1
            while (index + run < keys.size && keys[index + run] == code) run++
            val pressAt = at
            for (repeat in 0 until run) {
                steps.add(Step(at, code, KeyEvent.ACTION_DOWN, repeat, pressAt))
                at += plan.intervalMs
            }
            steps.add(Step(at - plan.intervalMs + minOf(40L, plan.intervalMs / 2), code, KeyEvent.ACTION_UP, 0, pressAt))
            index += run
        }
        return steps.sortedBy { it.at }
    }

    private fun send(code: Int, action: Int, repeat: Int, downTime: Long) {
        // Android marks a held key's first repeat as a long press; arrows ignore it, as here
        val flags = if (repeat == 1) KeyEvent.FLAG_LONG_PRESS else 0
        val event = KeyEvent(downTime, SystemClock.uptimeMillis(), action, code, repeat, 0,
            KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags, InputDevice.SOURCE_DPAD)
        activity.dispatchKeyEvent(event)
    }
}
