package scorpion.stingerlab.sn

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.color.MaterialColors
import com.topjohnwu.superuser.nio.ExtendedFile
import com.topjohnwu.superuser.nio.FileSystemManager
import java.io.File

internal const val STORAGE_ROOT = "/storage/emulated/0"
internal const val STORAGE_START = "$STORAGE_ROOT/Download"

internal fun Context.storageTitle(path: String) = getString(R.string.zip_picker_root) + path.removePrefix(STORAGE_ROOT)

internal class FileEntry(val name: String, val path: String, val directory: Boolean, val size: Long, val modified: Long)

internal fun File.toEntry(): FileEntry {
    val directory = isDirectory
    return FileEntry(name, path, directory, if (directory) 0L else length(), lastModified())
}

internal fun Iterable<FileEntry>.sortedForListing(): List<FileEntry> =
    sortedWith(compareByDescending<FileEntry> { it.directory }.thenBy { it.name.lowercase() })

internal fun bindFileEntry(entry: FileEntry, icon: ImageView, name: TextView, meta: TextView, showDate: Boolean = false) {
    icon.setImageResource(if (entry.directory) R.drawable.ic_folder else R.drawable.ic_file)
    name.text = entry.name
    val original = !entry.directory && isOriginalName(entry.name)
    icon.imageTintList = if (original) ColorStateList.valueOf(ORIGINAL_COLOR) else null
    name.setTextColor(if (original) ORIGINAL_COLOR else MaterialColors.getColor(name, com.google.android.material.R.attr.colorOnSurface))
    meta.isVisible = !entry.directory
    if (entry.directory) return
    val size = Formatter.formatShortFileSize(meta.context, entry.size)
    meta.text = if (showDate) {
        val date = DateUtils.formatDateTime(meta.context, entry.modified, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH)
        "$size · $date"
    } else size
}

internal class EntryAdapter<B : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup, Boolean) -> B,
    private val bind: (B, FileEntry) -> Unit,
    private val onClick: (FileEntry, Int) -> Unit,
) : RecyclerView.Adapter<EntryAdapter.Holder<B>>() {
    private var items: List<FileEntry> = emptyList()

    class Holder<B : ViewBinding>(val binding: B) : RecyclerView.ViewHolder(binding.root)

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<FileEntry>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder<B>, position: Int) {
        bind(holder.binding, items[position])
        holder.itemView.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) onClick(items[pos], pos)
        }
    }
}

abstract class FileListActivity : AppCompatActivity(), FileSystemService.Listener {
    protected abstract val rootPath: String
    protected abstract val emptyText: Int
    protected abstract val toolbar: Toolbar
    protected abstract val closeButton: View
    protected abstract val info: TextView
    protected abstract val listView: RecyclerView
    internal abstract val adapter: EntryAdapter<*>
    protected open val startPath: String get() = rootPath
    protected open val fallbackToRoot = false
    protected open val showParentEntry = false
    protected lateinit var currentPath: String
    protected var fs: FileSystemManager? = null
        private set
    private val upCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            goUp()
        }
    }

    protected abstract fun titleFor(path: String): String

    protected abstract fun children(dir: ExtendedFile): List<File>

    internal open fun listEntries(manager: FileSystemManager, path: String): List<FileEntry> =
        children(manager.getFile(path)).map { it.toEntry() }

    protected open fun inRoot(path: String) = path == rootPath || path.startsWith("$rootPath/")

    protected open fun parentOf(path: String) = File(path).parent?.takeIf { inRoot(it) }

    protected fun startBrowsing(state: Bundle?) {
        currentPath = state?.getString(STATE_PATH)?.takeIf { !it.contains("..") && inRoot(it) } ?: startPath
        toolbar.setBackButton(this)
        closeButton.setOnClickListener { finish() }
        listView.adapter = adapter
        onBackPressedDispatcher.addCallback(this, upCallback)
        updateTitle()
        info.setText(R.string.loading)
        info.isVisible = true
        FileSystemService.start(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PATH, currentPath)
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
        info.setText(R.string.please_grant_root)
        info.isVisible = true
    }

    protected fun reload() {
        if (fs != null) load(currentPath)
    }

    protected fun navigate(path: String) {
        currentPath = path
        updateTitle()
        load(path)
    }

    private fun updateTitle() {
        toolbar.setWrappedTitle(titleFor(currentPath))
        upCallback.isEnabled = currentPath != rootPath
    }

    private fun goUp() {
        parentOf(currentPath)?.let { navigate(it) }
    }

    private fun load(path: String) {
        val manager = fs ?: return
        App.executor.submit {
            val entries = try {
                listEntries(manager, path).sortedForListing()
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isDestroyed || path != currentPath) return@runOnUiThread
                if (entries == null && fallbackToRoot && path != rootPath) {
                    navigate(rootPath)
                    return@runOnUiThread
                }
                val parent = if (showParentEntry) parentOf(path) else null
                adapter.submit(listOfNotNull(parent?.let { FileEntry("..", it, true, 0L, 0L) }) + entries.orEmpty())
                info.setText(if (entries == null) R.string.file_open_failed else emptyText)
                info.isVisible = entries.isNullOrEmpty()
            }
        }
    }

    private companion object {
        const val STATE_PATH = "state_path"
    }
}
