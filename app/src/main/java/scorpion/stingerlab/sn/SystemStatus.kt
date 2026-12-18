package scorpion.stingerlab.sn

import android.content.Context
import android.graphics.Typeface
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.view.Gravity
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.topjohnwu.superuser.Shell
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import scorpion.stingerlab.sn.databinding.DialogSystemStatusBinding
import scorpion.stingerlab.sn.databinding.ItemInfoHeaderBinding
import scorpion.stingerlab.sn.databinding.ItemStatusRowBinding
import scorpion.stingerlab.sn.store.Manager
import scorpion.stingerlab.sn.store.ManagerInfo
import scorpion.stingerlab.sn.store.ModuleInstaller
import scorpion.stingerlab.sn.store.RepoStore

private fun Context.exportStatus(report: String): Boolean {
    val temp = File(cacheDir, "system-status.txt").apply { writeText(report) }
    val target = "${ModuleInstaller.DOWNLOAD_DIR}/system-status-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ENGLISH).format(Date())}.txt"
    val saved = ModuleInstaller.copy(temp.path, target)
    temp.delete()
    if (saved) MediaScannerConnection.scanFile(this, arrayOf(target), null, null)
    return saved
}

internal class StatusRow(val label: String, val value: String)

internal class StatusSection(val title: String, val rows: List<StatusRow>, val numbered: Boolean = false)

private fun row(label: String, value: String?) = value?.takeIf { it.isNotBlank() }?.let { StatusRow(label, it) }

private fun row(label: String, count: Int) = row(label, count.takeIf { it > 0 }?.let { "$it ${if (it == 1) "Module" else "Modules"}" })

private fun shellLines(command: String): List<String> =
    Shell.cmd(command).exec().out.map { it.trim() }.filter { it.isNotEmpty() }

private fun managerVersion(info: ManagerInfo): String? {
    val bin = ModuleInstaller.quote(info.bin)
    if (info.type != Manager.MAGISK) return shellLines("$bin --version").firstOrNull()
    val out = shellLines("$bin -v; $bin -V")
    return if (out.size > 1) "${out[0]} (${out[1]})" else out.firstOrNull()
}

private fun builtInZygisk(info: ManagerInfo): Boolean =
    shellLines("${ModuleInstaller.quote(info.bin)} --sqlite \"SELECT value FROM settings WHERE key='zygisk'\"").contains("value=1")

private fun susfsVersion(): String? =
    shellLines("s=/data/adb/ksu/bin/ksu_susfs; [ -x \"\$s\" ] || s=\$(command -v ksu_susfs); [ -n \"\$s\" ] && \"\$s\" show version").firstOrNull()

private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    val parts = listOf(
        Measure(minutes / 1440, MeasureUnit.DAY),
        Measure(minutes / 60 % 24, MeasureUnit.HOUR),
        Measure(minutes % 60, MeasureUnit.MINUTE),
    ).dropWhile { it.number.toLong() == 0L }
    return MeasureFormat.getInstance(Locale.ENGLISH, MeasureFormat.FormatWidth.NARROW).formatMeasures(*parts.toTypedArray())
}

