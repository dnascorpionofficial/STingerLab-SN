package scorpion.stingerlab.sn

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.os.Bundle
import android.os.Looper
import android.animation.ValueAnimator
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.text.style.RelativeSizeSpan
import android.view.animation.LinearInterpolator
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.LinearLayout
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.widget.TextView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.databinding.ActivityMainBinding
import scorpion.stingerlab.sn.databinding.DialogInfoBinding
import scorpion.stingerlab.sn.databinding.ItemInfoCardBinding
import scorpion.stingerlab.sn.databinding.ItemInfoHeaderBinding
import scorpion.stingerlab.sn.databinding.ItemInfoNoteBinding
import scorpion.stingerlab.sn.databinding.ItemGridModuleBinding
import scorpion.stingerlab.sn.databinding.ItemInfoRowBinding
import scorpion.stingerlab.sn.databinding.ItemModuleBinding
import scorpion.stingerlab.sn.databinding.ItemModulePickBinding
import scorpion.stingerlab.sn.databinding.ItemPowerRowBinding
import scorpion.stingerlab.sn.databinding.ItemSheetActionBinding
import scorpion.stingerlab.sn.databinding.ItemSheetGroupBinding
import scorpion.stingerlab.sn.databinding.SheetBannerTransparencyBinding
import scorpion.stingerlab.sn.databinding.SheetPowerBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding
import scorpion.stingerlab.sn.databinding.SheetModulesRebootBinding
import scorpion.stingerlab.sn.store.LabState
import scorpion.stingerlab.sn.store.ModuleIcons
import scorpion.stingerlab.sn.store.InstallActivity
import scorpion.stingerlab.sn.store.ModuleInstaller
import scorpion.stingerlab.sn.store.PendingReboot
import scorpion.stingerlab.sn.store.ModuleDetailActivity
import scorpion.stingerlab.sn.store.AssetPicker
import scorpion.stingerlab.sn.store.InstalledModules
import scorpion.stingerlab.sn.store.RepoStore
import scorpion.stingerlab.sn.store.StoreActivity
import scorpion.stingerlab.sn.store.ModuleSource
import scorpion.stingerlab.sn.store.StoreVersion
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import androidx.core.net.toUri
import androidx.core.content.edit
import androidx.drawerlayout.widget.DrawerLayout
import com.topjohnwu.superuser.Shell
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MOUNT_DIRS = setOf("system", "vendor", "product", "system_ext", "odm")
private val SCRIPT_FILES = setOf("service.sh", "post-fs-data.sh", "boot-completed.sh")
private const val KEY_OPT_BANNERS = "opt_banners"
private const val DEFAULT_OPT_BANNERS = true
private const val KEY_OPT_BLEND = "opt_blend_banners"
private const val DEFAULT_OPT_BLEND = false
private const val KEY_SORT = "sort_"
private const val NEUTRAL_LUMA = 0.5f
private const val KEY_BANNER_ALPHA = "banner_alpha_"
private const val BANNER_PCT_MIN_BLEND = 5
private const val BANNER_PCT_MAX = 80
private const val KEY_OPT_ICONS = "opt_icons"
private const val KEY_OPT_DISABLED = "opt_disabled"
private const val KEY_OPT_HIDDEN = "opt_hidden"
private const val KEY_PINNED = "pinned_modules"
private const val KEY_FAVOURITES = "favourite_modules"
internal const val TITLE_NAME_SCALE = 0.86f
internal const val TITLE_VERSION_SCALE = 0.5f
private const val KEY_HIDDEN = "hidden_modules"
private const val KEY_PENDING_REBOOT = "pending_reboot"
private const val KEY_PENDING_BOOT = "pending_boot_id"
private const val DISABLED_RED = 0xFFE53935.toInt()
private const val PENDING_REBOOT_AMBER = 0xFFF9A825.toInt()
private const val BANNER_INK_LIGHT = 0xFFF5F5F5.toInt()
private const val BANNER_INK_DARK = 0xFF121212.toInt()
private const val BUSY_SCRIM = 0.55f
private const val REBOOT_CMD = "svc power reboot || reboot"
private const val MAX_VISIBLE_MODULES = 5
private const val MODULE_ROW_HEIGHT_DP = 60
private const val SOFT_REBOOT_CMD = "setprop ctl.restart zygote || killall zygote"

private enum class SortMode(val key: String, val label: Int) {
    DEFAULT("default", R.string.sort_default),
    NAME_ASC("name_asc", R.string.sort_name_asc),
    NAME_DESC("name_desc", R.string.sort_name_desc),
    FAVOURITE_FIRST("favourite_first", R.string.sort_favourite_first),
    DATE_NEW("date_new", R.string.sort_date_new),
    DATE_OLD("date_old", R.string.sort_date_old),
    SIZE_BIG("size_big", R.string.sort_size_big),
    SIZE_SMALL("size_small", R.string.sort_size_small);

    companion object {
        fun from(key: String?, fallback: SortMode): SortMode = values().firstOrNull { it.key == key } ?: fallback
    }
}

private class ToggleTints(val track: ColorStateList?, val thumb: ColorStateList?, val outline: ColorStateList?)

private enum class TabMode(val key: String) {
    NONE(""), FAVOURITE("favourite"), GRID("grid"), DISABLED("disabled");

    companion object {
        fun from(key: String?): TabMode = values().firstOrNull { it.key == key } ?: NONE
    }
}

@SuppressLint("NotifyDataSetChanged")
class MainActivity : AppCompatActivity(), FileSystemService.Listener {
    private lateinit var binding: ActivityMainBinding
    private var titleAnim: ValueAnimator? = null
    private var allModules = emptyList<Module>()
        set(value) {
            field = value
            pushNavCounts()
        }
    private val moduleUpdates = HashMap<String, StoreVersion>()
    private var moduleList = emptyList<Module>()
    private var searchQuery = ""
    private var showWebUI = true
    private val splitTabs get() = prefs.getBoolean(KEY_OPT_SPLIT, true)
    private var imeWasVisible = false
    private var imeHiddenAt = 0L

