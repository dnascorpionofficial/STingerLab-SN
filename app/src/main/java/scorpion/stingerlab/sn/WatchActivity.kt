package scorpion.stingerlab.sn

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import scorpion.stingerlab.sn.databinding.ActivityMainBinding
import scorpion.stingerlab.sn.databinding.ItemGridModuleBinding
import scorpion.stingerlab.sn.databinding.ItemModuleBinding
import scorpion.stingerlab.sn.databinding.ItemRepoBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding
import scorpion.stingerlab.sn.store.ModuleDetailActivity
import scorpion.stingerlab.sn.store.RepoStore

private const val WATCH_PREFS = "watch"

private class RepoHolder(val binding: ItemRepoBinding) : RecyclerView.ViewHolder(binding.root)

@SuppressLint("NotifyDataSetChanged")
class WatchActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var app: SharedApp
    private lateinit var prefs: SharedPreferences
    private lateinit var style: CardStyle
    private lateinit var favourites: Set<String>
    private var tabId = 0
    private var shown = emptyList<SharedModule>()
    private var toggleDefaults: ToggleTints? = null
    private val listAdapter = ListAdapter()
    private val gridAdapter = GridAdapter()
    private val repoAdapter = RepoAdapter()
    private val drawerBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = binding.drawer.closeDrawer(GravityCompat.START)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = AppShare.current
        if (shared == null) {
            finish()
            return
        }
        app = shared
        followSharedTheme(savedInstanceState)
        enableClearEdgeToEdge()
        reapplyTheme()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        favourites = app.modules.filter { it.state.favourite }.map { it.module.id }.toSet()
        prefs = getSharedPreferences(WATCH_PREFS, MODE_PRIVATE)
        writePrefs()
        style = CardStyle(
            ContextCompat.getColor(this, R.color.card),
            MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurfaceVariant),
            MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurface),
        )
        val title = getString(R.string.shared_by, app.device)
        binding.toolbar.title = title
        binding.drawer.findViewById<TextView>(R.id.drawer_title).text = title
        binding.toolbar.setDrawerButton(binding.drawer)
        onBackPressedDispatcher.addCallback(this, drawerBack)
        binding.drawer.enableBackWhileOpen(drawerBack)
        binding.appbar.fitSystemBars(top = true)
        binding.list.fitSystemBars()
        binding.storeList.fitSystemBars()
        binding.gridList.fitSystemBars(extra = resources.dp(10))
        binding.drawer.findViewById<View>(R.id.drawer_panel).fitSystemBars(right = false, top = true, bottom = true)
        bindSettingsDrawer(
            binding.root, prefs,
            DrawerCallbacks(
                tabCount = { 0 },
                onTabsFull = {},
                onInfo = {},
                onLink = {},
                onStatus = { showStatus(app.status, title) },
                onSchedulers = {
                    startActivity(Intent(this, SchedulersActivity::class.java).putExtra(SchedulersActivity.EXTRA_SHARED, true))
                },
                readOnly = true,
            )
        )
        binding.fabInstall.isVisible = false
        binding.swipeRefresh.onRefresh = { binding.swipeRefresh.isRefreshing = false }
        binding.storeSwipe.onRefresh = { binding.storeSwipe.isRefreshing = false }
        binding.list.adapter = listAdapter
        binding.gridList.adapter = gridAdapter
        binding.storeList.adapter = repoAdapter
        tabId = navTabs(prefs).first().id
        binding.bottomNav.setNavTabs(navTabs(prefs), prefs, tabId)
        binding.bottomNav.setCounts(moduleNavCounts(prefs, app.modules.map { NavItem(it.module.id, it.module.hasWebUI, it.module.disabled) }))
        binding.bottomNav.floatOverSystemBars()
        binding.bottomNav.attachContent(binding.tabContent, listOf(binding.list, binding.gridList, binding.storeList), emptyList())
        binding.bottomNav.setOnItemSelectedListener {
            select(it.id)
            true
        }
        select(tabId)
    }

    override fun onDestroy() {
        if (isFinishing) {
            AppShare.current = null
            deleteSharedPreferences(WATCH_PREFS)
        }
        super.onDestroy()
    }

    private fun writePrefs() = prefs.edit {
        clear()
        putInt(KEY_THEME_MODE, app.theme)
        app.options.forEach { (key, on) -> putBoolean(key, on) }
        app.sorts.forEach { (key, value) -> putString(key, value) }
        putStringSet(KEY_FAVOURITES, favourites)
        putStringSet(KEY_HIDDEN, app.modules.filter { it.module.hidden }.map { it.module.id }.toSet())
    }

    private fun select(id: Int) {
        tabId = id
        val store = id == R.id.nav_store
        val grid = id == R.id.nav_grid
        binding.swipeRefresh.isVisible = !store
        binding.storeSwipe.isVisible = store
        binding.list.isVisible = !grid
        binding.gridList.isVisible = grid
        if (store) binding.info.isVisible = false else applyFilter()
    }

    private fun applyFilter() {
        val showHidden = prefs.getBoolean(KEY_OPT_HIDDEN, false)
        val showDisabled = prefs.getBoolean(KEY_OPT_DISABLED, true)
        val disabledTab = tabId == R.id.nav_disabled
        val mode = SortMode.from(
            prefs.getString(KEY_SORT + navSortSection(tabId), null),
            if (tabId == R.id.nav_grid) SortMode.NAME_ASC else SortMode.DEFAULT
        )
        val order = moduleOrder(mode, favourites)
        shown = app.modules.filter {
            val m = it.module
            val inTab = when (tabId) {
                R.id.nav_webui -> m.hasWebUI
                R.id.nav_non_webui -> !m.hasWebUI
                R.id.nav_favourite -> m.id in favourites
                R.id.nav_disabled -> m.disabled
                else -> true
            }
            inTab && (showHidden || !m.hidden) && (disabledTab || showDisabled || !m.disabled)
        }.sortedWith(Comparator { a, b -> order.compare(a.module, b.module) })
        listAdapter.notifyDataSetChanged()
        gridAdapter.notifyDataSetChanged()
        binding.info.setText(
            when (tabId) {
                R.id.nav_favourite -> R.string.no_favourites
                R.id.nav_disabled -> R.string.no_disabled_modules
                else -> R.string.no_modules_found
            }
        )
        binding.info.isVisible = shown.isEmpty()
    }

    private fun viewOnly() = showMessage(R.string.watch_view_only, MessageType.INFO)

    private fun openDetails(shared: SharedModule) = startActivity(
        Intent(this, ModuleDetailActivity::class.java)
            .putExtra(ModuleDetailActivity.EXTRA_ID, shared.module.id)
            .putExtra(ModuleDetailActivity.EXTRA_SHARED, true)
    )

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (e: ActivityNotFoundException) {
        }
    }

    private inner class ListAdapter : RecyclerView.Adapter<MainActivity.ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            MainActivity.ViewHolder(ItemModuleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = shown.size

        override fun onBindViewHolder(holder: MainActivity.ViewHolder, position: Int) {
            val shared = shown[position]
            val b = holder.binding
            val defaults = toggleDefaults
                ?: ToggleTints(b.toggle.trackTintList, b.toggle.thumbTintList, b.toggle.trackDecorationTintList).also { toggleDefaults = it }
            b.bindCard(shared.module, style, shared.state, holder.texts, defaults)
            b.toggle.setOnTouchListener { _, _ -> true }
            b.action.setOnClickListener { viewOnly() }
            b.webui.setOnClickListener { viewOnly() }
            b.settings.setOnClickListener { showSettings(shared) }
            b.root.setOnClickListener { openDetails(shared) }
        }
    }

    private inner class GridAdapter : RecyclerView.Adapter<MainActivity.GridHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            MainActivity.GridHolder(ItemGridModuleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = shown.size

        override fun onBindViewHolder(holder: MainActivity.GridHolder, position: Int) {
            val shared = shown[position]
            val b = holder.binding
            b.bindGrid(shared.module, style.strongText, shared.state.favourite, shared.state.bell, shared.state.scheduled != null)
            b.card.setOnClickListener { openDetails(shared) }
        }
    }

    private inner class RepoAdapter : RecyclerView.Adapter<RepoHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RepoHolder {
            val b = ItemRepoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            b.root.setBackgroundResource(R.drawable.bg_sheet_group)
            (b.root.layoutParams as ViewGroup.MarginLayoutParams).setMargins(resources.dp(16), resources.dp(4), resources.dp(16), resources.dp(4))
            b.repoDelete.isVisible = false
            b.repoSwitch.isClickable = false
            return RepoHolder(b)
        }

        override fun getItemCount() = app.repos.size

        override fun onBindViewHolder(holder: RepoHolder, position: Int) {
            val repo = app.repos[position]
            val b = holder.binding
            b.repoName.text = repo.name
            b.repoDefault.isVisible = repo.builtin
            b.repoUrl.text = RepoStore.label(repo.url)
            b.repoSwitch.isChecked = repo.enabled
            b.root.setOnClickListener { openLink(repo.url) }
        }
    }

    private fun showSettings(shared: SharedModule) {
        val item = shared.module
        val state = shared.state
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = item.name
        val groups = ArrayList<Pair<Int, View>>()
        fun group(title: Int) = sheetGroup(sheet, title).also { groups += title to it.parent as View }
        fun row(body: LinearLayout, icon: Int, label: Int) = sheetAction(dialog, body, icon, label) { viewOnly() }

        val actions = group(R.string.group_actions)
        if (item.updateAvailable) row(actions, R.drawable.ic_update, R.string.update_module)
        val scheduleLabel = state.scheduled?.let { getString(R.string.schedule_scheduled_row, it) } ?: getString(R.string.schedule)
        sheetAction(dialog, actions, R.drawable.ic_schedule, scheduleLabel) { viewOnly() }
        row(actions, R.drawable.ic_push_pin, if (item.pinned) R.string.unpin else R.string.pin)
        row(
            actions,
            if (state.favourite) R.drawable.ic_star else R.drawable.ic_star_outline,
            if (state.favourite) R.string.favourite_remove else R.string.favourite_add
        )
        if (state.bell) row(actions, R.drawable.ic_notifications_off, R.string.notify_updates_stop)
        row(
            actions,
            if (item.hidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
            if (item.hidden) R.string.unhide else R.string.hide
        )

        if (item.hasWebUI || item.hasAction && !item.pendingReboot) {
            val developer = group(R.string.group_developer)
            if (!item.pendingReboot) {
                if (item.hasAction) row(
                    developer,
                    if (state.actionBlocked) R.drawable.ic_action_circle else R.drawable.ic_action_circle_off,
                    if (state.actionBlocked) R.string.action_enable else R.string.action_disable
                )
                if (item.hasWebUI) row(
                    developer,
                    if (state.webuiBlocked) R.drawable.ic_web else R.drawable.ic_web_off,
                    if (state.webuiBlocked) R.string.webui_enable else R.string.webui_disable
                )
            }
            if (item.hasWebUI) row(
                developer,
                R.drawable.ic_terminal,
                if (state.console) R.string.console_disable else R.string.console_enable
            )
        }

        if (groups.size > 1) sheetTabs(sheet, groups, 0)
        dialog.setExpandedContent(sheet.root)
        dialog.show()
    }
}
