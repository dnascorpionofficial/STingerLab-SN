package scorpion.stingerlab.sn

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import scorpion.stingerlab.sn.databinding.DialogInfoBinding
import scorpion.stingerlab.sn.databinding.ItemInfoHeaderBinding
import scorpion.stingerlab.sn.databinding.ItemInfoNoteBinding
import scorpion.stingerlab.sn.databinding.ItemInfoRowBinding
import scorpion.stingerlab.sn.databinding.ItemInfoTitleBinding

private sealed interface InfoItem {
    object Title : InfoItem
    class Header(val title: Int) : InfoItem
    class Note(val body: Int) : InfoItem
    class Row(
        val title: Int,
        val body: Int,
        val icon: Int,
        val tint: Int,
        val tagBg: Int,
        val tagFg: Int,
    ) : InfoItem
}

private const val TYPE_TITLE = 0
private const val TYPE_HEADER = 1
private const val TYPE_NOTE = 2
private const val TYPE_ROW = 3
private const val PAYLOAD_TOGGLE = "toggle"
private const val INFO_LIST_HEIGHT_FRACTION = 0.62f

private class InfoAdapter(
    private val items: List<InfoItem>,
    private val neutral: Int,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val expanded = HashSet<Int>()

    override fun getItemCount() = items.size

    override fun getItemViewType(position: Int) = when (items[position]) {
        InfoItem.Title -> TYPE_TITLE
        is InfoItem.Header -> TYPE_HEADER
        is InfoItem.Note -> TYPE_NOTE
        is InfoItem.Row -> TYPE_ROW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_TITLE -> Simple(ItemInfoTitleBinding.inflate(inflater, parent, false).root)
            TYPE_HEADER -> Simple(ItemInfoHeaderBinding.inflate(inflater, parent, false).root)
            TYPE_NOTE -> Simple(ItemInfoNoteBinding.inflate(inflater, parent, false).root)
            else -> RowHolder(ItemInfoRowBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is InfoItem.Header -> (holder.itemView as android.widget.TextView).setText(item.title)
            is InfoItem.Note -> (holder.itemView as android.widget.TextView).setText(item.body)
            is InfoItem.Row -> (holder as RowHolder).bind(item, expanded.contains(position), animate = false)
            else -> Unit
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && holder is RowHolder) {
            holder.setExpanded(expanded.contains(position), animate = true)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private class Simple(view: View) : RecyclerView.ViewHolder(view)

    private inner class RowHolder(val b: ItemInfoRowBinding) : RecyclerView.ViewHolder(b.root) {
        private val defaultTitleColor = b.title.currentTextColor
        private val defaultTitleSizePx = b.title.textSize
        private val defaultBodyStart = (b.body.layoutParams as ViewGroup.MarginLayoutParams).marginStart
        private var current: InfoItem.Row? = null
        private var iconAnim: ValueAnimator? = null
        private var iconBg = 0
        private var iconFg = 0

        init {
            b.root.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                if (!expanded.add(pos)) expanded.remove(pos)
                notifyItemChanged(pos, PAYLOAD_TOGGLE)
            }
        }

        fun bind(item: InfoItem.Row, open: Boolean, animate: Boolean) {
            current = item
            b.title.setText(item.title)
            b.body.setText(item.body)
            if (item.tagBg != 0) {
                b.title.setBackgroundResource(R.drawable.bg_tag_pill)
                b.title.backgroundTintList = ColorStateList.valueOf(item.tagBg)
                b.title.setTextColor(item.tagFg)
                b.title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                b.root.resources.run { b.title.setPadding(dp(8), dp(2), dp(8), dp(2)) }
            } else {
                b.title.background = null
                b.title.backgroundTintList = null
                b.title.setTextColor(defaultTitleColor)
                b.title.setTextSize(TypedValue.COMPLEX_UNIT_PX, defaultTitleSizePx)
                b.title.setPadding(0, 0, 0, 0)
            }
            val bodyLp = b.body.layoutParams as ViewGroup.MarginLayoutParams
            if (item.icon != 0) {
                b.icon.isVisible = true
                b.icon.setImageResource(item.icon)
                b.icon.imageTintList = ColorStateList.valueOf(item.tint)
                bodyLp.marginStart = defaultBodyStart
            } else {
                b.icon.isVisible = false
                bodyLp.marginStart = 0
            }
            b.body.layoutParams = bodyLp
            setExpanded(open, animate)
        }

        fun setExpanded(open: Boolean, animate: Boolean) {
            b.root.isActivated = open
            b.body.animate().cancel()
            b.body.isVisible = open
            b.body.alpha = 1f
            if (open && animate) {
                b.body.alpha = 0f
                b.body.animate().alpha(1f).setDuration(180).start()
            }
            val target = if (open) 180f else 0f
            b.chevron.animate().cancel()
            if (animate) b.chevron.animate().rotation(target).setDuration(160).start() else b.chevron.rotation = target
            applyIcon(open, animate)
        }

        private fun applyIcon(open: Boolean, animate: Boolean) {
            val item = current ?: return
            if (item.icon == 0) return
            val surface = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorSurface)
            val onSurface = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorOnSurface)
            val bgTo = if (open) onSurface else ContextCompat.getColor(b.root.context, R.color.card_stroke)
            val fgTo = if (open) surface else item.tint
            iconAnim?.cancel()
            if (!animate) {
                setIconColors(bgTo, fgTo)
                return
            }
            val bgFrom = iconBg
            val fgFrom = iconFg
            val evaluator = ArgbEvaluator()
            iconAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 180
                addUpdateListener {
                    val f = it.animatedFraction
                    setIconColors(evaluator.evaluate(f, bgFrom, bgTo) as Int, evaluator.evaluate(f, fgFrom, fgTo) as Int)
                }
                start()
            }
        }

        private fun setIconColors(bg: Int, fg: Int) {
            iconBg = bg
            iconFg = fg
            b.icon.backgroundTintList = ColorStateList.valueOf(bg)
            b.icon.imageTintList = ColorStateList.valueOf(fg)
        }
    }
}

