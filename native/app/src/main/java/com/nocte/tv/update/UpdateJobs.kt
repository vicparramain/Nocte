package com.nocte.tv.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.nocte.tv.Out
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The updater's moments, by Android's JobScheduler (no new library): the daily look (periodic, with a network, kept
 * across reboots), a first look soon after a fresh install or a look that found no answer, the install at its moment,
 * and NocteOS's looks after its update. Each runs in [UpdateJob], which keeps the process alive while it works.
 */
object UpdateJobs {
    const val DAILY = 41001
    const val INSTALL = 41002
    const val AFTER = 41003
    const val SOON = 41004
    private const val DAY_MS = 24 * 3_600_000L
    private const val FLEX_MS = 6 * 3_600_000L
    /** A first look this soon after the start that asks for one: the network and the TV settle first. */
    private const val SOON_MS = 3 * 60_000L

    /** The daily look while the updater is [on] (and a first look [soon]); off, none of its jobs. */
    fun schedule(context: Context, on: Boolean, soon: Boolean) {
        val jobs = jobs(context) ?: return
        if (!on) {
            cancel(context)
            return
        }
        if (jobs.getPendingJob(DAILY) == null) {
            jobs.schedule(builder(context, DAILY).setPeriodic(DAY_MS, FLEX_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
        }
        if (soon && jobs.getPendingJob(SOON) == null) soon(context, SOON_MS)
    }

    /** A look [delayMs] from now, with a network. */
    fun soon(context: Context, delayMs: Long) {
        jobs(context)?.schedule(builder(context, SOON).setMinimumLatency(delayMs)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
    }

    /** The install's look at its moment, [delayMs] from now (it replaces the last one asked for). */
    fun install(context: Context, delayMs: Long) {
        jobs(context)?.schedule(builder(context, INSTALL).setMinimumLatency(delayMs.coerceAtLeast(0L)).setPersisted(true).build())
    }

    /** NocteOS's next look after its update. */
    fun after(context: Context, delayMs: Long) {
        jobs(context)?.schedule(builder(context, AFTER).setMinimumLatency(delayMs).build())
    }

    fun cancel(context: Context) {
        val jobs = jobs(context) ?: return
        for (id in listOf(DAILY, INSTALL, AFTER, SOON)) jobs.cancel(id)
    }

    private fun builder(context: Context, id: Int) =
        JobInfo.Builder(id, ComponentName(context.applicationContext, UpdateJob::class.java))

    private fun jobs(context: Context): JobScheduler? =
        runCatching { context.getSystemService(JobScheduler::class.java) }.getOrNull()
}

/** The updater's jobs ([UpdateJobs]), each on the IO threads until its work ends. */
class UpdateJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        scope.launch {
            try {
                when (params.jobId) {
                    UpdateJobs.DAILY, UpdateJobs.SOON -> {
                        Updater.check(app, Updater.Why.DAILY)
                        Deliveries.look(app, Updater.Why.DAILY)
                    }
                    UpdateJobs.INSTALL -> Updater.install(app, Updater.Why.DAILY)
                    UpdateJobs.AFTER -> Updater.afterCheck(app)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("updates: job ${params.jobId}", e)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    /** Stopped by Android (its network gone): the work ends where it is, and the next moment takes it up. */
    override fun onStopJob(params: JobParameters): Boolean = false
}
