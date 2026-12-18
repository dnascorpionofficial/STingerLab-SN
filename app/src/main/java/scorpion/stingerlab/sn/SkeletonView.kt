package scorpion.stingerlab.sn

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils

class SkeletonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var grid = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val density = resources.displayMetrics.density
    private val bandWidth = dp(140f)
    private val base = ContextCompat.getColor(context, R.color.skeleton_base)
    private val cardFill = ContextCompat.getColor(context, R.color.card)
    private val divider = ContextCompat.getColor(context, R.color.divider)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = ContextCompat.getColor(context, R.color.card_stroke)
    }
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val highlight = ContextCompat.getColor(context, R.color.skeleton_highlight)
        shader = LinearGradient(
            0f, 0f, bandWidth, 0f,
            intArrayOf(ColorUtils.setAlphaComponent(highlight, 0), highlight, ColorUtils.setAlphaComponent(highlight, 0)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    private val bandMatrix = Matrix()
    private val rect = RectF()

    private var phase = 0f
    private var barIndex = 0
    private var offset = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = CYCLE_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    private fun dp(value: Float) = value * density

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) {
            if (!animator.isStarted) animator.start()
        } else {
            animator.cancel()
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val left = paddingLeft.toFloat()
        val right = (width - paddingRight).toFloat()
        if (grid) drawGrid(canvas, left, right) else drawList(canvas, left, right)
    }

    private fun drawList(canvas: Canvas, left: Float, right: Float) {
        var top = dp(8f)
        var index = 0
        while (top < height) {
            drawListCard(canvas, left + dp(16f), top, right - dp(16f), index)
            top += dp(LIST_CARD_HEIGHT + 16f)
            index++
        }
    }

    private fun drawGrid(canvas: Canvas, left: Float, right: Float) {
        val start = left + dp(10f)
        val column = (right - dp(10f) - start) / 2f
        val cardWidth = column - dp(12f)
        val cardHeight = dp(GRID_CARD_HEIGHT)
        var top = dp(6f)
        var row = 0
        while (top < height) {
            for (c in 0..1) {
                val l = start + c * column + dp(6f)
                beginCard(row * 0.05f + c * 0.03f)
                card(canvas, l, top, l + cardWidth, top + cardHeight, dp(16f))
                val barWidth = cardWidth * 0.55f
                val barLeft = l + (cardWidth - barWidth) / 2f
                val centre = top + cardHeight / 2f
                shape(canvas, barLeft, centre - dp(7f), barLeft + barWidth, centre + dp(7f), dp(7f))
            }
            top += cardHeight + dp(12f)
            row++
        }
    }

    private fun drawListCard(canvas: Canvas, left: Float, top: Float, right: Float, index: Int) {
        beginCard(index * 0.03f)
        card(canvas, left, top, right, top + dp(LIST_CARD_HEIGHT), dp(24f))
        val px = left + dp(20f)
        val contentRight = right - dp(20f)
        var y = top + dp(16f)

        shape(canvas, px, y, px + dp(50f), y + dp(50f), dp(25f))
        val tx = px + dp(70f)
        val tw = contentRight - tx
        shape(canvas, tx, y + dp(3f), tx + tw * 0.55f, y + dp(17f), dp(7f))
        shape(canvas, tx, y + dp(25f), tx + tw * 0.36f, y + dp(36f), dp(5.5f))
        shape(canvas, tx, y + dp(44f), tx + tw * 0.26f, y + dp(55f), dp(5.5f))
        shape(canvas, tx, y + dp(63f), tx + tw * 0.2f, y + dp(74f), dp(5.5f))
        y += dp(73f) + dp(10f)

        fillPaint.color = divider
        canvas.drawRect(px, y, contentRight, y + dp(1f), fillPaint)
        y += dp(11f)

        val cw = contentRight - px
        shape(canvas, px, y, px + cw, y + dp(11f), dp(5.5f))
        shape(canvas, px, y + dp(19f), px + cw * 0.7f, y + dp(30f), dp(5.5f))
        y += dp(30f) + dp(8f)

        val centre = y + dp(17f)
        for (i in 0..2) {
            val x = px + dp(38f) * i
            shape(canvas, x, centre - dp(14f), x + dp(28f), centre + dp(14f), dp(14f))
        }
        val toggleLeft = contentRight - dp(48f)
        shape(canvas, px + dp(114f), centre - dp(11f), toggleLeft - dp(12f), centre + dp(11f), dp(11f))
        shape(canvas, toggleLeft, centre - dp(14f), contentRight, centre + dp(14f), dp(14f))
    }

    private fun beginCard(cardOffset: Float) {
        barIndex = 0
        offset = cardOffset
    }

    private fun card(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float) {
        rect.set(l, t, r, b)
        fillPaint.color = cardFill
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        rect.inset(strokePaint.strokeWidth / 2f, strokePaint.strokeWidth / 2f)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    private fun shape(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float) {
        rect.set(l, t, r, b)
        fillPaint.color = base
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        val local = ((phase + offset - barIndex * STAGGER) % 1f + 1f) % 1f / SWEEP
        barIndex++
        if (local >= 1f) return
        val eased = local * local * (3f - 2f * local)
        bandMatrix.setTranslate(l - bandWidth + eased * (r - l + bandWidth), 0f)
        val band = sweepPaint.shader
        band.setLocalMatrix(bandMatrix)
        sweepPaint.shader = band
        canvas.drawRoundRect(rect, radius, radius, sweepPaint)
    }

    private companion object {
        const val CYCLE_MS = 1400L
        const val SWEEP = 0.65f
        const val STAGGER = 0.06f
        const val LIST_CARD_HEIGHT = 198f
        const val GRID_CARD_HEIGHT = 64f
    }
}
