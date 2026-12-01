package scorpion.stingerlab.sn.store

import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.text.format.Formatter
import android.view.LayoutInflater
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.databinding.ItemSheetPackageBinding
import scorpion.stingerlab.sn.databinding.SheetModuleSettingsBinding

object AssetPicker {
    private val ABI_TOKENS = mapOf(
        "arm64-v8a" to "arm64|aarch64",
        "armeabi-v7a" to "armv7a?|armeabi|arm32",
        "x86_64" to "x86[_-]64|x64|amd64",
        "x86" to "x86(?![_-]?64)|i[36]86",
        "riscv64" to "riscv64",
    )

    private fun matching(assets: List<StoreAsset>): StoreAsset? =
        Build.SUPPORTED_ABIS.firstNotNullOfOrNull { abi ->
            val regex = ABI_TOKENS[abi]?.let { Regex("(^|[^a-z0-9])($it)([^a-z0-9]|$)", RegexOption.IGNORE_CASE) }
            regex?.let { r -> assets.firstOrNull { r.containsMatchIn(it.name) } }
        }

    fun pick(context: Context, version: StoreVersion, onPick: (StoreAsset) -> Unit) {
        val choices = version.choices
        if (choices.size == 1) {
            onPick(choices[0])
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
        dialog.setContentView(sheet.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.show()
    }
}
