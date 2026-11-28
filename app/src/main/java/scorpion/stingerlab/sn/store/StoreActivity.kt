package scorpion.stingerlab.sn.store

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.text.format.Formatter
import android.text.style.RelativeSizeSpan
import android.view.MotionEvent
import android.view.View
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.RecyclerView
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.CenteredSizeSpan
import scorpion.stingerlab.sn.TITLE_NAME_SCALE
import scorpion.stingerlab.sn.TITLE_VERSION_SCALE
import scorpion.stingerlab.sn.NavItem
import scorpion.stingerlab.sn.NavTab
import scorpion.stingerlab.sn.KEY_OPT_ICONS
import scorpion.stingerlab.sn.PREFS_SETTINGS
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.TabSwipe
import scorpion.stingerlab.sn.TabAxis
import scorpion.stingerlab.sn.axisEnter
import scorpion.stingerlab.sn.axisExit
import scorpion.stingerlab.sn.attachContent
import scorpion.stingerlab.sn.floatOverSystemBars
import scorpion.stingerlab.sn.DrawerCallbacks
import scorpion.stingerlab.sn.bindSettingsDrawer
import scorpion.stingerlab.sn.fadeTransition
import scorpion.stingerlab.sn.navTabCount
import scorpion.stingerlab.sn.showInfoDialog
import scorpion.stingerlab.sn.UpdateChecker
import scorpion.stingerlab.sn.moduleNavCounts
import scorpion.stingerlab.sn.navTabs
import scorpion.stingerlab.sn.selectTab
import scorpion.stingerlab.sn.setNavTabs
import scorpion.stingerlab.sn.databinding.ActivityStoreBinding
import scorpion.stingerlab.sn.databinding.ItemRepoBinding
import scorpion.stingerlab.sn.databinding.ItemStoreModuleBinding
import scorpion.stingerlab.sn.databinding.SheetReposBinding
import scorpion.stingerlab.sn.showToast

private const val KEY_STORE_SORT = "store_sort"

@SuppressLint("NotifyDataSetChanged")
class StoreActivity : AppCompatActivity() {

    private enum class Filter { ALL, INSTALLED, UPDATES }

    private enum class Sort(val id: String, val label: Int) {
        NAME_ASC("name_asc", R.string.sort_name_asc),
        NAME_DESC("name_desc", R.string.sort_name_desc),
        UPDATED("updated", R.string.sort_recently_updated),
        INSTALLED_FIRST("installed_first", R.string.sort_installed_first),
        STARS("stars", R.string.sort_star_count),
    }

    private companion object {
        const val ENTER_FALLBACK_MS = 220L

        @Volatile
        var installedMemo: Map<String, InstalledModule>? = null
    }

