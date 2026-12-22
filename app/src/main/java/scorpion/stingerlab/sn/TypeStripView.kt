package scorpion.stingerlab.sn

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.view.isVisible
import kotlin.math.min

internal enum class CardType(val label: Int, val fill: Int, val ink: Int, val info: Int, val of: (MainActivity.Module) -> Boolean) {
    ZYGISK_IMPL(R.string.tag_zygisk_impl, R.color.tag_zygisk_impl_bg, R.color.tag_on, R.string.info_tag_zygisk_impl_body, { it.zygiskImpl }),
    ZYGISK_BASED(R.string.tag_zygisk_based, R.color.tag_zygisk_based_bg, R.color.tag_on, R.string.info_tag_zygisk_based_body, { it.zygiskBased }),
    META_IMPL(R.string.tag_meta_impl, R.color.tag_meta_impl_bg, R.color.tag_on, R.string.info_tag_meta_impl_body, { it.metaImpl }),
    META_BASED(R.string.tag_meta_based, R.color.tag_meta_based_bg, R.color.tag_on_meta_based, R.string.info_tag_meta_based_body, { it.metaBased }),
    SYSTEM(R.string.tag_system, R.color.tag_system_bg, R.color.tag_on, R.string.info_tag_system_body, { it.systemMod }),
    SCRIPT(R.string.tag_script, R.color.tag_script_bg, R.color.tag_on, R.string.info_tag_script_body, { it.scriptMod }),
    HOSTS(R.string.tag_hosts, R.color.tag_hosts_bg, R.color.tag_on, R.string.info_tag_hosts_body, { it.hostsMod }),
    SUSFS(R.string.tag_susfs, R.color.tag_susfs_bg, R.color.tag_on, R.string.info_tag_susfs_body, { it.susfsMod })
}

class TypeStripView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val clip = Path()
    private val textSize = ChipScale.tagSize(resources, ChipScale.factor(context))
    private var types = emptyList<CardType>()
    private var stacked = false
    private var belowStar = false

    internal fun show(types: List<CardType>, stacked: Boolean, belowStar: Boolean) {
        this.types = types
        this.stacked = stacked
        this.belowStar = belowStar
        isVisible = types.isNotEmpty()
        contentDescription = types.joinToString { context.getString(it.label) }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(
        MeasureSpec.getSize(widthMeasureSpec),
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else 0
    )

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val radius = 24 * d
        val left = if (layoutDirection == LAYOUT_DIRECTION_RTL) -2 * radius else 0f
        clip.rewind()
        clip.addRoundRect(left, 0f, left + width + 2 * radius, height.toFloat(), radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)
        val labels = types.map { context.getString(it.label) }
        val total = labels.sumOf { it.length + 2 }.toFloat()
        val start = (if (belowStar) 34 else 10) * d
        val usable = height - 10 * d - start
        var y = start
        types.forEachIndexed { i, type ->
            val label = labels[i]
            val span = usable * (label.length + 2) / total
            paint.color = context.getColor(type.fill)
            canvas.drawRect(0f, if (i == 0) 0f else y, width.toFloat(), if (i == types.lastIndex) height.toFloat() else y + span, paint)
            paint.color = context.getColor(type.ink)
            drawLabel(canvas, label, width / 2f, y + span / 2, span - 4 * d)
            y += span
        }
    }

    private fun drawLabel(canvas: Canvas, label: String, x: Float, y: Float, room: Float) {
        paint.textSize = textSize
        if (stacked) {
            val line = min(textSize * 1.1f, room / label.length)
            paint.textSize = line / 1.1f
            val middle = (paint.ascent() + paint.descent()) / 2
            label.forEachIndexed { i, c -> canvas.drawText(c.toString(), x, y + (i - (label.length - 1) / 2f) * line - middle, paint) }
        } else {
            paint.textSize = textSize * min(1f, room / paint.measureText(label))
            canvas.save()
            canvas.rotate(-90f, x, y)
            canvas.drawText(label, x, y - (paint.ascent() + paint.descent()) / 2, paint)
            canvas.restore()
        }
    }
}
