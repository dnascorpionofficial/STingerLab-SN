package scorpion.stingerlab.sn

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

fun Context.isNightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun AppCompatActivity.reapplyTheme() {
    theme.applyStyle(R.style.Theme_STingerLabSN, true)
    window.setBackgroundDrawable(ColorDrawable(ContextCompat.getColor(this, R.color.bg)))
}
