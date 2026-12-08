package scorpion.stingerlab.sn

import android.content.Intent
import android.os.Bundle
import com.topjohnwu.superuser.nio.ExtendedFile
import scorpion.stingerlab.sn.databinding.ActivityFileBrowserBinding
import scorpion.stingerlab.sn.databinding.ItemFileBinding

class FileBrowserActivity : FileListActivity() {
    private lateinit var binding: ActivityFileBrowserBinding
    private lateinit var moduleName: String
    override lateinit var rootPath: String
    override val emptyText = R.string.folder_empty
    override val toolbar get() = binding.toolbar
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
        rootPath = "/data/adb/modules/$id/webroot"
        startBrowsing(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun titleFor(path: String) = if (path == rootPath) moduleName else path.removePrefix("$rootPath/")

    override fun children(dir: ExtendedFile) = dir.listFiles().orEmpty().toList()

    private fun open(entry: FileEntry) {
        if (entry.directory) {
            navigate(entry.path)
        } else {
            startActivity(
                Intent(this, EditorActivity::class.java)
                    .putExtra(EditorActivity.EXTRA_PATH, entry.path)
                    .putExtra(EditorActivity.EXTRA_NAME, entry.name)
            )
        }
    }

    companion object {
        const val EXTRA_ID = "module_id"
        const val EXTRA_NAME = "module_name"
    }
}
