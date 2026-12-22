package scorpion.stingerlab.sn

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import com.google.android.material.chip.Chip
import scorpion.stingerlab.sn.databinding.ItemGridModuleBinding
import scorpion.stingerlab.sn.databinding.ItemModuleBinding
import scorpion.stingerlab.sn.store.ModuleIcons

internal class ToggleTints(val track: ColorStateList?, val thumb: ColorStateList?, val outline: ColorStateList?)

internal class CardStyle(val cardColor: Int, val normalText: Int, val strongText: Int) {
    val dark = ColorUtils.calculateLuminance(cardColor) < 0.5

    fun autoScrim(luma: Float): Float {
        val badness = if (dark) luma else 1f - luma
        return if (dark) 0.6f + 0.3f * badness else 0.4f + 0.3f * badness
    }

    fun scrim(luma: Float, transparency: Float?): Float =
        transparency?.coerceAtLeast(BANNER_PCT_MIN_BLEND / 100f) ?: autoScrim(luma)

    fun ink(luma: Float, scrim: Float): Int {
        val cardLuma = (0.299f * Color.red(cardColor) + 0.587f * Color.green(cardColor) + 0.114f * Color.blue(cardColor)) / 255f
        val seen = luma * (1f - scrim) + cardLuma * scrim
        return if (seen < 0.5f) BANNER_INK_LIGHT else BANNER_INK_DARK
    }
}

internal data class CardState(
    val blend: Boolean,
    val transparency: Float?,
    val iconsOn: Boolean,
    val scheduled: String?,
    val bell: Boolean,
    val actionBlocked: Boolean,
    val webuiBlocked: Boolean,
    val favourite: Boolean,
    val console: Boolean = false,
    val side: Boolean = false,
    val stacked: Boolean = false,
)

internal fun ItemGridModuleBinding.bindGrid(item: MainActivity.Module, strongText: Int, favourite: Boolean, bell: Boolean, scheduled: Boolean) {
    name.text = item.name
    name.setTextColor(
        when {
            item.disabled || item.removing -> DANGER_RED
            item.pendingReboot -> PENDING_REBOOT_AMBER
            else -> strongText
        }
    )
    pin.isVisible = item.pinned
    this.favourite.isVisible = favourite
    this.bell.isVisible = bell
    this.scheduled.isVisible = scheduled
}

internal fun bindBlockable(button: ImageView, blocked: Boolean, icon: Int, offIcon: Int, tint: ColorStateList) {
    button.setImageResource(if (blocked) offIcon else icon)
    button.imageTintList = if (blocked) ColorStateList.valueOf(DANGER_RED) else tint
}

internal fun ItemModuleBinding.prepareCard(): List<TextView> {
    val inflater = LayoutInflater.from(root.context)
    val typeChips = CardType.entries.map { type ->
        (inflater.inflate(R.layout.item_tag_chip, chipsGroup, false) as Chip).apply {
            setText(type.label)
            setChipBackgroundColorResource(type.fill)
            setTextColor(context.getColor(type.ink))
            chipsGroup.addView(this, type.ordinal)
        }
    }
    val consumeTouch = View.OnTouchListener { _, _ -> true }
    listOf(
        sizeDateChip,
        tagReboot, statusRemoving, statusDisabled, statusHidden, statusUpdate
    ).plus(typeChips).forEach { it.setOnTouchListener(consumeTouch) }
    actionsRow.setOnTouchListener(consumeTouch)
    val scale = ChipScale.factor(root.context)
    if (scale > 1f) {
        typeChips.plus(listOf(tagReboot, statusUpdate)).forEach { ChipScale.applyTag(it, scale) }
        sizeDateChip.minimumHeight = (root.resources.getDimension(R.dimen.chip_meta_height) * scale).toInt()
        ChipScale.applyMetaText(size, scale)
        ChipScale.applyMetaText(date, scale)
        ChipScale.applyMetaText(scheduled, scale)
    }
    return listOf(name, author, version, versionCode, desc, size, date, scheduled)
}

