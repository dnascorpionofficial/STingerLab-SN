package scorpion.stingerlab.sn

import android.animation.ValueAnimator
import android.content.Context
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.progressindicator.CircularProgressIndicator

class PullRefreshLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs), NestedScrollingParent3 {

    var onRefresh: () -> Unit = {}
    private val helper = NestedScrollingParentHelper(this)
    private val threshold = resources.dp(72).toFloat()
    private var animator: ValueAnimator? = null
    private var startedAt = 0L

    private val indicator = CircularProgressIndicator(context).apply {
        isIndeterminate = true
        indicatorSize = resources.dp(28)
        indicatorInset = 0
        trackThickness = resources.dp(3)
        isVisible = false
    }

    private var pull = 0f
        set(value) {
            field = value
            getChildAt(1).translationY = value
            val fraction = (value / threshold).coerceIn(0f, 1f)
            indicator.isVisible = value > 0f
            indicator.alpha = fraction
            indicator.scaleX = fraction
            indicator.scaleY = fraction
        }

    var isRefreshing = false
        set(value) {
            if (field == value) return
            field = value
            if (value) startedAt = SystemClock.uptimeMillis()
            settle()
        }

    init {
        addView(indicator, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = ((threshold - indicator.indicatorSize) / 2).toInt()
        })
    }

    private fun settle() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(pull, if (isRefreshing) threshold else 0f).apply {
            duration = 220
            startDelay = if (isRefreshing) 0 else (MIN_REFRESH - (SystemClock.uptimeMillis() - startedAt)).coerceAtLeast(0)
            interpolator = DecelerateInterpolator()
            addUpdateListener { pull = it.animatedValue as Float }
            start()
        }
    }

    override fun onStartNestedScroll(child: View, target: View, axes: Int, type: Int) =
        type == ViewCompat.TYPE_TOUCH && axes and ViewCompat.SCROLL_AXIS_VERTICAL != 0

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
        helper.onNestedScrollAccepted(child, target, axes, type)
        animator?.cancel()
    }

    override fun onStopNestedScroll(target: View, type: Int) {
        helper.onStopNestedScroll(target, type)
        if (!isRefreshing && pull >= threshold) {
            isRefreshing = true
            onRefresh()
        } else settle()
    }

    override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray, type: Int) {
        if (dy <= 0 || pull <= 0f) return
        val used = minOf(dy, (pull / RESISTANCE).toInt())
        consumed[1] = used
        pull -= used * RESISTANCE
    }

    override fun onNestedScroll(target: View, dxConsumed: Int, dyConsumed: Int, dxUnconsumed: Int, dyUnconsumed: Int, type: Int, consumed: IntArray) {
        if (dyUnconsumed >= 0) return
        pull = minOf(pull - dyUnconsumed * RESISTANCE, threshold * MAX_PULL)
        consumed[1] += dyUnconsumed
    }

    override fun onNestedScroll(target: View, dxConsumed: Int, dyConsumed: Int, dxUnconsumed: Int, dyUnconsumed: Int, type: Int) =
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, IntArray(2))

    private companion object {
        const val RESISTANCE = 0.5f
        const val MAX_PULL = 2.5f
        const val MIN_REFRESH = 1500L
    }
}
