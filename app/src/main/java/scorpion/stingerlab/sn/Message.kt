package scorpion.stingerlab.sn

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M
import kotlin.math.abs
import kotlin.math.min

private const val MESSAGE_TAG = "message_view"
private const val POPUP_MS = 8000L

fun Activity.isOnMessage(x: Float, y: Float): Boolean {
    val content = findViewById<ViewGroup>(android.R.id.content) ?: return false
    val popups = findViewById<ViewGroup>(R.id.update_popups)
    val rect = Rect()
    return (content.children + popups?.children.orEmpty()).any {
        it.tag == MESSAGE_TAG && it.isShown && it.getGlobalVisibleRect(rect) && rect.contains(x.toInt(), y.toInt())
    }
}

enum class MessageType(val icon: Int, val color: Int) {
    INFO(R.drawable.ic_info, R.color.badge_installed_fg),
    SUCCESS(R.drawable.ic_check_circle, R.color.update_chip),
    UPDATE(R.drawable.ic_update, R.color.update_chip),
    WARNING(R.drawable.ic_block, R.color.badge_warning_fg),
    ERROR(R.drawable.ic_error, R.color.status_red)
}

private fun Activity.messageChip(type: MessageType, surface: Int) = LayerDrawable(
    arrayOf(
        GradientDrawable().apply {
            cornerRadius = 10 * resources.density
            setColor(getColor(type.color))
        },
        AppCompatResources.getDrawable(this, type.icon)!!.mutate().apply { setTint(surface) }
    )
).apply {
    val inset = resources.dp(7)
    setLayerInset(1, inset, inset, inset, inset)
    setBounds(0, 0, resources.dp(32), resources.dp(32))
}

private fun Activity.messageBackground(type: MessageType, surface: Int) = GradientDrawable().apply {
    cornerRadius = 16 * resources.density
    setColor(ColorUtils.blendARGB(surface, getColor(type.color), 0.16f))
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
        val surface = MaterialColors.getColor(root, M.attr.colorSurface)
        Snackbar.make(root, text, Snackbar.LENGTH_LONG).apply {
            view.tag = MESSAGE_TAG
            view.backgroundTintList = null
            view.background = activity.messageBackground(type, surface)
            setTextColor(MaterialColors.getColor(root, M.attr.colorOnSurface))
            setActionTextColor(activity.getColor(type.color))
            view.findViewById<TextView>(M.id.snackbar_text).apply {
                maxLines = 4
                compoundDrawablePadding = resources.dp(12)
                setCompoundDrawablesRelative(activity.messageChip(type, surface), null, null, null)
            }
            view.enableSwipeDismiss({ dismiss() }, view.findViewById(M.id.snackbar_action))
            action?.let { (label, click) -> setAction(label) { click() } }
            onDismiss?.let {
                addCallback(object : BaseTransientBottomBar.BaseCallback<Snackbar>() {
                    override fun onDismissed(transientBottomBar: Snackbar?, event: Int) = it()
                })
            }
        }.show()
    }
}

fun Activity.showUpdatePopup(container: ViewGroup, text: CharSequence, onClick: () -> Unit) {
    val surface = MaterialColors.getColor(container, M.attr.colorSurface)
    val popup = TextView(this)
    val remove = {
        popup.animate().alpha(0f).setDuration(150).withEndAction { container.removeView(popup) }.start()
    }
    popup.apply {
        tag = MESSAGE_TAG
        this.text = text
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER_VERTICAL
        compoundDrawablePadding = resources.dp(12)
        val chevron = AppCompatResources.getDrawable(context, R.drawable.ic_chevron_right)!!.mutate().apply {
            setTint(getColor(MessageType.UPDATE.color))
            setBounds(0, 0, resources.dp(24), resources.dp(24))
        }
        setCompoundDrawablesRelative(messageChip(MessageType.UPDATE, surface), null, chevron, null)
        setTextColor(MaterialColors.getColor(container, M.attr.colorOnSurface))
        setPadding(resources.dp(16), resources.dp(14), resources.dp(16), resources.dp(14))
        background = messageBackground(MessageType.UPDATE, surface)
        elevation = 6 * resources.density
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = resources.dp(8)
        }
        setOnClickListener {
            onClick()
            remove()
        }
        enableSwipeDismiss(remove)
        alpha = 0f
        translationY = resources.dp(16).toFloat()
        postDelayed({ remove() }, POPUP_MS)
    }
    container.addView(popup, 0)
    popup.animate().alpha(1f).translationY(0f).setDuration(180).start()
}

fun Context.showMessage(
    @StringRes res: Int,
    type: MessageType = MessageType.INFO,
    action: Pair<Int, () -> Unit>? = null,
    onDismiss: (() -> Unit)? = null,
    anchor: View? = null
) = showMessage(getString(res), type, action, onDismiss, anchor)

private fun View.enableSwipeDismiss(dismiss: () -> Unit, vararg children: View?) {
    val target = this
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
                } else if (v === target) {
                    v.performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> if (dragging) reset()
        }
        v === target || dragging
    }
    target.setOnTouchListener(onTouch)
    children.forEach { it?.setOnTouchListener(onTouch) }
}
