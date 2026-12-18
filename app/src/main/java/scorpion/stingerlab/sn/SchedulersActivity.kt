package scorpion.stingerlab.sn

import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialog
import scorpion.stingerlab.sn.databinding.ActivitySchedulersBinding
import scorpion.stingerlab.sn.databinding.ItemSchedulerBinding
import scorpion.stingerlab.sn.databinding.ItemSheetActionBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding
import scorpion.stingerlab.sn.store.ScheduleService
import scorpion.stingerlab.sn.store.ScheduledTask
import scorpion.stingerlab.sn.store.ScheduledTasks

class SchedulersActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_SHARED = "shared"
    }

    private lateinit var binding: ActivitySchedulersBinding
    private var shared: SharedApp? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val watching = intent.getBooleanExtra(EXTRA_SHARED, false)
        shared = AppShare.current.takeIf { watching }
        if (watching && shared == null) {
            finish()
            return
        }
        if (watching) followSharedTheme(savedInstanceState)
        enableClearEdgeToEdge()
        binding = ActivitySchedulersBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        binding.toolbar.title = shared?.let { getString(R.string.shared_by, it.device) } ?: getString(R.string.schedulers)
        binding.toolbar.setBackButton(this)
        binding.info.setText(R.string.schedulers_empty)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val tasks = shared?.tasks ?: ScheduledTasks.all()
        binding.info.isVisible = tasks.isEmpty()
        binding.list.removeAllViews()
        tasks.forEach { task ->
            val row = ItemSchedulerBinding.inflate(layoutInflater, binding.list, false)
            bindTaskRow(row, task)
            row.root.setOnClickListener { showTask(task) }
            binding.list.addView(row.root)
        }
    }

    private fun showTask(task: ScheduledTask) {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        val title = taskTitle(task)
        val summary = taskSubtitle(task)
        sheet.title.text = title
        if (task.targets.size > 1) {
            val modules = sheetGroup(sheet, R.string.nav_modules)
            task.targets.forEach { infoRow(modules, R.drawable.ic_modules, it.name) }
        }
        if (shared != null) {
            infoRow(sheetGroup(sheet, summary), R.drawable.ic_schedule, formatDue(this, task.at))
            dialog.setExpandedContent(sheet.root)
            dialog.showBlurred(this)
            return
        }
        val group = sheetGroup(sheet, "$summary \u00b7 ${formatDue(this, task.at)}")
        sheetAction(dialog, group, R.drawable.ic_schedule, R.string.schedule_edit) {
            showScheduleDialog(listOf(task.kind), task.at, task.reboot) { _, at, reboot ->
                ScheduledTasks.update(task.id, at, reboot)
                showMessage(getString(R.string.schedule_set, formatDue(this, at)), MessageType.SUCCESS)
                render()
            }
        }
        sheetAction(dialog, group, R.drawable.ic_redo, R.string.schedule_run_now) {
            startForegroundService(ScheduleService.intent(this, task.id))
        }
        sheetAction(dialog, group, R.drawable.ic_delete, R.string.schedule_delete, danger = true) {
            showConfirmDialog(getString(R.string.schedule_delete), "$title\n$summary", R.drawable.ic_delete) {
                ScheduledTasks.remove(task.id)
                showMessage(R.string.schedule_cancelled, MessageType.SUCCESS)
                render()
            }
        }
        dialog.setExpandedContent(sheet.root)
        dialog.showBlurred(this)
    }

    private fun infoRow(group: LinearLayout, icon: Int, text: String) {
        val row = ItemSheetActionBinding.inflate(layoutInflater, group, false)
        row.icon.setImageResource(icon)
        row.label.text = text
        row.root.background = null
        row.root.isClickable = false
        group.addView(row.root)
    }
}