    private lateinit var binding: ActivityStoreBinding
    private val adapter = Adapter()
    private var catalog: List<StoreModule> = emptyList()
    private var installed: Map<String, InstalledModule> = emptyMap()
    private val localIcons = HashMap<String, Bitmap?>()
    private var shown: List<StoreModule> = emptyList()
    private var searchText = ""
    private var filter = Filter.ALL
    private var sort = Sort.NAME_ASC
    private var loaded = false
    private var iconsOn = true
    private var filterCount = 0
    private var tabs: List<NavTab> = emptyList()
    private var leaving = false
    private var enterAxis = 0
    private var entered = true
    private var settingTabs = false
    private val drawerBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = binding.drawer.closeDrawer(GravityCompat.START)
    }
    private val tabSwipe by lazy { TabSwipe(this, binding.swipe, enabled = { !binding.drawer.isDrawerOpen(GravityCompat.START) }, onSwipe = ::onTabSwipe) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
        binding = ActivityStoreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.title = buildSpannedString {
            inSpans(RelativeSizeSpan(TITLE_NAME_SCALE)) { append("${getString(R.string.app_name)} ") }
            inSpans(CenteredSizeSpan(TITLE_VERSION_SCALE, TITLE_NAME_SCALE)) { append(UpdateChecker.installedLabel()) }
        }
        binding.toolbar.inflateMenu(R.menu.store_menu)
        binding.toolbar.setNavigationIcon(R.drawable.ic_menu)
        binding.toolbar.setNavigationContentDescription(R.string.open_menu)
        binding.toolbar.children.filterIsInstance<ImageButton>().firstOrNull()?.let { nav ->
            val d = resources.displayMetrics.density
            nav.minimumWidth = (48 * d).toInt()
            nav.setPaddingRelative((8 * d).toInt(), nav.paddingTop, 0, nav.paddingBottom)
        }
        binding.toolbar.setNavigationOnClickListener { binding.drawer.openDrawer(GravityCompat.START) }
        onBackPressedDispatcher.addCallback(this, drawerBack)
        binding.toolbar.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.repos -> showRepos()
                R.id.sort -> showSort()
            }
            true
        }
        (binding.toolbar.menu.findItem(R.id.search).actionView as SearchView).apply {
            queryHint = getString(R.string.store_search_hint)
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(q: String?) = false
                override fun onQueryTextChange(newText: String?): Boolean {
                    searchText = newText.orEmpty()
                    applyFilter()
                    return true
                }
            })
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.appbar) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(left = b.left, top = b.top, right = b.right)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.drawer.findViewById<View>(R.id.drawer_panel)) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(left = b.left, top = b.top, bottom = b.bottom)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.list) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(left = b.left, right = b.right)
            insets
        }

        binding.chips.setOnCheckedStateChangeListener { _, ids ->
            filter = when (ids.firstOrNull()) {
                R.id.chip_installed -> Filter.INSTALLED
                R.id.chip_updates -> Filter.UPDATES
                else -> Filter.ALL
            }
            applyFilter()
        }

        binding.list.adapter = adapter
        binding.swipe.setOnRefreshListener { load(spinner = true) }
        binding.btnAdd.setOnClickListener { showRepos() }

        val prefs = getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE)
        sort = Sort.entries.firstOrNull { it.id == prefs.getString(KEY_STORE_SORT, null) } ?: Sort.NAME_ASC
        tabs = navTabs(prefs)
        binding.bottomNav.setNavTabs(tabs)
        binding.bottomNav.floatOverSystemBars()
        binding.bottomNav.attachContent(binding.tabContent, listOf(binding.list), listOf(binding.empty))
        binding.bottomNav.selectedItemId = R.id.nav_store
        binding.bottomNav.setOnItemSelectedListener {
            if (it.itemId == R.id.nav_store) {
                true
            } else {
                prefs.selectTab(it.itemId)
                leave(1)
                false
            }
        }
        binding.bottomNav.setOnItemReselectedListener { if (!settingTabs) binding.list.smoothScrollToPosition(0) }

        binding.drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                drawerBack.isEnabled = true
            }

            override fun onDrawerClosed(drawerView: View) {
                drawerBack.isEnabled = false
            }
        })
        bindSettingsDrawer(
            binding.root, prefs,
            DrawerCallbacks(
                tabCount = { navTabCount(prefs) },
                onTabsFull = { showToast(this, R.string.nav_tabs_full) },
                onInfo = { showInfoDialog(binding.root) },
                onStyle = ::syncIcons,
                onVisibility = ::pushNavCounts,
                onNavMode = {
                    tabs = navTabs(prefs)
                    settingTabs = true
                    binding.bottomNav.setNavTabs(tabs)
                    binding.bottomNav.selectedItemId = R.id.nav_store
                    settingTabs = false
                    pushNavCounts()
                },
            )
        )

        iconsOn = prefs.getBoolean(KEY_OPT_ICONS, true)
        installedMemo?.let { installed = it }
        try {
            RepoStore.cachedAll()?.let { catalog = it }
        } catch (e: Throwable) {
            catalog = emptyList()
        }
        if (catalog.isNotEmpty()) applyFilter()

        val axis = TabAxis.consume()
        if (axis != 0) {
            enterAxis = axis
            entered = false
            binding.tabContent.alpha = 0f
            binding.tabContent.postDelayed({ playEnter() }, ENTER_FALLBACK_MS)
            if (catalog.isNotEmpty()) playEnter()
        }

        load(spinner = catalog.isEmpty())
    }

    private fun playEnter() {
        if (entered) return
        entered = true
        binding.tabContent.doOnPreDraw { it.axisEnter(enterAxis) }
    }

    private fun syncIcons() {
        val icons = getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).getBoolean(KEY_OPT_ICONS, true)
        if (icons != iconsOn) {
            iconsOn = icons
            adapter.notifyDataSetChanged()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = tabSwipe.dispatch(ev) { super.dispatchTouchEvent(it) }

    override fun finish() {
        super.finish()
        if (leaving) fadeTransition()
    }

    private fun leave(direction: Int) {
        if (leaving) return
        leaving = true
        TabAxis.incoming = direction
        binding.tabContent.axisExit(direction)
        finish()
    }

    private fun onTabSwipe(direction: Int) {
        val target = (if (direction < 0) tabs.firstOrNull() else tabs.lastOrNull()) ?: return
        getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).selectTab(target.id)
        leave(direction)
    }

    override fun onResume() {
        super.onResume()
        syncIcons()
        if (loaded && LabState.modulesChanged) loadInstalled() else if (loaded) pushNavCounts()
    }

    private fun load(spinner: Boolean = true) {
        if (spinner) binding.swipe.isRefreshing = true else binding.refreshBar.show()
        App.executor.execute {
            val inst = readInstalled()
            if (!loaded && catalog.isEmpty()) {
                RepoStore.cachedAll()?.let { snapshot ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed || loaded) return@runOnUiThread
                        catalog = snapshot
                        installed = inst
                        localIcons.clear()
                        applyFilter()
                    }
                }
            }
            val result = RepoStore.loadAll()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                loaded = true
                binding.refreshBar.hide()
                catalog = result.modules
                installed = inst
                localIcons.clear()
                binding.swipe.isRefreshing = false
                if (result.failed > 0) showToast(this, R.string.store_load_failed)
                else if (result.cached) showToast(this, R.string.store_cached)
                applyFilter()
            }
        }
    }

    private fun loadInstalled() {
        App.executor.execute {
            val inst = readInstalled()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                installed = inst
                localIcons.clear()
                applyFilter()
            }
        }
    }

    private fun readInstalled(): Map<String, InstalledModule> = try {
        InstalledModules.read().associateBy { it.key }.also { installedMemo = it }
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
        binding.toolbar.menu.findItem(R.id.sort)?.isVisible = filter == Filter.ALL
        filterCount = inFilter.size
        val count = if (catalog.isEmpty()) "" else " ${inFilter.size}"
        binding.chipAll.text = getString(R.string.store_filter_all) + if (filter == Filter.ALL) count else ""
        binding.chipInstalled.text = getString(R.string.store_filter_installed) + if (filter == Filter.INSTALLED) count else ""
        binding.chipUpdates.text = getString(R.string.store_filter_updates) + if (filter == Filter.UPDATES) count else ""
        adapter.notifyDataSetChanged()
        pushNavCounts()
        val noRepos = RepoStore.repos().none { it.enabled }
        binding.empty.isVisible = loaded && shown.isEmpty()
        binding.emptyTitle.setText(if (noRepos) R.string.store_empty_title else R.string.store_no_results)
        binding.emptyMessage.isVisible = noRepos
        binding.btnAdd.isVisible = noRepos
        if (!entered && (catalog.isNotEmpty() || loaded)) playEnter()
    }

    private fun pushNavCounts() {
        val prefs = getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE)
        val counts = HashMap<Int, Int>()
        if (installed.isNotEmpty()) {
            counts.putAll(moduleNavCounts(prefs, installed.values.map { NavItem(it.id, it.hasWebUI, it.disabled) }))
        }
        if (catalog.isNotEmpty()) counts[R.id.nav_store] = filterCount
        binding.bottomNav.setCounts(counts)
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

    private fun showSort() {
        val options = Sort.entries
        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(R.string.sort_by)
            .setSingleChoiceItems(
                options.map { getString(it.label) }.toTypedArray(),
                options.indexOf(sort)
            ) { d, which ->
                sort = options[which]
                getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).edit().putString(KEY_STORE_SORT, sort.id).apply()
                applyFilter()
                binding.list.scrollToPosition(0)
                d.dismiss()
            }
            .show()
    }

    private fun showRepos() {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetReposBinding.inflate(layoutInflater)
        var changed = false

        fun render() {
            sheet.repoList.removeAllViews()
            RepoStore.repos().forEach { repo ->
                val row = ItemRepoBinding.inflate(layoutInflater, sheet.repoList, false)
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
                sheet.urlLayout.error = getString(R.string.repo_invalid, sheet.urlInput.text?.toString().orEmpty())
                return@setOnClickListener
            }
            if (RepoStore.isDefault(url) || RepoStore.repos().any { it.url == url }) {
                sheet.urlLayout.error = getString(R.string.repo_exists)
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
                runOnUiThread {
                    sheet.btnAddRepo.isEnabled = true
                    sheet.btnAddRepo.setText(R.string.store_add_repo)
                    if (info == null) {
                        sheet.urlLayout.error = getString(R.string.repo_invalid, error)
                    } else if (info.existing.isNotEmpty()) {
                        sheet.urlLayout.error = getString(R.string.repo_module_exists, info.existing)
                    } else if (!RepoStore.add(info.url, info.name)) {
                        sheet.urlLayout.error = getString(R.string.repo_exists)
                    } else {
                        changed = true
                        sheet.urlInput.setText("")
                        showToast(this, getString(R.string.repo_added, info.name, info.count))
                        render()
                    }
                }
            }
        }

        dialog.setOnDismissListener { if (changed) load() }
        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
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
                if (isFinishing || isDestroyed) return@post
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
            if (size > 0) b.size.text = Formatter.formatShortFileSize(this@StoreActivity, size)
            b.category.isVisible = m.category.isNotEmpty()
            b.category.text = m.category
            val rebootPending = cur?.pendingReboot == true
            b.badgeInstalled.isVisible = cur != null && !update && !rebootPending
            b.badgeReboot.isVisible = rebootPending
            b.badgeUpdate.isVisible = update
            b.metaRow.isVisible = b.stars.isVisible || b.date.isVisible
            b.tags.isVisible = b.category.isVisible || b.size.isVisible || cur != null
            b.footerDivider.isVisible = b.metaRow.isVisible || b.tags.isVisible
            b.root.setOnClickListener {
                startActivity(
                    Intent(this@StoreActivity, ModuleDetailActivity::class.java)
                        .putExtra(ModuleDetailActivity.EXTRA_ID, m.id)
                        .putExtra(ModuleDetailActivity.EXTRA_STORE, m.toJson().toString())
                )
            }
        }
    }
}
