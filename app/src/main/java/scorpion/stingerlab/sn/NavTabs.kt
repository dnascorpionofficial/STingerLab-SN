package scorpion.stingerlab.sn

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.PathInterpolator
import android.view.ViewConfiguration
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView

const val KEY_OPT_SPLIT = "opt_webui_split"
const val KEY_OPT_FAVOURITE = "opt_favourite_view"
const val KEY_OPT_GRID = "opt_grid_view"
const val DEFAULT_OPT_GRID = true
const val KEY_OPT_DISABLED_MODE = "opt_disabled_mode"
const val KEY_OPT_NAV_LABELS = "opt_nav_labels"
const val KEY_OPT_NAV_COUNTS = "opt_nav_counts"
const val MAX_NAV_TABS = 6

class NavTab(val id: Int, val title: Int, val icon: Int)

fun navTabs(prefs: SharedPreferences): List<NavTab> = buildList {
    if (prefs.getBoolean(KEY_OPT_SPLIT, true)) {
        add(NavTab(R.id.nav_webui, R.string.nav_webui, R.drawable.ic_web))
        add(NavTab(R.id.nav_non_webui, R.string.nav_non_webui, R.drawable.ic_modules))
    } else {
        add(NavTab(R.id.nav_modules, R.string.nav_modules, R.drawable.ic_all_modules))
    }
    if (prefs.getBoolean(KEY_OPT_FAVOURITE, false)) add(NavTab(R.id.nav_favourite, R.string.nav_favourite, R.drawable.ic_star))
    if (prefs.getBoolean(KEY_OPT_GRID, DEFAULT_OPT_GRID)) add(NavTab(R.id.nav_grid, R.string.nav_grid, R.drawable.ic_grid))
    if (prefs.getBoolean(KEY_OPT_DISABLED_MODE, false)) add(NavTab(R.id.nav_disabled, R.string.nav_disabled, R.drawable.ic_block))
}.take(MAX_NAV_TABS - 1)

class NavItem(val id: String, val hasWebUI: Boolean, val disabled: Boolean)

fun moduleNavCounts(prefs: SharedPreferences, items: List<NavItem>): Map<Int, Int> {
    val showHidden = prefs.getBoolean(KEY_OPT_HIDDEN, false)
    val showDisabled = prefs.getBoolean(KEY_OPT_DISABLED, true)
    val hidden = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
    val favourites = prefs.getStringSet(KEY_FAVOURITES, emptySet()).orEmpty()
    val shown = items.filter { showHidden || it.id !in hidden }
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

fun LiftedNavBar.setNavTabs(tabs: List<NavTab>, prefs: SharedPreferences) {
    showLabels = prefs.getBoolean(KEY_OPT_NAV_LABELS, true)
    showCounts = prefs.getBoolean(KEY_OPT_NAV_COUNTS, true)
    setTabs(tabs + NavTab(R.id.nav_store, R.string.nav_store, R.drawable.ic_store))
}

fun SharedPreferences.selectTab(id: Int) = edit {
    when (id) {
        R.id.nav_webui, R.id.nav_non_webui -> {
            putBoolean(KEY_TAB_WEBUI, id == R.id.nav_webui)
            remove(KEY_TAB_MODE)
        }
        R.id.nav_favourite -> putString(KEY_TAB_MODE, "favourite")
        R.id.nav_grid -> putString(KEY_TAB_MODE, "grid")
        R.id.nav_disabled -> putString(KEY_TAB_MODE, "disabled")
        else -> remove(KEY_TAB_MODE)
    }
}

@Suppress("DEPRECATION")
fun Activity.fadeTransition() = overridePendingTransition(R.anim.tab_fade_in, R.anim.tab_fade_out)

object TabAxis {
    @Volatile
    var incoming = 0

    fun consume() = incoming.also { incoming = 0 }
}

private const val AXIS_SHIFT = 0.1f

private val EMPHASIZED_DECELERATE = PathInterpolator(0.05f, 0.7f, 0.1f, 1f)

fun View.axisExit(direction: Int, end: () -> Unit = {}) {
    animate().cancel()
    animate()
        .translationX(width * AXIS_SHIFT * direction)
        .alpha(0f)
        .setDuration(110)
        .setInterpolator(AccelerateInterpolator(1.4f))
        .withLayer()
        .withEndAction(end)
        .start()
}

fun View.axisEnter(direction: Int) {
    animate().cancel()
    translationX = -width * AXIS_SHIFT * direction
    alpha = 0f
    animate()
        .translationX(0f)
        .alpha(1f)
        .setDuration(280)
        .setInterpolator(EMPHASIZED_DECELERATE)
        .withLayer()
        .start()
}

fun View.axisReset() {
    animate().cancel()
    translationX = 0f
    alpha = 1f
}

fun View.floatOverSystemBars() {
    val d = resources.displayMetrics.density
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        val lp = v.layoutParams as ViewGroup.MarginLayoutParams
        val l = b.left + (16 * d).toInt()
        val t = 0
        val r = b.right + (16 * d).toInt()
        val bt = b.bottom + (10 * d).toInt()
        if (lp.leftMargin != l || lp.topMargin != t || lp.rightMargin != r || lp.bottomMargin != bt) {
            lp.setMargins(l, t, r, bt)
            v.layoutParams = lp
        }
        insets
    }
}

