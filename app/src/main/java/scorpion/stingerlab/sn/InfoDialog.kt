package scorpion.stingerlab.sn

import android.app.Activity
import android.content.res.ColorStateList
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import scorpion.stingerlab.sn.databinding.DialogInfoBinding
import scorpion.stingerlab.sn.databinding.ItemInfoCardBinding
import scorpion.stingerlab.sn.databinding.ItemInfoHeaderBinding
import scorpion.stingerlab.sn.databinding.ItemInfoNoteBinding
import scorpion.stingerlab.sn.databinding.ItemInfoRowBinding

fun Activity.showInfoDialog(anchor: View) {
    val dialog = DialogInfoBinding.inflate(layoutInflater)
    val neutral = MaterialColors.getColor(anchor, com.google.android.material.R.attr.colorOnSurfaceVariant)
    val primary = ContextCompat.getColor(this, R.color.accent)
    val red = ContextCompat.getColor(this, R.color.status_red)
    var card: LinearLayout? = null

    fun header(title: Int) {
        val h = ItemInfoHeaderBinding.inflate(layoutInflater, dialog.content, false)
        h.root.setText(title)
        dialog.content.addView(h.root)
        card = null
    }
    fun note(body: Int) {
        val n = ItemInfoNoteBinding.inflate(layoutInflater, dialog.content, false)
        n.root.setText(body)
        dialog.content.addView(n.root)
    }
    fun row(title: Int, body: Int, icon: Int = 0, tint: Int = neutral, tagBg: Int = 0, tagFg: Int = 0) {
        val group = card ?: ItemInfoCardBinding.inflate(layoutInflater, dialog.content, false).root.also {
            dialog.content.addView(it)
            card = it
        }
        val r = ItemInfoRowBinding.inflate(layoutInflater, group, false)
        val d = resources.displayMetrics.density
        r.title.setText(title)
        r.body.setText(body)
        if (tagBg != 0) {
            r.title.setBackgroundResource(R.drawable.bg_tag_pill)
            r.title.backgroundTintList = ColorStateList.valueOf(tagBg)
            r.title.setTextColor(tagFg)
            r.title.textSize = 11f
            r.title.setPadding((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (2 * d).toInt())
        }
        if (icon != 0) {
            r.icon.setImageResource(icon)
            r.icon.imageTintList = ColorStateList.valueOf(tint)
        } else {
            r.icon.isVisible = false
            (r.body.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
        }
        r.root.setOnClickListener {
            val open = !r.body.isVisible
            TransitionManager.beginDelayedTransition(dialog.content, AutoTransition().setDuration(160))
            r.body.isVisible = open
            r.chevron.animate().rotation(if (open) 180f else 0f).setDuration(160).start()
        }
        group.addView(r.root)
    }

    header(R.string.info_section_navigation)
    row(R.string.info_tabs_title, R.string.info_tabs_body, R.drawable.ic_modules)
    row(R.string.search, R.string.info_search_body, R.drawable.ic_search)
    row(R.string.sort_by, R.string.info_sort_body, R.drawable.ic_sort)
    row(R.string.power_menu, R.string.info_power_body, R.drawable.ic_power)
    row(R.string.info_refresh_title, R.string.info_refresh_body, R.drawable.ic_update)
    row(R.string.info_install_title, R.string.info_install_body, R.drawable.ic_add)
    row(R.string.info_app_update_title, R.string.info_app_update_body, R.drawable.ic_download)

    header(R.string.settings)
    row(R.string.info_theme_title, R.string.info_theme_body, R.drawable.ic_theme)
    row(R.string.opt_banners, R.string.info_banners_body, R.drawable.ic_image)
    row(R.string.opt_blend_banners, R.string.info_blend_banners_body, R.drawable.ic_opacity)
    row(R.string.opt_icons, R.string.info_icons_body, R.drawable.ic_extension)
    row(R.string.opt_disabled, R.string.info_disabled_body, R.drawable.ic_block)
    row(R.string.opt_hidden, R.string.info_hidden_body, R.drawable.ic_visibility_off)
    row(R.string.opt_webui_split, R.string.info_webui_split_body, R.drawable.ic_web)
    row(R.string.opt_favourite_view, R.string.info_favourite_view_body, R.drawable.ic_star)
    row(R.string.opt_grid_view, R.string.info_grid_view_body, R.drawable.ic_grid)
    row(R.string.opt_disabled_mode, R.string.info_disabled_mode_body, R.drawable.ic_block)

    header(R.string.info_section_cards)
    note(R.string.info_cards_note)
    row(R.string.module_settings, R.string.info_gear_body, R.drawable.ic_settings)
    row(R.string.action_run, R.string.info_action_body, R.drawable.ic_action_circle)
    row(R.string.open_webui, R.string.info_webui_body, R.drawable.ic_web)
    row(R.string.info_size_date_title, R.string.info_size_date_body, R.drawable.ic_file)
    row(R.string.module_toggle, R.string.info_switch_body, R.drawable.ic_toggle)
    row(R.string.info_pinned_title, R.string.info_pinned_body, R.drawable.ic_push_pin)
    row(R.string.info_favourite_badge_title, R.string.info_favourite_badge_body, R.drawable.ic_star, primary)

    header(R.string.info_section_favourites)
    row(R.string.favourite_add, R.string.info_favourite_toggle_body, R.drawable.ic_star_outline, primary)
    row(R.string.info_favourite_sort_title, R.string.info_favourite_sort_body, R.drawable.ic_sort)
    row(R.string.info_favourite_enable_title, R.string.info_favourite_enable_body, R.drawable.ic_toggle)
    row(R.string.info_favourite_unmark_title, R.string.info_favourite_unmark_body, R.drawable.ic_star_outline)

    header(R.string.info_section_module_settings)
    row(R.string.update_module, R.string.info_ms_update_body, R.drawable.ic_update, ContextCompat.getColor(this, R.color.update_chip))
    row(R.string.pin, R.string.info_ms_pin_body, R.drawable.ic_push_pin)
    row(R.string.favourite_add, R.string.info_favourite_toggle_body, R.drawable.ic_star_outline, primary)
    row(R.string.add_to_home, R.string.info_ms_home_body, R.drawable.ic_add)
    row(R.string.hide, R.string.info_ms_hide_body, R.drawable.ic_visibility_off)
    row(R.string.info_ms_appearance_title, R.string.info_ms_appearance_body, R.drawable.ic_image)
    row(R.string.console_enable, R.string.info_ms_console_body, R.drawable.ic_terminal)
    row(R.string.clear_module_data, R.string.info_ms_clear_body, R.drawable.ic_delete, red)

    header(R.string.info_section_marking)
    row(R.string.info_mark_title, R.string.info_mark_body, R.drawable.ic_check)
    row(R.string.info_marked_actions_title, R.string.info_marked_actions_body, R.drawable.ic_all_modules)
    row(R.string.info_grid_tile_title, R.string.info_grid_tile_body, R.drawable.ic_grid)

    header(R.string.info_section_status)
    note(R.string.info_status_icons_note)
    row(R.string.module_disabled, R.string.info_status_disabled_body, R.drawable.ic_block, red)
    row(R.string.module_hidden, R.string.info_status_hidden_body, R.drawable.ic_visibility_off, red)
    row(R.string.badge_reboot_required, R.string.info_status_reboot_body, R.drawable.ic_reboot, ContextCompat.getColor(this, R.color.status_amber))
    row(R.string.badge_pending_removal, R.string.info_status_removing_body, R.drawable.ic_delete, red)
    row(R.string.module_update_available, R.string.info_status_update_body, R.drawable.ic_update, ContextCompat.getColor(this, R.color.update_chip))

    header(R.string.info_section_tags)
    row(R.string.tag_zygisk_impl, R.string.info_tag_zygisk_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_zygisk_based, R.string.info_tag_zygisk_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_meta_impl, R.string.info_tag_meta_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_meta_based, R.string.info_tag_meta_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on_meta_based))
    row(R.string.tag_system, R.string.info_tag_system_body, tagBg = ContextCompat.getColor(this, R.color.tag_system_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_script, R.string.info_tag_script_body, tagBg = ContextCompat.getColor(this, R.color.tag_script_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_hosts, R.string.info_tag_hosts_body, tagBg = ContextCompat.getColor(this, R.color.tag_hosts_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_susfs, R.string.info_tag_susfs_body, tagBg = ContextCompat.getColor(this, R.color.tag_susfs_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))

    MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setView(dialog.root)
        .setPositiveButton(R.string.info_close, null)
        .showBlurred(this)
}
