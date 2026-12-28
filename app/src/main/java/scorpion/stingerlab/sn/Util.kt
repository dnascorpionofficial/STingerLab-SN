package scorpion.stingerlab.sn

import android.media.MediaScannerConnection
import java.io.File
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.core.view.isGone
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.topjohnwu.superuser.Shell
import java.util.Locale
import java.util.WeakHashMap
import scorpion.stingerlab.sn.databinding.DialogConfirmBinding
import scorpion.stingerlab.sn.databinding.ItemSheetActionBinding
import scorpion.stingerlab.sn.databinding.ItemSheetGroupBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding
import scorpion.stingerlab.sn.store.ModuleInstaller

internal const val DANGER_RED = 0xFFE53935.toInt()

internal fun Activity.sheetAction(dialog: BottomSheetDialog, body: LinearLayout, icon: Int, label: Int, danger: Boolean = false, run: () -> Unit) =
    sheetAction(dialog, body, icon, getString(label), danger, run)

internal fun Activity.sheetAction(dialog: BottomSheetDialog, body: LinearLayout, icon: Int, label: CharSequence, danger: Boolean = false, run: () -> Unit) {
    val row = ItemSheetActionBinding.inflate(layoutInflater, body, false)
    row.icon.setImageResource(icon)
    row.label.text = label
    if (danger) {
        row.icon.imageTintList = ColorStateList.valueOf(DANGER_RED)
        row.label.setTextColor(DANGER_RED)
    }
    row.root.setOnClickListener {
        dialog.dismiss()
        run()
    }
    body.addView(row.root)
}

internal fun Activity.sheetGroup(sheet: SheetModuleSettingsBinding, title: Int): LinearLayout = sheetGroup(sheet, getString(title))

internal fun Activity.sheetGroup(sheet: SheetModuleSettingsBinding, title: CharSequence): LinearLayout {
    val g = ItemSheetGroupBinding.inflate(layoutInflater, sheet.actions, false)
    g.title.text = title
    sheet.actions.addView(g.root)
    return g.body
}

internal fun Activity.sheetTabs(sheet: SheetModuleSettingsBinding, tabs: List<Pair<Int, View>>, selected: Int) {
    val bar = MaterialButtonToggleGroup(this).apply {
        isSingleSelection = true
        isSelectionRequired = true
        setPaddingRelative(resources.dp(16), 0, resources.dp(16), resources.dp(8))
    }
    val ids = tabs.map { (title, group) ->
        group.findViewById<View>(R.id.title).isGone = true
        MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = View.generateViewId()
            setText(title)
            maxLines = 1
            setTextColor(ContextCompat.getColorStateList(context, R.color.theme_btn_text))
            backgroundTintList = ContextCompat.getColorStateList(context, R.color.theme_btn_bg)
            bar.addView(this, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }.id
    }
    var shown = -1
    val shift = resources.dp(26).toFloat()
    val ease = PathInterpolator(0.2f, 0f, 0f, 1f)
    bar.addOnButtonCheckedListener { _, buttonId, checked ->
        if (!checked) return@addOnButtonCheckedListener
        val i = ids.indexOf(buttonId)
        tabs.forEachIndexed { k, tab -> tab.second.isVisible = k == i }
        if (shown >= 0) {
            val dir = if (i > shown) 1 else -1
            tabs[i].second.findViewById<LinearLayout>(R.id.body).children.forEachIndexed { k, row ->
                row.alpha = 0f
                row.translationX = dir * shift
                row.animate().alpha(1f).translationX(0f).setStartDelay(k * 45L).setDuration(260).setInterpolator(ease).start()
            }
        }
        shown = i
    }
    sheet.actions.doOnPreDraw { actions ->
        val spec = View.MeasureSpec.makeMeasureSpec(actions.width, View.MeasureSpec.EXACTLY)
        val heights = tabs.map { (_, group) ->
            group.measure(spec, View.MeasureSpec.UNSPECIFIED)
            group.measuredHeight
        }
        val tallest = heights.max()
        tabs.forEachIndexed { i, (_, group) ->
            val body = group.findViewById<LinearLayout>(R.id.body)
            if (heights[i] < tallest) body.showDividers = body.showDividers or LinearLayout.SHOW_DIVIDER_END
            body.minimumHeight = tallest
        }
    }
    bar.check(ids[selected])
    sheet.actions.addView(bar, 0)
}

val Resources.density: Float get() = displayMetrics.density

val deviceModel: String get() = "${Build.MANUFACTURER.replaceFirstChar(Char::titlecase)} ${Build.MODEL}"

fun Resources.dp(value: Int): Int = (value * density).toInt()

fun Context.copyText(label: String, text: CharSequence) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun Context.exportText(name: String, text: String): Boolean {
    val temp = File(cacheDir, name).apply { writeText(text) }
    val target = "${ModuleInstaller.DOWNLOAD_DIR}/$name"
    val saved = ModuleInstaller.copy(temp.path, target)
    temp.delete()
    if (saved) MediaScannerConnection.scanFile(this, arrayOf(target), null, null)
    return saved
}

object ShEnv {
    val EXPORT: String
        get() {
            val webui = ComponentName(BuildConfig.APPLICATION_ID, WebUIActivity::class.java.name).flattenToString()
            return "export STINGERLAB=true STINGERLAB_VER='${BuildConfig.VERSION_NAME}' STINGERLAB_VER_CODE=${BuildConfig.VERSION_CODE} STINGERLAB_WEBUI='$webui'"
        }
}

class ShEnvInitializer : Shell.Initializer() {
    override fun onInit(context: Context, shell: Shell): Boolean {
        shell.newJob().add(ShEnv.EXPORT).exec()
        return true
    }
}

inline fun <T> withNewRootShell(block: Shell.() -> T): T = createRootShell().use(block)