internal fun ItemModuleBinding.bindCard(
    item: MainActivity.Module,
    style: CardStyle,
    state: CardState,
    texts: List<TextView>,
    defaults: ToggleTints,
) {
    val context = root.context
    name.text = item.name
    author.text = context.getString(R.string.author, item.author)
    version.text = context.getString(R.string.version, item.version)
    versionCode.text = context.getString(R.string.version_code, item.versionCode)
    versionCode.isVisible = item.versionCode.isNotEmpty()
    size.text = item.size
    val isScheduled = state.scheduled != null
    size.isVisible = !isScheduled && item.size.isNotEmpty()
    toggle.setOnCheckedChangeListener(null)
    toggle.isEnabled = true
    toggle.isChecked = !item.disabled
    tagReboot.isVisible = item.pendingReboot
    statusRemoving.isVisible = item.removing
    statusDisabled.isVisible = item.disabled
    statusHidden.isVisible = item.hidden
    statusUpdate.isVisible = item.updateAvailable
    bell.isVisible = state.bell
    date.setDates(item.date, item.dateShort)
    date.isVisible = !isScheduled && item.date.isNotEmpty()
    sizeDateDivider.isVisible = size.isVisible && date.isVisible
    scheduledIcon.isVisible = isScheduled
    scheduled.isVisible = isScheduled
    if (state.scheduled != null) scheduled.text = state.scheduled
    sizeDateChip.isVisible = size.isVisible || date.isVisible || isScheduled
    desc.text = item.desc
    val types = CardType.entries.filter { it.of(item) }
    CardType.entries.forEach { chipsGroup.getChildAt(it.ordinal).isVisible = !state.side && it in types }
    typeStrip.show(if (state.side) types else emptyList(), state.stacked, state.favourite)
    chipsScroll.isVisible = (0 until chipsGroup.childCount).any { chipsGroup.getChildAt(it).isVisible }
    chipsScroll.scrollTo(0, 0)
    val scrim = style.scrim(item.luma, state.transparency)
    banner.setImageBitmap(if (state.blend) null else item.banner)
    banner.alpha = 1f - (state.transparency ?: 0f)
    banner.isVisible = item.banner != null && !state.blend
    content.background = item.banner?.takeIf { state.blend }?.let {
        BannerBackdrop(it, ColorUtils.setAlphaComponent(style.cardColor, (scrim * 255).toInt()))
    }
    val ink = if (state.blend) style.ink(item.luma, scrim) else null
    val halo = if (ink == BANNER_INK_LIGHT) Color.BLACK else Color.WHITE
    val busy = state.blend && scrim < BUSY_SCRIM
    val text = ink ?: style.normalText
    val d = root.resources.density
    texts.forEach {
        it.setTextColor(if (it === name) ink ?: style.strongText else text)
        if (busy) it.setShadowLayer(4 * d, 0f, d, ColorUtils.setAlphaComponent(halo, 0xE6))
        else it.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
    }
    scheduledIcon.imageTintList = ColorStateList.valueOf(text)
    if (ink == null) {
        toggle.trackTintList = defaults.track
        toggle.thumbTintList = defaults.thumb
        toggle.trackDecorationTintList = defaults.outline
    } else {
        fun states(on: Int, off: Int) = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(on, off)
        )
        toggle.trackTintList = states(ink, ColorUtils.setAlphaComponent(halo, 0x99))
        toggle.thumbTintList = states(halo, ink)
        toggle.trackDecorationTintList = states(ink, ink)
    }
    sizeDateDivider.backgroundTintList = ink?.let { ColorStateList.valueOf(it) }
    sizeDateChip.background = if (ink == null) {
        ContextCompat.getDrawable(context, R.drawable.bg_size_date_chip)
    } else GradientDrawable().apply {
        cornerRadius = 8 * d
        setStroke(d.toInt().coerceAtLeast(1), ink)
        setColor(if (busy) ColorUtils.setAlphaComponent(halo, 0x66) else Color.TRANSPARENT)
    }
    val iconTint = ColorStateList.valueOf(ink ?: style.strongText)
    settings.imageTintList = iconTint
    icon.isVisible = state.iconsOn
    if (item.icon != null) icon.setImageBitmap(item.icon) else icon.setImageResource(ModuleIcons.placeholder(item.hasWebUI))
    action.isVisible = true
    bindBlockable(action, state.actionBlocked, R.drawable.ic_action_circle, R.drawable.ic_action_circle_off, iconTint)
    action.alpha = if (item.hasAction && !item.pendingReboot) 1f else 0.38f
    pin.isVisible = item.pinned
    bindBlockable(webui, state.webuiBlocked, R.drawable.ic_web, R.drawable.ic_web_off, iconTint)
    webui.alpha = if (item.hasWebUI && !item.pendingReboot) 1f else 0.38f
    favourite.isVisible = state.favourite
}