internal fun Context.statusSections(modules: List<MainActivity.Module>): List<StatusSection> {
    val info = ModuleInstaller.detect()
    val magisk = info?.takeIf { it.type == Manager.MAGISK }
    val zygisk = modules.filter { it.zygiskImpl }.joinToString { it.name }
    val meta = modules.filter { it.metaImpl }.joinToString { it.name }
    val enabled = modules.count { !it.disabled }
    val sys = shellLines("echo \"\$(getenforce)|\$(getprop ro.boot.slot_suffix)\"").firstOrNull().orEmpty().split('|')
    val uptime = SystemClock.elapsedRealtime()
    val repos = RepoStore.repos()
    val list = modules.sortedBy { it.name.lowercase() }.mapIndexed { i, m ->
        StatusRow(
            "${i + 1}",
            listOfNotNull(
                "Name: ${m.name} ${if (m.disabled) "\u2718" else "\u2714"}",
                m.id.takeIf { it.isNotBlank() }?.let { "ModuleID: $it" },
                m.version.takeIf { it.isNotBlank() && it != "?" }?.let { "Version: $it" },
                m.versionCode.takeIf { it.isNotBlank() }?.let { "VersionCode: $it" },
            ).joinToString("\n"),
        )
    }

    return listOf(
        StatusSection(
            "Root",
            listOfNotNull(
                row("Root manager", info?.type?.label ?: if (Shell.getShell().isRoot) "Unknown" else "Root not granted"),
                row("Reported version", info?.let(::managerVersion)),
            ),
        ),
        StatusSection(
            "Modules",
            listOfNotNull(
                row("Zygisk", zygisk.ifEmpty { if (magisk != null && builtInZygisk(magisk)) "Built-in" else "" }),
                row("Metamodule", meta),
                row("SUSFS", susfsVersion()),
                row("Installed", modules.size),
                row("Enabled", enabled),
                row("Disabled", modules.size - enabled),
                row("Reboot required", modules.count { it.pendingReboot }),
                row("Removing", modules.count { it.removing }),
                row("Storage", modules.sumOf { it.sizeKb }.takeIf { it > 0 }?.let { "${formatSize(it)} / ${formatSize(StatFs(Environment.getDataDirectory().path).totalBytes / 1024)}" }),
            ),
        ),
        StatusSection(
            "Device",
            listOfNotNull(
                row("Model", deviceModel),
                row("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
                row("Security patch", Build.VERSION.SECURITY_PATCH),
                row("Fingerprint", Build.FINGERPRINT),
                row("Architecture", Build.SUPPORTED_ABIS.firstOrNull()),
            ),
        ),
        StatusSection(
            "System",
            listOfNotNull(
                row("Kernel", System.getProperty("os.version")),
                row("SELinux", sys.getOrNull(0)?.trim()),
                row("Boot slot", sys.getOrNull(1)?.trim()?.removePrefix("_")?.uppercase()),
                row("Uptime", duration(uptime)),
                row("Last boot", SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ENGLISH).format(Date(System.currentTimeMillis() - uptime))),
            ),
        ),
        StatusSection(
            "STingerLab-SN",
            listOfNotNull(
                row("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"),
                row("Repositories", "${repos.count { it.enabled }} of ${repos.size} active"),
            ),
        ),
    ) + listOfNotNull(StatusSection("Module list", list, numbered = true).takeIf { list.isNotEmpty() })
}

private fun statusReport(sections: List<StatusSection>): String =
    sections.joinToString("\n\n") { section ->
        section.title + "\n" + section.rows.joinToString("\n") {
            if (section.numbered) "${it.label}. ${it.value.replace("\n", "\n" + " ".repeat(it.label.length + 2))}" else "${it.label}: ${it.value}"
        }
    }

fun AppCompatActivity.showSystemStatus(modules: List<MainActivity.Module>) {
    lifecycleScope.launch {
        val sections = withContext(Dispatchers.IO) { statusSections(modules) }
        if (isFinishing || isDestroyed) return@launch
        showStatus(sections, null)
    }
}

internal fun AppCompatActivity.showStatus(sections: List<StatusSection>, title: String?) {
    val binding = DialogSystemStatusBinding.inflate(layoutInflater)
    val vPad = (2 * resources.displayMetrics.density).toInt()
    sections.forEach { section ->
        binding.container.addView(ItemInfoHeaderBinding.inflate(layoutInflater, binding.container, false).root.apply { text = section.title })
        section.rows.forEach {
            val item = ItemStatusRowBinding.inflate(layoutInflater, binding.container, false)
            item.label.text = it.label
            if (section.numbered) {
                item.label.updateLayoutParams<LinearLayout.LayoutParams> { weight = 0.1f }
                val fields = LinearLayout(this@showStatus).apply { orientation = LinearLayout.VERTICAL }
                it.value.lines().forEach { line ->
                    val field = ItemStatusRowBinding.inflate(layoutInflater, fields, false)
                    field.root.setPadding(0, vPad, 0, vPad)
                    field.label.text = line.substringBefore(' ')
                    field.label.setTypeface(null, Typeface.BOLD)
                    field.label.updateLayoutParams<LinearLayout.LayoutParams> { gravity = Gravity.CENTER_VERTICAL }
                    field.value.text = line.substringAfter(' ')
                    fields.addView(field.root)
                }
                item.root.removeView(item.value)
                item.root.addView(fields, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f))
            } else {
                item.value.text = it.value
            }
            binding.container.addView(item.root)
        }
    }
    val dialog = MaterialAlertDialogBuilder(this@showStatus, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setView(binding.root)
        .setNegativeButton(R.string.close, null)
    if (title == null) {
        dialog.setPositiveButton(R.string.status_export) { _, _ ->
            lifecycleScope.launch {
                val saved = withContext(Dispatchers.IO) { exportStatus(statusReport(sections)) }
                if (saved) showMessage(getString(R.string.status_exported, ModuleInstaller.DOWNLOAD_FOLDER), MessageType.SUCCESS) else showMessage(R.string.file_save_failed, MessageType.ERROR)
            }
        }
    } else {
        dialog.setTitle(title)
    }
    dialog.showBlurred(this@showStatus)
}
