package scorpion.stingerlab.sn.store

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.R

enum class TaskKind(val label: Int, val icon: Int) {
    DISABLE(R.string.schedule_kind_disable, R.drawable.ic_toggle_off),
    ENABLE(R.string.schedule_kind_enable, R.drawable.ic_toggle),
    UNINSTALL(R.string.schedule_kind_uninstall, R.drawable.ic_delete),
    INSTALL(R.string.install, R.drawable.ic_download),
}

enum class TaskOrigin(val label: Int, val icon: Int, val bg: Int, val fg: Int) {
    STORE(R.string.nav_store, R.drawable.ic_store, R.color.badge_installed_bg, R.color.badge_installed_fg),
    FILE(R.string.task_origin_file, R.drawable.ic_file, R.color.badge_warning_bg, R.color.badge_warning_fg),
    LINK(R.string.task_origin_link, R.drawable.ic_link, R.color.badge_link_bg, R.color.update_chip);

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name }
    }
}

data class TaskTarget(val id: String, val name: String, val zip: String = "", val source: String = "", val origin: TaskOrigin? = null)

data class ScheduledTask(val id: Int, val kind: TaskKind, val at: Long, val reboot: Boolean, val targets: List<TaskTarget>)

object ScheduledTasks {
    private const val PREFS = "scheduled_tasks"
    private const val KEY = "tasks"
    private const val MISSED_GRACE_MS = 60_000L

    private val app get() = App.instance
    private val prefs get() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val alarms get() = app.getSystemService(AlarmManager::class.java)
    private val tasks: MutableList<ScheduledTask> by lazy { load() }

    var listener: ((modulesChanged: Boolean) -> Unit)? = null

    const val TRACE = "\u0001"
    val logFile get() = File(stagingRoot, "last.log")
    private val stagingRoot get() = File(app.filesDir, "scheduled")

    fun newStagingDir(): File = File(stagingRoot, System.nanoTime().toString()).apply { mkdirs() }

    @Synchronized
    fun taskFor(moduleId: String): ScheduledTask? = tasks.firstOrNull { t -> t.targets.any { it.id == moduleId } }

    @Synchronized
    fun hasConflict(targets: List<TaskTarget>): Boolean = targets.any { it.id.isNotEmpty() && taskFor(it.id) != null }

    @Synchronized
    fun add(kind: TaskKind, at: Long, reboot: Boolean, targets: List<TaskTarget>) {
        detachAll(targets.map { it.id }.filter { it.isNotEmpty() }.toSet())
        val task = ScheduledTask((tasks.maxOfOrNull { it.id } ?: 0) + 1, kind, at, reboot, targets)
        tasks.add(task)
        save()
        arm(task)
        changed(false)
    }

    @Synchronized
    fun all(): List<ScheduledTask> = tasks.sortedBy { it.at }

    @Synchronized
    fun update(taskId: Int, at: Long, reboot: Boolean) {
        val i = tasks.indexOfFirst { it.id == taskId }
        if (i < 0) return
        tasks[i] = tasks[i].copy(at = at, reboot = reboot)
        save()
        arm(tasks[i])
        changed(false)
    }

    @Synchronized
    fun detach(moduleId: String) {
        detachAll(setOf(moduleId))
        save()
        changed(false)
    }

    @Synchronized
    fun remove(taskId: Int) {
        val task = tasks.firstOrNull { it.id == taskId } ?: return
        drop(task)
        deleteZips(task.targets)
        save()
        changed(false)
    }

    @Synchronized
    fun take(taskId: Int): ScheduledTask? {
        val task = tasks.firstOrNull { it.id == taskId } ?: return null
        drop(task)
        save()
        changed(false)
        return task
    }

    @Synchronized
    fun missed(): List<ScheduledTask> =
        tasks.filter { it.at < System.currentTimeMillis() - MISSED_GRACE_MS }.sortedBy { it.at }

    @Synchronized
    fun armAll() {
        val cutoff = System.currentTimeMillis() - MISSED_GRACE_MS
        tasks.filter { it.at > cutoff }.forEach { arm(it) }
    }

    fun deleteZips(targets: List<TaskTarget>) {
        targets.filter { it.zip.isNotEmpty() }.map { File(it.zip) }.forEach {
            it.delete()
            it.parentFile?.delete()
        }
    }

    fun finished() = changed(true)

    private fun detachAll(ids: Set<String>) {
        if (ids.isEmpty()) return
        for (task in tasks.filter { t -> t.targets.any { it.id in ids } }) {
            val (dropped, kept) = task.targets.partition { it.id in ids }
            deleteZips(dropped)
            if (kept.isEmpty()) drop(task) else tasks[tasks.indexOf(task)] = task.copy(targets = kept)
        }
    }

    private fun drop(task: ScheduledTask) {
        tasks.remove(task)
        alarm(task.id, PendingIntent.FLAG_NO_CREATE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    private fun alarm(id: Int, flag: Int): PendingIntent? =
        PendingIntent.getForegroundService(app, id, ScheduleService.intent(app, id), PendingIntent.FLAG_IMMUTABLE or flag)

    private fun arm(task: ScheduledTask) {
        val pending = alarm(task.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        runCatching {
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.at, pending)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.at, pending)
            }
        }
    }

    private fun changed(modules: Boolean) {
        App.handler.post { listener?.invoke(modules) }
    }

    private fun save() = prefs.edit { putString(KEY, JSONArray(tasks.map { it.toJson() }).toString()) }

    private fun load(): MutableList<ScheduledTask> = runCatching {
        val arr = JSONArray(prefs.getString(KEY, null) ?: "[]")
        MutableList(arr.length()) { arr.getJSONObject(it).toTask() }
    }.getOrElse { mutableListOf() }

    private fun ScheduledTask.toJson() = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("at", at)
        .put("reboot", reboot)
        .put("targets", JSONArray(targets.map { JSONObject().put("id", it.id).put("name", it.name).put("zip", it.zip).put("source", it.source).put("origin", it.origin?.name) }))

    private fun JSONObject.toTask(): ScheduledTask {
        val arr = getJSONArray("targets")
        return ScheduledTask(
            getInt("id"),
            TaskKind.valueOf(getString("kind")),
            getLong("at"),
            getBoolean("reboot"),
            List(arr.length()) { i ->
                arr.getJSONObject(i).let { TaskTarget(it.getString("id"), it.getString("name"), it.optString("zip"), it.optString("source"), TaskOrigin.of(it.optString("origin"))) }
            }
        )
    }
}
