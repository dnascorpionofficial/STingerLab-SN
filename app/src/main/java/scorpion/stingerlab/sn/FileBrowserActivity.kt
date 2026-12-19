package scorpion.stingerlab.sn

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.topjohnwu.superuser.nio.ExtendedFile
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.databinding.ActivityFileBrowserBinding
import scorpion.stingerlab.sn.databinding.ItemFileBinding
import scorpion.stingerlab.sn.databinding.ItemSheetGroupBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding

class FileBrowserActivity : FileListActivity() {
    private lateinit var binding: ActivityFileBrowserBinding
    private lateinit var moduleName: String
    private lateinit var moduleDir: String
    private lateinit var dataDir: String
    override val rootPath = "/data/adb"
    override val startPath get() = "$moduleDir/webroot"
    override val fallbackToRoot = true
    override val showParentEntry = true
    override val emptyText = R.string.folder_empty
    override val toolbar get() = binding.toolbar
    override val closeButton get() = binding.btnClose.root
    override val info get() = binding.info
    override val listView get() = binding.list
    override val adapter = EntryAdapter<ItemFileBinding>(
        ItemFileBinding::inflate,
        { b, entry -> bindFileEntry(entry, b.icon, b.name, b.meta, showDate = true) },
        { entry, _ -> open(entry) },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableClearEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityFileBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)

        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        if (id.isEmpty() || id.contains('/') || id.contains("..")) {
            finish()
            return
        }
        moduleName = intent.getStringExtra(EXTRA_NAME) ?: id
        moduleDir = "$rootPath/modules/$id"
        dataDir = "$rootPath/$id"
        binding.toolbar.inflateMenu(R.menu.file_browser_menu)
        binding.toolbar.setOnMenuItemClickListener {
            finish()
            true
        }
        startBrowsing(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun titleFor(path: String) = if (path == rootPath) moduleName else path

    override fun children(dir: ExtendedFile) = dir.listFiles().orEmpty().toList()

    override fun listEntries(manager: FileSystemManager, path: String): List<FileEntry> {
        if (path != rootPath) return super.listEntries(manager, path)
        return listOf(moduleDir, dataDir)
            .filter { manager.getFile(it).isDirectory }
            .map { FileEntry(it, it, true, 0L, 0L) }
    }

    override fun inRoot(path: String) = path == rootPath || within(path, moduleDir) || within(path, dataDir)

    override fun parentOf(path: String) = if (path == moduleDir) rootPath else super.parentOf(path)

    private fun within(path: String, dir: String) = path == dir || path.startsWith("$dir/")

    private fun open(entry: FileEntry) {
        when {
            entry.directory -> navigate(entry.path)
            isOriginalName(entry.name) -> showOriginalSheet(entry)
            else -> openEditor(entry)
        }
    }

    private fun openEditor(entry: FileEntry) {
        startActivity(
            Intent(this, EditorActivity::class.java)
                .putExtra(EditorActivity.EXTRA_PATH, entry.path)
                .putExtra(EditorActivity.EXTRA_NAME, entry.name)
        )
    }

    private fun showOriginalSheet(entry: FileEntry) {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = entry.name
        val group = ItemSheetGroupBinding.inflate(layoutInflater, sheet.actions, false)
        group.title.visibility = View.GONE
        sheet.actions.addView(group.root)
        sheetAction(dialog, group.body, R.drawable.ic_visibility, R.string.original_open) { openEditor(entry) }
        sheetAction(dialog, group.body, R.drawable.ic_history, R.string.original_restore) {
            showConfirmDialog(
                getString(R.string.original_restore_title),
                getString(R.string.original_restore_message),
                R.drawable.ic_history
            ) { runAction(R.string.original_restored) { restoreOriginal(entry.path) } }
        }
        sheetAction(dialog, group.body, R.drawable.ic_delete, R.string.original_delete, danger = true) {
            showConfirmDialog(
                getString(R.string.original_delete_title),
                getString(R.string.original_delete_message),
                R.drawable.ic_delete
            ) { runAction(R.string.original_deleted) { deleteOriginal(entry.path) } }
        }
        dialog.setExpandedContent(sheet.root)
        dialog.showBlurred(this)
    }

    private fun runAction(success: Int, block: () -> Boolean) {
        App.executor.submit {
            val ok = block()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                showMessage(if (ok) success else R.string.original_action_failed, if (ok) MessageType.SUCCESS else MessageType.ERROR)
                reload()
            }
        }
    }

    companion object {
        const val EXTRA_ID = "module_id"
        const val EXTRA_NAME = "module_name"
    }
}
