package scorpion.stingerlab.sn.store

import android.content.Context
import android.text.format.Formatter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import scorpion.stingerlab.sn.R

object AssetPicker {
    fun pick(context: Context, version: StoreVersion, onPick: (StoreAsset) -> Unit) {
        val choices = version.choices
        if (choices.size == 1) {
            onPick(choices[0])
            return
        }
        val labels = choices.map { a ->
            if (a.size > 0) "${a.name}\n${Formatter.formatShortFileSize(context, a.size)}" else a.name
        }.toTypedArray<CharSequence>()
        MaterialAlertDialogBuilder(context, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(R.string.choose_package)
            .setItems(labels) { _, which -> onPick(choices[which]) }
            .setNegativeButton(R.string.package_cancel, null)
            .show()
    }
}
