package scorpion.stingerlab.sn

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M

enum class MessageType(val icon: Int, val color: Int) {
    INFO(R.drawable.ic_info, R.color.badge_installed_fg),
    SUCCESS(R.drawable.ic_check_circle, R.color.update_chip),
    WARNING(R.drawable.ic_block, R.color.badge_reboot_fg),
    ERROR(R.drawable.ic_error, R.color.status_red)
}

fun Context.showMessage(
    text: CharSequence,
    type: MessageType = MessageType.INFO,
    action: Pair<Int, () -> Unit>? = null,
    onDismiss: (() -> Unit)? = null,
    anchor: View? = null
) {
    val activity = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.firstOrNull { it is Activity } as? Activity ?: return
    App.handler.post {
        if (activity.isFinishing || activity.isDestroyed) return@post
        val root = anchor ?: activity.findViewById(android.R.id.content)
        val density = resources.displayMetrics.density
        val accent = activity.getColor(type.color)
        val surface = MaterialColors.getColor(root, M.attr.colorSurface)
        val chip = LayerDrawable(
            arrayOf(
                GradientDrawable().apply {
                    cornerRadius = 10 * density
                    setColor(accent)
                },
                AppCompatResources.getDrawable(activity, type.icon)!!.mutate().apply { setTint(surface) }
            )
        ).apply {
            val inset = (7 * density).toInt()
            setLayerInset(1, inset, inset, inset, inset)
            setBounds(0, 0, (32 * density).toInt(), (32 * density).toInt())
        }
        Snackbar.make(root, text, Snackbar.LENGTH_LONG).apply {
            view.backgroundTintList = null
            view.background = GradientDrawable().apply {
                cornerRadius = 16 * density
                setColor(ColorUtils.blendARGB(surface, accent, 0.16f))
            }
            setTextColor(MaterialColors.getColor(root, M.attr.colorOnSurface))
            setActionTextColor(accent)
            view.findViewById<TextView>(M.id.snackbar_text).apply {
                maxLines = 4
                compoundDrawablePadding = (12 * density).toInt()
                setCompoundDrawablesRelative(chip, null, null, null)
            }
            action?.let { (label, click) -> setAction(label) { click() } }
            onDismiss?.let {
                addCallback(object : BaseTransientBottomBar.BaseCallback<Snackbar>() {
                    override fun onDismissed(transientBottomBar: Snackbar?, event: Int) = it()
                })
            }
        }.show()
    }
}

fun Context.showMessage(
    @StringRes res: Int,
    type: MessageType = MessageType.INFO,
    action: Pair<Int, () -> Unit>? = null,
    onDismiss: (() -> Unit)? = null,
    anchor: View? = null
) = showMessage(getString(res), type, action, onDismiss, anchor)
