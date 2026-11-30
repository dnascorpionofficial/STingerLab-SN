package scorpion.stingerlab.sn

import android.animation.ValueAnimator
import android.text.style.RelativeSizeSpan
import android.view.MenuItem
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout

private const val TITLE_NAME_SCALE = 0.86f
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

class TitleMarquee(toolbar: Toolbar) {
    private var anim: ValueAnimator? = null

    init {
        toolbar.title = buildSpannedString {
            inSpans(RelativeSizeSpan(TITLE_NAME_SCALE)) { append("${toolbar.context.getString(R.string.app_name)} ") }
            inSpans(CenteredSizeSpan(TITLE_VERSION_SCALE, TITLE_NAME_SCALE)) { append(UpdateChecker.installedLabel()) }
        }
        toolbar.children.filterIsInstance<TextView>().firstOrNull()?.apply {
            setHorizontallyScrolling(true)
            ellipsize = null
            var lastRange = -1
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val tv = v as TextView
                val range = ((tv.layout?.getLineWidth(0) ?: 0f) - (tv.width - tv.paddingLeft - tv.paddingRight)).toInt()
                if (range == lastRange) return@addOnLayoutChangeListener
                lastRange = range
                anim?.cancel()
                anim = null
                tv.scrollTo(0, 0)
                if (range <= 0) return@addOnLayoutChangeListener
                anim = ValueAnimator.ofInt(0, range).apply {
                    duration = (range * 1000L / (24 * tv.resources.displayMetrics.density)).toLong().coerceAtLeast(2000L)
                    startDelay = 1200L
                    interpolator = LinearInterpolator()
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    addUpdateListener { tv.scrollTo(it.animatedValue as Int, 0) }
                    start()
                }
            }
        }
    }

    fun pause() = anim?.pause()

    fun resume() = anim?.resume()

    fun cancel() = anim?.cancel()
}
