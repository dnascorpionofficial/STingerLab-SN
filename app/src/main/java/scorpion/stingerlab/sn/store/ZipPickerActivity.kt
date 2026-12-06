package scorpion.stingerlab.sn.store

import android.os.Bundle
import androidx.core.view.isVisible
import com.topjohnwu.superuser.nio.ExtendedFile
import java.io.File
import java.io.IOException
import scorpion.stingerlab.sn.EntryAdapter
import scorpion.stingerlab.sn.FileListActivity
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.bindFileEntry
import scorpion.stingerlab.sn.databinding.ActivityZipPickerBinding
import scorpion.stingerlab.sn.databinding.ItemZipBinding
import scorpion.stingerlab.sn.enableClearEdgeToEdge
import scorpion.stingerlab.sn.fitSystemBars

class ZipPickerActivity : FileListActivity() {
    private lateinit var binding: ActivityZipPickerBinding
    private val selected = LinkedHashSet<String>()
    override val rootPath = ROOT
    override val startPath = START
    override val fallbackToRoot = true
    override val emptyText = R.string.zip_picker_empty
    override val toolbar get() = binding.toolbar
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
        updateButton()
        startBrowsing(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selected))
    }

    override fun titleFor(path: String) = if (path == ROOT) getString(R.string.zip_picker_root) else File(path).name

    override fun children(dir: ExtendedFile): List<File> {
        if (!dir.isDirectory) throw IOException("Not a directory")
        return dir.listFiles().orEmpty()
            .filter { !it.name.startsWith(".") && (it.isDirectory || it.name.endsWith(".zip", ignoreCase = true)) }
    }

    private fun updateButton() {
        val n = selected.size
        binding.btnInstall.isVisible = n > 0
        binding.btnInstall.text = if (n == 1) getString(R.string.install) else getString(R.string.install_bulk, n)
        binding.toolbar.subtitle = if (n > 0) getString(R.string.zip_selected_count, n) else null
    }

    private companion object {
        const val ROOT = "/storage/emulated/0"
        const val START = "$ROOT/Download"
        const val STATE_SELECTED = "state_selected"
    }
}
