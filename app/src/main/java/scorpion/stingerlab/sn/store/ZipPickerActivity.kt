package scorpion.stingerlab.sn.store

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.FileSystemService
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.databinding.ActivityZipPickerBinding
import scorpion.stingerlab.sn.databinding.ItemZipBinding
import java.io.File

class ZipPickerActivity : AppCompatActivity(), FileSystemService.Listener {

    private class Entry(val name: String, val path: String, val directory: Boolean, val size: Long)

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {
        private var items: List<Entry> = emptyList()

        inner class Holder(val binding: ItemZipBinding) : RecyclerView.ViewHolder(binding.root)

        @SuppressLint("NotifyDataSetChanged")
        fun submit(list: List<Entry>) {
            items = list
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemZipBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val entry = items[position]
            val b = holder.binding
            b.icon.setImageResource(if (entry.directory) R.drawable.ic_folder else R.drawable.ic_file)
            b.name.text = entry.name
            b.meta.isVisible = !entry.directory
            if (!entry.directory) b.meta.text = Formatter.formatShortFileSize(holder.itemView.context, entry.size)
            b.check.isVisible = !entry.directory
            b.check.isChecked = entry.path in selected
            holder.itemView.setOnClickListener {
                val pos = holder.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                val e = items[pos]
                if (e.directory) {
                    currentPath = e.path
                    updateTitle()
                    load(currentPath)
                } else {
                    if (!selected.remove(e.path)) selected.add(e.path)
                    notifyItemChanged(pos)
                    updateButton()
                }
            }
        }
    }

    private lateinit var binding: ActivityZipPickerBinding
    private var fs: FileSystemManager? = null
    private var currentPath = START
    private val selected = LinkedHashSet<String>()
    private val adapter = Adapter()
    private val upCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            goUp()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
        binding = ActivityZipPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        savedInstanceState?.let { state ->
            state.getString(STATE_PATH)?.takeIf { !it.contains("..") && (it == ROOT || it.startsWith("$ROOT/")) }
                ?.let { currentPath = it }
            state.getStringArrayList(STATE_SELECTED)?.let { selected.addAll(it) }
        }
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationContentDescription(R.string.navigate_back)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.list.adapter = adapter
        binding.btnInstall.setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            startActivity(InstallActivity.fromPaths(this, ArrayList(selected)))
            finish()
        }
        onBackPressedDispatcher.addCallback(this, upCallback)
        updateTitle()
        updateButton()
        binding.info.setText(R.string.loading)
        binding.info.isVisible = true
        FileSystemService.start(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PATH, currentPath)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selected))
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
        binding.toolbar.title = if (currentPath == ROOT) getString(R.string.zip_picker_root) else File(currentPath).name
        upCallback.isEnabled = currentPath != ROOT
    }

    private fun updateButton() {
        val n = selected.size
        binding.btnInstall.isVisible = n > 0
        binding.btnInstall.text = if (n == 1) getString(R.string.install) else getString(R.string.install_bulk, n)
        binding.toolbar.subtitle = if (n > 0) getString(R.string.zip_selected_count, n) else null
    }

    private fun goUp() {
        val parent = File(currentPath).parent ?: return
        if (parent != ROOT && !parent.startsWith("$ROOT/")) return
        currentPath = parent
        updateTitle()
        load(currentPath)
    }

    private fun load(path: String) {
        val manager = fs ?: return
        App.executor.submit {
            val entries = try {
                val dir = manager.getFile(path)
                if (!dir.isDirectory) throw java.io.IOException("Not a directory")
                dir.listFiles().orEmpty()
                    .filter { !it.name.startsWith(".") && (it.isDirectory || it.name.endsWith(".zip", ignoreCase = true)) }
                    .map { file ->
                        val directory = file.isDirectory
                        Entry(file.name, file.path, directory, if (directory) 0L else file.length())
                    }
                    .sortedWith(compareByDescending<Entry> { it.directory }.thenBy { it.name.lowercase() })
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isDestroyed || path != currentPath) return@runOnUiThread
                if (entries == null && path != ROOT) {
                    currentPath = ROOT
                    updateTitle()
                    load(ROOT)
                    return@runOnUiThread
                }
                if (entries == null) {
                    adapter.submit(emptyList())
                    binding.info.setText(R.string.file_open_failed)
                    binding.info.isVisible = true
                } else {
                    adapter.submit(entries)
                    binding.info.setText(R.string.zip_picker_empty)
                    binding.info.isVisible = entries.isEmpty()
                }
            }
        }
    }

    companion object {
        private const val ROOT = "/storage/emulated/0"
        private const val START = "$ROOT/Download"
        private const val STATE_PATH = "state_path"
        private const val STATE_SELECTED = "state_selected"
    }
}