    private val searchBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            val visible = ViewCompat.getRootWindowInsets(binding.root)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            val justHidden = (imeWasVisible && !visible) || SystemClock.uptimeMillis() - imeHiddenAt < 400
            imeWasVisible = visible
            when {
                visible -> WindowCompat.getInsetsController(window, binding.root)
                    .hide(WindowInsetsCompat.Type.ime())
                justHidden -> Unit
                else -> binding.toolbar.collapseActionView()
            }
        }
    }
    private val drawerBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = binding.drawer.closeDrawer(GravityCompat.START)
    }
    private val markBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = clearMarks()
    }
    private lateinit var adapter: Adapter
    private lateinit var gridAdapter: GridAdapter
    private val marked = LinkedHashSet<String>()
    private var favourites: Set<String> = emptySet()
    private var tabMode = TabMode.NONE
    private fun modeEnabled(mode: TabMode): Boolean = when (mode) {
        TabMode.NONE -> true
        TabMode.FAVOURITE -> prefs.getBoolean(KEY_OPT_FAVOURITE, false)
        TabMode.GRID -> prefs.getBoolean(KEY_OPT_GRID, DEFAULT_OPT_GRID)
        TabMode.DISABLED -> prefs.getBoolean(KEY_OPT_DISABLED_MODE, false)
    }
    private val activeMode: TabMode get() = if (modeEnabled(tabMode)) tabMode else TabMode.NONE
    private val gridActive get() = activeMode == TabMode.GRID
    private fun tabCount() = (if (splitTabs) 2 else 1) + TabMode.values().count { it != TabMode.NONE && modeEnabled(it) } + 1
    private val activeList: RecyclerView get() = if (gridActive) binding.gridList else binding.list
    private val prefs by lazy { getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE) }
    private val cardColor by lazy { ContextCompat.getColor(this, R.color.card) }
    private val darkCard by lazy { ColorUtils.calculateLuminance(cardColor) < 0.5 }
    private val normalText by lazy { MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurfaceVariant) }
    private val strongText by lazy { MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurface) }
    private var shouldRefresh = false
    private val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startActivity(InstallActivity.fromUri(this, uri))
    }
    private var pickTarget: Pair<String, Boolean>? = null
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val (id, isBanner) = pickTarget ?: return@registerForActivityResult
        pickTarget = null
        if (uri == null) return@registerForActivityResult
        App.executor.execute {
            val bytes = try {
                contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                null
            }
            if (bytes == null || bytes.size > 16 * 1024 * 1024) return@execute
            val src = decodeSampled(bytes, if (isBanner) 1080 else 192) ?: return@execute
            saveCustom(if (isBanner) "banner_$id.png" else "icon_$id.png", src)
            if (isBanner) prefs.edit { remove(KEY_BANNER_ALPHA + id) }
            val (shown, luma) = if (isBanner) prepBanner(src) else circleIcon(src) to NEUTRAL_LUMA
            runOnUiThread {
                val i = allModules.indexOfFirst { it.id == id }
                if (i >= 0) {
                    val m = allModules[i]
                    allModules = allModules.toMutableList().also {
                        it[i] = if (isBanner) m.copy(banner = shown, luma = luma) else m.copy(icon = shown)
                    }
                    applyFilter()
                }
            }
        }
    }

    private fun stringSet(key: String): MutableSet<String> =
        prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()

    private fun setMember(key: String, id: String, on: Boolean) {
        val ids = stringSet(key)
        if (on) ids.add(id) else ids.remove(id)
        prefs.edit { putStringSet(key, ids) }
    }

    private fun togglePin(item: Module) {
        item.pinned = !item.pinned
        setMember(KEY_PINNED, item.id, item.pinned)
        applyFilter()
    }

    private fun toggleFavourite(id: String) {
        setMember(KEY_FAVOURITES, id, id !in stringSet(KEY_FAVOURITES))
        favourites = stringSet(KEY_FAVOURITES)
        pushNavCounts()
        if (activeMode == TabMode.FAVOURITE || currentSort() == SortMode.FAVOURITE_FIRST) applyFilter() else notifyLists()
    }

    private fun toggleHidden(item: Module) {
        item.hidden = !item.hidden
        setMember(KEY_HIDDEN, item.id, item.hidden)
        pushNavCounts()
        applyFilter()
    }

    private fun toggleConsole(item: Module) {
        setMember(KEY_CONSOLE_MODULES, item.id, item.id !in stringSet(KEY_CONSOLE_MODULES))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.title = buildSpannedString {
            inSpans(RelativeSizeSpan(TITLE_NAME_SCALE)) { append("${getString(R.string.app_name)} ") }
            inSpans(CenteredSizeSpan(TITLE_VERSION_SCALE, TITLE_NAME_SCALE)) { append(UpdateChecker.installedLabel()) }
        }
        binding.toolbar.children.filterIsInstance<TextView>().firstOrNull()?.apply {
            setHorizontallyScrolling(true)
            ellipsize = null
            var lastRange = -1
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val tv = v as TextView
                val range = ((tv.layout?.getLineWidth(0) ?: 0f) - (tv.width - tv.paddingLeft - tv.paddingRight)).toInt()
                if (range == lastRange) return@addOnLayoutChangeListener
                lastRange = range
                titleAnim?.cancel()
                titleAnim = null
                tv.scrollTo(0, 0)
                if (range <= 0) return@addOnLayoutChangeListener
                titleAnim = ValueAnimator.ofInt(0, range).apply {
                    duration = (range * 1000L / (40 * tv.resources.displayMetrics.density)).toLong().coerceAtLeast(600L)
                    startDelay = 1200L
                    interpolator = LinearInterpolator()
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    addUpdateListener { tv.scrollTo(it.animatedValue as Int, 0) }
                    start()
                }
            }
        }
        binding.toolbar.inflateMenu(R.menu.main_menu)
        binding.toolbar.setNavigationIcon(R.drawable.ic_menu)
        binding.toolbar.setNavigationContentDescription(R.string.open_menu)
        binding.toolbar.children.filterIsInstance<ImageButton>().firstOrNull()?.let { nav ->
            val d = resources.displayMetrics.density
            nav.minimumWidth = (48 * d).toInt()
            nav.setPaddingRelative((8 * d).toInt(), nav.paddingTop, 0, nav.paddingBottom)
        }
        binding.toolbar.setNavigationOnClickListener { binding.drawer.openDrawer(GravityCompat.START) }
        setRootUi(false)
        onBackPressedDispatcher.addCallback(this, markBack)
        onBackPressedDispatcher.addCallback(this, searchBack)
        onBackPressedDispatcher.addCallback(this, drawerBack)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val visible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeWasVisible && !visible) imeHiddenAt = SystemClock.uptimeMillis()
            imeWasVisible = visible
            ViewCompat.onApplyWindowInsets(v, insets)
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.appbar) { v, insets ->
            val cutoutAndBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.updatePadding(left = cutoutAndBars.left, top = cutoutAndBars.top, right = cutoutAndBars.right)
            return@setOnApplyWindowInsetsListener insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.list) { v, insets ->
            val cutoutAndBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.updatePadding(left = cutoutAndBars.left, right = cutoutAndBars.right)
            return@setOnApplyWindowInsetsListener insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.gridList) { v, insets ->
            val cutoutAndBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val d = resources.displayMetrics.density
            v.updatePadding(
                left = cutoutAndBars.left + (10 * d).toInt(),
                right = cutoutAndBars.right + (10 * d).toInt()
            )
            return@setOnApplyWindowInsetsListener insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.drawerPanel) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.updatePadding(left = b.left, top = b.top, bottom = b.bottom)
            insets
        }

        setupMenu(binding.toolbar.menu)
        setupDrawer()
        if (savedInstanceState == null) prefs.edit {
            putBoolean(KEY_TAB_WEBUI, true)
            remove(KEY_TAB_MODE)
        }
        showWebUI = prefs.getBoolean(KEY_TAB_WEBUI, true)
        tabMode = TabMode.from(prefs.getString(KEY_TAB_MODE, null)).takeIf { modeEnabled(it) } ?: TabMode.NONE
        setupNavigation()

        if (savedInstanceState == null) {
            lifecycleScope.launch(Dispatchers.IO) { UpdateChecker.cleanup() }
            UpdateChecker.available = UpdateChecker.cached()
            showUpdate(UpdateChecker.available)
            lifecycleScope.launch(Dispatchers.IO) {
                val found = UpdateChecker.check()
                UpdateChecker.available = found
                withContext(Dispatchers.Main) {
                    showUpdate(found)
                    if (found) showMessage(getString(R.string.update_title))
                }
            }
        } else {
            showUpdate(UpdateChecker.available)
        }

        adapter = Adapter()
        gridAdapter = GridAdapter()
        binding.list.adapter = adapter
        binding.list.setHasFixedSize(true)
        binding.gridList.adapter = gridAdapter
        binding.gridList.setHasFixedSize(true)
        val fabScroll = object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                if (!binding.bottomNav.isVisible) return
                syncFabs(newState != RecyclerView.SCROLL_STATE_IDLE)
            }
        }
        binding.list.addOnScrollListener(fabScroll)
        binding.gridList.addOnScrollListener(fabScroll)
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ -> activeList.canScrollVertically(-1) }
        updateGridVisibility()
        binding.list.setItemViewCacheSize(6)
        binding.list.recycledViewPool.setMaxRecycledViews(0, 10)
        prewarmCards()
        binding.swipeRefresh.setOnRefreshListener {
            refresh()
        }
        refresh()
    }

    private fun prewarmCards() {
        val pool = binding.list.recycledViewPool
        var left = 6
        Looper.myQueue().addIdleHandler {
            if (isDestroyed) return@addIdleHandler false
            pool.putRecycledView(adapter.createViewHolder(binding.list, 0))
            --left > 0
        }
    }

    private fun setupMenu(menu: Menu) {
        val searchItem = menu.findItem(R.id.search)
        searchItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                searchBack.isEnabled = true
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                searchBack.isEnabled = false
                searchQuery = ""
                applyFilter()
                return true
            }
        })
        (searchItem.actionView as SearchView).apply {
            queryHint = getString(R.string.search_modules)
            maxWidth = Int.MAX_VALUE
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?) = false
                override fun onQueryTextChange(newText: String?): Boolean {
                    searchQuery = newText.orEmpty()
                    applyFilter()
                    return true
                }
            })
        }
        menu.findItem(R.id.update).actionView?.setOnClickListener {
            if (UpdateChecker.available && !fetchingRelease) {
                fetchingRelease = true
                lifecycleScope.launch {
                    val update = withContext(Dispatchers.IO) { UpdateChecker.fetchRelease() }
                    fetchingRelease = false
                    if (update != null) showUpdateDialog(update) else showMessage(UpdateChecker.status)
                }
            }
        }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.power -> showPowerSheet()
                R.id.sort -> showSortSheet()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
    }

    private fun blurTargets(): List<View> = listOf(binding.swipeRefresh, binding.bottomNav)

    private class PowerOption(val icon: Int, val label: Int, val desc: Int, val run: () -> Unit)

    private fun showPowerSheet() {
        fun reboot(icon: Int, label: Int, desc: Int, message: Int, cmd: String) =
            PowerOption(icon, label, desc) {
                showConfirm(icon, label, message) { App.executor.execute { Shell.cmd(cmd).exec() } }
            }
        val options = listOf(
            reboot(R.drawable.ic_reboot, R.string.reboot, R.string.reboot_desc, R.string.confirm_reboot, REBOOT_CMD),
            reboot(R.drawable.ic_soft_reboot, R.string.soft_reboot, R.string.soft_reboot_desc, R.string.confirm_soft_reboot, SOFT_REBOOT_CMD),
            reboot(R.drawable.ic_recovery, R.string.reboot_recovery, R.string.reboot_recovery_desc, R.string.confirm_reboot_recovery, "svc power reboot recovery || reboot recovery"),
            PowerOption(R.drawable.ic_modules, R.string.modules_reboot, R.string.modules_reboot_desc, ::showModulesReboot),
            reboot(R.drawable.ic_safe_mode, R.string.reboot_safe_mode, R.string.reboot_safe_mode_desc, R.string.confirm_reboot_safe_mode, "setprop persist.sys.safemode 1; $REBOOT_CMD")
        )
        val dialog = BottomSheetDialog(this)
        val sheet = SheetPowerBinding.inflate(layoutInflater)
        val density = resources.displayMetrics.density
        options.forEachIndexed { index, option ->
            if (index > 0) {
                val divider = View(this)
                divider.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (1 * density).toInt()
                ).apply { marginStart = (76 * density).toInt() }
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider))
                sheet.list.addView(divider)
            }
            val row = ItemPowerRowBinding.inflate(layoutInflater, sheet.list, false)
            row.icon.setImageResource(option.icon)
            row.label.setText(option.label)
            row.desc.setText(option.desc)
            row.root.setOnClickListener {
                dialog.dismiss()
                option.run()
            }
            sheet.list.addView(row.root)
        }
        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private class PickModule(val id: String, val name: String, val disabled: Boolean)

    private fun showModulesReboot() {
        App.executor.execute {
            val script = "for d in /data/adb/modules/*/; do [ -f \"\$d/module.prop\" ] || continue; " +
                "id=\${d%/}; id=\${id##*/}; " +
                "n=; while IFS= read -r l; do case \$l in name=*) n=\${l#name=}; break;; esac; done < \"\$d/module.prop\"; " +
                "x=0; [ -e \"\$d/disable\" ] && x=1; echo \"\$x|\$id|\$n\"; done"
            val mods = Shell.cmd(script).exec().out.mapNotNull { line ->
                val p = line.trimEnd('\r').split("|", limit = 3)
                if (p.size < 3 || p[1].isEmpty()) null
                else PickModule(p[1], p[2].trim().ifEmpty { p[1] }, p[0] == "1")
            }.sortedBy { it.name.lowercase() }
            runOnUiThread { if (!isFinishing) showModulesRebootSheet(mods) }
        }
    }

    private fun showModulesRebootSheet(mods: List<PickModule>) {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModulesRebootBinding.inflate(layoutInflater)
        val icons = allModules.associate { it.id to it.icon }
        val favouriteIds = stringSet(KEY_FAVOURITES)
        val boxes = mods.map { m ->
            val row = ItemModulePickBinding.inflate(layoutInflater, sheet.list, false)
            row.name.text = m.name
            row.favourite.isVisible = m.id in favouriteIds
            val icon = icons[m.id]
            if (icon != null) row.icon.setImageBitmap(icon) else row.icon.setImageResource(R.drawable.ic_module_default)
            row.check.isChecked = !m.disabled
            row.root.setOnClickListener { row.check.toggle() }
            sheet.list.addView(row.root)
            row.check
        }
        if (boxes.size > MAX_VISIBLE_MODULES) {
            val dp = resources.displayMetrics.density
            val visibleHeight = ((MODULE_ROW_HEIGHT_DP * MAX_VISIBLE_MODULES + (MAX_VISIBLE_MODULES - 1)) * dp).toInt()
            sheet.listScroll.layoutParams.height = visibleHeight
        }
        val favouriteIndices = mods.indices.filter { mods[it].id in favouriteIds }
        fun updateButtons() {
            sheet.disableAll.isVisible = boxes.any { it.isChecked }
            sheet.enableAll.isVisible = boxes.any { !it.isChecked }
            sheet.enableFavourites.isVisible = favouriteIndices.any { !boxes[it].isChecked }
        }
        boxes.forEach { it.setOnCheckedChangeListener { _, _ -> updateButtons() } }
        sheet.disableAll.setOnClickListener { boxes.forEach { it.isChecked = false } }
        sheet.enableAll.setOnClickListener { boxes.forEach { it.isChecked = true } }
        sheet.enableFavourites.setOnClickListener { favouriteIndices.forEach { boxes[it].isChecked = true } }
        sheet.applyButton.setOnClickListener {
            val changed = mods.indices.filter { boxes[it].isChecked == mods[it].disabled }
            if (changed.isEmpty()) {
                MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
                    .setTitle(R.string.modules_unchanged)
                    .setMessage(R.string.modules_unchanged_message)
                    .setPositiveButton(R.string.info_close, null)
                    .showBlurred(this)
                return@setOnClickListener
            }
            val disabling = changed.count { !boxes[it].isChecked }
            val enabling = changed.size - disabling
            val summary = listOfNotNull(
                getString(R.string.modules_to_disable, disabling).takeIf { disabling > 0 },
                getString(R.string.modules_to_enable, enabling).takeIf { enabling > 0 }
            ).joinToString("\n")
            sheet.applyButton.isEnabled = false
            applyModuleStates(changed.associate { mods[it].id to !boxes[it].isChecked }) { ok ->
                dialog.dismiss()
                if (!ok) {
                    showMessage(getString(R.string.module_toggle_failed))
                    return@applyModuleStates
                }
                val original = changed.associate { mods[it].id to mods[it].disabled }
                showConfirm(
                    R.drawable.ic_reboot,
                    getString(R.string.modules_applied),
                    summary + "\n\n" + getString(R.string.confirm_reboot),
                    R.string.reboot_now, R.string.modules_exit,
                    onCancel = {
                        applyModuleStates(original) { reverted ->
                            if (!reverted) showMessage(getString(R.string.module_toggle_failed))
                        }
                    }
                ) {
                    App.executor.execute { Shell.cmd(REBOOT_CMD).exec() }
                }
            }
        }
        updateButtons()
        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.isDraggable = false
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private fun applyModuleStates(states: Map<String, Boolean>, done: (Boolean) -> Unit) {
        val cmd = states.entries.joinToString(" && ") { (id, disabled) -> "${if (disabled) "touch" else "rm -f"} ${disableMarker(id)}" }
        App.executor.execute {
            val ok = Shell.cmd(cmd).exec().isSuccess
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (ok) {
                    allModules = allModules.map { m -> states[m.id]?.let { m.copy(disabled = it) } ?: m }
                    applyFilter()
                } else {
                    refresh()
                }
                done(ok)
            }
        }
    }

    private fun showConfirm(icon: Int?, title: Int, message: Int, onConfirm: () -> Unit): Unit =
        showConfirm(icon, getString(title), getString(message), onConfirm = onConfirm)

    private fun showConfirm(
        icon: Int?, title: CharSequence, message: CharSequence,
        confirmText: Int = R.string.yes, cancelText: Int = R.string.no, onCancel: (() -> Unit)? = null, onConfirm: () -> Unit
    ) {
        showConfirmDialog(title, message, icon, confirmText, cancelText, onCancel, onConfirm = onConfirm)
    }

    private fun setupDrawer() {
        binding.drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                drawerBack.isEnabled = true
            }

            override fun onDrawerClosed(drawerView: View) {
                drawerBack.isEnabled = false
            }
        })
        binding.themeGroup.check(
            when (themeMode(prefs)) {
                THEME_SYSTEM -> R.id.btn_system
                THEME_DARK -> R.id.btn_dark
                else -> R.id.btn_light
            }
        )
        binding.themeGroup.addOnButtonCheckedListener { _, id, checked ->
            val mode = when (id) {
                R.id.btn_system -> THEME_SYSTEM
                R.id.btn_dark -> THEME_DARK
                else -> THEME_LIGHT
            }
            if (!checked || mode == themeMode(prefs)) return@addOnButtonCheckedListener
            prefs.edit { putInt("theme_mode", mode) }
            AppCompatDelegate.setDefaultNightMode(nightMode(mode))
        }
        binding.drawerInfo.setOnClickListener { showInfoDialog() }
        binding.swBanners.bindPref(KEY_OPT_BANNERS, DEFAULT_OPT_BANNERS) {
            binding.swBlendBanners.isVisible = it
            refresh()
        }
        binding.swBlendBanners.bindPref(KEY_OPT_BLEND, DEFAULT_OPT_BLEND) { refresh() }
        binding.swBlendBanners.isVisible = binding.swBanners.isChecked
        binding.swIcons.bindPref(KEY_OPT_ICONS, true) { refresh() }
        binding.swDisabled.bindPref(KEY_OPT_DISABLED, true) {
            pushNavCounts()
            applyFilter()
        }
        binding.swHidden.bindPref(KEY_OPT_HIDDEN, false) {
            pushNavCounts()
            applyFilter()
        }
        binding.swWebuiSplit.bindNavPref(KEY_OPT_SPLIT, true) { updateNavMode() }
        binding.swFavouriteView.bindNavPref(KEY_OPT_FAVOURITE, false) { updateNavMode() }
        binding.swGridView.bindNavPref(KEY_OPT_GRID, DEFAULT_OPT_GRID) { updateNavMode() }
        binding.swDisabledMode.bindNavPref(KEY_OPT_DISABLED_MODE, false) { updateNavMode() }
    }

    private fun CompoundButton.bindNavPref(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) {
        isChecked = prefs.getBoolean(key, default)
        setOnCheckedChangeListener { button, on ->
            prefs.edit { putBoolean(key, on) }
            if (on && tabCount() > MAX_NAV_TABS) {
                button.isChecked = false
                showMessage(getString(R.string.nav_tabs_full))
                return@setOnCheckedChangeListener
            }
            onChange(on)
        }
    }

    private fun CompoundButton.bindPref(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) {
        isChecked = prefs.getBoolean(key, default)
        setOnCheckedChangeListener { _, on ->
            prefs.edit { putBoolean(key, on) }
            onChange(on)
        }
    }

    private var fetchingRelease = false

    private fun showUpdate(visible: Boolean) {
        binding.toolbar.menu.findItem(R.id.update)?.isVisible = visible
    }

    override fun onPause() {
        super.onPause()
        titleAnim?.pause()
    }

    override fun onResume() {
        super.onResume()
        titleAnim?.resume()
        openingStore = false
        val axis = TabAxis.consume()
        if (axis != 0) binding.tabContent.axisEnter(axis) else binding.tabContent.axisReset()
        val savedTab = prefs.getBoolean(KEY_TAB_WEBUI, true)
        val savedMode = TabMode.from(prefs.getString(KEY_TAB_MODE, null)).takeIf { modeEnabled(it) } ?: TabMode.NONE
        noSlide = true
        if (savedMode != tabMode) {
            binding.bottomNav.selectedItemId = when (savedMode) {
                TabMode.FAVOURITE -> R.id.nav_favourite
                TabMode.GRID -> R.id.nav_grid
                TabMode.DISABLED -> R.id.nav_disabled
                TabMode.NONE -> if (splitTabs) navIdFor(savedTab) else R.id.nav_modules
            }
        } else if (tabMode == TabMode.NONE && splitTabs && savedTab != showWebUI) {
            binding.bottomNav.selectedItemId = navIdFor(savedTab)
        }
        noSlide = false
        if (binding.bottomNav.selectedItemId == R.id.nav_store) {
            suppressNav = true
            binding.bottomNav.selectedItemId = currentNavId()
            suppressNav = false
        }
        if (shouldRefresh || LabState.modulesChanged) {
            LabState.modulesChanged = false
            shouldRefresh = false
            refresh()
        }
    }

    private fun refresh() {
        binding.swipeRefresh.isRefreshing = true
        allModules = emptyList()
        moduleList = emptyList()
        notifyLists()
        binding.info.setText(R.string.loading)
        binding.info.isVisible = true
        FileSystemService.start(this)
    }

    override fun onServiceAvailable(fs: FileSystemManager) {
        runOnUiThread { setRootUi(true) }
        App.executor.submit {
            val mods = mutableListOf<Module>()
            val mountDelegated = mutableSetOf<String>()
            val showBanners = prefs.getBoolean(KEY_OPT_BANNERS, DEFAULT_OPT_BANNERS)
            val showIcons = prefs.getBoolean(KEY_OPT_ICONS, true)
            val sizes = HashMap<String, Long>()
            try {
                Shell.cmd("du -sk /data/adb/modules/*").exec().out.forEach { l ->
                    val p = l.trim().split(Regex("\\s+"), limit = 2)
                    if (p.size == 2) p[0].toLongOrNull()?.let { sizes[p[1].substringAfterLast('/')] = it }
                }
            } catch (e: Exception) {
            }
            fs.getFile("/data/adb/modules").listFiles()!!.forEach { f ->
                if (!f.isDirectory) return@forEach
                if (!fs.getFile(f, "module.prop").exists()) return@forEach
                val hasWebUI = fs.getFile(f, "webroot").isDirectory
                val removing = fs.getFile(f, "remove").exists()
                val hasAction = fs.getFile(f, "action.sh").exists()
                val disabled = fs.getFile(f, "disable").exists()
                val pendingReboot = PendingReboot.isPending(fs, f.name)
                var name = f.name
                val id = f.name
                var author = "?"
                var version = "?"
                var versionCode = ""
                var updateJson = ""
                var desc = ""
                var bannerRaw: String? = null
                var coverRaw: String? = null
                var iconRaw: String? = null
                var metaProp = ""
                fs.getFile(f, "module.prop").newInputStream().bufferedReader().use {
                    it.lines().forEach { l ->
                        val ls = l.split("=", limit = 2)
                        if (ls.size == 2) {
                            when (ls[0]) {
                                "name" -> name = ls[1]
                                "description" -> desc = ls[1]
                                "author" -> author = ls[1]
                                "version" -> version = ls[1]
                                "versionCode" -> versionCode = ls[1].trim()
                                "updateJson" -> updateJson = ls[1].trim()
                                "banner" -> bannerRaw = ls[1]
                                "cover" -> coverRaw = ls[1]
                                "metamodule" -> metaProp = ls[1].trim()
                                "icon", "logo" -> if (iconRaw == null) iconRaw = ls[1]
                            }
                        }
                    }
                }
                val files = f.list().orEmpty()
                val metaImpl = (metaProp == "1" || metaProp.equals("true", ignoreCase = true)) || "metamount.sh" in files
                val zygiskImpl = fs.getFile(f, "bin").list().orEmpty().any { it.startsWith("zygiskd") }
                val zygiskBased = !zygiskImpl && fs.getFile(f, "zygisk").list().orEmpty().any { it.endsWith(".so") }
                val hasMountContent = files.any { it in MOUNT_DIRS }
                if (!metaImpl && "skip_mount" !in files && hasMountContent) mountDelegated.add(id)
                val hostsMod = fs.getFile("${f.path}/system/etc/hosts").exists()
                val susfsMod = id.contains("susfs", ignoreCase = true) ||
                    name.contains("susfs", ignoreCase = true) ||
                    files.any { it.startsWith("susfs", ignoreCase = true) || it.startsWith("ksu_susfs", ignoreCase = true) } ||
                    fs.getFile(f, "tools").list().orEmpty().any { it.startsWith("susfs", ignoreCase = true) || it.startsWith("ksu_susfs", ignoreCase = true) }
                val scriptMod = !hostsMod && !susfsMod && !zygiskImpl && !zygiskBased && !metaImpl && (!hasMountContent || "skip_mount" in files) && files.any { it in SCRIPT_FILES }
                val ownBanner = if (showBanners) ownBannerBytes(fs, f.path, bannerRaw ?: coverRaw) else null
                val ownIcon = if (showIcons) ownIconBytes(fs, f.path, iconRaw) else null
                val banner = if (showBanners) loadBanner(ownBanner, id) else null
                val icon = if (showIcons) loadIcon(ownIcon, id) else null
                val modified = try {
                    fs.getFile(if (hasWebUI) "${f.path}/webroot/index.html" else "${f.path}/module.prop").lastModified()
                } catch (e: Exception) {
                    0L
                }
                val size = sizes[id]?.let { formatSize(it) } ?: ""
                val date = if (modified > 0) {
                    SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(modified))
                } else {
                    ""
                }
                val dateShort = if (modified > 0) {
                    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(modified))
                } else {
                    ""
                }
                mods.add(Module(name, id, desc, author, version, banner?.first, icon, size, date, disabled, versionCode = versionCode, updateJson = updateJson, luma = banner?.second ?: NEUTRAL_LUMA, hasWebUI = hasWebUI, removing = removing, hasAction = hasAction, zygiskImpl = zygiskImpl, zygiskBased = zygiskBased, metaImpl = metaImpl, scriptMod = scriptMod, hostsMod = hostsMod, susfsMod = susfsMod, hasOwnBanner = ownBanner != null, hasOwnIcon = ownIcon != null, dateShort = dateShort, modified = modified, sizeKb = sizes[id] ?: 0L, pendingReboot = pendingReboot))
            }

            if (mods.any { it.metaImpl }) {
                mods.replaceAll { if (it.id in mountDelegated) it.copy(metaBased = true) else it }
            } else {
                mods.replaceAll { if (it.id in mountDelegated) it.copy(systemMod = true) else it }
            }
            val pinnedIds = stringSet(KEY_PINNED)
            val hiddenIds = stringSet(KEY_HIDDEN)
            val favouriteIds = stringSet(KEY_FAVOURITES)
            mods.forEach {
                it.pinned = it.id in pinnedIds
                it.hidden = it.id in hiddenIds
            }
            runOnUiThread {
                setRootUi(true)
                favourites = favouriteIds
                allModules = mods
                if (marked.retainAll(mods.map { it.id }.toSet())) onMarksChanged()
                applyFilter()
                binding.swipeRefresh.isRefreshing = false
                if (mods.isEmpty()) {
                    binding.info.setText(R.string.no_modules)
                    binding.info.isVisible = true
                }
                checkModuleUpdates(mods)
            }
        }
    }

    private fun formatSize(kb: Long): String =
        if (kb >= 1024) String.format(Locale.getDefault(), "%.2f MB", kb / 1024.0) else "$kb KB"

    private fun readRemote(fs: FileSystemManager, path: String, max: Long): ByteArray? = try {
        val f = fs.getFile(path)
        if (!f.isFile || f.length() > max) null else f.newInputStream().use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    private fun decodeSampled(bytes: ByteArray, maxW: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW) sample *= 2
        BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    } catch (e: Exception) {
        null
    }

    private fun toGpu(bmp: Bitmap): Bitmap =
        bmp.copy(Bitmap.Config.HARDWARE, false)?.also { bmp.recycle() } ?: bmp

    private fun customFile(name: String) = File(File(filesDir, "custom"), name)

    private fun saveCustom(name: String, bmp: Bitmap) {
        val f = customFile(name)
        f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val imageExts = listOf("png", "jpg", "jpeg", "webp")

    private fun resolveModulePath(moduleDir: String, raw: String?): String? {
        val v = raw?.trim()?.trim('"', '\'')?.replace("<MODULECWD>", moduleDir)
        if (v.isNullOrEmpty() || v.startsWith("http", ignoreCase = true)) return null
        return if (v.startsWith("/")) v else "$moduleDir/$v"
    }

    private fun readFirst(fs: FileSystemManager, paths: List<String>, max: Long): ByteArray? {
        for (p in paths) readRemote(fs, p, max)?.let { return it }
        return null
    }

    private fun ownBannerBytes(fs: FileSystemManager, moduleDir: String, raw: String?): ByteArray? {
        val declared = resolveModulePath(moduleDir, raw)
        val candidates = buildList {
            if (declared != null) add(declared)
            for (base in listOf("banner", "cover")) for (ext in imageExts) {
                add("$moduleDir/$base.$ext")
                add("$moduleDir/webroot/$base.$ext")
            }
        }
        return readFirst(fs, candidates, 8L * 1024 * 1024)
    }

    private fun loadBanner(own: ByteArray?, id: String): Pair<Bitmap, Float>? {
        val custom = customFile("banner_$id.png")
        val bytes = if (custom.isFile) custom.readBytes() else own
        return bytes?.let { decodeSampled(it, 1080) }?.let { prepBanner(it) }
    }

    private fun prepBanner(src: Bitmap): Pair<Bitmap, Float> {
        if (!prefs.getBoolean(KEY_OPT_BLEND, DEFAULT_OPT_BLEND)) return blendBanner(src) to NEUTRAL_LUMA
        var sum = 0f
        for (y in 0 until 8) for (x in 0 until 8) {
            val c = src.getPixel((x * 2 + 1) * src.width / 16, (y * 2 + 1) * src.height / 16)
            sum += 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
        }
        return toGpu(src) to sum / 64f / 255f
    }

    private fun ownIconBytes(fs: FileSystemManager, moduleDir: String, raw: String?): ByteArray? {
        val declared = resolveModulePath(moduleDir, raw)
        val candidates = buildList {
            if (declared != null) add(declared)
            for (ext in imageExts) {
                add("$moduleDir/webroot/icon.$ext")
                add("$moduleDir/icon.$ext")
                add("$moduleDir/logo.$ext")
            }
        }
        return readFirst(fs, candidates, 2L * 1024 * 1024)
    }

    private fun loadIcon(own: ByteArray?, id: String): Bitmap? {
        val custom = customFile("icon_$id.png")
        val bytes = if (custom.isFile) custom.readBytes() else own
        return bytes?.let { decodeSampled(it, 192) }?.let { circleIcon(it) }
    }

    private fun circleIcon(src: Bitmap): Bitmap {
        val size = 192
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, size, size, true)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(out).drawCircle(size / 2f, size / 2f, size / 2f, paint)
        return toGpu(out)
    }

    private fun blendBanner(src: Bitmap): Bitmap {
        var cw = src.width
        var ch = (cw / 2.4f).toInt()
        if (ch > src.height) {
            ch = src.height
            cw = (ch * 2.4f).toInt()
        }
        val scale = minOf(1f, resources.displayMetrics.widthPixels / cw.toFloat())
        val cropped = Bitmap.createBitmap(
            src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch,
            Matrix().apply { setScale(scale, scale) }, true
        )
        val wf = cropped.width.toFloat()
        val hf = cropped.height.toFloat()

        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(cropped, 0f, 0f, null)
        c.drawRect(0f, 0f, wf, hf, Paint().apply {
            shader = LinearGradient(0f, hf * 0.75f, 0f, hf, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        })
        return toGpu(out)
    }

    private fun moduleOrder(mode: SortMode): Comparator<Module> {
        val byName = compareBy<Module> { it.name.lowercase() }
        val key: Comparator<Module> = when (mode) {
            SortMode.NAME_ASC -> byName
            SortMode.DEFAULT -> compareByDescending<Module> { it.banner != null }.then(byName)
            SortMode.FAVOURITE_FIRST -> compareByDescending<Module> { it.id in favourites }.then(byName)
            SortMode.NAME_DESC -> compareByDescending<Module> { it.name.lowercase() }
            SortMode.DATE_NEW -> compareByDescending<Module> { it.modified }.then(byName)
            SortMode.DATE_OLD -> compareBy<Module> { if (it.modified > 0) it.modified else Long.MAX_VALUE }.then(byName)
            SortMode.SIZE_BIG -> compareByDescending<Module> { it.sizeKb }.then(byName)
            SortMode.SIZE_SMALL -> compareBy<Module> { if (it.sizeKb > 0) it.sizeKb else Long.MAX_VALUE }.then(byName)
        }
        return compareByDescending<Module> { it.pinned }.then(key)
    }

    private fun sortSection() = when (activeMode) {
        TabMode.FAVOURITE -> "favourite"
        TabMode.GRID -> "grid"
        TabMode.DISABLED -> "disabled"
        TabMode.NONE -> if (splitTabs) (if (showWebUI) "webui" else "non_webui") else "all"
    }

    private fun sortSectionLabel() = getString(
        when (activeMode) {
            TabMode.FAVOURITE -> R.string.nav_favourite
            TabMode.GRID -> R.string.nav_grid
            TabMode.DISABLED -> R.string.nav_disabled
            TabMode.NONE -> if (splitTabs) (if (showWebUI) R.string.nav_webui else R.string.nav_non_webui) else R.string.nav_modules
        }
    )

    private fun currentSort() = SortMode.from(
        prefs.getString(KEY_SORT + sortSection(), null),
        if (activeMode == TabMode.GRID) SortMode.NAME_ASC else SortMode.DEFAULT
    )

    private fun showSortSheet() {
        val section = sortSection()
        val current = currentSort()
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = getString(R.string.sort_title, sortSectionLabel())
        sheet.title.gravity = Gravity.CENTER_HORIZONTAL
        val group = sheetGroup(sheet, R.string.sort_pinned_note)
        SortMode.values().filter { it != SortMode.FAVOURITE_FIRST || activeMode != TabMode.FAVOURITE }.forEach { mode ->
            val row = ItemSheetActionBinding.inflate(layoutInflater, group, false)
            row.label.setText(mode.label)
            if (mode == current) row.icon.setImageResource(R.drawable.ic_check) else row.icon.setImageDrawable(null)
            row.root.setOnClickListener {
                dialog.dismiss()
                if (mode == current) return@setOnClickListener
                prefs.edit { putString(KEY_SORT + section, mode.key) }
                applyFilter()
                activeList.scrollToPosition(0)
            }
            group.addView(row.root)
        }
        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private fun sheetGroup(sheet: SheetModuleSettingsBinding, title: Int): LinearLayout {
        val g = ItemSheetGroupBinding.inflate(layoutInflater, sheet.actions, false)
        g.title.setText(title)
        sheet.actions.addView(g.root)
        return g.body
    }

    private fun sheetAction(dialog: BottomSheetDialog, body: LinearLayout, icon: Int, label: Int, danger: Boolean = false, run: () -> Unit) {
        val row = ItemSheetActionBinding.inflate(layoutInflater, body, false)
        row.icon.setImageResource(icon)
        row.label.setText(label)
        if (danger) {
            row.icon.imageTintList = ColorStateList.valueOf(DISABLED_RED)
            row.label.setTextColor(DISABLED_RED)
        }
        row.root.setOnClickListener {
            dialog.dismiss()
            run()
        }
        body.addView(row.root)
    }

    private fun navCounts(): Map<Int, Int> {
        val showHidden = prefs.getBoolean(KEY_OPT_HIDDEN, false)
        val showDisabled = prefs.getBoolean(KEY_OPT_DISABLED, true)
        val shown = allModules.filter { showHidden || !it.hidden }
        val listed = if (showDisabled) shown else shown.filter { !it.disabled }
        return mapOf(
            R.id.nav_webui to listed.count { it.hasWebUI },
            R.id.nav_non_webui to listed.count { !it.hasWebUI },
            R.id.nav_modules to listed.size,
            R.id.nav_favourite to listed.count { it.id in favourites },
            R.id.nav_grid to listed.size,
            R.id.nav_disabled to shown.count { it.disabled }
        )
    }

    private fun pushNavCounts() {
        if (!::binding.isInitialized) return
        binding.bottomNav.setCounts(if (allModules.isEmpty()) emptyMap() else navCounts())
    }

    private fun notifyLists() {
        adapter.notifyDataSetChanged()
        gridAdapter.notifyDataSetChanged()
    }

    private fun normalize(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun applyFilter() {
        val q = normalize(searchQuery)
        val mode = activeMode
        val inTab = when {
            mode == TabMode.FAVOURITE -> allModules.filter { it.id in favourites }
            mode == TabMode.GRID -> allModules
            mode == TabMode.DISABLED -> allModules.filter { it.disabled }
            splitTabs -> allModules.filter { it.hasWebUI == showWebUI }
            else -> allModules
        }
        val showHidden = prefs.getBoolean(KEY_OPT_HIDDEN, false)
        val showDisabled = prefs.getBoolean(KEY_OPT_DISABLED, true)
        val visible = inTab.filter {
            (showHidden || !it.hidden) && (mode == TabMode.DISABLED || showDisabled || !it.disabled)
        }
        moduleList = (if (q.isEmpty()) visible else visible.filter {
            normalize(it.name).contains(q)
        }).sortedWith(moduleOrder(currentSort()))
        notifyLists()
        syncFabs()
        if (allModules.isNotEmpty()) {
            binding.info.setText(if (mode == TabMode.FAVOURITE && q.isEmpty()) R.string.no_favourites else R.string.no_results)
            binding.info.isVisible = moduleList.isEmpty()
        }
    }

    private fun showMessage(text: CharSequence) {
        val root = binding.root
        val bar = Snackbar.make(root, text, Snackbar.LENGTH_LONG)
        val density = resources.displayMetrics.density
        bar.view.background = GradientDrawable().apply {
            cornerRadius = 16 * density
            setColor(MaterialColors.getColor(root, com.google.android.material.R.attr.colorSurfaceContainerHigh))
            setStroke(
                (1 * density).toInt(),
                MaterialColors.getColor(root, com.google.android.material.R.attr.colorOutlineVariant)
            )
        }
        bar.view.backgroundTintList = null
        bar.setTextColor(MaterialColors.getColor(root, com.google.android.material.R.attr.colorOnSurface))
        bar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text).maxLines = 4
        bar.show()
    }

    private fun autoBlendAlpha(luma: Float): Float {
        val badness = if (darkCard) luma else 1f - luma
        return if (darkCard) 0.6f + 0.3f * badness else 0.4f + 0.3f * badness
    }

    private fun bannerTransparency(id: String): Float? {
        val key = KEY_BANNER_ALPHA + id
        return if (prefs.contains(key)) prefs.getFloat(key, 0f).coerceIn(0f, BANNER_PCT_MAX / 100f) else null
    }

    private fun bannerInk(luma: Float, scrim: Float): Int {
        val cardLuma = (0.299f * Color.red(cardColor) + 0.587f * Color.green(cardColor) + 0.114f * Color.blue(cardColor)) / 255f
        val seen = luma * (1f - scrim) + cardLuma * scrim
        return if (seen < 0.5f) BANNER_INK_LIGHT else BANNER_INK_DARK
    }

    private fun blendScrim(item: Module): Float =
        bannerTransparency(item.id)?.coerceAtLeast(BANNER_PCT_MIN_BLEND / 100f) ?: autoBlendAlpha(item.luma)

    private fun showBannerTransparency(item: Module) {
        val bmp = item.banner ?: return
        val blend = prefs.getBoolean(KEY_OPT_BLEND, DEFAULT_OPT_BLEND)
        val key = KEY_BANNER_ALPHA + item.id
        val minPct = if (blend) BANNER_PCT_MIN_BLEND else 0
        val default = if (blend) autoBlendAlpha(item.luma) else 0f
        val sheet = SheetBannerTransparencyBinding.inflate(layoutInflater)
        val dialog = BottomSheetDialog(this)

        fun toPct(t: Float) = Math.round(t * 100f).coerceIn(minPct, BANNER_PCT_MAX).toFloat()

        sheet.slider.valueFrom = minPct.toFloat()
        sheet.slider.valueTo = BANNER_PCT_MAX.toFloat()
        sheet.slider.stepSize = 1f
        sheet.slider.value = toPct(bannerTransparency(item.id) ?: default)

        sheet.preview.clipToOutline = true
        sheet.preview.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, 16 * resources.displayMetrics.density)
            }
        }
        sheet.previewName.text = item.name
        sheet.previewName.setTextColor(if (blend && !darkCard) strongText else normalText)

        fun render(pct: Float) {
            sheet.value.text = "${pct.toInt()}%"
            if (blend) sheet.previewName.setTextColor(bannerInk(item.luma, pct / 100f))
            sheet.preview.background = LayerDrawable(
                arrayOf(
                    ColorDrawable(cardColor),
                    BannerBackdrop(bmp, ColorUtils.setAlphaComponent(cardColor, (pct / 100f * 255).toInt()))
                )
            )
        }

        fun updateCard() {
            val i = moduleList.indexOfFirst { it.id == item.id }
            if (i >= 0) adapter.notifyItemChanged(i, true)
        }

        render(sheet.slider.value)
        sheet.reset.isEnabled = bannerTransparency(item.id) != null
        sheet.slider.addOnChangeListener { _, v, fromUser ->
            render(v)
            if (fromUser) {
                prefs.edit { putFloat(key, v / 100f) }
                sheet.reset.isEnabled = true
                updateCard()
            }
        }
        sheet.reset.setOnClickListener {
            prefs.edit { remove(key) }
            sheet.slider.value = toPct(default)
            sheet.reset.isEnabled = false
            updateCard()
        }
        sheet.done.setOnClickListener { dialog.dismiss() }

        dialog.setContentView(sheet.root)
        dialog.window?.setDimAmount(0f)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.show()
    }

    private fun showModuleSettings(item: Module) {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = item.name

        fun group(title: Int) = sheetGroup(sheet, title)
        fun action(body: LinearLayout, icon: Int, label: Int, danger: Boolean = false, run: () -> Unit) =
            sheetAction(dialog, body, icon, label, danger, run)

        val showBanners = prefs.getBoolean(KEY_OPT_BANNERS, DEFAULT_OPT_BANNERS)
        val showIcons = prefs.getBoolean(KEY_OPT_ICONS, true)
        val bannerFile = customFile("banner_${item.id}.png")
        val iconFile = customFile("icon_${item.id}.png")
        if (showBanners || showIcons) {
            val appearance by lazy { group(R.string.group_appearance) }
            if (showBanners && !item.hasOwnBanner && !bannerFile.exists()) {
                action(appearance, R.drawable.ic_image, R.string.set_banner) {
                    pickTarget = item.id to true
                    pickImage.launch("image/*")
                }
            }
            if (showIcons && !item.hasOwnIcon && !iconFile.exists()) {
                action(appearance, R.drawable.ic_account_circle, R.string.set_icon) {
                    pickTarget = item.id to false
                    pickImage.launch("image/*")
                }
            }
            if (showBanners && item.banner != null) action(appearance, R.drawable.ic_opacity, R.string.banner_transparency) {
                showBannerTransparency(item)
            }
            if (showBanners && bannerFile.exists()) action(appearance, R.drawable.ic_delete, R.string.remove_banner, danger = true) {
                bannerFile.delete()
                prefs.edit { remove(KEY_BANNER_ALPHA + item.id) }
                refresh()
            }
            if (showIcons && iconFile.exists()) action(appearance, R.drawable.ic_delete, R.string.remove_icon, danger = true) {
                iconFile.delete()
                refresh()
            }
        }

        val actions = group(R.string.group_actions)
        moduleUpdates[item.id]?.let { v ->
            action(actions, R.drawable.ic_update, R.string.update_module) {
                AssetPicker.pick(this, v) { asset ->
                    startActivity(InstallActivity.fromUrl(this, asset.url, item.name, asset.sha256))
                }
            }
        }
        action(actions, R.drawable.ic_push_pin, if (item.pinned) R.string.unpin else R.string.pin) { togglePin(item) }
        val favourite = item.id in stringSet(KEY_FAVOURITES)
        action(
            actions,
            if (favourite) R.drawable.ic_star else R.drawable.ic_star_outline,
            if (favourite) R.string.favourite_remove else R.string.favourite_add
        ) { toggleFavourite(item.id) }
        if (item.hasWebUI) action(actions, R.drawable.ic_add, R.string.add_to_home) { addToHomeScreen(item) }
        action(
            actions,
            if (item.hidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
            if (item.hidden) R.string.unhide else R.string.hide
        ) { toggleHidden(item) }

        if (item.hasWebUI) {
            val developer = group(R.string.group_developer)
            action(
                developer,
                R.drawable.ic_terminal,
                if (item.id in stringSet(KEY_CONSOLE_MODULES)) R.string.console_disable else R.string.console_enable
            ) { toggleConsole(item) }
            action(developer, R.drawable.ic_delete, R.string.clear_module_data, danger = true) {
                showConfirm(R.drawable.ic_delete, R.string.clear_module_data, R.string.clear_module_data_message) {
                    clearModuleData(item.id) { showMessage(getString(R.string.module_data_cleared)) }
                }
            }
        }

        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private fun addToHomeScreen(item: Module) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            showMessage(getString(R.string.shortcut_unsupported))
            return
        }
        val intent = Intent(this, WebUIActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData("stingerlab://webui/${item.id}".toUri())
            .putExtra("id", item.id)
            .putExtra("name", item.name)
        val info = ShortcutInfoCompat.Builder(this, "module_${item.id}")
            .setShortLabel(item.name)
            .setLongLabel(item.name)
            .setIcon(shortcutIcon(item))
            .setIntent(intent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(this, info, null)
    }

    private fun shortcutIcon(item: Module): IconCompat {
        val src = item.icon?.copy(Bitmap.Config.ARGB_8888, false)
            ?: ContextCompat.getDrawable(this, R.drawable.ic_module_default_web)!!.toBitmap(192, 192)
        val size = 432
        val inset = size / 6
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawBitmap(src, null, Rect(inset, inset, size - inset, size - inset), Paint(Paint.FILTER_BITMAP_FLAG))
        return IconCompat.createWithAdaptiveBitmap(bmp)
    }

    private fun setRootUi(granted: Boolean) {
        if (!granted) binding.toolbar.menu.findItem(R.id.search)?.collapseActionView()
        binding.toolbar.menu.findItem(R.id.search)?.isVisible = granted
        binding.toolbar.menu.findItem(R.id.sort)?.isVisible = granted
        binding.toolbar.menu.findItem(R.id.power)?.isVisible = granted
        binding.bottomNav.isVisible = granted
        syncFabs()
        binding.drawer.setDrawerLockMode(
            if (granted) DrawerLayout.LOCK_MODE_UNLOCKED else DrawerLayout.LOCK_MODE_LOCKED_CLOSED
        )
        if (granted) {
            binding.toolbar.setNavigationIcon(R.drawable.ic_menu)
            binding.toolbar.setNavigationContentDescription(R.string.open_menu)
        } else {
            binding.toolbar.navigationIcon = null
            binding.toolbar.navigationContentDescription = null
        }
    }

    override fun onLaunchFailed() {
        setRootUi(false)
        allModules = emptyList()
        moduleList = emptyList()
        notifyLists()
        binding.info.setText(R.string.please_grant_root)
        binding.info.isVisible = true
        binding.swipeRefresh.isRefreshing = false
    }

    data class Module(val name: String, val id: String, val desc: String, val author: String, val version: String, val banner: Bitmap? = null, val icon: Bitmap? = null, val size: String = "", val date: String = "", val disabled: Boolean = false, var pinned: Boolean = false, var hidden: Boolean = false, val versionCode: String = "", val updateJson: String = "", val updateAvailable: Boolean = false, val luma: Float = NEUTRAL_LUMA, val hasWebUI: Boolean = true, val removing: Boolean = false, val hasAction: Boolean = false, val zygiskImpl: Boolean = false, val zygiskBased: Boolean = false, val metaImpl: Boolean = false, val metaBased: Boolean = false, val systemMod: Boolean = false, val scriptMod: Boolean = false, val hostsMod: Boolean = false, val susfsMod: Boolean = false, val hasOwnBanner: Boolean = false, val hasOwnIcon: Boolean = false, val dateShort: String = "", val modified: Long = 0L, val sizeKb: Long = 0L, val pendingReboot: Boolean = false)

    class ViewHolder(val binding: ItemModuleBinding) : RecyclerView.ViewHolder(binding.root) {
        val texts: List<TextView>
        init {
            val consumeTouch = View.OnTouchListener { _, _ -> true }
            listOf(
                binding.sizeDateChip,
                binding.statusReboot, binding.statusRemoving, binding.statusDisabled, binding.statusHidden, binding.statusUpdate,
                binding.tagZygiskImpl, binding.tagZygiskBased, binding.tagMetaImpl,
                binding.tagMetaBased, binding.tagSystem, binding.tagScript, binding.tagHosts, binding.tagSusfs
            ).forEach { it.setOnTouchListener(consumeTouch) }
            binding.actionsRow.setOnTouchListener(consumeTouch)
            texts = listOf(
                binding.name, binding.author, binding.version, binding.versionCode,
                binding.desc, binding.size, binding.date
            )
            val scale = ChipScale.factor(binding.root.context)
            if (scale > 1f) {
                listOf(
                    binding.tagZygiskImpl, binding.tagZygiskBased, binding.tagMetaImpl,
                    binding.tagMetaBased, binding.tagSystem, binding.tagScript, binding.tagHosts, binding.tagSusfs
                ).forEach { ChipScale.applyTag(it, scale) }
                binding.sizeDateChip.minimumHeight =
                    (binding.root.resources.getDimension(R.dimen.chip_meta_height) * scale).toInt()
                ChipScale.applyMetaText(binding.size, scale)
                ChipScale.applyMetaText(binding.date, scale)
            }
        }
    }

    inner class Adapter : RecyclerView.Adapter<ViewHolder>() {

        private var toggleDefaults: ToggleTints? = null

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(
                ItemModuleBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
            )
        }

        override fun getItemCount(): Int = moduleList.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = moduleList[position]
            val id = item.id
            val name = item.name
            holder.binding.name.text = name
            holder.binding.author.text = resources.getString(R.string.author, item.author)
            holder.binding.version.text = resources.getString(R.string.version, item.version)
            holder.binding.versionCode.text = resources.getString(R.string.version_code, item.versionCode)
            holder.binding.versionCode.isVisible = item.versionCode.isNotEmpty()
            holder.binding.size.text = item.size
            holder.binding.size.isVisible = item.size.isNotEmpty()
            holder.binding.toggle.setOnCheckedChangeListener(null)
            holder.binding.toggle.isEnabled = true
            holder.binding.toggle.isChecked = !item.disabled
            holder.binding.toggle.setOnCheckedChangeListener { button, on ->
                button.isEnabled = false
                setModuleEnabled(item, on)
            }
            holder.binding.statusReboot.isVisible = item.pendingReboot
            holder.binding.statusRemoving.isVisible = item.removing
            holder.binding.statusDisabled.isVisible = item.disabled
            holder.binding.statusHidden.isVisible = item.hidden
            holder.binding.statusUpdate.isVisible = item.updateAvailable
            holder.binding.date.setDates(item.date, item.dateShort)
            holder.binding.date.isVisible = item.date.isNotEmpty()
            holder.binding.sizeDateDivider.isVisible = holder.binding.size.isVisible && holder.binding.date.isVisible
            holder.binding.sizeDateChip.isVisible = holder.binding.size.isVisible || holder.binding.date.isVisible
            holder.binding.desc.text = item.desc
            holder.binding.tagZygiskImpl.isVisible = item.zygiskImpl
            holder.binding.tagZygiskBased.isVisible = item.zygiskBased
            holder.binding.tagMetaImpl.isVisible = item.metaImpl
            holder.binding.tagMetaBased.isVisible = item.metaBased
            holder.binding.tagSystem.isVisible = item.systemMod
            holder.binding.tagScript.isVisible = item.scriptMod
            holder.binding.tagHosts.isVisible = item.hostsMod
            holder.binding.tagSusfs.isVisible = item.susfsMod
            holder.binding.chipsScroll.isVisible = (0 until holder.binding.chipsGroup.childCount).any { holder.binding.chipsGroup.getChildAt(it).isVisible }
            holder.binding.chipsScroll.scrollTo(0, 0)
            val blend = item.banner != null && prefs.getBoolean(KEY_OPT_BLEND, DEFAULT_OPT_BLEND)
            val scrim = blendScrim(item)
            holder.binding.banner.setImageBitmap(if (blend) null else item.banner)
            holder.binding.banner.alpha = 1f - (bannerTransparency(id) ?: 0f)
            holder.binding.banner.isVisible = item.banner != null && !blend
            holder.binding.content.background = if (blend) {
                BannerBackdrop(item.banner, ColorUtils.setAlphaComponent(cardColor, (scrim * 255).toInt()))
            } else null
            val ink = if (blend) bannerInk(item.luma, scrim) else null
            val halo = if (ink == BANNER_INK_LIGHT) Color.BLACK else Color.WHITE
            val busy = blend && scrim < BUSY_SCRIM
            val text = ink ?: normalText
            val d = resources.displayMetrics.density
            holder.texts.forEach {
                it.setTextColor(if (it === holder.binding.name) ink ?: strongText else text)
                if (busy) it.setShadowLayer(4 * d, 0f, d, ColorUtils.setAlphaComponent(halo, 0xE6))
                else it.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            }
            val sw = holder.binding.toggle
            val defaults = toggleDefaults ?: ToggleTints(sw.trackTintList, sw.thumbTintList, sw.trackDecorationTintList)
                .also { toggleDefaults = it }
            if (ink == null) {
                sw.trackTintList = defaults.track
                sw.thumbTintList = defaults.thumb
                sw.trackDecorationTintList = defaults.outline
            } else {
                fun states(on: Int, off: Int) = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(on, off)
                )
                sw.trackTintList = states(ink, ColorUtils.setAlphaComponent(halo, 0x99))
                sw.thumbTintList = states(halo, ink)
                sw.trackDecorationTintList = states(ink, ink)
            }
            holder.binding.sizeDateDivider.backgroundTintList = ink?.let { ColorStateList.valueOf(it) }
            holder.binding.sizeDateChip.background = if (ink == null) {
                ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_size_date_chip)
            } else GradientDrawable().apply {
                cornerRadius = 8 * d
                setStroke(d.toInt().coerceAtLeast(1), ink)
                setColor(if (busy) ColorUtils.setAlphaComponent(halo, 0x66) else Color.TRANSPARENT)
            }
            val iconTint = ColorStateList.valueOf(ink ?: strongText)
            holder.binding.settings.imageTintList = iconTint
            holder.binding.action.imageTintList = iconTint
            holder.binding.webui.imageTintList = iconTint
            val iconsOn = prefs.getBoolean(KEY_OPT_ICONS, true)
            holder.binding.icon.isVisible = iconsOn
            if (item.icon != null) holder.binding.icon.setImageBitmap(item.icon)
            else holder.binding.icon.setImageResource(
                ModuleIcons.placeholder(item.hasWebUI)
            )
            holder.binding.settings.setOnClickListener { showModuleSettings(item) }
            holder.binding.action.isVisible = true
            holder.binding.action.alpha = if (item.hasAction && !item.pendingReboot) 1f else 0.38f
            holder.binding.action.setOnClickListener {
                if (item.pendingReboot) {
                    showRebootRequired(R.string.reboot_required_action_message)
                } else if (item.hasAction) {
                    startActivity(InstallActivity.fromAction(this@MainActivity, id, name))
                } else {
                    showMessage(getString(R.string.action_unavailable))
                }
            }
            holder.binding.name.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, if (item.pinned) R.drawable.ic_push_pin else 0, 0
            )
            holder.binding.webui.alpha = if (item.hasWebUI && !item.pendingReboot) 1f else 0.38f
            holder.binding.webui.setOnClickListener {
                when {
                    !item.hasWebUI -> showMessage(getString(R.string.webui_unavailable))
                    item.pendingReboot -> showRebootRequired(R.string.reboot_required_webui_message)
                    item.disabled -> showConfirm(null, R.string.module_disabled, R.string.confirm_open_disabled) { openModule(id, name) }
                    else -> openModule(id, name)
                }
            }
            val isMarked = id in marked
            val density = resources.displayMetrics.density
            holder.binding.mark.isVisible = isMarked
            holder.binding.favourite.isVisible = id in favourites
            holder.binding.root.strokeColor = ContextCompat.getColor(
                this@MainActivity, if (isMarked) R.color.accent else R.color.card_stroke
            )
            holder.binding.root.strokeWidth = ((if (isMarked) 2 else 1) * density).toInt()
            holder.binding.root.setOnClickListener {
                if (marked.isNotEmpty()) toggleMark(id) else openDetails(id)
            }
            holder.binding.root.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                toggleMark(id)
                true
            }
        }

    }

    class GridHolder(val binding: ItemGridModuleBinding) : RecyclerView.ViewHolder(binding.root)

    inner class GridAdapter : RecyclerView.Adapter<GridHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridHolder =
            GridHolder(ItemGridModuleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = moduleList.size

        override fun onBindViewHolder(holder: GridHolder, position: Int) {
            val item = moduleList[position]
            val b = holder.binding
            val isMarked = item.id in marked
            val density = resources.displayMetrics.density
            b.name.text = item.name
            b.name.setTextColor(
                when {
                    item.disabled || item.removing -> DISABLED_RED
                    item.pendingReboot -> PENDING_REBOOT_AMBER
                    else -> strongText
                }
            )
            b.name.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, if (item.pinned) R.drawable.ic_push_pin else 0, 0
            )
            b.mark.isVisible = isMarked
            b.favourite.isVisible = item.id in favourites
            b.card.strokeColor = ContextCompat.getColor(
                this@MainActivity, if (isMarked) R.color.accent else R.color.card_stroke
            )
            b.card.strokeWidth = ((if (isMarked) 2 else 1) * density).toInt()
            b.card.setOnClickListener {
                if (marked.isNotEmpty()) toggleMark(item.id) else showGridActions(item)
            }
            b.card.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                toggleMark(item.id)
                true
            }
        }
    }

    private fun syncFabs(scrolling: Boolean = false) {
        val root = binding.bottomNav.isVisible
        val marking = marked.isNotEmpty()
        val canMarkMore = marking && moduleList.any { it.id !in marked }
        val canInstall = activeMode != TabMode.DISABLED
        if (root && canInstall && !marking && !scrolling) binding.fabInstall.show() else binding.fabInstall.hide()
        if (root && marking && !scrolling) binding.fabMarked.show() else binding.fabMarked.hide()
        if (root && canMarkMore && !scrolling) binding.fabMarkAll.show() else binding.fabMarkAll.hide()
        refreshListPadding()
    }

    private var refreshListPadding: () -> Unit = {}

    private fun onMarksChanged() {
        refreshListPadding()
        markBack.isEnabled = marked.isNotEmpty()
        binding.fabMarked.text = getString(R.string.marked_count, marked.size)
        syncFabs()
    }

    private fun toggleMark(id: String) {
        if (!marked.add(id)) marked.remove(id)
        val i = moduleList.indexOfFirst { it.id == id }
        if (i >= 0) {
            adapter.notifyItemChanged(i)
            gridAdapter.notifyItemChanged(i)
        }
        onMarksChanged()
    }

    private fun markAll() {
        if (!marked.addAll(moduleList.map { it.id })) return
        notifyLists()
        onMarksChanged()
    }

    private fun unmarkFavourites() {
        if (!marked.removeAll(stringSet(KEY_FAVOURITES))) return
        notifyLists()
        onMarksChanged()
    }

    private fun setMarkedFavourite(mods: List<Module>, add: Boolean) {
        val ids = mods.map { it.id }
        prefs.edit { putStringSet(KEY_FAVOURITES, stringSet(KEY_FAVOURITES).apply { if (add) addAll(ids) else removeAll(ids.toSet()) }) }
        favourites = stringSet(KEY_FAVOURITES)
        clearMarks()
        pushNavCounts()
        if (activeMode == TabMode.FAVOURITE || currentSort() == SortMode.FAVOURITE_FIRST) applyFilter()
    }

    private fun clearMarks() {
        if (marked.isEmpty()) return
        marked.clear()
        notifyLists()
        onMarksChanged()
    }

    private fun showGridActions(item: Module) {
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = item.name
        val group = sheetGroup(sheet, R.string.group_actions)

        fun action(icon: Int, label: Int, run: () -> Unit) = sheetAction(dialog, group, icon, label, run = run)

        if (item.hasWebUI) action(R.drawable.ic_web, R.string.open_webui) {
            if (item.pendingReboot) {
                showRebootRequired(R.string.reboot_required_webui_message)
            } else if (item.disabled) {
                showConfirm(null, R.string.module_disabled, R.string.confirm_open_disabled) { openModule(item.id, item.name) }
            } else {
                openModule(item.id, item.name)
            }
        }
        if (item.hasAction) action(R.drawable.ic_action_circle, R.string.action_run) {
            if (item.pendingReboot) showRebootRequired(R.string.reboot_required_action_message)
            else startActivity(InstallActivity.fromAction(this, item.id, item.name))
        }
        action(R.drawable.ic_info, R.string.open_module_details) { openDetails(item.id) }
        action(R.drawable.ic_push_pin, if (item.pinned) R.string.unpin else R.string.pin) { togglePin(item) }
        val favourite = item.id in stringSet(KEY_FAVOURITES)
        action(
            if (favourite) R.drawable.ic_star else R.drawable.ic_star_outline,
            if (favourite) R.string.favourite_remove else R.string.favourite_add
        ) { toggleFavourite(item.id) }
        if (item.removing) action(R.drawable.ic_undo, R.string.uninstall_cancel) { cancelUninstall(listOf(item)) }
        action(R.drawable.ic_check, R.string.mark) { toggleMark(item.id) }

        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private fun showMarkedActions() {
        val mods = allModules.filter { it.id in marked }
        if (mods.isEmpty()) {
            clearMarks()
            return
        }
        val dialog = BottomSheetDialog(this)
        val sheet = SheetModuleSettingsBinding.inflate(layoutInflater)
        sheet.title.text = getString(R.string.marked_title, mods.size)
        val group = sheetGroup(sheet, R.string.group_actions)

        fun action(icon: Int, label: Int, danger: Boolean = false, run: () -> Unit) = sheetAction(dialog, group, icon, label, danger, run)

        val toDisable = mods.filter { !it.disabled }
        val toEnable = mods.filter { it.disabled }
        val toUninstall = mods.filter { !it.removing }
        val toCancel = mods.filter { it.removing }
        val favouriteIds = stringSet(KEY_FAVOURITES)
        if (toDisable.isNotEmpty()) action(R.drawable.ic_block, R.string.disable_marked) { setMarkedEnabled(toDisable, false) }
        if (toEnable.isNotEmpty()) action(R.drawable.ic_power, R.string.enable_marked) { setMarkedEnabled(toEnable, true) }
        if (toUninstall.isNotEmpty()) action(R.drawable.ic_delete, R.string.uninstall_marked, danger = true) { uninstallMarked(toUninstall) }
        if (toCancel.isNotEmpty()) action(R.drawable.ic_undo, R.string.cancel_uninstall_marked) { cancelUninstall(toCancel) }
        val inFavourites = activeMode == TabMode.FAVOURITE
        if (!inFavourites && mods.none { it.id in favouriteIds }) action(R.drawable.ic_star_outline, R.string.favourite_add) { setMarkedFavourite(mods, true) }
        if (inFavourites || mods.all { it.id in favouriteIds }) action(R.drawable.ic_star, R.string.favourite_remove) { setMarkedFavourite(mods, false) }
        if (!inFavourites && mods.any { it.id in favouriteIds }) action(R.drawable.ic_star_outline, R.string.unmark_favourites) { unmarkFavourites() }
        action(R.drawable.ic_close, R.string.clear_marks) { clearMarks() }

        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.showBlurred(this, blurTargets())
    }

    private fun setMarkedEnabled(mods: List<Module>, enable: Boolean) {
        val ids = mods.map { it.id }
        applyModuleStates(ids.associateWith { !enable }) { ok ->
            if (!ok) {
                showMessage(getString(R.string.module_toggle_failed))
                return@applyModuleStates
            }
            clearMarks()
            App.executor.execute {
                val needsReboot = markPendingReboot(ids)
                runOnUiThread { if (!isFinishing && needsReboot) showRebootPrompt(enable) }
            }
        }
    }

    private fun uninstallMarked(mods: List<Module>) {
        showConfirm(
            R.drawable.ic_delete,
            getString(R.string.uninstall_marked),
            getString(R.string.uninstall_marked_message, mods.size)
        ) {
            App.executor.execute {
                val done = mods.filter { ModuleInstaller.scheduleRemoval(it.id) }.map { it.id }.toSet()
                runOnUiThread {
                    if (isFinishing) return@runOnUiThread
                    if (done.isEmpty()) {
                        showMessage(getString(R.string.uninstall_failed))
                        return@runOnUiThread
                    }
                    allModules = allModules.map { if (it.id in done) it.copy(removing = true) else it }
                    clearMarks()
                    applyFilter()
                    showRebootPrompt(R.string.reboot_to_uninstall, R.string.reboot_to_uninstall_message)
                }
            }
        }
    }

    private fun cancelUninstall(mods: List<Module>) {
        App.executor.execute {
            val done = mods.filter { ModuleInstaller.cancelRemoval(it.id) }.map { it.id }.toSet()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (done.isEmpty()) {
                    showMessage(getString(R.string.cancel_uninstall_failed))
                    return@runOnUiThread
                }
                allModules = allModules.map { if (it.id in done) it.copy(removing = false) else it }
                clearMarks()
                applyFilter()
                showMessage(getString(R.string.uninstall_cancelled))
            }
        }
    }

    private fun showInfoDialog() {
        val dialog = DialogInfoBinding.inflate(layoutInflater)
        val neutral = MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val primary = ContextCompat.getColor(this, R.color.accent)
        val red = ContextCompat.getColor(this, R.color.status_red)
        var card: LinearLayout? = null

        fun header(title: Int) {
            val h = ItemInfoHeaderBinding.inflate(layoutInflater, dialog.content, false)
            h.root.setText(title)
            dialog.content.addView(h.root)
            card = null
        }
        fun note(body: Int) {
            val n = ItemInfoNoteBinding.inflate(layoutInflater, dialog.content, false)
            n.root.setText(body)
            dialog.content.addView(n.root)
        }
        fun row(title: Int, body: Int, icon: Int = 0, tint: Int = neutral, tagBg: Int = 0, tagFg: Int = 0) {
            val group = card ?: ItemInfoCardBinding.inflate(layoutInflater, dialog.content, false).root.also {
                dialog.content.addView(it)
                card = it
            }
            val r = ItemInfoRowBinding.inflate(layoutInflater, group, false)
            val d = resources.displayMetrics.density
            r.title.setText(title)
            r.body.setText(body)
            if (tagBg != 0) {
                r.title.setBackgroundResource(R.drawable.bg_tag_pill)
                r.title.backgroundTintList = ColorStateList.valueOf(tagBg)
                r.title.setTextColor(tagFg)
                r.title.textSize = 11f
                r.title.setPadding((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (2 * d).toInt())
            }
            if (icon != 0) {
                r.icon.setImageResource(icon)
                r.icon.imageTintList = ColorStateList.valueOf(tint)
            } else {
                r.icon.isVisible = false
                (r.body.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
            }
            r.root.setOnClickListener {
                val open = !r.body.isVisible
                TransitionManager.beginDelayedTransition(dialog.content, AutoTransition().setDuration(160))
                r.body.isVisible = open
                r.chevron.animate().rotation(if (open) 180f else 0f).setDuration(160).start()
            }
            group.addView(r.root)
        }

        header(R.string.info_section_navigation)
        row(R.string.info_tabs_title, R.string.info_tabs_body, R.drawable.ic_modules)
        row(R.string.search, R.string.info_search_body, R.drawable.ic_search)
        row(R.string.sort_by, R.string.info_sort_body, R.drawable.ic_sort)
        row(R.string.power_menu, R.string.info_power_body, R.drawable.ic_power)
        row(R.string.info_refresh_title, R.string.info_refresh_body, R.drawable.ic_update)
        row(R.string.info_install_title, R.string.info_install_body, R.drawable.ic_add)
        row(R.string.info_app_update_title, R.string.info_app_update_body, R.drawable.ic_download)

        header(R.string.settings)
        row(R.string.info_theme_title, R.string.info_theme_body, R.drawable.ic_theme)
        row(R.string.opt_banners, R.string.info_banners_body, R.drawable.ic_image)
        row(R.string.opt_blend_banners, R.string.info_blend_banners_body, R.drawable.ic_opacity)
        row(R.string.opt_icons, R.string.info_icons_body, R.drawable.ic_extension)
        row(R.string.opt_disabled, R.string.info_disabled_body, R.drawable.ic_block)
        row(R.string.opt_hidden, R.string.info_hidden_body, R.drawable.ic_visibility_off)
        row(R.string.opt_webui_split, R.string.info_webui_split_body, R.drawable.ic_web)
        row(R.string.opt_favourite_view, R.string.info_favourite_view_body, R.drawable.ic_star)
        row(R.string.opt_grid_view, R.string.info_grid_view_body, R.drawable.ic_grid)
        row(R.string.opt_disabled_mode, R.string.info_disabled_mode_body, R.drawable.ic_block)

        header(R.string.info_section_cards)
        note(R.string.info_cards_note)
        row(R.string.module_settings, R.string.info_gear_body, R.drawable.ic_settings)
        row(R.string.action_run, R.string.info_action_body, R.drawable.ic_action_circle)
        row(R.string.open_webui, R.string.info_webui_body, R.drawable.ic_web)
        row(R.string.info_size_date_title, R.string.info_size_date_body, R.drawable.ic_file)
        row(R.string.module_toggle, R.string.info_switch_body, R.drawable.ic_toggle)
        row(R.string.info_pinned_title, R.string.info_pinned_body, R.drawable.ic_push_pin)
        row(R.string.info_favourite_badge_title, R.string.info_favourite_badge_body, R.drawable.ic_star, primary)

        header(R.string.info_section_favourites)
        row(R.string.favourite_add, R.string.info_favourite_toggle_body, R.drawable.ic_star_outline, primary)
        row(R.string.info_favourite_sort_title, R.string.info_favourite_sort_body, R.drawable.ic_sort)
        row(R.string.info_favourite_enable_title, R.string.info_favourite_enable_body, R.drawable.ic_toggle)
        row(R.string.info_favourite_unmark_title, R.string.info_favourite_unmark_body, R.drawable.ic_star_outline)

        header(R.string.info_section_module_settings)
        row(R.string.update_module, R.string.info_ms_update_body, R.drawable.ic_update, ContextCompat.getColor(this, R.color.update_chip))
        row(R.string.pin, R.string.info_ms_pin_body, R.drawable.ic_push_pin)
        row(R.string.favourite_add, R.string.info_favourite_toggle_body, R.drawable.ic_star_outline, primary)
        row(R.string.add_to_home, R.string.info_ms_home_body, R.drawable.ic_add)
        row(R.string.hide, R.string.info_ms_hide_body, R.drawable.ic_visibility_off)
        row(R.string.info_ms_appearance_title, R.string.info_ms_appearance_body, R.drawable.ic_image)
        row(R.string.console_enable, R.string.info_ms_console_body, R.drawable.ic_terminal)
        row(R.string.clear_module_data, R.string.info_ms_clear_body, R.drawable.ic_delete, red)

        header(R.string.info_section_marking)
        row(R.string.info_mark_title, R.string.info_mark_body, R.drawable.ic_check)
        row(R.string.info_marked_actions_title, R.string.info_marked_actions_body, R.drawable.ic_all_modules)
        row(R.string.info_grid_tile_title, R.string.info_grid_tile_body, R.drawable.ic_grid)

        header(R.string.info_section_status)
        note(R.string.info_status_icons_note)
        row(R.string.module_disabled, R.string.info_status_disabled_body, R.drawable.ic_block, red)
        row(R.string.module_hidden, R.string.info_status_hidden_body, R.drawable.ic_visibility_off, red)
        row(R.string.badge_reboot_required, R.string.info_status_reboot_body, R.drawable.ic_reboot, ContextCompat.getColor(this, R.color.status_amber))
        row(R.string.badge_pending_removal, R.string.info_status_removing_body, R.drawable.ic_delete, red)
        row(R.string.module_update_available, R.string.info_status_update_body, R.drawable.ic_update, ContextCompat.getColor(this, R.color.update_chip))

        header(R.string.info_section_tags)
        row(R.string.tag_zygisk_impl, R.string.info_tag_zygisk_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_zygisk_based, R.string.info_tag_zygisk_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_meta_impl, R.string.info_tag_meta_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_meta_based, R.string.info_tag_meta_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on_meta_based))
        row(R.string.tag_system, R.string.info_tag_system_body, tagBg = ContextCompat.getColor(this, R.color.tag_system_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_script, R.string.info_tag_script_body, tagBg = ContextCompat.getColor(this, R.color.tag_script_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_hosts, R.string.info_tag_hosts_body, tagBg = ContextCompat.getColor(this, R.color.tag_hosts_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
        row(R.string.tag_susfs, R.string.info_tag_susfs_body, tagBg = ContextCompat.getColor(this, R.color.tag_susfs_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))

        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setView(dialog.root)
            .setPositiveButton(R.string.info_close, null)
            .showBlurred(this)
    }

    private fun checkModuleUpdates(mods: List<Module>) {
        moduleUpdates.clear()
        lifecycleScope.launch(Dispatchers.IO) {
            val catalog = RepoStore.cachedCatalog()
            val gate = Semaphore(4)
            mods.map { m ->
                launch {
                    val current = m.versionCode.toLongOrNull() ?: return@launch
                    gate.withPermit {
                        var best: StoreVersion? = catalog[InstalledModules.key(m.id)].orEmpty()
                            .filter { ModuleSource.matches(m.id, m.author, m.updateJson, it) }
                            .mapNotNull { it.latest }
                            .maxByOrNull { it.versionCode }
                        if (m.updateJson.startsWith("http", ignoreCase = true)) {
                            val remote = ModuleUpdateChecker.latest(m.updateJson)
                            if (remote != null && (best == null || remote.versionCode >= best.versionCode)) best = remote
                        }
                        val found = best ?: return@withPermit
                        if (found.versionCode > current) {
                            withContext(Dispatchers.Main) { setModuleUpdate(m.id, found) }
                        }
                    }
                }
            }.joinAll()
        }
    }

    private fun setModuleUpdate(id: String, version: StoreVersion) {
        moduleUpdates[id] = version
        val i = allModules.indexOfFirst { it.id == id }
        if (i < 0) return
        allModules = allModules.toMutableList().also { it[i] = it[i].copy(updateAvailable = true) }
        applyFilter()
    }

    private fun openDetails(id: String) {
        startActivity(Intent(this, ModuleDetailActivity::class.java).putExtra(ModuleDetailActivity.EXTRA_ID, id))
    }

    private var pendingSlide = 0

    private fun navIdFor(webui: Boolean) = if (webui) R.id.nav_webui else R.id.nav_non_webui

    private var shownTabId = -1
    private var noSlide = false

    private fun listTabIds(): List<Int> {
        return binding.bottomNav.tabIds.filter { it != R.id.nav_store }
    }

    private fun changeTab(newId: Int, swap: () -> Unit) {
        val ids = listTabIds()
        val from = ids.indexOf(shownTabId)
        val to = ids.indexOf(newId)
        val slide = pendingSlide.takeIf { it != 0 } ?: when {
            from < 0 || to < 0 || from == to -> 0
            to > from -> -1
            else -> 1
        }
        pendingSlide = 0
        shownTabId = newId
        if (slide == 0 || noSlide) swap() else slideList(slide, swap)
    }

    private fun slideList(direction: Int, swap: () -> Unit) {
        for (l in listOf(binding.list, binding.gridList)) {
            l.animate().cancel()
            l.translationX = 0f
            l.alpha = 1f
        }
        val out = activeList
        val dist = out.width * 0.25f * direction
        out.animate()
            .translationX(dist)
            .alpha(0f)
            .setDuration(90)
            .withLayer()
            .withEndAction {
                out.translationX = 0f
                out.alpha = 1f
                swap()
                val incoming = activeList
                incoming.animate().cancel()
                incoming.translationX = -dist
                incoming.alpha = 0f
                incoming.animate().translationX(0f).alpha(1f).setDuration(140).withLayer().start()
            }
            .start()
    }

    private val tabSwipe by lazy {
        TabSwipe(
            this, binding.swipeRefresh,
            enabled = { binding.bottomNav.isVisible && !binding.drawer.isDrawerOpen(GravityCompat.START) },
            onSwipe = ::onTabSwipe
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = tabSwipe.dispatch(ev) { super.dispatchTouchEvent(it) }

    private fun onTabSwipe(direction: Int) {
        val ids = listTabIds() + R.id.nav_store
        val cur = ids.indexOf(shownTabId).takeIf { it >= 0 } ?: ids.indexOf(currentNavId())
        if (cur < 0) return
        val target = ids[(cur + (if (direction < 0) 1 else -1) + ids.size) % ids.size]
        if (target == R.id.nav_store) {
            storeDir = direction
            binding.bottomNav.selectedItemId = target
        } else {
            pendingSlide = direction
            binding.bottomNav.selectedItemId = target
        }
    }

    private var storeDir = -1
    private var openingStore = false
    private var suppressNav = false

    private fun openStore(direction: Int) {
        if (openingStore) return
        openingStore = true
        TabAxis.incoming = direction
        binding.tabContent.axisExit(direction) {
            startActivity(Intent(this, StoreActivity::class.java))
            noTransition()
        }
    }

    private fun showNavItems() {
        binding.bottomNav.setNavTabs(navTabs(prefs))
    }

    private fun currentNavId() = when (activeMode) {
        TabMode.FAVOURITE -> R.id.nav_favourite
        TabMode.GRID -> R.id.nav_grid
        TabMode.DISABLED -> R.id.nav_disabled
        TabMode.NONE -> if (splitTabs) navIdFor(showWebUI) else R.id.nav_modules
    }

    private fun setTabMode(mode: TabMode) {
        tabMode = mode
        if (mode == TabMode.NONE) prefs.edit { remove(KEY_TAB_MODE) } else prefs.edit { putString(KEY_TAB_MODE, mode.key) }
        clearMarks()
        updateGridVisibility()
    }

    private fun enterMode(mode: TabMode) {
        setTabMode(mode)
        applyFilter()
        activeList.scrollToPosition(0)
    }

    private fun updateGridVisibility() {
        val grid = gridActive
        binding.list.isVisible = !grid
        binding.gridList.isVisible = grid
        syncFabs()
    }

    private fun updateNavMode() {
        if (!modeEnabled(tabMode)) setTabMode(TabMode.NONE)
        showNavItems()
        binding.bottomNav.selectedItemId = currentNavId()
    }

    private fun setupNavigation() {
        showNavItems()
        binding.bottomNav.selectedItemId = currentNavId()
        shownTabId = currentNavId()
        binding.bottomNav.floatOverSystemBars()
        refreshListPadding = binding.bottomNav.attachContent(
            binding.tabContent,
            listOf(binding.list, binding.gridList),
            listOf(binding.fabRow),
            listOf(binding.fabInstall)
        ) {
            val d = resources.displayMetrics.density
            when {
                marked.isNotEmpty() -> (60 * d).toInt()
                binding.bottomNav.isVisible && activeMode != TabMode.DISABLED ->
                    (maxOf(binding.fabInstall.height, (44 * d).toInt()) + 16 * d - binding.bottomNav.headroom).toInt().coerceAtLeast(0)
                else -> 0
            }
        }
        binding.bottomNav.setOnItemSelectedListener {
            val id = it.itemId
            if (suppressNav) return@setOnItemSelectedListener true
            when (id) {
                R.id.nav_store -> {
                    val dir = storeDir
                    storeDir = -1
                    openStore(dir)
                    true
                }
                R.id.nav_favourite -> {
                    changeTab(id) { enterMode(TabMode.FAVOURITE) }
                    true
                }
                R.id.nav_grid -> {
                    changeTab(id) { enterMode(TabMode.GRID) }
                    true
                }
                R.id.nav_disabled -> {
                    changeTab(id) { enterMode(TabMode.DISABLED) }
                    true
                }
                R.id.nav_modules -> {
                    changeTab(id) {
                        setTabMode(TabMode.NONE)
                        applyFilter()
                        binding.list.scrollToPosition(0)
                    }
                    true
                }
                else -> {
                    val webui = id == R.id.nav_webui
                    changeTab(id) {
                        setTabMode(TabMode.NONE)
                        showWebUI = webui
                        prefs.edit { putBoolean(KEY_TAB_WEBUI, webui) }
                        applyFilter()
                        binding.list.scrollToPosition(0)
                    }
                    true
                }
            }
        }
        binding.bottomNav.setOnItemReselectedListener { activeList.smoothScrollToPosition(0) }
        binding.fabMarked.setOnClickListener { showMarkedActions() }
        binding.fabMarkAll.setOnClickListener { markAll() }
        binding.fabInstall.setOnClickListener {
            pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
    }

    private fun disableMarker(id: String) = "'/data/adb/modules/${id.replace("'", "'\\''")}/disable'"

    private fun setModuleEnabled(item: Module, enable: Boolean) {
        val marker = disableMarker(item.id)
        App.executor.execute {
            val ok = Shell.cmd(if (enable) "rm -f $marker" else "touch $marker").exec().isSuccess
            val needsReboot = ok && markPendingReboot(item.id)
            runOnUiThread {
                if (!ok) {
                    showMessage(getString(R.string.module_toggle_failed))
                } else {
                    val i = allModules.indexOfFirst { it.id == item.id }
                    if (i >= 0) allModules = allModules.toMutableList().also { it[i] = it[i].copy(disabled = !enable) }
                }
                applyFilter()
                if (needsReboot) showRebootPrompt(enable)
            }
        }
    }

    private fun markPendingReboot(id: String): Boolean = markPendingReboot(listOf(id))

    private fun markPendingReboot(ids: Collection<String>): Boolean {
        val boot = Shell.cmd("cat /proc/sys/kernel/random/boot_id").exec().out.firstOrNull()?.trim().orEmpty()
        if (boot.isEmpty()) return true
        if (prefs.getString(KEY_PENDING_BOOT, null) != boot) {
            prefs.edit {
                putString(KEY_PENDING_BOOT, boot)
                remove(KEY_PENDING_REBOOT)
            }
        }
        val pending = stringSet(KEY_PENDING_REBOOT)
        var anyNeeded = false
        for (id in ids) {
            val needed = pending.add(id)
            if (!needed) pending.remove(id)
            if (needed) anyNeeded = true
        }
        prefs.edit { putStringSet(KEY_PENDING_REBOOT, pending) }
        return anyNeeded
    }

    private fun showRebootPrompt(enabled: Boolean) = showRebootPrompt(
        if (enabled) R.string.reboot_to_enable else R.string.reboot_to_disable,
        R.string.reboot_to_apply_message
    )

    private fun showRebootRequired(message: Int) = showRebootPrompt(R.string.reboot_required_title, message)

    private fun showRebootPrompt(title: Int, message: Int) {
        showConfirm(
            R.drawable.ic_reboot,
            getString(title),
            getString(message),
            R.string.reboot_now, R.string.update_later
        ) {
            App.executor.execute { Shell.cmd(REBOOT_CMD).exec() }
        }
    }

    private fun openModule(id: String, name: String) {
        shouldRefresh = true
        startActivity(
            Intent(this, WebUIActivity::class.java)
                .setData("stingerlab://webui/$id".toUri())
                .putExtra("id", id)
                .putExtra("name", name)
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        titleAnim?.cancel()
        FileSystemService.removeListener(this)
    }
}
