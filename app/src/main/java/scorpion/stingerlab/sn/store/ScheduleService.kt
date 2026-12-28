package scorpion.stingerlab.sn.store

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.topjohnwu.superuser.Shell
import java.util.concurrent.Executors
import scorpion.stingerlab.sn.MainActivity
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.UpdateNotifier
import java.io.File

class ScheduleService : Service() {

    companion object {
        const val EXTRA_REBOOT_PROMPT = "reboot_prompt"
        private const val EXTRA_ID = "task_id"
        private const val CHANNEL = "scheduled"
        private const val ONGOING_ID = -1
        private val worker = Executors.newSingleThreadExecutor()

        fun intent(context: Context, id: Int): Intent = Intent(context, ScheduleService::class.java).putExtra(EXTRA_ID, id)
    }

    private enum class Outcome { DONE, FAILED, SKIPPED }

    private val notifications get() = getSystemService(NotificationManager::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.schedule_channel), NotificationManager.IMPORTANCE_LOW))
        val task = intent?.getIntExtra(EXTRA_ID, 0)?.let { ScheduledTasks.take(it) }
        ServiceCompat.startForeground(
            this, ONGOING_ID,
            notification(getString(R.string.schedule_running), task?.let { getString(it.kind.label) }.orEmpty()).build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        worker.execute {
            if (task != null) perform(task)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf(startId)
    }

    private fun notification(title: String, text: String) = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_schedule)
        .setContentTitle(title)
        .setContentText(text)

    private fun perform(task: ScheduledTask) {
        val root = Shell.getShell().isRoot
        val outcomes = when {
            task.kind == TaskKind.INSTALL -> install(task.targets, root)
            root -> toggle(task)
            else -> task.targets.map { Outcome.FAILED }
        }
        if (task.kind == TaskKind.DISABLE || task.kind == TaskKind.ENABLE) {
            val changed = task.targets.filterIndexed { i, _ -> outcomes[i] == Outcome.DONE }.map { it.id }
            if (changed.isNotEmpty()) PendingReboot.toggle(changed)
        }
        LabState.modulesChanged = true
        ScheduledTasks.finished()
        val done = outcomes.count { it == Outcome.DONE }
        val failed = outcomes.count { it == Outcome.FAILED }
        val summary = getString(R.string.schedule_result_text, getString(task.kind.label), done, failed, outcomes.count { it == Outcome.SKIPPED })
        val failedNames = task.targets.filterIndexed { i, _ -> outcomes[i] == Outcome.FAILED }.joinToString("\n") { it.name }
        val rebooting = task.reboot && failed == 0 && done > 0
        val prompt = done > 0 && !rebooting
        val open = if (task.kind == TaskKind.INSTALL) {
            InstallActivity.fromLog(this, failed > 0, prompt).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(this, MainActivity::class.java)
                .putExtra(EXTRA_REBOOT_PROMPT, prompt)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        notifications.notify(
            task.id,
            notification(getString(if (failed > 0) R.string.schedule_result_failed else R.string.schedule_result_ok), summary)
                .setStyle(Notification.BigTextStyle().bigText(listOf(summary, failedNames).filter { it.isNotEmpty() }.joinToString("\n")))
                .setContentIntent(PendingIntent.getActivity(this, task.id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build()
        )
        if (rebooting) ModuleInstaller.reboot()
    }

    private fun toggle(task: ScheduledTask): List<Outcome> {
        val marker = if (task.kind == TaskKind.UNINSTALL) ModuleInstaller.REMOVE else ModuleInstaller.DISABLE
        val on = task.kind != TaskKind.ENABLE
        return task.targets.map {
            val state = ModuleInstaller.hasMarker(it.id, marker)
            when {
                state == null || state == on -> Outcome.SKIPPED
                ModuleInstaller.setMarker(it.id, marker, on) -> Outcome.DONE
                else -> Outcome.FAILED
            }
        }
    }

    private fun install(targets: List<TaskTarget>, root: Boolean): List<Outcome> {
        val log = ScheduledTasks.logFile.apply { parentFile?.mkdirs() }
        val manager = if (root) ModuleInstaller.detect() else null
        val outcomes = log.bufferedWriter().use { out ->
            fun line(text: String) {
                out.appendLine(text)
            }
            if (manager == null) {
                line("\u2717 " + getString(if (root) R.string.install_no_manager else R.string.please_grant_root))
                return@use targets.map { Outcome.FAILED }
            }
            line("# ${manager.type.label}")
            targets.mapIndexed { i, t ->
                line("")
                line("# [${i + 1}/${targets.size}]  ${t.name}")
                val output = ArrayList<String>()
                val command = ModuleInstaller.command(manager, t.zip)
                fun trace(text: String) = text.lines().forEach { line(ScheduledTasks.TRACE + it) }
                trace(ModuleInstaller.describe(File(t.zip)) + "\nCommand: $command")
                val result = Shell.cmd(command).to(output).exec()
                output.forEach(::line)
                trace("Exit code: ${result.code}")
                if (result.isSuccess) {
                    if (t.id.isNotEmpty()) ModuleSource.remember(t.id, t.source)
                    line("\u2713 " + getString(R.string.bulk_result_ok))
                    Outcome.DONE
                } else {
                    line("\u2717 " + getString(R.string.install_failed, result.code))
                    Outcome.FAILED
                }
            }
        }
        ScheduledTasks.deleteZips(targets)
        return outcomes
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ScheduledTasks.armAll()
            UpdateNotifier.schedule()
        }
    }
}
