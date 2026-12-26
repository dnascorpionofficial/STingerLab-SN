package scorpion.stingerlab.sn.store

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.KEY_HIDDEN
import scorpion.stingerlab.sn.KEY_OPT_ICONS
import scorpion.stingerlab.sn.MessageType
import scorpion.stingerlab.sn.PREFS_SETTINGS
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.UpdateNotifier
import scorpion.stingerlab.sn.SortOption
import scorpion.stingerlab.sn.databinding.ActivityMainBinding
import scorpion.stingerlab.sn.databinding.ItemRepoBinding
import scorpion.stingerlab.sn.databinding.ItemStoreModuleBinding
import scorpion.stingerlab.sn.databinding.SheetReposBinding
import scorpion.stingerlab.sn.scheduleLabel
import scorpion.stingerlab.sn.setExpandedContent
import scorpion.stingerlab.sn.showMessage

private const val KEY_STORE_SORT = "store_sort"
private const val STATE_FILTER = "store_filter"
private const val STATE_SEARCH = "store_search"

@SuppressLint("NotifyDataSetChanged")
class StoreScreen(
    private val activity: AppCompatActivity,
    private val binding: ActivityMainBinding,
    private val onChange: () -> Unit,
    private val onCatalog: () -> Unit,
) {

    private enum class Filter(val chip: Int) {
        ALL(R.id.chip_all),
        INSTALLED(R.id.chip_installed),
        UPDATES(R.id.chip_updates),
    }

    private enum class Sort(val id: String, val icon: Int, val label: Int) {
        NAME_ASC("name_asc", R.drawable.ic_sort_az, R.string.sort_name_asc),
        NAME_DESC("name_desc", R.drawable.ic_sort_za, R.string.sort_name_desc),
        UPDATED("updated", R.drawable.ic_schedule, R.string.sort_recently_updated),
        INSTALLED_FIRST("installed_first", R.drawable.ic_download, R.string.sort_installed_first),
        STARS("stars", R.drawable.ic_star, R.string.sort_star_count),
    }

    private val prefs = activity.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
    private val adapter = Adapter()
    private var catalog: List<StoreModule> = emptyList()
    private var installed: Map<String, InstalledModule> = emptyMap()
    private val localIcons = HashMap<String, Bitmap?>()
    private var shown: List<StoreModule> = emptyList()
    private var searchText = ""
    private var filter = Filter.ALL
    private var sort = Sort.entries.firstOrNull { it.id == prefs.getString(KEY_STORE_SORT, null) } ?: Sort.NAME_ASC
    private var started = false
    private var loaded = false
    private var stale = false
    private var noRepos = RepoStore.repos().none { it.enabled }
    private var iconsOn = prefs.getBoolean(KEY_OPT_ICONS, true)
    private var hidden: Set<String> = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
    private var notifying = UpdateNotifier.keys()
    private var filterCount = 0

    val query get() = searchText

    val sortable get() = filter == Filter.ALL

    private val gone get() = activity.isFinishing || activity.isDestroyed

    init {
        binding.chips.setOnCheckedStateChangeListener { _, ids ->
            filter = Filter.entries.firstOrNull { it.chip == ids.firstOrNull() } ?: Filter.ALL
            applyFilter()
        }
        binding.storeList.adapter = adapter
        binding.storeSwipe.onRefresh = { load(false) }
        binding.btnAdd.setOnClickListener { showRepos() }
    }

    fun navCounts(): Map<Int, Int> = if (started && catalog.isNotEmpty()) mapOf(R.id.nav_store to filterCount) else emptyMap()

    fun saveState(out: Bundle) {
        out.putString(STATE_FILTER, filter.name)
        out.putString(STATE_SEARCH, searchText)
    }

    fun restoreState(state: Bundle) {
        searchText = state.getString(STATE_SEARCH).orEmpty()
        binding.chips.check(Filter.valueOf(state.getString(STATE_FILTER) ?: Filter.ALL.name).chip)
    }

    fun onShown() {
        syncPrefs()
        if (started) {
            refreshStale()
            return
        }
        started = true
        StorePrefetch.installed?.let { installed = it }
        StorePrefetch.catalog?.let { catalog = it }
        if (catalog.isNotEmpty()) applyFilter()
        load()
    }

    fun onResume(visible: Boolean) {
        if (LabState.modulesChanged) stale = true
        if (!visible) return
        syncPrefs()
        refreshStale()
    }

    fun search(query: String) {
        searchText = query
        applyFilter()
    }

    fun syncPrefs() {
        val icons = prefs.getBoolean(KEY_OPT_ICONS, true)
        val hid = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
        val notify = UpdateNotifier.keys()
        if (icons != iconsOn || hid != hidden || notify != notifying) {
            iconsOn = icons
            hidden = hid
            notifying = notify
            adapter.notifyDataSetChanged()
        }
    }

    fun refreshTags() = adapter.notifyDataSetChanged()

    fun scrollToTop() = binding.storeList.smoothScrollToPosition(0)

    private fun refreshStale() {
        if (!stale || !loaded) return
        stale = false
        loadInstalled()
    }

    private fun load(bar: Boolean = true) {
        noRepos = RepoStore.repos().none { it.enabled }
        if (bar) binding.refreshBar.show()
        App.executor.execute {
            if (!loaded && catalog.isEmpty()) {
                RepoStore.cachedAll()?.let { snapshot ->
                    activity.runOnUiThread {
                        if (gone || loaded) return@runOnUiThread
                        catalog = snapshot
                        localIcons.clear()
                        applyFilter()
                    }
                }
            }
            val inst = readInstalled()
            val result = RepoStore.loadAll()
            activity.runOnUiThread {
                if (gone) return@runOnUiThread
                val changed = result.modules != catalog || inst != installed
                loaded = true
                binding.refreshBar.hide()
                StorePrefetch.catalog = result.modules
                catalog = result.modules
                installed = inst
                onCatalog()
                binding.storeSwipe.isRefreshing = false
                if (result.failed > 0) activity.showMessage(R.string.store_load_failed, MessageType.ERROR)
                else if (result.cached) activity.showMessage(R.string.store_cached)
                if (changed) {
                    localIcons.clear()
                    applyFilter()
                } else {
                    updateEmptyState()
                }
            }
        }
    }

    private fun loadInstalled() {
        App.executor.execute {
            val inst = readInstalled()
            activity.runOnUiThread {
                if (gone) return@runOnUiThread
                installed = inst
                localIcons.clear()
                applyFilter()
            }
        }
    }

    private fun readInstalled(): Map<String, InstalledModule> = try {
        InstalledModules.read().associateBy { it.key }.also { StorePrefetch.installed = it }
    } catch (e: Throwable) {
        emptyMap()
    }

    private fun hasUpdate(m: StoreModule): Boolean {
        val cur = installedFor(m) ?: return false
        return (m.latest?.versionCode ?: 0L) > cur.versionCode
    }

    private fun installedFor(m: StoreModule): InstalledModule? =
        installed[InstalledModules.key(m.id)]?.takeIf { ModuleSource.matches(it, m) }

    private fun normalize(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun applyFilter() {
        val q = normalize(searchText)
        val inFilter = catalog.filter { m ->
            when (filter) {
                Filter.ALL -> true
                Filter.INSTALLED -> installedFor(m) != null
                Filter.UPDATES -> hasUpdate(m)
            }
        }
        shown = inFilter.filter { m ->
            q.isEmpty() || normalize(m.name + m.id + m.author + m.description + m.category).contains(q)
        }.sortedWith(comparator())
        filterCount = inFilter.size
        val count = if (catalog.isEmpty()) "" else " ${inFilter.size}"
        binding.chipAll.text = activity.getString(R.string.store_filter_all) + if (filter == Filter.ALL) count else ""
        binding.chipInstalled.text = activity.getString(R.string.store_filter_installed) + if (filter == Filter.INSTALLED) count else ""
        binding.chipUpdates.text = activity.getString(R.string.store_filter_updates) + if (filter == Filter.UPDATES) count else ""
        adapter.notifyDataSetChanged()
        updateEmptyState()
        onChange()
    }

    fun updateEmptyState() {
        binding.storeEmpty.isVisible = binding.storeSwipe.isVisible && loaded && shown.isEmpty()
        binding.emptyTitle.setText(if (noRepos) R.string.store_empty_title else R.string.no_modules_found)
        binding.emptyMessage.isVisible = noRepos
        binding.btnAdd.isVisible = noRepos
    }

    private fun comparator(): Comparator<StoreModule> {
        val byName = compareBy<StoreModule> { it.sortName }.thenBy { it.name }
        if (filter != Filter.ALL) return byName
        return when (sort) {
            Sort.NAME_ASC -> byName
            Sort.NAME_DESC -> byName.reversed()
            Sort.UPDATED -> compareByDescending<StoreModule> { it.latest?.timestamp ?: 0L }.then(byName)
            Sort.INSTALLED_FIRST -> compareBy<StoreModule> { if (installedFor(it) != null) 0 else 1 }.then(byName)
            Sort.STARS -> compareByDescending<StoreModule> { it.stars }.then(byName)
        }
    }

    fun sortOptions() = Sort.entries.map { option ->
        SortOption(option.icon, option.label, option == sort) {
            sort = option
            prefs.edit { putString(KEY_STORE_SORT, option.id) }
            applyFilter()
            binding.storeList.scrollToPosition(0)
        }
    }

    fun showRepos() {
        val dialog = BottomSheetDialog(activity)
        val sheet = SheetReposBinding.inflate(activity.layoutInflater)
        var changed = false

        fun render() {
            sheet.repoList.removeAllViews()
            RepoStore.repos().forEach { repo ->
                val row = ItemRepoBinding.inflate(activity.layoutInflater, sheet.repoList, false)
                row.repoName.text = repo.name
                row.repoUrl.text = RepoStore.label(repo.url)
                row.repoSwitch.isChecked = repo.enabled
                row.repoDefault.isVisible = repo.builtin
                row.repoDelete.isVisible = !repo.builtin
                row.repoSwitch.setOnCheckedChangeListener { _, on ->
                    RepoStore.setEnabled(repo.url, on)
                    changed = true
                }
                row.repoDelete.setOnClickListener {
                    RepoStore.remove(repo.url)
                    changed = true
                    render()
                }
                sheet.repoList.addView(row.root)
            }
            sheet.repoList.isVisible = sheet.repoList.childCount > 0
        }
        render()

        sheet.btnAddRepo.setOnClickListener {
            val url = RepoStore.normalize(sheet.urlInput.text?.toString().orEmpty())
            if (url.isEmpty()) {
                sheet.urlLayout.error = activity.getString(R.string.repo_invalid, sheet.urlInput.text?.toString().orEmpty())
                return@setOnClickListener
            }
            if (RepoStore.isDefault(url) || RepoStore.repos().any { it.url == url }) {
                sheet.urlLayout.error = activity.getString(R.string.repo_exists)
                return@setOnClickListener
            }
            sheet.urlLayout.error = null
            sheet.btnAddRepo.isEnabled = false
            sheet.btnAddRepo.setText(R.string.repo_checking)
            App.executor.execute {
                var found: RepoStore.Added? = null
                var error = ""
                try {
                    found = RepoStore.validate(url)
                } catch (e: Exception) {
                    error = e.message.orEmpty()
                }
                val info = found
                activity.runOnUiThread {
                    sheet.btnAddRepo.isEnabled = true
                    sheet.btnAddRepo.setText(R.string.store_add_repo)
                    if (info == null) {
                        sheet.urlLayout.error = activity.getString(R.string.repo_invalid, error)
                    } else if (info.existing.isNotEmpty()) {
                        sheet.urlLayout.error = activity.getString(R.string.repo_module_exists, info.existing)
                    } else if (!RepoStore.add(info.url, info.name)) {
                        sheet.urlLayout.error = activity.getString(R.string.repo_exists)
                    } else {
                        changed = true
                        sheet.urlInput.setText("")
                        activity.showMessage(activity.getString(R.string.repo_added, info.name, info.count), MessageType.SUCCESS, anchor = sheet.root)
                        render()
                    }
                }
            }
        }

        dialog.setOnDismissListener {
            if (changed) {
                StorePrefetch.catalog = null
                load()
            }
        }
        dialog.setExpandedContent(sheet.root)
        dialog.show()
    }

    private fun showLocalIcon(b: ItemStoreModuleBinding, id: String) {
        val key = "local:$id"
        b.icon.tag = key
        if (localIcons.containsKey(id)) {
            localIcons[id]?.let { b.icon.setImageBitmap(it) }
            return
        }
        App.executor.execute {
            val bmp = try {
                ModuleIcons.load(id)
            } catch (e: Throwable) {
                null
            }
            App.handler.post {
                if (gone) return@post
                localIcons[id] = bmp
                if (bmp != null && b.icon.tag == key) b.icon.setImageBitmap(bmp)
            }
        }
    }

    private inner class Holder(val b: ItemStoreModuleBinding) : RecyclerView.ViewHolder(b.root)

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemStoreModuleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = shown.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val m = shown[position]
            val b = holder.b
            val latest = m.latest
            val cur = installedFor(m)
            val update = hasUpdate(m)
            b.name.text = m.name
            val ver = latest?.let { if (it.versionCode > 0) "${it.version} (${it.versionCode})" else it.version }
            b.meta.text = listOfNotNull(ver, m.author.ifEmpty { null }).joinToString(" \u00b7 ")
            b.desc.text = m.description
            b.desc.isVisible = m.description.isNotEmpty()
            b.iconFrame.isVisible = iconsOn
            b.icon.tag = null
            if (iconsOn) {
                val placeholder = ModuleIcons.placeholder(cur?.hasWebUI ?: m.webui ?: false)
                b.icon.setImageResource(placeholder)
                if (m.icon.isNotEmpty()) {
                    IconLoader.load(b.icon, m.icon, placeholder)
                } else if (cur != null) {
                    showLocalIcon(b, cur.id)
                }
            }
            b.stars.isVisible = m.stars > 0
            if (m.stars > 0) b.stars.text = NumberFormat.getIntegerInstance().format(m.stars)
            val time = latest?.timestamp ?: 0L
            b.date.isVisible = time > 0
            if (time > 0) b.date.text = DateFormat.getDateInstance(DateFormat.LONG).format(Date(time))
            val size = latest?.size ?: 0L
            b.size.isVisible = size > 0
            if (size > 0) b.size.text = Formatter.formatShortFileSize(activity, size)
            b.badgeArchived.isVisible = m.archived
            b.category.isVisible = m.category.isNotEmpty()
            b.category.text = m.category
            b.badgeInstalled.isVisible = cur != null && !update
            b.badgeReboot.isVisible = cur?.pendingReboot == true
            val scheduled = ScheduledTasks.taskFor(cur?.id ?: m.id)
            b.badgeScheduled.isVisible = scheduled != null
            if (scheduled != null) b.badgeScheduled.text = activity.scheduleLabel(scheduled)
            b.badgeUpdate.isVisible = update
            b.badgeRemoving.isVisible = cur?.removing == true
            b.badgeDisabled.isVisible = cur?.disabled == true
            b.badgeHidden.isVisible = cur != null && cur.id in hidden
            b.badgeNotify.isVisible = InstalledModules.key(m.id) in notifying
            b.badgePrerelease.isVisible = latest?.prerelease == true
            val rows = listOf(b.metaRow, b.tags, b.statusTags)
            rows.forEach { row -> row.isVisible = row.children.any { it.isVisible } }
            b.footerDivider.isVisible = rows.any { it.isVisible }
            b.root.setOnClickListener {
                activity.startActivity(
                    Intent(activity, ModuleDetailActivity::class.java)
                        .putExtra(ModuleDetailActivity.EXTRA_ID, m.id)
                        .putExtra(ModuleDetailActivity.EXTRA_STORE, m.toJson().toString())
                )
            }
        }
    }
}
