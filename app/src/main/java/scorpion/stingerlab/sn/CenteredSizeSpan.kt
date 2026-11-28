package scorpion.stingerlab.sn

import android.text.TextPaint
import android.text.style.MetricAffectingSpan

class CenteredSizeSpan(private val scale: Float, private val referenceScale: Float) : MetricAffectingSpan() {

    override fun updateDrawState(paint: TextPaint) = adjust(paint)

    override fun updateMeasureState(paint: TextPaint) = adjust(paint)

    private fun adjust(paint: TextPaint) {
        val base = paint.textSize
        paint.textSize = base * referenceScale
        val referenceCenter = (paint.ascent() + paint.descent()) / 2f
        paint.textSize = base * scale
        val center = (paint.ascent() + paint.descent()) / 2f
        paint.baselineShift += (referenceCenter - center).toInt()
    }
}
