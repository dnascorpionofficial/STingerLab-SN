package scorpion.stingerlab.sn.store

import android.content.Context
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.databinding.ItemPackageBinding

object AssetPicker {
    fun pick(context: Context, version: StoreVersion, onPick: (StoreAsset) -> Unit) {
        val choices = version.choices
        if (choices.size == 1) {
            onPick(choices[0])
            return
        }
        val pad = (24 * context.resources.displayMetrics.density).toInt()
        var dialog: AlertDialog? = null
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, 0, pad, 0)
        }
        choices.forEach { asset ->
            val row = ItemPackageBinding.inflate(LayoutInflater.from(context), list, false)
            row.name.text = asset.name
            if (asset.size > 0) {
                row.size.text = Formatter.formatShortFileSize(context, asset.size)
            } else {
                row.size.visibility = View.GONE
            }
            row.root.setOnClickListener {
                dialog?.dismiss()
                onPick(asset)
            }
            list.addView(row.root)
        }
        dialog = MaterialAlertDialogBuilder(context, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(R.string.choose_package)
            .setView(ScrollView(context).apply { addView(list) })
            .setNegativeButton(R.string.package_cancel, null)
            .show()
    }
}
