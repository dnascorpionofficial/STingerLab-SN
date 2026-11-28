package scorpion.stingerlab.sn

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.PixelCopy
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat

fun Context.isNightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun AppCompatActivity.reapplyTheme() {
    theme.applyStyle(R.style.Theme_STingerLabSN, true)
    window.setBackgroundDrawable(ColorDrawable(ContextCompat.getColor(this, R.color.bg)))
}

private object ThemeSnapshot {
    var bitmap: Bitmap? = null
    var takenAt = 0L
}

private const val SNAPSHOT_MAX_AGE_MS = 1500L
private const val SNAPSHOT_FADE_MS = 260L

fun Activity.switchNightMode(mode: Int) {
    val decor = window.decorView
    val apply = { AppCompatDelegate.setDefaultNightMode(nightMode(mode)) }
    if (decor.width == 0 || decor.height == 0) {
        apply()
        return
    }
    val bmp = try {
        Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        apply()
        return
    }
    try {
        PixelCopy.request(window, bmp, { result ->
            if (result == PixelCopy.SUCCESS) {
                ThemeSnapshot.bitmap = bmp
                ThemeSnapshot.takenAt = SystemClock.uptimeMillis()
            }
            apply()
        }, App.handler)
    } catch (e: Exception) {
        apply()
    }
}

fun Activity.playThemeSnapshot() {
    val bmp = ThemeSnapshot.bitmap ?: return
    ThemeSnapshot.bitmap = null
    if (SystemClock.uptimeMillis() - ThemeSnapshot.takenAt > SNAPSHOT_MAX_AGE_MS) return
    val decor = window.decorView as? ViewGroup ?: return
    val overlay = ImageView(this).apply {
        setImageBitmap(bmp)
        scaleType = ImageView.ScaleType.FIT_XY
        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    decor.addView(overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    overlay.animate()
        .alpha(0f)
        .setStartDelay(80)
        .setDuration(SNAPSHOT_FADE_MS)
        .withEndAction { decor.removeView(overlay) }
        .start()
}
