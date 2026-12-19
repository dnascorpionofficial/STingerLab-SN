package scorpion.stingerlab.sn.store

import android.content.ClipboardManager
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.topjohnwu.superuser.nio.ExtendedFile
import java.io.File
import java.io.IOException
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.EntryAdapter
import scorpion.stingerlab.sn.FileListActivity
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.STORAGE_ROOT
import scorpion.stingerlab.sn.STORAGE_START
import scorpion.stingerlab.sn.MessageType
import scorpion.stingerlab.sn.bindFileEntry
import scorpion.stingerlab.sn.commitSchedule
import scorpion.stingerlab.sn.databinding.ActivityZipPickerBinding
import scorpion.stingerlab.sn.databinding.DialogLinkBinding
import scorpion.stingerlab.sn.databinding.ItemZipBinding
import scorpion.stingerlab.sn.enableClearEdgeToEdge
import scorpion.stingerlab.sn.fitSystemBars
import scorpion.stingerlab.sn.showBlurred
import scorpion.stingerlab.sn.showMessage
import scorpion.stingerlab.sn.showScheduleDialog
import scorpion.stingerlab.sn.storageTitle

class ZipPickerActivity : FileListActivity() {
    private lateinit var binding: ActivityZipPickerBinding
    private val selected = LinkedHashSet<String>()
    override val rootPath = STORAGE_ROOT
    override val startPath = STORAGE_START
    override val fallbackToRoot = true
    override val emptyText = R.string.zip_picker_empty
    override val toolbar get() = binding.toolbar
    override val closeButton get() = binding.btnClose.root
    override val info get() = binding.info
    override val listView get() = binding.list
    override val adapter: EntryAdapter<ItemZipBinding> = EntryAdapter(
        ItemZipBinding::inflate,
        { b, entry ->
            bindFileEntry(entry, b.icon, b.name, b.meta, showDate = true)
            b.check.isVisible = !entry.directory
            b.check.isChecked = entry.path in selected
        },
        { entry, pos ->
            if (entry.directory) {
                navigate(entry.path)
            } else {
                if (!selected.remove(entry.path)) selected.add(entry.path)
                adapter.notifyItemChanged(pos)
                updateButton()
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableClearEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityZipPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        savedInstanceState?.getStringArrayList(STATE_SELECTED)?.let { selected.addAll(it) }
        binding.btnInstall.setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            startActivity(InstallActivity.fromPaths(this, ArrayList(selected)))
            finish()
        }
        binding.btnSchedule.setOnClickListener {
            val paths = selected.toList()
            if (paths.isEmpty()) return@setOnClickListener
            showScheduleDialog(listOf(TaskKind.INSTALL)) { _, at, reboot -> stage(paths, at, reboot) }
        }
        binding.toolbar.inflateMenu(R.menu.zip_picker_menu)
        binding.toolbar.setOnMenuItemClickListener {
            showLinkDialog()
            true
        }
        updateButton()
        startBrowsing(savedInstanceState)
    }

    private fun showLinkDialog() {
        val input = DialogLinkBinding.inflate(layoutInflater)
        val clip = getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty().trim()
        if (LINK.matches(clip)) input.urlInput.setText(clip)
        val dialog = MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(R.string.install_link)
            .setView(input.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.install, null)
            .create()
        dialog.showBlurred(this)
        val confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        confirm.setOnClickListener {
            val link = input.urlInput.text?.toString().orEmpty().trim()
            if (!LINK.matches(link)) {
                input.urlLayout.error = getString(R.string.install_link_invalid)
                return@setOnClickListener
            }
            input.urlLayout.error = null
            confirm.isEnabled = false
            App.executor.execute {
                val result = runCatching { LinkResolver.resolve(link) }
                runOnUiThread {
                    result.onSuccess { url ->
                        dialog.dismiss()
                        startActivity(InstallActivity.fromUrl(this, url, "", origin = TaskOrigin.LINK))
                        finish()
                    }.onFailure {
                        confirm.isEnabled = true
                        input.urlLayout.error = getString(R.string.download_failed, it.message.orEmpty())
                    }
                }
            }
        }
    }

    private fun stage(paths: List<String>, at: Long, reboot: Boolean) {
        val manager = fs ?: return
        App.executor.execute {
            val dir = ScheduledTasks.newStagingDir()
            val targets = paths.mapIndexedNotNull { i, path ->
                val zip = File(dir, "$i-${path.substringAfterLast('/')}")
                val props = runCatching {
                    manager.getFile(path).newInputStream().use { src -> zip.outputStream().use { src.copyTo(it) } }
                    ModuleInstaller.readProps(zip)
                }.getOrNull()
                if (props == null) {
                    zip.delete()
                    return@mapIndexedNotNull null
                }
                TaskTarget(props["id"].orEmpty(), props["name"].orEmpty().ifEmpty { zip.name.substringAfter('-') }, zip.path, origin = TaskOrigin.FILE)
            }
            runOnUiThread {
                if (targets.isEmpty() || isFinishing || isDestroyed) {
                    dir.deleteRecursively()
                    if (targets.isEmpty()) showMessage(R.string.install_not_module, MessageType.ERROR)
                    return@runOnUiThread
                }
                commitSchedule(TaskKind.INSTALL, at, reboot, targets) { done ->
                    if (done) finish() else dir.deleteRecursively()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selected))
    }

    override fun titleFor(path: String) = storageTitle(path)

    override fun children(dir: ExtendedFile): List<File> {
        if (!dir.isDirectory) throw IOException("Not a directory")
        return dir.listFiles().orEmpty()
            .filter { !it.name.startsWith(".") && (it.isDirectory || it.name.endsWith(".zip", ignoreCase = true)) }
    }

    private fun updateButton() {
        val n = selected.size
        binding.actions.isVisible = n > 0
        binding.btnInstall.text = if (n == 1) getString(R.string.install) else getString(R.string.install_bulk, n)
        binding.toolbar.subtitle = if (n > 0) getString(R.string.zip_selected_count, n) else null
    }

    private companion object {
        const val STATE_SELECTED = "state_selected"
        val LINK = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
    }
}
