package scorpion.stingerlab.sn.store

import android.content.Context
import android.content.res.ColorStateList
import android.text.format.Formatter
import android.view.LayoutInflater
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialog
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.databinding.ItemSheetPackageBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding
import scorpion.stingerlab.sn.setExpandedContent

object AssetPicker {
    private fun matching(assets: List<StoreAsset>): StoreAsset? =
        assets.filter { StoreAsset.abiIndex(it.name) >= 0 }.minByOrNull { StoreAsset.abiIndex(it.name) }

    fun pick(context: Context, version: StoreVersion, onPick: (StoreAsset) -> Unit) {
        val choices = version.choices
        val single = choices.singleOrNull() ?: choices.filterNot { StoreAsset.foreign(it.name) }.singleOrNull()
        if (single != null) {
            onPick(single)
            return
        }
        val inflater = LayoutInflater.from(context)
        val dialog = BottomSheetDialog(context)
        val sheet = SheetModuleSettingsBinding.inflate(inflater)
        sheet.title.setText(R.string.choose_package)
        val match = matching(choices)
        choices.forEach { asset ->
            val row = ItemSheetPackageBinding.inflate(inflater, sheet.actions, false)
            row.name.text = asset.name
            row.size.text = Formatter.formatShortFileSize(context, asset.size)
            row.size.isVisible = asset.size > 0
            val matched = asset == match
            row.detail.isVisible = matched
            if (matched) {
                row.size.backgroundTintList = ColorStateList.valueOf(context.getColor(R.color.badge_installed_bg))
                row.size.setTextColor(context.getColor(R.color.badge_installed_fg))
            }
            row.root.setOnClickListener {
                dialog.dismiss()
                onPick(asset)
            }
            sheet.actions.addView(row.root)
        }
        dialog.setExpandedContent(sheet.root)
        dialog.show()
    }
}
