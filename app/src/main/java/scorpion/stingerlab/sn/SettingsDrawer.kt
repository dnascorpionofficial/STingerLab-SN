package scorpion.stingerlab.sn

import android.content.SharedPreferences
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.TextView
import android.app.Activity
import android.content.ContextWrapper
import androidx.core.content.edit
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.button.MaterialButtonToggleGroup

class DrawerCallbacks(
    val tabCount: () -> Int,
    val onTabsFull: () -> Unit,
    val onInfo: () -> Unit,
    val onLink: () -> Unit,
    val onStatus: () -> Unit,
    val onSchedulers: () -> Unit,
    val onStyle: () -> Unit = {},
    val onVisibility: () -> Unit = {},
    val onNavMode: () -> Unit = {},
    val onNotifyInterval: () -> Unit = {},
    val onBackup: () -> Unit = {},
    val readOnly: Boolean = false,
)

private class Opt(
    val label: Int,
    val key: String,
    val default: Boolean,
    val onChange: (DrawerCallbacks) -> () -> Unit,
    val nav: Boolean = false,
    val parent: String? = null,
)

private class Section(val title: Int, val opts: List<Opt>)

private val sections = listOf(
    Section(
        R.string.group_style,
        listOf(
            Opt(R.string.opt_banners, KEY_OPT_BANNERS, DEFAULT_OPT_BANNERS, { it.onStyle }),
            Opt(R.string.opt_blend_banners, KEY_OPT_BLEND, DEFAULT_OPT_BLEND, { it.onStyle }, parent = KEY_OPT_BANNERS),
            Opt(R.string.opt_icons, KEY_OPT_ICONS, true, { it.onStyle }),
            Opt(R.string.opt_side_types, KEY_OPT_SIDE, false, { it.onStyle }),
            Opt(R.string.opt_stacked_types, KEY_OPT_STACKED, false, { it.onStyle }, parent = KEY_OPT_SIDE),
        ),
    ),
    Section(
        R.string.group_visibility,
        listOf(
            Opt(R.string.opt_disabled, KEY_OPT_DISABLED, true, { it.onVisibility }),
            Opt(R.string.opt_hidden, KEY_OPT_HIDDEN, false, { it.onVisibility }),
            Opt(R.string.opt_nav_labels, KEY_OPT_NAV_LABELS, true, { it.onVisibility }),
            Opt(R.string.opt_nav_counts, KEY_OPT_NAV_COUNTS, true, { it.onVisibility }),
        ),
    ),
    Section(
        R.string.group_filtering,
        listOf(
            Opt(R.string.opt_webui_split, KEY_OPT_SPLIT, true, { it.onNavMode }, nav = true),
            Opt(R.string.opt_favourite_view, KEY_OPT_FAVOURITE, false, { it.onNavMode }, nav = true),
            Opt(R.string.opt_grid_view, KEY_OPT_GRID, DEFAULT_OPT_GRID, { it.onNavMode }, nav = true),
            Opt(R.string.opt_disabled_mode, KEY_OPT_DISABLED_MODE, false, { it.onNavMode }, nav = true),
        ),
    ),
)

internal val optionDefaults: Map<String, Boolean> = sections.flatMap { it.opts }.associate { it.key to it.default }