fun createRootShell(): Shell =
    Shell.Builder.create().setFlags(Shell.FLAG_MOUNT_MASTER).setInitializers(ShEnvInitializer::class.java).build()

private val blurOwner = WeakHashMap<View, Any>()

fun MaterialAlertDialogBuilder.showBlurred(owner: Activity, onDismiss: (() -> Unit)? = null) =
    create().showBlurred(owner, onDismiss = onDismiss)

fun Dialog.showBlurred(
    owner: Activity,
    targets: List<View> = listOf(owner.findViewById(android.R.id.content)),
    onDismiss: (() -> Unit)? = null
) {
    window?.setDimAmount(0f)
    val token = Any()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val radius = 16f * owner.resources.density
        val blur = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        targets.forEach { blurOwner[it] = token; it.setRenderEffect(blur) }
        setOnDismissListener {
            targets.forEach { if (blurOwner[it] === token) { it.setRenderEffect(null); blurOwner.remove(it) } }
            onDismiss?.invoke()
        }
        show()
        return
    }
    val decor = owner.window.decorView
    if (decor.width == 0 || decor.height == 0) {
        show()
        return
    }
    val scale = 1f / 8f
    val snapshot = Bitmap.createBitmap(
        (decor.width * scale).toInt().coerceAtLeast(1),
        (decor.height * scale).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )
    val overlays = ArrayList<Pair<View, BitmapDrawable>>()
    setOnDismissListener {
        overlays.forEach { (v, d) -> v.overlay.remove(d) }
        onDismiss?.invoke()
    }
    try {
        PixelCopy.request(owner.window, snapshot, { result ->
            if (result == PixelCopy.SUCCESS) {
                boxBlur(snapshot, 3, 2)
                val loc = IntArray(2)
                targets.forEach { v ->
                    if (v.width == 0 || v.height == 0) return@forEach
                    v.getLocationInWindow(loc)
                    val l = (loc[0] * scale).toInt().coerceIn(0, snapshot.width - 1)
                    val t = (loc[1] * scale).toInt().coerceIn(0, snapshot.height - 1)
                    val cw = (v.width * scale).toInt().coerceIn(1, snapshot.width - l)
                    val ch = (v.height * scale).toInt().coerceIn(1, snapshot.height - t)
                    val d = BitmapDrawable(owner.resources, Bitmap.createBitmap(snapshot, l, t, cw, ch))
                    d.isFilterBitmap = true
                    d.setBounds(0, 0, v.width, v.height)
                    v.overlay.add(d)
                    overlays.add(v to d)
                }
            }
            show()
        }, Handler(Looper.getMainLooper()))
    } catch (e: Exception) {
        show()
    }
}

private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int) {
    val w = bmp.width
    val h = bmp.height
    val a = IntArray(w * h)
    val b = IntArray(w * h)
    bmp.getPixels(a, 0, w, 0, 0, w, h)
    repeat(passes) {
        boxBlurPass(a, b, w, h, radius, true)
        boxBlurPass(b, a, w, h, radius, false)
    }
    bmp.setPixels(a, 0, w, 0, 0, w, h)
}

private fun boxBlurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val size = 2 * r + 1
    for (line in 0 until lines) {
        fun px(i: Int): Int {
            val c = i.coerceIn(0, len - 1)
            return if (horizontal) src[line * w + c] else src[c * w + line]
        }
        var sr = 0
        var sg = 0
        var sb = 0
        for (i in -r..r) {
            val p = px(i)
            sr += p shr 16 and 0xFF
            sg += p shr 8 and 0xFF
            sb += p and 0xFF
        }
        for (i in 0 until len) {
            val out = (0xFF shl 24) or (sr / size shl 16) or (sg / size shl 8) or (sb / size)
            if (horizontal) dst[line * w + i] = out else dst[i * w + line] = out
            val add = px(i + r + 1)
            val sub = px(i - r)
            sr += (add shr 16 and 0xFF) - (sub shr 16 and 0xFF)
            sg += (add shr 8 and 0xFF) - (sub shr 8 and 0xFF)
            sb += (add and 0xFF) - (sub and 0xFF)
        }
    }
}

fun Activity.showConfirmDialog(
    title: CharSequence,
    message: CharSequence? = null,
    icon: Int? = null,
    confirmText: Int = R.string.yes,
    cancelText: Int = R.string.no,
    onCancel: (() -> Unit)? = null,
    blurred: Boolean = true,
    onConfirm: () -> Unit
): AlertDialog {
    val view = DialogConfirmBinding.inflate(layoutInflater)
    if (icon != null) {
        view.icon.setImageResource(icon)
        view.icon.visibility = View.VISIBLE
    }
    view.title.text = title
    if (message != null) view.message.text = message else view.message.visibility = View.GONE
    view.confirm.setText(confirmText)
    view.cancel.setText(cancelText)
    val dialog = MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setView(view.root)
        .create()
    view.cancel.setOnClickListener {
        dialog.dismiss()
        onCancel?.invoke()
    }
    view.confirm.setOnClickListener {
        dialog.dismiss()
        onConfirm()
    }
    dialog.setOnCancelListener { onCancel?.invoke() }
    if (blurred) dialog.showBlurred(this) else dialog.show()
    return dialog
}

fun formatSize(kb: Long): String = when {
    kb >= 1024L * 1024 * 1024 -> String.format(Locale.getDefault(), "%.2f TB", kb / (1024.0 * 1024 * 1024))
    kb >= 1024 * 1024 -> String.format(Locale.getDefault(), "%.2f GB", kb / (1024.0 * 1024))
    kb >= 1024 -> String.format(Locale.getDefault(), "%.2f MB", kb / 1024.0)
    else -> "$kb KB"
}
