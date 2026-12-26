package scorpion.stingerlab.sn.store

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Outline
import android.os.Bundle
import android.text.format.Formatter
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.view.ViewOutlineProvider
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isVisible
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONObject
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.ChangelogHtml
import scorpion.stingerlab.sn.KEY_HIDDEN
import scorpion.stingerlab.sn.KEY_OPT_ICONS
import scorpion.stingerlab.sn.AppShare
import scorpion.stingerlab.sn.ModuleUpdateChecker
import scorpion.stingerlab.sn.PREFS_SETTINGS
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.UpdateNotifier
import scorpion.stingerlab.sn.fitSystemBars
import scorpion.stingerlab.sn.SharedModule
import scorpion.stingerlab.sn.followSharedTheme
import scorpion.stingerlab.sn.scheduleLabel
import scorpion.stingerlab.sn.setBackButton
import scorpion.stingerlab.sn.changelogWebView
import scorpion.stingerlab.sn.databinding.ActivityModuleDetailBinding
import scorpion.stingerlab.sn.databinding.ItemDetailPackageBinding
import scorpion.stingerlab.sn.databinding.ItemDetailRowBinding
import scorpion.stingerlab.sn.loadChangelog
import scorpion.stingerlab.sn.showConfirmDialog
import scorpion.stingerlab.sn.MessageType
import scorpion.stingerlab.sn.showMessage

class ModuleDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_STORE = "store"
        const val EXTRA_SHARED = "shared"
        private const val MAX_CHANGELOG = 256 * 1024
        private val ID = Regex("[A-Za-z0-9._-]{1,128}")
    }

    private lateinit var binding: ActivityModuleDetailBinding
    private lateinit var id: String
    private var installed: InstalledModule? = null
    private var store: StoreModule? = null
    private var moduleIcon: Bitmap? = null
    private var selected: StoreVersion? = null
    private var started = false
    private var installedLoaded = false
    private var watching = false
    private var sharedModule: SharedModule? = null
    private var packagesOpen = false
    private val changelogs = HashMap<String, String>()
    private var changelogWeb: WebView? = null
    private var shownChangelog: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        watching = intent.getBooleanExtra(EXTRA_SHARED, false)
        val moduleId = intent.getStringExtra(EXTRA_ID).orEmpty()
        val shared = if (watching) AppShare.current?.modules?.firstOrNull { it.module.id == moduleId } else null
        if (!ID.matches(moduleId) || watching && shared == null) {
            finish()
            return
        }
        if (watching) followSharedTheme(savedInstanceState)
        enableEdgeToEdge()
        id = moduleId
        sharedModule = shared
        installed = shared?.installed()
        installedLoaded = watching
        moduleIcon = shared?.module?.icon
        binding = ActivityModuleDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        binding.icon.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        binding.icon.clipToOutline = true
        binding.toolbar.title = if (shared != null) getString(R.string.shared_by, AppShare.current?.device.orEmpty()) else getString(R.string.module_details)
        binding.toolbar.setBackButton(this)

        store = shared?.store ?: try {
            intent.getStringExtra(EXTRA_STORE)?.let { RepoParser.module(JSONObject(it), "", "") }
        } catch (e: Exception) {
            null
        }
        selected = store?.latest
        render()
        reload()
        started = true
    }

    override fun onResume() {
        super.onResume()
        if (started) reload()
    }

    private fun reload() {
        if (watching) return
        App.executor.execute {
            val inst = try {
                InstalledModules.read().firstOrNull { it.key == InstalledModules.key(id) }
            } catch (e: Throwable) {
                null
            }
            val icon = if (inst != null) ModuleIcons.load(inst.id) else null
            var st = store ?: RepoStore.cachedModule(id) { inst == null || ModuleSource.matches(inst, it) }
            if (st == null && inst != null && inst.updateJson.startsWith("http", true)) {
                val v = ModuleUpdateChecker.latest(inst.updateJson)
                if (v != null) {
                    st = StoreModule(inst.id, inst.name, inst.author, inst.description, versions = listOf(v))
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                installed = inst
                installedLoaded = true
                moduleIcon = icon
                store = st
                if (selected == null || st?.versions?.none { it.versionCode == selected?.versionCode } == true) {
                    selected = st?.latest
                }
                render()
            }
        }
    }

    private fun render() {
        val st = store
        val inst = installed?.takeIf { watching || st == null || ModuleSource.matches(it, st) }
        val latest = st?.latest
        val update = inst != null && latest != null && latest.versionCode > inst.versionCode
        val downgrade = inst != null && latest != null && inst.versionCode > latest.versionCode

        binding.loading.isVisible = !installedLoaded
        binding.name.text = st?.name ?: inst?.name ?: id
        binding.author.text = (st?.author?.takeIf { it.isNotEmpty() } ?: inst?.author).orEmpty()
        binding.author.isVisible = binding.author.text.isNotEmpty()
        val desc = (st?.description?.takeIf { it.isNotEmpty() } ?: inst?.description).orEmpty()
        binding.desc.text = desc
        binding.desc.isVisible = desc.isNotEmpty()
        val iconsOn = sharedModule?.state?.iconsOn ?: getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).getBoolean(KEY_OPT_ICONS, true)
        binding.icon.isVisible = iconsOn
        val localIcon = moduleIcon
        if (!iconsOn) {
            binding.icon.tag = null
        } else if (localIcon != null) {
            binding.icon.tag = null
            binding.icon.setImageBitmap(localIcon)
        } else {
            IconLoader.load(
                binding.icon,
                st?.icon.orEmpty(),
                ModuleIcons.placeholder(inst?.hasWebUI ?: st?.webui ?: false)
            )
        }

        binding.badgeInstalled.isVisible = inst != null && !update
        binding.badgeReboot.isVisible = inst?.pendingReboot == true
        val scheduled = if (watching) sharedModule?.state?.scheduled else ScheduledTasks.taskFor(inst?.id ?: id)?.let { scheduleLabel(it) }
        binding.badgeScheduled.isVisible = scheduled != null
        if (scheduled != null) binding.badgeScheduled.text = scheduled
        binding.badgeUpdate.isVisible = update
        binding.badgeRemoving.isVisible = inst?.removing == true
        binding.badgeDisabled.isVisible = inst?.disabled == true
        binding.badgeHidden.isVisible = inst != null && (
            sharedModule?.module?.hidden
                ?: (inst.id in getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).getStringSet(KEY_HIDDEN, emptySet()).orEmpty())
            )

        val menu = binding.toolbar.menu
        menu.clear()
        if (st != null && !watching && installedLoaded) {
            val key = InstalledModules.key(id)
            val on = UpdateNotifier.on(key)
            val follow = installed == null
            val label = when {
                follow && on -> R.string.notify_releases_stop
                follow -> R.string.notify_releases
                on -> R.string.notify_updates_stop
                else -> R.string.notify_updates
            }
            menu.add(label)
                .setIcon(if (on) R.drawable.ic_notifications else R.drawable.ic_notifications_off)
                .setIconTintList(
                    ColorStateList.valueOf(
                        MaterialColors.getColor(binding.toolbar, if (on) androidx.appcompat.R.attr.colorPrimary else androidx.appcompat.R.attr.colorControlNormal)
                    )
                )
                .setOnMenuItemClickListener {
                    UpdateNotifier.toggle(
                        this, key, st.name.ifEmpty { inst?.name ?: id }, st.author.ifEmpty { inst?.author.orEmpty() },
                        inst?.updateJson ?: st.updateJson, inst?.versionCode ?: latest?.versionCode ?: 0L, !follow
                    )
                    val message = when {
                        UpdateNotifier.on(key) -> if (follow) R.string.notify_releases_enabled else R.string.notify_enabled
                        else -> if (follow) R.string.notify_releases_disabled else R.string.notify_disabled
                    }
                    showMessage(message, MessageType.SUCCESS)
                    render()
                    true
                }
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }

        binding.btnPrimary.isVisible = latest != null
        binding.btnPrimary.isEnabled = true
        latest?.choices?.firstOrNull()?.let { a -> App.executor.execute { Http.warm(a.url) } }
        if (latest != null) {
            binding.btnPrimary.setText(
                when {
                    inst == null -> R.string.install
                    update -> R.string.update_module
                    downgrade -> R.string.downgrade
                    else -> R.string.reinstall
                }
            )
            binding.btnPrimary.setOnClickListener {
                val name = st.name.ifEmpty { null } ?: inst?.name ?: id
                val installedVersion = inst?.version.orEmpty()
                val other = installed?.takeIf { inst == null }
                when {
                    other != null -> {
                        val unknown = getString(R.string.replace_fork_unknown_author)
                        showConfirmDialog(
                            getString(R.string.replace_fork_title),
                            getString(
                                R.string.replace_fork_message,
                                name, st.author.ifEmpty { unknown },
                                other.name, other.author.ifEmpty { unknown }
                            )
                        ) { install(latest) }
                    }
                    inst == null || update -> install(latest)
                    downgrade -> showConfirmDialog(
                        getString(R.string.downgrade),
                        getString(R.string.downgrade_confirm_message, name, installedVersion, latest.version)
                    ) { install(latest) }
                    else -> showConfirmDialog(
                        getString(R.string.reinstall),
                        getString(R.string.reinstall_confirm_message, name, latest.version)
                    ) { install(latest) }
                }
            }
        }
        binding.btnUninstall.isVisible = inst != null
        binding.buttonsRow.isVisible = !watching && installedLoaded && (latest != null || inst != null)

        binding.infoGroup.removeAllViews()
        if (inst != null) {
            row(R.string.detail_installed_version, "${inst.version} (${inst.versionCode})")
            if (inst.pendingReboot) row(R.string.badge_reboot_required, getString(R.string.reboot_required_detail))
        } else if (installedLoaded) {
            row(R.string.detail_installed_version, getString(R.string.detail_not_installed))
        }
        if (latest != null) {
            val version = listOfNotNull(
                "${latest.version} (${latest.versionCode})",
                getString(R.string.badge_prerelease).takeIf { latest.prerelease },
                getString(R.string.badge_archived).takeIf { st.archived },
            ).joinToString(" \u00b7 ")
            val packages = latest.choices
            if (packages.size == 1) {
                row(R.string.detail_latest_version, version)
            } else {
                val header = row(R.string.detail_latest_version, "$version\n${getString(R.string.detail_packages, packages.size)}")
                val items = packages.map { packageRow(it) }
                fun sync() {
                    val arrow = if (packagesOpen) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down
                    header.value.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, arrow, 0)
                    items.forEach { it.isVisible = packagesOpen }
                }
                header.root.setOnClickListener {
                    packagesOpen = !packagesOpen
                    sync()
                }
                sync()
            }
        }
        st?.license?.takeIf { it.isNotEmpty() }?.let { row(R.string.detail_license, it) }
        st?.category?.takeIf { it.isNotEmpty() }?.let { row(R.string.detail_category, it) }
        st?.repoName?.takeIf { it.isNotEmpty() }?.let { row(R.string.detail_repository, it) }
        val homepage = st?.homepage.orEmpty()
        binding.btnHomepage.isVisible = homepage.isNotEmpty()
        binding.btnHomepage.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, homepage.toUri()))
            } catch (e: ActivityNotFoundException) {
            }
        }

        binding.changelogSection.isVisible = !watching || st != null
        showChangelog()

        binding.btnUninstall.setText(if (inst?.removing == true) R.string.uninstall_cancel else R.string.uninstall_module)
        binding.btnUninstall.setOnClickListener {
            if (inst == null) return@setOnClickListener
            if (inst.removing) {
                App.executor.execute {
                    val ok = ModuleInstaller.setMarker(inst.id, ModuleInstaller.REMOVE, false)
                    runOnUiThread {
                        if (ok) showMessage(R.string.uninstall_cancelled, MessageType.SUCCESS)
                        LabState.modulesChanged = true
                        reload()
                    }
                }
            } else {
                MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
                    .setTitle(R.string.uninstall_module)
                    .setMessage(if (inst.pendingReboot) R.string.uninstall_pending_module_message else R.string.uninstall_module_message)
                    .setPositiveButton(R.string.yes) { _, _ ->
                        App.executor.execute {
                            val ok = ModuleInstaller.setMarker(inst.id, ModuleInstaller.REMOVE, true)
                            runOnUiThread {
                                LabState.modulesChanged = true
                                reload()
                                if (ok && !isFinishing && !isDestroyed) {
                                    showConfirmDialog(
                                        getString(R.string.reboot_to_uninstall),
                                        getString(R.string.reboot_to_uninstall_module_message),
                                        R.drawable.ic_reboot,
                                        cancelText = R.string.update_later
                                    ) {
                                        App.executor.execute { ModuleInstaller.reboot() }
                                    }
                                }
                            }
                        }
                    }
                    .setNegativeButton(R.string.no, null)
                    .show()
            }
        }
    }

    private fun row(label: Int, value: String, onClick: (() -> Unit)? = null): ItemDetailRowBinding {
        val r = ItemDetailRowBinding.inflate(layoutInflater, binding.infoGroup, false)
        r.label.setText(label)
        r.value.text = value
        if (onClick != null) r.root.setOnClickListener { onClick() } else r.root.isClickable = false
        binding.infoGroup.addView(r.root)
        return r
    }

    private fun packageRow(asset: StoreAsset): View {
        val r = ItemDetailPackageBinding.inflate(layoutInflater, binding.infoGroup, false)
        r.name.text = asset.name
        r.size.isVisible = asset.size > 0
        r.size.text = Formatter.formatShortFileSize(this, asset.size)
        binding.infoGroup.addView(r.root)
        return r.root
    }

    private fun install(v: StoreVersion) {
        AssetPicker.pick(this, v) { asset ->
            binding.btnPrimary.isEnabled = false
            startActivity(
                InstallActivity.fromUrl(
                    this, asset.url, store?.name ?: installed?.name ?: id, asset.sha256,
                    store?.let { ModuleSource.fingerprint(it) }.orEmpty()
                )
            )
        }
    }

    private fun changelogMessage(text: String) {
        binding.changelogHost.isVisible = false
        binding.changelog.text = text
        binding.changelog.isVisible = true
        shownChangelog = null
    }

    private fun changelogMarkdown(markdown: String) {
        binding.changelog.isVisible = false
        binding.changelogHost.isVisible = true
        val repo = store?.homepage.orEmpty()
        val key = repo + "\u0000" + markdown
        if (shownChangelog == key) return
        shownChangelog = key
        val web = changelogWeb ?: changelogWebView(this, ViewGroup.LayoutParams.WRAP_CONTENT, false).also {
            changelogWeb = it
            binding.changelogHost.addView(it)
        }
        App.executor.execute {
            val html = ChangelogHtml.fromMarkdown(markdown, repo)
            runOnUiThread {
                if (isFinishing || isDestroyed || shownChangelog != key) return@runOnUiThread
                web.loadChangelog(html)
            }
        }
    }

    private fun showChangelog() {
        val v = selected
        binding.changelogVersion.text = v?.let {
            if (it.prerelease) it.version + " \u00b7 " + getString(R.string.badge_prerelease) else it.version
        }.orEmpty()
        binding.changelogVersion.isVisible = v != null
        if (v == null) {
            changelogMessage(getString(R.string.detail_no_changelog))
            return
        }
        if (v.changelog.isNotEmpty()) {
            changelogMarkdown(v.changelog)
            return
        }
        val url = v.changelogUrl
        if (url.isEmpty()) {
            changelogMessage(getString(R.string.detail_no_changelog))
            return
        }
        val cached = changelogs[url]
        if (cached != null) {
            if (cached.isEmpty()) changelogMessage(getString(R.string.detail_no_changelog)) else changelogMarkdown(cached)
            return
        }
        changelogMessage(getString(R.string.detail_loading_changelog))
        App.executor.execute {
            val text = try {
                Http.text(url, MAX_CHANGELOG, 10000).takeUnless { it.trimStart().startsWith("<", true) && it.contains("<html", true) }.orEmpty()
            } catch (e: Exception) {
                ""
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                changelogs[url] = text
                if (selected?.changelogUrl == url) showChangelog()
            }
        }
    }

    override fun onDestroy() {
        changelogWeb?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        changelogWeb = null
        super.onDestroy()
    }
}