fun Activity.showInfoDialog(anchor: View) {
    val neutral = MaterialColors.getColor(anchor, com.google.android.material.R.attr.colorOnSurfaceVariant)
    val primary = ContextCompat.getColor(this, R.color.accent)
    val red = ContextCompat.getColor(this, R.color.status_red)
    val items = ArrayList<InfoItem>(80)
    items.add(InfoItem.Title)

    fun header(title: Int) { items.add(InfoItem.Header(title)) }
    fun note(body: Int) { items.add(InfoItem.Note(body)) }
    fun row(title: Int, body: Int, icon: Int = 0, tint: Int = neutral, tagBg: Int = 0, tagFg: Int = 0) {
        items.add(InfoItem.Row(title, body, icon, tint, tagBg, tagFg))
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
    row(R.string.opt_nav_labels, R.string.info_nav_labels_body, R.drawable.ic_visibility)
    row(R.string.opt_nav_counts, R.string.info_nav_counts_body, R.drawable.ic_all_modules)
    row(R.string.opt_webui_split, R.string.info_webui_split_body, R.drawable.ic_web)
    row(R.string.opt_favourite_view, R.string.info_favourite_view_body, R.drawable.ic_star)
    row(R.string.opt_grid_view, R.string.info_grid_view_body, R.drawable.ic_grid)
    row(R.string.opt_disabled_mode, R.string.info_disabled_mode_body, R.drawable.ic_block)
    row(R.string.status_title, R.string.info_status_screen_body, R.drawable.ic_info)

    header(R.string.info_section_cards)
    note(R.string.info_cards_note)
    row(R.string.module_settings, R.string.info_gear_body, R.drawable.ic_settings)
    row(R.string.action_run, R.string.info_action_body, R.drawable.ic_action_circle)
    row(R.string.open_webui, R.string.info_webui_body, R.drawable.ic_web)
    row(R.string.info_size_date_title, R.string.info_size_date_body, R.drawable.ic_file)
    row(R.string.module_toggle, R.string.info_switch_body, R.drawable.ic_toggle)
    row(R.string.info_pinned_title, R.string.info_pinned_body, R.drawable.ic_push_pin)
    row(R.string.info_favourite_badge_title, R.string.info_favourite_badge_body, R.drawable.ic_star, primary)

    header(R.string.nav_favourite)
    row(R.string.favourite_add, R.string.info_favourite_toggle_body, R.drawable.ic_star_outline, primary)
    row(R.string.info_favourite_sort_title, R.string.info_favourite_sort_body, R.drawable.ic_sort)
    row(R.string.enable_favourites, R.string.info_favourite_enable_body, R.drawable.ic_toggle)
    row(R.string.unmark_favourites, R.string.info_favourite_unmark_body, R.drawable.ic_star_outline)

    header(R.string.module_settings)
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

    header(R.string.info_section_scheduler)
    row(R.string.schedule, R.string.info_sched_create_body, R.drawable.ic_schedule)
    row(R.string.schedule_auto_reboot, R.string.info_sched_reboot_body, R.drawable.ic_reboot)
    row(R.string.schedulers, R.string.info_sched_manage_body, R.drawable.ic_schedule)
    row(R.string.schedule_missed_title, R.string.info_sched_missed_body, R.drawable.ic_redo)

    header(R.string.info_section_status)
    note(R.string.info_status_icons_note)
    row(R.string.module_disabled, R.string.info_status_disabled_body, R.drawable.ic_block, red)
    row(R.string.module_hidden, R.string.info_status_hidden_body, R.drawable.ic_visibility_off, red)
    row(R.string.badge_pending_removal, R.string.info_status_removing_body, R.drawable.ic_delete, red)
    row(R.string.badge_scheduled, R.string.info_status_scheduled_body, R.drawable.ic_schedule, ContextCompat.getColor(this, R.color.badge_installed_fg))

    header(R.string.info_section_tags)
    row(R.string.badge_reboot_required, R.string.info_status_reboot_body, tagBg = ContextCompat.getColor(this, R.color.badge_reboot_bg), tagFg = ContextCompat.getColor(this, R.color.badge_reboot_fg))
    row(R.string.update_module, R.string.info_status_update_body, tagBg = ContextCompat.getColor(this, R.color.update_chip_solid), tagFg = ContextCompat.getColor(this, R.color.update_chip_on))
    row(R.string.tag_zygisk_impl, R.string.info_tag_zygisk_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_zygisk_based, R.string.info_tag_zygisk_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_zygisk_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_meta_impl, R.string.info_tag_meta_impl_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_impl_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_meta_based, R.string.info_tag_meta_based_body, tagBg = ContextCompat.getColor(this, R.color.tag_meta_based_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on_meta_based))
    row(R.string.tag_system, R.string.info_tag_system_body, tagBg = ContextCompat.getColor(this, R.color.tag_system_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_script, R.string.info_tag_script_body, tagBg = ContextCompat.getColor(this, R.color.tag_script_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_hosts, R.string.info_tag_hosts_body, tagBg = ContextCompat.getColor(this, R.color.tag_hosts_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))
    row(R.string.tag_susfs, R.string.info_tag_susfs_body, tagBg = ContextCompat.getColor(this, R.color.tag_susfs_bg), tagFg = ContextCompat.getColor(this, R.color.tag_on))

    val binding = DialogInfoBinding.inflate(layoutInflater)
    val adapter = InfoAdapter(items, neutral)
    binding.list.apply {
        layoutManager = LinearLayoutManager(this@showInfoDialog)
        this.adapter = adapter
        setHasFixedSize(false)
        itemAnimator = DefaultItemAnimator().apply {
            supportsChangeAnimations = false
            moveDuration = 160
        }
        layoutParams = layoutParams.also {
            it.height = (resources.displayMetrics.heightPixels * INFO_LIST_HEIGHT_FRACTION).toInt()
        }
    }

    MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
        .setView(binding.root)
        .setPositiveButton(R.string.close, null)
        .showBlurred(this)
}
