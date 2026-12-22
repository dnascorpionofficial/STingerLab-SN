package scorpion.stingerlab.sn

import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import android.widget.TextView
import com.google.android.material.chip.Chip

object ChipScale {
    private const val REF_DPI = 320f
    private const val MAX_SCALE = 1.4f
    private const val MAX_TAG_SCALE = 1.2f

    fun factor(context: Context): Float {
        val dpi = context.resources.configuration.densityDpi.toFloat()
        return if (dpi >= REF_DPI || dpi <= 0f) 1f else (REF_DPI / dpi).coerceAtMost(MAX_SCALE)
    }

    fun applyTag(chip: Chip, scale: Float) {
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, tagSize(chip.resources, scale))
    }

    fun tagSize(r: Resources, scale: Float) = r.getDimension(R.dimen.chip_tag_text_size) * scale.coerceAtMost(MAX_TAG_SCALE)

    fun applyMetaText(tv: TextView, scale: Float) {
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, tv.resources.getDimension(R.dimen.chip_meta_text_size) * scale)
    }
}
