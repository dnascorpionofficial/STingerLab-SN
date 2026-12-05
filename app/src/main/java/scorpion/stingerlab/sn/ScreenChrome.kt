package scorpion.stingerlab.sn

import android.animation.ValueAnimator
import android.text.Layout
import android.text.style.RelativeSizeSpan
import android.view.MenuItem
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.TextView
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import kotlin.math.floor

private const val TITLE_NAME_SCALE = 0.86f
private const val TITLE_NAME_MIN_SCALE = 0.7f
private const val ACTION_BUTTON_WIDTH_DP = 42
private const val TITLE_VERSION_SCALE = 0.5f

fun View.fitSystemBars(left: Boolean = true, top: Boolean = false, right: Boolean = true, bottom: Boolean = false, extra: Int = 0) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        v.updatePadding(
            left = if (left) b.left + extra else v.paddingLeft,
            top = if (top) b.top else v.paddingTop,
            right = if (right) b.right + extra else v.paddingRight,
            bottom = if (bottom) b.bottom else v.paddingBottom,
        )
        insets
    }
}

fun Toolbar.setupAppBar(drawer: DrawerLayout): TitleMarquee {
    val marquee = TitleMarquee(this)
    inflateMenu(R.menu.main_menu)
    setDrawerButton(drawer)
    return marquee
}

fun Toolbar.setSearchHint(hint: Int) {
    (menu.findItem(R.id.search).actionView as SearchView).queryHint = context.getString(hint)
}

fun Toolbar.showSearch(query: String) {
    val item = menu.findItem(R.id.search)
    item.expandActionView()
    (item.actionView as SearchView).setQuery(query, false)
}

fun Toolbar.bindSearch(onExpand: (Boolean) -> Unit, onQuery: (String) -> Unit) {
    val item = menu.findItem(R.id.search)
    item.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
        override fun onMenuItemActionExpand(item: MenuItem): Boolean {
            onExpand(true)
            return true
        }

        override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
            onExpand(false)
            onQuery("")
            return true
        }
    })
    (item.actionView as SearchView).apply {
        maxWidth = Int.MAX_VALUE
        setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = false

            override fun onQueryTextChange(newText: String?): Boolean {
                onQuery(newText.orEmpty())
                return true
            }
        })
    }
}

class TitleMarquee(private val toolbar: Toolbar) {
    private val name = "${toolbar.context.getString(R.string.app_name)} "
    private val version = UpdateChecker.installedLabel()
    private var anim: ValueAnimator? = null
    private var nameScale = TITLE_NAME_SCALE
    private var lastRange = -1

    init {
        toolbar.title = titleText(nameScale)
        toolbar.children.filterIsInstance<TextView>().firstOrNull()?.apply {
            setHorizontallyScrolling(true)
            ellipsize = null
            toolbar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> refit(this) }
        }
    }

    private fun titleText(scale: Float, withName: Boolean = true) = buildSpannedString {
        if (withName) inSpans(RelativeSizeSpan(scale)) { append(name) }
        inSpans(CenteredSizeSpan(TITLE_VERSION_SCALE, scale)) { append(version) }
    }

    private fun fitScale(tv: TextView, space: Float): Float {
        val versionWidth = Layout.getDesiredWidth(titleText(TITLE_NAME_SCALE, false), tv.paint)
        val nameWidth = Layout.getDesiredWidth(titleText(TITLE_NAME_SCALE), tv.paint) - versionWidth
        val scale = floor(TITLE_NAME_SCALE * (space - versionWidth) / nameWidth * 100f) / 100f
        return scale.coerceIn(TITLE_NAME_MIN_SCALE, TITLE_NAME_SCALE)
    }

    private fun refit(tv: TextView) {
        if (tv.visibility == View.GONE) return
        val menuView = toolbar.children.filterIsInstance<ActionMenuView>().firstOrNull() ?: return
        val buttonWidth = (ACTION_BUTTON_WIDTH_DP * tv.resources.displayMetrics.density).toInt()
        menuView.children.filterIsInstance<TextView>().filter { it.layoutParams.width != buttonWidth }
            .forEach { it.updateLayoutParams { width = buttonWidth } }
        val rtl = toolbar.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val space = (if (rtl) tv.right - menuView.right else menuView.left - tv.left) -
            toolbar.titleMarginEnd - tv.paddingLeft - tv.paddingRight
        val scale = fitScale(tv, space.toFloat())
        if (scale != nameScale) {
            nameScale = scale
            toolbar.title = titleText(scale)
            return
        }
        val range = ((tv.layout?.getLineWidth(0) ?: 0f) - (tv.width - tv.paddingLeft - tv.paddingRight)).toInt()
        if (range == lastRange) return
        lastRange = range
        anim?.cancel()
        anim = null
        tv.scrollTo(0, 0)
        if (range <= 0) return
        anim = ValueAnimator.ofInt(0, range).apply {
            duration = (range * 1000L / (24 * tv.resources.density)).toLong().coerceAtLeast(2000L)
            startDelay = 1200L
            interpolator = LinearInterpolator()
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { tv.scrollTo(it.animatedValue as Int, 0) }
            start()
        }
    }

    fun pause() = anim?.pause()

    fun resume() = anim?.resume()

    fun cancel() = anim?.cancel()
}