fun LiftedNavBar.attachContent(
    source: View,
    lists: List<RecyclerView>,
    floating: List<View>,
    touching: List<View> = emptyList(),
    extra: () -> Int = { 0 }
): () -> Unit {
    setBackdrop(source)
    var reserved = -1
    var navTotal = 0
    fun applyLists() {
        val bottom = navTotal + extra()
        lists.forEach {
            it.clipToPadding = !glass
            if (it.paddingBottom != bottom) it.updatePadding(bottom = bottom)
        }
    }
    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        val lp = v.layoutParams as ViewGroup.MarginLayoutParams
        val total = v.height + lp.bottomMargin
        navTotal = total
        if (total != reserved) {
            reserved = total
            floating.forEach {
                val params = it.layoutParams as ViewGroup.MarginLayoutParams
                val base = (it.getTag(R.id.nav_reserve_base) as? Int) ?: params.bottomMargin.also { b -> it.setTag(R.id.nav_reserve_base, b) }
                params.bottomMargin = base + total
                it.layoutParams = params
            }
            touching.forEach {
                val params = it.layoutParams as ViewGroup.MarginLayoutParams
                val base = (it.getTag(R.id.nav_reserve_base) as? Int) ?: params.bottomMargin.also { b -> it.setTag(R.id.nav_reserve_base, b) }
                params.bottomMargin = base + total - headroom + (8 * resources.displayMetrics.density).toInt()
                it.layoutParams = params
            }
        }
        applyLists()
    }
    if (glass) {
        val listener = object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = invalidate()
        }
        lists.forEach { it.addOnScrollListener(listener) }
    }
    return ::applyLists
}

class TabSwipe(
    private val activity: Activity,
    private val area: ViewGroup,
    private val enabled: () -> Boolean,
    private val onSwipe: (direction: Int) -> Unit,
) {
    private var downX = 0f
    private var downY = 0f
    private var tracking = false
    private var active = false

    fun dispatch(ev: MotionEvent, superDispatch: (MotionEvent) -> Boolean): Boolean {
        val density = activity.resources.displayMetrics.density
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                active = false
                val rect = Rect()
                tracking = enabled() && ev.rawX > 24 * density &&
                    area.getGlobalVisibleRect(rect) && rect.contains(ev.rawX.toInt(), ev.rawY.toInt())
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                tracking = false
                active = false
            }
            MotionEvent.ACTION_MOVE -> if (tracking && !active) {
                val dx = Math.abs(ev.rawX - downX)
                val dy = Math.abs(ev.rawY - downY)
                if (dx > dy) area.requestDisallowInterceptTouchEvent(true)
                if (dx > ViewConfiguration.get(activity).scaledTouchSlop && dx > dy * 1.5f) {
                    active = true
                    val cancel = MotionEvent.obtain(ev)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    superDispatch(cancel)
                    cancel.recycle()
                }
            }
            MotionEvent.ACTION_UP -> if (active) {
                val dx = ev.rawX - downX
                tracking = false
                active = false
                if (Math.abs(dx) >= 72 * density) onSwipe(if (dx < 0) -1 else 1)
                return true
            }
        }
        return active || superDispatch(ev)
    }
}
