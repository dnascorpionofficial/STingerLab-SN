package scorpion.stingerlab.sn

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.databinding.ActivityFileBrowserBinding
import scorpion.stingerlab.sn.databinding.ItemFileBinding
import java.io.File

internal class FileEntry(val name: String, val path: String, val directory: Boolean, val size: Long)

internal fun File.toEntry(): FileEntry {
    val directory = isDirectory
    return FileEntry(name, path, directory, if (directory) 0L else length())
}

internal fun Iterable<FileEntry>.sortedForListing(): List<FileEntry> =
    sortedWith(compareByDescending<FileEntry> { it.directory }.thenBy { it.name.lowercase() })

internal fun bindFileEntry(entry: FileEntry, icon: ImageView, name: TextView, meta: TextView) {
    icon.setImageResource(if (entry.directory) R.drawable.ic_folder else R.drawable.ic_file)
    name.text = entry.name
    meta.isVisible = !entry.directory
    if (!entry.directory) meta.text = Formatter.formatShortFileSize(meta.context, entry.size)
}

private class FileAdapter(private val onClick: (FileEntry) -> Unit) : RecyclerView.Adapter<FileAdapter.Holder>() {
    private var items: List<FileEntry> = emptyList()

    class Holder(val binding: ItemFileBinding) : RecyclerView.ViewHolder(binding.root)

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<FileEntry>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemFileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = items[position]
        bindFileEntry(entry, holder.binding.icon, holder.binding.name, holder.binding.meta)
        holder.itemView.setOnClickListener { onClick(entry) }
    }
}

class FileBrowserActivity : AppCompatActivity(), FileSystemService.Listener {
    private lateinit var binding: ActivityFileBrowserBinding
    private lateinit var rootPath: String
    private lateinit var currentPath: String
    private lateinit var moduleName: String
    private var fs: FileSystemManager? = null
    private val adapter = FileAdapter { entry -> open(entry) }
    private val upCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            goUp()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableClearEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityFileBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        if (id.isEmpty() || id.contains('/') || id.contains("..")) {
            finish()
            return
        }
        moduleName = intent.getStringExtra(EXTRA_NAME) ?: id
        rootPath = "/data/adb/modules/$id/webroot"
        currentPath = rootPath
        savedInstanceState?.getString(STATE_PATH)
            ?.takeIf { !it.contains("..") && (it == rootPath || it.startsWith("$rootPath/")) }
            ?.let { currentPath = it }

        binding.toolbar.setBackButton(this)
        binding.list.adapter = adapter
        onBackPressedDispatcher.addCallback(this, upCallback)
        updateTitle()
        binding.info.setText(R.string.loading)
        binding.info.isVisible = true
        FileSystemService.start(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PATH, currentPath)
    }

    override fun onResume() {
        super.onResume()
        if (fs != null) load(currentPath)
    }

    override fun onDestroy() {
        FileSystemService.removeListener(this)
        super.onDestroy()
    }

    override fun onServiceAvailable(fs: FileSystemManager) {
        this.fs = fs
        load(currentPath)
    }

    override fun onLaunchFailed() {
        binding.info.setText(R.string.please_grant_root)
        binding.info.isVisible = true
    }

    private fun updateTitle() {
        binding.toolbar.title = if (currentPath == rootPath) moduleName else currentPath.removePrefix("$rootPath/")
        upCallback.isEnabled = currentPath != rootPath
    }

    private fun goUp() {
        val parent = File(currentPath).parent ?: return
        if (!parent.startsWith(rootPath)) return
        currentPath = parent
        updateTitle()
        load(currentPath)
    }

    private fun open(entry: FileEntry) {
        if (entry.directory) {
            currentPath = entry.path
            updateTitle()
            load(currentPath)
        } else {
            startActivity(
                Intent(this, EditorActivity::class.java)
                    .putExtra(EditorActivity.EXTRA_PATH, entry.path)
                    .putExtra(EditorActivity.EXTRA_NAME, entry.name)
            )
        }
    }

    private fun load(path: String) {
        val manager = fs ?: return
        App.executor.submit {
            val entries = try {
                manager.getFile(path).listFiles().orEmpty().map { it.toEntry() }.sortedForListing()
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isDestroyed || path != currentPath) return@runOnUiThread
                if (entries == null) {
                    adapter.submit(emptyList())
                    binding.info.setText(R.string.file_open_failed)
                    binding.info.isVisible = true
                } else {
                    adapter.submit(entries)
                    binding.info.setText(R.string.folder_empty)
                    binding.info.isVisible = entries.isEmpty()
                }
            }
        }
    }

    companion object {
        const val EXTRA_ID = "module_id"
        const val EXTRA_NAME = "module_name"
        private const val STATE_PATH = "state_path"
    }
}
