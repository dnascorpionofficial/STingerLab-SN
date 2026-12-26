package scorpion.stingerlab.sn

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import org.json.JSONObject
import scorpion.stingerlab.sn.store.InstalledModules
import scorpion.stingerlab.sn.store.RepoStore

object UpdateNotifier {
    const val KEY_INTERVAL = "notify_interval"
    val INTERVALS = listOf(4, 8, 12, 24)

    private const val DEFAULT_INTERVAL = 8
    private const val HOUR_MS = 3_600_000L
    private const val PREFIX = "notify_mod_"
    private const val JOB_ID = 1
    private const val NOTIFICATION_ID = -2
    private const val CHANNEL = "updates"

    private class Entry(val name: String, val author: String, val updateJson: String, val code: Long)

    private val app get() = App.instance
    private val prefs get() = app.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
    private val notifications get() = app.getSystemService(NotificationManager::class.java)

    fun interval() = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL)

    fun on(key: String) = prefs.contains(PREFIX + key)

    fun keys() = prefs.all.keys.filter { it.startsWith(PREFIX) }.map { it.removePrefix(PREFIX) }.toSet()

    fun enabled() = keys().isNotEmpty()

    fun put(key: String, name: String, author: String, updateJson: String, code: Long) = prefs.edit {
        putString(PREFIX + key, JSONObject().put("n", name).put("a", author).put("u", updateJson).put("c", code).toString())
    }

    fun remove(key: String) = prefs.edit { remove(PREFIX + key) }

    fun commit(activity: Activity, enabled: Boolean) {
        if (enabled) activity.requestNotificationPermission()
        schedule()
    }

    fun toggle(activity: Activity, key: String, name: String, author: String, updateJson: String, code: Long) {
        val enable = !on(key)
        if (enable) put(key, name, author, updateJson, code) else remove(key)
        commit(activity, enable)
    }

    fun schedule() {
        val jobs = app.getSystemService(JobScheduler::class.java)
        if (!enabled()) {
            jobs.cancel(JOB_ID)
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        val period = interval() * HOUR_MS
        if (jobs.getPendingJob(JOB_ID)?.intervalMillis == period) return
        jobs.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(app, UpdateJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(period)
                .setPersisted(true)
                .build()
        )
    }

    private fun entries(): Map<String, Entry> = prefs.all.mapNotNull { (k, v) ->
        if (!k.startsWith(PREFIX)) return@mapNotNull null
        try {
            val o = JSONObject(v as String)
            k.removePrefix(PREFIX) to Entry(o.getString("n"), o.getString("a"), o.getString("u"), o.getLong("c"))
        } catch (e: Exception) {
            null
        }
    }.toMap()

    fun check() {
        val entries = entries()
        if (entries.isEmpty()) return
        val catalog = RepoStore.loadAll().modules.groupBy { it.id }
        val installed = InstalledModules.read().associateBy { it.key }
        val updates = entries.mapNotNull { (key, e) ->
            val module = installed[key]
            if (module == null && installed.isNotEmpty()) return@mapNotNull null
            val code = module?.versionCode?.takeIf { it > 0 } ?: e.code
            ModuleUpdateChecker.best(key, e.author, e.updateJson, catalog)
                ?.takeIf { it.versionCode > code }
                ?.let { "${e.name} ${it.version}" }
        }
        if (updates.isEmpty()) {
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, app.getString(R.string.notify_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        notifications.notify(
            NOTIFICATION_ID,
            Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(app.getString(R.string.notify_title))
                .setContentText(updates.joinToString(", "))
                .setStyle(Notification.BigTextStyle().bigText(updates.joinToString("\n")))
                .setContentIntent(PendingIntent.getActivity(app, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()
        )
    }
}

class UpdateJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        App.executor.execute {
            try {
                UpdateNotifier.check()
            } catch (e: Exception) {
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false
}
