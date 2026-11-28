package scorpion.stingerlab.sn

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

class DateTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {

    private var full = ""
    private var short = ""

    fun setDates(full: String, short: String) {
        this.full = full
        this.short = short.ifEmpty { full }
        text = full
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (full.isNotEmpty() && short != full && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val avail = MeasureSpec.getSize(widthMeasureSpec) - compoundPaddingLeft - compoundPaddingRight
            val want = if (paint.measureText(full) <= avail) full else short
            if (text.toString() != want) text = want
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