fun bindSettingsDrawer(root: View, prefs: SharedPreferences, cb: DrawerCallbacks) {
    fun <T : View> id(res: Int): T = root.findViewById(res)

    val themeGroup = id<MaterialButtonToggleGroup>(R.id.theme_group)
    themeGroup.check(
        when (themeMode(prefs)) {
            THEME_SYSTEM -> R.id.btn_system
            THEME_DARK -> R.id.btn_dark
            else -> R.id.btn_light
        }
    )
    themeGroup.addOnButtonCheckedListener { _, checkedId, checked ->
        val mode = when (checkedId) {
            R.id.btn_system -> THEME_SYSTEM
            R.id.btn_dark -> THEME_DARK
            else -> THEME_LIGHT
        }
        if (!checked || mode == themeMode(prefs)) return@addOnButtonCheckedListener
        prefs.edit { putInt(KEY_THEME_MODE, mode) }
        root.context.findActivity()?.switchNightMode(mode)
    }
    themeGroup.doOnLayout {
        val cramped = themeGroup.children.any { button ->
            (button as TextView).layout?.let { it.lineCount > 1 || it.getEllipsisCount(0) > 0 } == true
        }
        if (cramped) themeGroup.post {
            themeGroup.orientation = LinearLayout.VERTICAL
            themeGroup.children.forEach {
                it.updateLayoutParams<LinearLayout.LayoutParams> {
                    width = LinearLayout.LayoutParams.MATCH_PARENT
                    weight = 0f
                }
            }
        }
    }
    if (cb.readOnly) {
        themeGroup.children.forEach { it.isClickable = false }
        id<View>(R.id.drawer_info).isVisible = false
        id<View>(R.id.drawer_link).isVisible = false
    } else {
        id<View>(R.id.drawer_info).setOnClickListener { cb.onInfo() }
        id<View>(R.id.drawer_link).setOnClickListener { cb.onLink() }
    }

    val inflater = LayoutInflater.from(root.context)
    val container = id<ViewGroup>(R.id.settings_groups)
    val panel = id<ViewGroup>(R.id.drawer_panel)
    val rows = mutableMapOf<String, Pair<View, CompoundButton>>()
    val counts = mutableListOf<Pair<TextView, List<Opt>>>()

    fun refresh() {
        sections.forEach { s -> s.opts.forEach { o -> o.parent?.let { rows.getValue(o.key).first.isVisible = rows.getValue(it).second.isChecked } } }
        counts.forEach { (tv, opts) ->
            val shown = opts.map { rows.getValue(it.key) }.filter { it.first.isVisible }
            tv.text = "${shown.count { it.second.isChecked }}/${shown.size}"
        }
    }

    sections.forEachIndexed { i, s ->
        val group = inflater.inflate(R.layout.item_settings_group, container, false)
        val body = group.findViewById<ViewGroup>(R.id.group_body)
        val chevron = group.findViewById<View>(R.id.group_chevron)
        group.findViewById<TextView>(R.id.group_title).setText(s.title)
        counts += group.findViewById<TextView>(R.id.group_count) to s.opts
        body.isVisible = i == 0
        chevron.rotation = if (i == 0) 180f else 0f
        group.findViewById<View>(R.id.group_header).setOnClickListener {
            val show = !body.isVisible
            TransitionManager.beginDelayedTransition(panel, AutoTransition().setDuration(180))
            body.isVisible = show
            chevron.animate().rotation(if (show) 180f else 0f).setDuration(180).start()
        }
        s.opts.forEach { o ->
            val row = inflater.inflate(R.layout.item_settings_row, body, false)
            val sw = row.findViewById<CompoundButton>(R.id.row_switch)
            row.findViewById<TextView>(R.id.row_label).setText(o.label)
            sw.isSaveEnabled = false
            sw.isChecked = prefs.getBoolean(o.key, o.default)
            if (cb.readOnly) {
                row.setOnClickListener { root.context.showMessage(R.string.watch_view_only, MessageType.INFO) }
            } else {
                row.setOnClickListener { sw.toggle() }
                sw.setOnCheckedChangeListener { button, on ->
                    prefs.edit { putBoolean(o.key, on) }
                    if (o.nav && on && cb.tabCount() > MAX_NAV_TABS) {
                        button.isChecked = false
                        cb.onTabsFull()
                        return@setOnCheckedChangeListener
                    }
                    refresh()
                    o.onChange(cb)()
                }
            }
            rows[o.key] = row to sw
            body.addView(row)
        }
        container.addView(group)
    }
    fun link(label: Int, onClick: () -> Unit) = inflater.inflate(R.layout.item_drawer_link, container, false).apply {
        findViewById<TextView>(R.id.link_label).setText(label)
        setOnClickListener { onClick() }
        container.addView(this)
    }
    link(R.string.schedulers, cb.onSchedulers)
    link(R.string.status_title, cb.onStatus)
    if (cb.readOnly) {
        refresh()
        return
    }
    link(R.string.backup_restore, cb.onBackup)
    val interval = link(R.string.notify_interval, cb.onNotifyInterval)
    fun syncInterval() {
        interval.isVisible = UpdateNotifier.enabled()
    }
    id<DrawerLayout>(R.id.drawer).addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
        override fun onDrawerStateChanged(newState: Int) = syncInterval()
    })
    syncInterval()
    refresh()
}

private fun android.content.Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
