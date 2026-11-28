package scorpion.stingerlab.sn

import android.content.DialogInterface
import android.text.TextUtils
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun AppCompatActivity.showUpdateDialog(update: UpdateChecker.Update) {
    val density = resources.displayMetrics.density
    val maxHeight = (resources.displayMetrics.heightPixels * 0.5).toInt()
    val web = changelogWebView(this, maxHeight, true)
    val box = FrameLayout(this).apply {
        val pad = (24 * density).toInt()
        setPadding(pad, (8 * density).toInt(), pad, 0)
        addView(web)
    }
    web.loadChangelog(update.changelogHtml.ifBlank { TextUtils.htmlEncode(getString(R.string.update_no_changelog)) }, update.title)

    MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setTitle(R.string.update_title)
        .setView(box)
        .setPositiveButton(R.string.update_download) { _, _ -> startUpdate(update) }
        .setNeutralButton(R.string.update_later, null)
        .showBlurred(this) {
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
}

private fun AppCompatActivity.startUpdate(update: UpdateChecker.Update) {
    val bar = LinearProgressIndicator(this).apply {
        isIndeterminate = true
        max = 100
    }
    val pad = (24 * resources.displayMetrics.density).toInt()
    val box = FrameLayout(this).apply {
        setPadding(pad, pad / 2, pad, 0)
        addView(bar)
    }
    var job: Job? = null
    val dialog = MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setTitle(R.string.update_downloading)
        .setView(box)
        .setCancelable(false)
        .setNegativeButton(android.R.string.cancel) { _, _ -> job?.cancel() }
        .create()
    dialog.showBlurred(this)

    job = lifecycleScope.launch {
        try {
            val error = withContext(Dispatchers.IO) {
                try {
                    val apk = UpdateChecker.download(update) { p ->
                        runOnUiThread {
                            bar.isIndeterminate = false
                            bar.setProgressCompat(p, true)
                        }
                    }
                    val apkCode = UpdateChecker.apkVersionCode(apk)
                    if (apkCode != null && apkCode <= BuildConfig.VERSION_CODE) {
                        apk.delete()
                        return@withContext getString(R.string.update_not_newer, apkCode, BuildConfig.VERSION_CODE)
                    }
                    runOnUiThread {
                        dialog.setTitle(R.string.update_installing)
                        bar.isIndeterminate = true
                        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).isEnabled = false
                    }
                    val err = UpdateChecker.install(apk)
                    apk.delete()
                    err
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: e.javaClass.simpleName
                }
            }
            if (error != null) {
                MaterialAlertDialogBuilder(this@startUpdate, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
                    .setMessage(getString(R.string.update_failed, error))
                    .setPositiveButton(android.R.string.ok, null)
                    .showBlurred(this@startUpdate)
            }
        } finally {
            if (dialog.isShowing) dialog.dismiss()
        }
    }
}
