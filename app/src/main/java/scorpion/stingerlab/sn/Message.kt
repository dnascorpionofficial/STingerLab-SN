package scorpion.stingerlab.sn

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M
import kotlin.math.abs
import kotlin.math.min

private const val MESSAGE_TAG = "message_view"

fun Activity.isOnMessage(x: Float, y: Float): Boolean {
    val content = findViewById<ViewGroup>(android.R.id.content) ?: return false
    val rect = Rect()
    for (i in 0 until content.childCount) {
        val child = content.getChildAt(i)
        if (child.tag == MESSAGE_TAG && child.isShown && child.getGlobalVisibleRect(rect) && rect.contains(x.toInt(), y.toInt())) return true
    }
    return false
}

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
        val density = resources.density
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
            val inset = resources.dp(7)
            setLayerInset(1, inset, inset, inset, inset)
            setBounds(0, 0, resources.dp(32), resources.dp(32))
        }
        Snackbar.make(root, text, Snackbar.LENGTH_LONG).apply {
            view.tag = MESSAGE_TAG
            view.backgroundTintList = null
            view.background = GradientDrawable().apply {
                cornerRadius = 16 * density
                setColor(ColorUtils.blendARGB(surface, accent, 0.16f))
            }
            setTextColor(MaterialColors.getColor(root, M.attr.colorOnSurface))
            setActionTextColor(accent)
            view.findViewById<TextView>(M.id.snackbar_text).apply {
                maxLines = 4
                compoundDrawablePadding = resources.dp(12)
                setCompoundDrawablesRelative(chip, null, null, null)
            }
            enableSwipeDismiss()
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

private fun Snackbar.enableSwipeDismiss() {
    val target = view
    val slop = ViewConfiguration.get(target.context).scaledTouchSlop
    val flingMin = 400 * target.resources.displayMetrics.density
    var downX = 0f
    var lastX = 0f
    var lastT = 0L
    var velocity = 0f
    var dragging = false
    fun reset() {
        target.animate().translationX(0f).alpha(1f).setDuration(150).start()
    }
    val onTouch = View.OnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                lastX = e.rawX
                lastT = e.eventTime
                velocity = 0f
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dt = e.eventTime - lastT
                if (dt > 0) velocity = (e.rawX - lastX) / dt * 1000f
                lastX = e.rawX
                lastT = e.eventTime
                if (!dragging && abs(dx) > slop) {
                    dragging = true
                    v.isPressed = false
                    target.parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) {
                    target.translationX = dx
                    target.alpha = 1f - min(1f, abs(dx) / target.width)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    val dx = e.rawX - downX
                    val flung = abs(velocity) > flingMin && velocity * dx > 0
                    if (flung || abs(dx) > target.width * 0.12f) {
                        val end = if (dx > 0) target.width.toFloat() else -target.width.toFloat()
                        target.animate().translationX(end).alpha(0f).setDuration(150).withEndAction { dismiss() }.start()
                    } else {
                        reset()
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> if (dragging) reset()
        }
        v === target || dragging
    }
    target.setOnTouchListener(onTouch)
    target.findViewById<View>(M.id.snackbar_action)?.setOnTouchListener(onTouch)
}
