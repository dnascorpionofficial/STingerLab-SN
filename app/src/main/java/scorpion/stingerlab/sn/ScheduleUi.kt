package scorpion.stingerlab.sn

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isVisible
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import scorpion.stingerlab.sn.databinding.DialogScheduleBinding
import scorpion.stingerlab.sn.databinding.ItemSchedulerBinding
import scorpion.stingerlab.sn.store.ScheduledTask
import scorpion.stingerlab.sn.store.ScheduledTasks
import scorpion.stingerlab.sn.store.TaskKind
import scorpion.stingerlab.sn.store.TaskTarget

fun formatDue(context: Context, at: Long): String = DateUtils.formatDateTime(
    context, at,
    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL
)

fun Context.formatShort(at: Long): String {
    val time = DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_TIME)
    return when {
        DateUtils.isToday(at) -> time
        DateUtils.isToday(at - DateUtils.DAY_IN_MILLIS) ->
            "${DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS)} $time"
        at - System.currentTimeMillis() < 6 * DateUtils.DAY_IN_MILLIS ->
            DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY or DateUtils.FORMAT_SHOW_TIME)
        else -> DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME)
    }
}

fun Context.scheduleLabel(task: ScheduledTask): String = "${getString(task.kind.label)} \u00b7 ${formatShort(task.at)}"

fun Context.taskTitle(task: ScheduledTask): String =
    task.targets.singleOrNull()?.name ?: getString(R.string.schedulers_modules_count, task.targets.size)

fun Context.taskSubtitle(task: ScheduledTask): String = listOfNotNull(
    getString(task.kind.label),
    task.targets.first().origin?.let { getString(it.label) },
    getString(R.string.schedule_auto_reboot).takeIf { task.reboot }
).joinToString(" \u00b7 ")

fun Context.bindTaskRow(row: ItemSchedulerBinding, task: ScheduledTask) {
    val origin = task.targets.first().origin
    val (bg, fg) = when {
        origin != null -> origin.bg to origin.fg
        task.kind == TaskKind.UNINSTALL -> R.color.badge_danger_bg to R.color.status_red
        else -> R.color.info_row_selected to R.color.text
    }
    row.tile.setImageResource(origin?.icon ?: task.kind.icon)
    row.tile.backgroundTintList = ColorStateList.valueOf(getColor(bg))
    row.tile.imageTintList = ColorStateList.valueOf(getColor(fg))
    row.title.text = taskTitle(task)
    row.subtitle.text = taskSubtitle(task)
    row.time.text = formatShort(task.at)
}

private fun View.styleTimePickerButtons() {
    fun tint(attr: Int) = ColorStateList.valueOf(MaterialColors.getColor(this, attr))
    fun button(id: Int) = findViewById<MaterialButton>(id).apply {
        strokeWidth = resources.getDimensionPixelSize(R.dimen.time_picker_stroke)
        strokeColor = tint(MaterialR.attr.colorOutline)
        backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
    }
    button(MaterialR.id.material_timepicker_mode_button).iconTint = tint(MaterialR.attr.colorOnSurface)
    button(MaterialR.id.material_timepicker_cancel_button).setTextColor(tint(MaterialR.attr.colorOnSurface))
    button(MaterialR.id.material_timepicker_ok_button).apply {
        strokeWidth = 0
        backgroundTintList = tint(androidx.appcompat.R.attr.colorPrimary)
        setTextColor(tint(MaterialR.attr.colorOnPrimary))
    }
}

