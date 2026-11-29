package scorpion.stingerlab.sn

import android.content.SharedPreferences
import android.view.View
import android.widget.CompoundButton
import android.app.Activity
import android.content.ContextWrapper
import androidx.core.content.edit
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButtonToggleGroup

class DrawerCallbacks(
    val tabCount: () -> Int,
    val onTabsFull: () -> Unit,
    val onInfo: () -> Unit,
    val onStyle: () -> Unit = {},
    val onVisibility: () -> Unit = {},
    val onNavMode: () -> Unit = {},
)

fun navTabCount(prefs: SharedPreferences): Int =
    (if (prefs.getBoolean(KEY_OPT_SPLIT, true)) 2 else 1) +
        (if (prefs.getBoolean(KEY_OPT_FAVOURITE, false)) 1 else 0) +
        (if (prefs.getBoolean(KEY_OPT_GRID, DEFAULT_OPT_GRID)) 1 else 0) +
        (if (prefs.getBoolean(KEY_OPT_DISABLED_MODE, false)) 1 else 0) + 1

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
        prefs.edit { putInt("theme_mode", mode) }
        root.context.findActivity()?.switchNightMode(mode)
    }
    id<View>(R.id.drawer_info).setOnClickListener { cb.onInfo() }

    fun CompoundButton.bindPref(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) {
        isChecked = prefs.getBoolean(key, default)
        setOnCheckedChangeListener { _, on ->
            prefs.edit { putBoolean(key, on) }
            onChange(on)
        }
    }

    fun CompoundButton.bindNavPref(key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) {
        isChecked = prefs.getBoolean(key, default)
        setOnCheckedChangeListener { button, on ->
            prefs.edit { putBoolean(key, on) }
            if (on && cb.tabCount() > MAX_NAV_TABS) {
                button.isChecked = false
                cb.onTabsFull()
                return@setOnCheckedChangeListener
            }
            onChange(on)
        }
    }

    val banners = id<CompoundButton>(R.id.sw_banners)
    val blend = id<CompoundButton>(R.id.sw_blend_banners)
    banners.bindPref(KEY_OPT_BANNERS, DEFAULT_OPT_BANNERS) {
        blend.isVisible = it
        cb.onStyle()
    }
    blend.bindPref(KEY_OPT_BLEND, DEFAULT_OPT_BLEND) { cb.onStyle() }
    blend.isVisible = banners.isChecked
    id<CompoundButton>(R.id.sw_icons).bindPref(KEY_OPT_ICONS, true) { cb.onStyle() }
    id<CompoundButton>(R.id.sw_disabled).bindPref(KEY_OPT_DISABLED, true) { cb.onVisibility() }
    id<CompoundButton>(R.id.sw_hidden).bindPref(KEY_OPT_HIDDEN, false) { cb.onVisibility() }
    id<CompoundButton>(R.id.sw_nav_labels).bindPref(KEY_OPT_NAV_LABELS, true) { cb.onVisibility() }
    id<CompoundButton>(R.id.sw_nav_counts).bindPref(KEY_OPT_NAV_COUNTS, true) { cb.onVisibility() }
    id<CompoundButton>(R.id.sw_webui_split).bindNavPref(KEY_OPT_SPLIT, true) { cb.onNavMode() }
    id<CompoundButton>(R.id.sw_favourite_view).bindNavPref(KEY_OPT_FAVOURITE, false) { cb.onNavMode() }
    id<CompoundButton>(R.id.sw_grid_view).bindNavPref(KEY_OPT_GRID, DEFAULT_OPT_GRID) { cb.onNavMode() }
    id<CompoundButton>(R.id.sw_disabled_mode).bindNavPref(KEY_OPT_DISABLED_MODE, false) { cb.onNavMode() }
}

private fun android.content.Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
