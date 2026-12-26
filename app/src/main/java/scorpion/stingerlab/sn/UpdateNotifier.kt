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
import scorpion.stingerlab.sn.store.ModuleDetailActivity
import scorpion.stingerlab.sn.store.RepoStore

object UpdateNotifier {
    const val KEY_INTERVAL = "notify_interval"
    val INTERVALS = listOf(4, 8, 12, 24)

    private const val DEFAULT_INTERVAL = 8
    private const val HOUR_MS = 3_600_000L
    private const val PREFIX = "notify_mod_"
    private const val JOB_ID = 1
    private const val NOTIFICATION_ID = -2
    private const val RELEASE_ID = -3
    private const val CHANNEL = "updates"

    private data class Entry(val name: String, val author: String, val updateJson: String, val code: Long, val installed: Boolean, val seen: Long = 0L)

    private val app get() = App.instance
    private val prefs get() = app.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
    private val notifications get() = app.getSystemService(NotificationManager::class.java)

    fun interval() = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL)

    fun on(key: String) = prefs.contains(PREFIX + key)

    fun keys() = prefs.all.keys.filter { it.startsWith(PREFIX) }.map { it.removePrefix(PREFIX) }.toSet()

    fun enabled() = keys().isNotEmpty()

    fun put(key: String, name: String, author: String, updateJson: String, code: Long, installed: Boolean = true) =
        save(key, Entry(name, author, updateJson, code, installed))

    private fun save(key: String, e: Entry) {
        prefs.edit {
            putString(PREFIX + key, JSONObject().put("n", e.name).put("a", e.author).put("u", e.updateJson).put("c", e.code).put("i", e.installed).put("s", e.seen).toString())
        }
        if (e.installed) notifications.cancel(key, RELEASE_ID)
    }

    fun remove(key: String) {
        prefs.edit { remove(PREFIX + key) }
        notifications.cancel(key, RELEASE_ID)
    }

    fun prune(present: Set<String>) = entries().filter { (key, e) -> e.installed && key !in present }.keys.forEach(::remove)

    fun commit(activity: Activity, enabled: Boolean) {
        if (enabled) activity.requestNotificationPermission()
        schedule()
    }

    fun toggle(activity: Activity, key: String, name: String, author: String, updateJson: String, code: Long, installed: Boolean) {
        val enable = !on(key)
        if (enable) put(key, name, author, updateJson, code, installed) else remove(key)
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
            k.removePrefix(PREFIX) to Entry(o.getString("n"), o.getString("a"), o.getString("u"), o.getLong("c"), o.optBoolean("i", true), o.optLong("s"))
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
            if (module == null && e.installed && installed.isNotEmpty()) return@mapNotNull null
            val code = module?.versionCode?.takeIf { it > 0 } ?: e.code
            val release = ModuleUpdateChecker.best(key, e.author, e.updateJson, catalog)
                ?.takeIf { it.versionCode > code }
                ?: return@mapNotNull null
            val text = "${e.name} ${release.version}"
            if (module != null || e.installed) {
                if (!e.installed && on(key)) save(key, e.copy(installed = true))
                return@mapNotNull text
            }
            if (key in catalog && release.versionCode > e.seen && on(key) && notifications.areNotificationsEnabled()) {
                post(key, RELEASE_ID, app.getString(R.string.notify_release_title), text)
                save(key, e.copy(seen = release.versionCode))
            }
            null
        }
        if (updates.isEmpty()) {
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        post(null, NOTIFICATION_ID, app.getString(R.string.notify_title), updates.joinToString("\n"))
    }

    private fun post(tag: String?, id: Int, title: String, text: String) {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, app.getString(R.string.notify_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val pending = if (tag == null) {
            PendingIntent.getActivity(app, 0, open, flags)
        } else {
            val detail = Intent(app, ModuleDetailActivity::class.java).putExtra(ModuleDetailActivity.EXTRA_ID, tag)
            PendingIntent.getActivities(app, tag.hashCode(), arrayOf(open, detail), flags)
        }
        notifications.notify(
            tag,
            id,
            Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(title)
                .setContentText(text.replace("\n", ", "))
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(pending)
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
