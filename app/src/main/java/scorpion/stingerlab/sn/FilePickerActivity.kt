package scorpion.stingerlab.sn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.view.isVisible
import com.topjohnwu.superuser.nio.ExtendedFile
import com.topjohnwu.superuser.nio.FileSystemManager
import java.io.File
import java.io.IOException
import scorpion.stingerlab.sn.databinding.ActivityZipPickerBinding
import scorpion.stingerlab.sn.databinding.ItemZipBinding

internal class PickFile(private val save: Boolean = false) : ActivityResultContract<Pair<String, String>, String?>() {
    override fun createIntent(context: Context, input: Pair<String, String>) =
        Intent(context, FilePickerActivity::class.java)
            .putExtra(FilePickerActivity.EXTRA_PREFIX, input.first)
            .putExtra(FilePickerActivity.EXTRA_SUFFIX, input.second)
            .putExtra(FilePickerActivity.EXTRA_SAVE, save)

    override fun parseResult(resultCode: Int, intent: Intent?): String? =
        if (resultCode == Activity.RESULT_OK) intent?.getStringExtra(FilePickerActivity.EXTRA_PATH) else null
}

internal fun FileSystemManager.readNamed(path: String, prefix: String, extension: String, maxBytes: Long): String? {
    val file = getFile(path)
    val valid = file.name.startsWith(prefix) && file.name.endsWith(extension, ignoreCase = true) && file.length() <= maxBytes
    return if (valid) String(file.newInputStream().use { it.readBytes() }, Charsets.UTF_8) else null
}

class FilePickerActivity : FileListActivity() {
    private lateinit var binding: ActivityZipPickerBinding
    private var prefix = ""
    private var suffix = ""
    private var saving = false
    override val rootPath = STORAGE_ROOT
    override val startPath = STORAGE_START
    override val fallbackToRoot = true
    override val emptyText = R.string.file_picker_empty
    override val toolbar get() = binding.toolbar
    override val info get() = binding.info
    override val listView get() = binding.list
    override val adapter: EntryAdapter<ItemZipBinding> = EntryAdapter(
        ItemZipBinding::inflate,
        { b, entry ->
            bindFileEntry(entry, b.icon, b.name, b.meta, showDate = true)
            b.check.isVisible = false
        },
        { entry, _ ->
            if (entry.directory) {
                navigate(entry.path)
            } else if (!saving) {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_PATH, entry.path))
                finish()
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableClearEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityZipPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        prefix = intent.getStringExtra(EXTRA_PREFIX).orEmpty()
        suffix = intent.getStringExtra(EXTRA_SUFFIX).orEmpty()
        saving = intent.getBooleanExtra(EXTRA_SAVE, false)
        binding.toolbar.subtitle = "$prefix*$suffix"
        binding.actions.isVisible = saving
        binding.btnSchedule.isVisible = false
        binding.btnInstall.setText(R.string.save_here)
        binding.btnInstall.setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra(EXTRA_PATH, currentPath))
            finish()
        }
        startBrowsing(savedInstanceState)
    }

    override fun titleFor(path: String) = if (path == STORAGE_ROOT) getString(R.string.zip_picker_root) else File(path).name

    override fun children(dir: ExtendedFile): List<File> {
        if (!dir.isDirectory) throw IOException("Not a directory")
        return dir.listFiles().orEmpty().filter {
            !it.name.startsWith(".") && (it.isDirectory || (it.name.startsWith(prefix) && it.name.endsWith(suffix, ignoreCase = true)))
        }
    }

    internal companion object {
        const val EXTRA_PREFIX = "prefix"
        const val EXTRA_SUFFIX = "suffix"
        const val EXTRA_PATH = "path"
        const val EXTRA_SAVE = "save"
    }
}
