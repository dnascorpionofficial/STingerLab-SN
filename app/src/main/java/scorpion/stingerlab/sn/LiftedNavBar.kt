package scorpion.stingerlab.sn

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.PathInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.hypot

class LiftedNavBar @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale.coerceAtMost(1.15f)

    var showLabels = true
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var showCounts = true
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val topSpace = 24 * density
    val headroom: Int get() = topSpace.toInt()
    private val barHeight = 64 * density
    private val bubbleRadius = 22 * density
    private val ringWidth = 3 * density
    private val bubbleRestY
        get() = when {
            showLabels && showCounts -> 2
            showLabels -> 8
            showCounts -> 16
            else -> 20
        } * density
    private val iconHalf = 12 * density
    private val countBaseline get() = (if (showLabels) 37 else 52) * density
    private val labelBaseline = 52 * density
    private val textRise = 4 * density
    private val labelSize = 13 * density * fontScale
    private val labelMinSize = 11 * density * fontScale
    private val strokeInset = 0.5f * density

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = labelSize
        typeface = Typeface.DEFAULT_BOLD
    }
    private val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10 * density * fontScale
        typeface = Typeface.DEFAULT_BOLD
    }
    private val barRect = RectF()
    private val barPath = Path()

    private var colorBar = 0
    private var colorStroke = 0
    private var colorBg = 0
    private var colorAccent = 0
    private var colorOnAccent = 0
    private var colorText = 0
    private var colorHint = 0
    private var colorCount = 0

    private var tabs: List<NavTab> = emptyList()
    private var labels: List<String> = emptyList()
    private var icons: List<android.graphics.drawable.Drawable?> = emptyList()
    private var lift = FloatArray(0)
    private var selected = 0
    private var downIndex = -1
    private var blur: GlassBlur? = null
    private var animator: ValueAnimator? = null
    private var animating = false
    private var focused = true
    private var immediate = false
    private val counts = HashMap<Int, Int>()

    private var selectListener: ((NavTab) -> Boolean)? = null
    private var reselectListener: ((NavTab) -> Unit)? = null

    private val night = context.isNightMode()

    val glass: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val tabIds: List<Int> get() = tabs.map { it.id }

    var backdropPaused = false
        set(value) {
            if (field == value) return
            field = value
            syncBlur()
            if (!value) invalidate()
        }

    var selectedItemId: Int
        get() = tabs.getOrNull(selected)?.id ?: View.NO_ID
        set(value) {
            val i = tabs.indexOfFirst { it.id == value }
            if (i >= 0) request(i)
        }

    init {
        loadColors()
        elevation = if (glass) 0f else 6 * density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, topSpace.toInt(), view.width, (topSpace + barHeight).toInt(), barHeight / 2f)
            }
        }
    }

    private fun loadColors() {
        colorBar = ContextCompat.getColor(context, R.color.nav_bar_fill)
        colorStroke = ContextCompat.getColor(context, R.color.nav_bar_stroke)
        colorBg = ContextCompat.getColor(context, R.color.bg)
        colorAccent = ContextCompat.getColor(context, R.color.accent)
        colorOnAccent = ContextCompat.getColor(context, R.color.on_accent)
        colorText = ContextCompat.getColor(context, R.color.text)
        colorHint = ContextCompat.getColor(context, R.color.nav_icon_idle)
        colorCount = ContextCompat.getColor(context, R.color.nav_count)
        if (glass) {
            colorBar = ContextCompat.getColor(context, R.color.nav_glass_tint)
            colorStroke = ContextCompat.getColor(context, R.color.nav_glass_stroke)
            colorHint = ContextCompat.getColor(context, R.color.nav_glass_icon)
            colorCount = colorHint
        }
    }

    fun setBackdrop(source: View) {
        if (!glass || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        blur = GlassBlur(this, source, (if (night) 14 else 18) * density)
        syncBlur()
        source.viewTreeObserver.addOnGlobalLayoutListener { invalidate() }
    }

    private fun syncBlur() {
        blur?.frozen = animating || backdropPaused || !focused
    }

    fun setTabs(list: List<NavTab>) {
        stopAnimation()
        tabs = list
        selected = if (list.isEmpty()) -1 else selected.coerceIn(0, list.size - 1)
        lift = FloatArray(list.size) { if (it == selected) 1f else 0f }
        labels = list.map { context.getString(it.title) }
        icons = list.map { ContextCompat.getDrawable(context, it.icon)?.mutate() }
        invalidate()
    }

    fun setCounts(values: Map<Int, Int>) {
        if (Looper.myLooper() == Looper.getMainLooper()) applyCounts(values) else post { applyCounts(values) }
    }

    private fun applyCounts(values: Map<Int, Int>) {
        if (counts == values) return
        counts.clear()
        counts.putAll(values)
        if (showCounts) invalidate()
    }

    fun setOnItemSelectedListener(listener: (NavTab) -> Boolean) {
        selectListener = listener
    }

    fun setOnItemReselectedListener(listener: (NavTab) -> Unit) {
        reselectListener = listener
    }

    fun selectImmediately(id: Int) {
        immediate = true
        selectedItemId = id
        immediate = false
    }

    private fun request(index: Int) {
        val tab = tabs[index]
        if (index == selected) {
            reselectListener?.invoke(tab)
            return
        }
        val accepted = selectListener?.invoke(tab) ?: true
        if (!accepted) return
        selected = index
        animateTo(index)
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
        animating = false
        syncBlur()
    }

    private fun animateTo(index: Int) {
        stopAnimation()
        val from = lift.copyOf()
        val to = FloatArray(tabs.size) { if (it == index) 1f else 0f }
        if (immediate || !isLaidOut) {
            to.copyInto(lift)
            invalidate()
            return
        }
        animating = true
        syncBlur()
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) {
                        animating = false
                        syncBlur()
                        invalidate()
                    }
                }
            })
            addUpdateListener {
                val t = it.animatedValue as Float
                for (i in lift.indices) lift[i] = from[i] + (to[i] - from[i]) * t
                invalidate()
            }
        }
        animator = anim
        postOnAnimation { if (animator === anim) anim.start() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(suggestedMinimumWidth, widthMeasureSpec),
            (topSpace + barHeight).toInt()
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        invalidateOutline()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        focused = hasWindowFocus
        syncBlur()
        if (hasWindowFocus) invalidate()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (tabs.isEmpty()) return
        val w = width.toFloat()
        val slot = w / tabs.size
        val restY = topSpace + barHeight / 2f
        val liftedY = topSpace + bubbleRestY

        barRect.set(strokeInset, topSpace + strokeInset, w - strokeInset, topSpace + barHeight - strokeInset)
        val corner = barRect.height() / 2f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blur?.let {
            barPath.reset()
            barPath.addRoundRect(barRect, corner, corner, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(barPath)
            it.draw(canvas)
            canvas.restore()
        }
        barPaint.color = colorBar
        canvas.drawRoundRect(barRect, corner, corner, barPaint)
        strokePaint.color = colorStroke
        canvas.drawRoundRect(barRect, corner, corner, strokePaint)

        for (i in tabs.indices) {
            val p = lift[i].coerceIn(0f, 1f)
            val cx = slot * i + slot / 2f
            val cy = restY + (liftedY - restY) * p

            if (p > 0f) {
                ringPaint.color = colorBg
                canvas.drawCircle(cx, cy, (bubbleRadius + ringWidth) * p, ringPaint)
                bubblePaint.color = colorAccent
                canvas.drawCircle(cx, cy, bubbleRadius * p, bubblePaint)
            }

            icons[i]?.let {
                it.setBounds(
                    (cx - iconHalf).toInt(), (cy - iconHalf).toInt(),
                    (cx + iconHalf).toInt(), (cy + iconHalf).toInt()
                )
                it.setTint(ColorUtils.blendARGB(colorHint, colorOnAccent, p))
                it.draw(canvas)
            }

            if (p > 0.01f) {
                val alpha = (255 * p).toInt()
                val rise = (1f - p) * textRise
                val count = if (showCounts) counts[tabs[i].id] else null
                if (count != null) {
                    countPaint.color = colorCount
                    countPaint.alpha = alpha
                    canvas.drawText(countText(count), cx, topSpace + countBaseline + rise, countPaint)
                }
                if (!showLabels) continue
                labelPaint.color = colorText
                labelPaint.alpha = alpha
                val edge = 14 * density
                val avail = maxOf(slot - 4 * density, 2 * minOf(cx - edge, w - cx - edge))
                labelPaint.textSize = labelSize
                val textWidth = labelPaint.measureText(labels[i])
                if (textWidth > avail) labelPaint.textSize = maxOf(labelSize * avail / textWidth, labelMinSize)
                val label = TextUtils.ellipsize(labels[i], labelPaint, avail, TextUtils.TruncateAt.END)
                canvas.drawText(label.toString(), cx, topSpace + labelBaseline + rise, labelPaint)
            }
        }
    }

    private fun countText(count: Int) = if (count > 999) "999+" else count.toString()

    private fun hit(x: Float, y: Float): Int {
        if (tabs.isEmpty() || x < 0f || x >= width) return -1
        val slot = width.toFloat() / tabs.size
        val i = (x / slot).toInt().coerceIn(0, tabs.size - 1)
        if (y >= topSpace) return i
        if (i != selected) return -1
        val cx = slot * i + slot / 2f
        val cy = topSpace + bubbleRestY
        return if (hypot(x - cx, y - cy) <= bubbleRadius + ringWidth) i else -1
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downIndex = hit(event.x, event.y)
                return downIndex >= 0
            }
            MotionEvent.ACTION_UP -> {
                val target = downIndex
                downIndex = -1
                if (target >= 0 && hit(event.x, event.y) == target) {
                    performClick()
                    request(target)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                downIndex = -1
                return true
            }
        }
        return downIndex >= 0
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