fun AppCompatActivity.showScheduleDialog(
    kinds: List<TaskKind>,
    initialAt: Long? = null,
    initialReboot: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    onSchedule: (TaskKind, Long, Boolean) -> Unit
) {
    val view = DialogScheduleBinding.inflate(layoutInflater)
    val kindButtons = mapOf(
        TaskKind.DISABLE to view.kindDisable,
        TaskKind.ENABLE to view.kindEnable,
        TaskKind.UNINSTALL to view.kindUninstall
    )
    kindButtons.forEach { (kind, button) -> button.isVisible = kind in kinds }
    view.kinds.isVisible = kinds.any { it in kindButtons }
    kindButtons[kinds.first()]?.let { view.kinds.check(it.id) }
    var minutes = 60
    var at = initialAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
        ?: LocalDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MINUTES)
    if (initialAt != null) view.mode.check(view.modeAt.id)
    view.reboot.isChecked = initialReboot
    fun counting() = view.mode.checkedButtonId == view.modeIn.id
    fun render() {
        view.time.text = if (counting()) {
            getString(R.string.schedule_in_value, minutes / 60, minutes % 60)
        } else {
            formatDue(this, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        }
    }
    lateinit var dialog: AlertDialog
    var open = 0
    fun hold() {
        open++
        dialog.hide()
    }
    fun release() {
        if (--open == 0) dialog.show()
    }
    fun pickTime(title: Int, hour: Int, minute: Int, clock24: Boolean, picked: (Int, Int) -> Unit) =
        MaterialTimePicker.Builder()
            .setTimeFormat(if (clock24) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setInputMode(MaterialTimePicker.INPUT_MODE_KEYBOARD)
            .setHour(hour)
            .setMinute(minute)
            .setTitleText(title)
            .build()
            .apply {
                addOnPositiveButtonClickListener { picked(this.hour, this.minute) }
                addOnDismissListener { release() }
                viewLifecycleOwnerLiveData.observe(this@showScheduleDialog) { owner -> if (owner != null) requireView().styleTimePickerButtons() }
                hold()
                show(supportFragmentManager, null)
            }
    view.mode.addOnButtonCheckedListener { _, _, checked -> if (checked) render() }
    view.time.setOnClickListener {
        if (counting()) {
            pickTime(R.string.schedule_in, minutes / 60, minutes % 60, true) { h, m ->
                minutes = h * 60 + m
                render()
            }
            return@setOnClickListener
        }
        val today = MaterialDatePicker.todayInUtcMilliseconds()
        val selected = maxOf(today, at.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.schedule_at)
            .setSelection(selected)
            .setCalendarConstraints(
                CalendarConstraints.Builder()
                    .setStart(today)
                    .setOpenAt(selected)
                    .setValidator(DateValidatorPointForward.from(today))
                    .build()
            )
            .build()
            .apply {
                addOnDismissListener { release() }
                addOnPositiveButtonClickListener { day ->
                    val date = Instant.ofEpochMilli(day).atZone(ZoneOffset.UTC).toLocalDate()
                    pickTime(R.string.schedule_at, at.hour, at.minute, DateFormat.is24HourFormat(this@showScheduleDialog)) { h, m ->
                        at = date.atTime(h, m)
                        render()
                    }
                }
                hold()
                show(supportFragmentManager, null)
            }
    }
    render()
    var scheduled = false
    dialog = MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setTitle(R.string.schedule)
        .setView(view.root)
        .setNegativeButton(R.string.action_cancel, null)
        .setPositiveButton(R.string.schedule, null)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val time = if (counting()) {
                System.currentTimeMillis() + minutes * 60_000L
            } else {
                at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            if (time <= System.currentTimeMillis()) {
                showMessage(R.string.schedule_time_past, MessageType.WARNING)
                return@setOnClickListener
            }
            val kind = kindButtons.entries.firstOrNull { it.value.id == view.kinds.checkedButtonId }?.key ?: kinds.first()
            scheduled = true
            dialog.dismiss()
            onSchedule(kind, time, view.reboot.isChecked)
        }
    }
    dialog.showBlurred(this, onDismiss = { if (!scheduled) onDismiss?.invoke() })
}

fun AppCompatActivity.commitSchedule(kind: TaskKind, at: Long, reboot: Boolean, targets: List<TaskTarget>, onDone: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
        showMessage(R.string.schedule_alarm_permission, MessageType.WARNING, R.string.settings to {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:$packageName".toUri()))
        })
        onDone(false)
        return
    }
    fun add() {
        ScheduledTasks.add(kind, at, reboot, targets)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        showMessage(getString(R.string.schedule_set, formatDue(this, at)), MessageType.SUCCESS)
        onDone(true)
    }
    if (!ScheduledTasks.hasConflict(targets)) {
        add()
        return
    }
    showConfirmDialog(
        getString(R.string.schedule_replace_title),
        getString(R.string.schedule_replace_message),
        R.drawable.ic_schedule,
        onCancel = { onDone(false) }
    ) { add() }
}
