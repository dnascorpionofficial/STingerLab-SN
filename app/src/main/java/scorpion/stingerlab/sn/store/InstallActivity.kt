package scorpion.stingerlab.sn.store

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.format.Formatter
import android.graphics.Typeface
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.nio.FileSystemManager
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.FileSystemService
import scorpion.stingerlab.sn.PREFS_SETTINGS
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.BuildConfig
import scorpion.stingerlab.sn.deviceModel
import scorpion.stingerlab.sn.exportText
import scorpion.stingerlab.sn.managerVersion
import scorpion.stingerlab.sn.fitSystemBars
import scorpion.stingerlab.sn.databinding.ActivityInstallBinding
import scorpion.stingerlab.sn.isNightMode
import scorpion.stingerlab.sn.reapplyTheme
import scorpion.stingerlab.sn.MessageType
import scorpion.stingerlab.sn.showMessage
import scorpion.stingerlab.sn.commitSchedule
import scorpion.stingerlab.sn.showScheduleDialog
import java.io.File
import java.io.IOException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.TimeUnit

class InstallActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_SHA256 = "sha256"
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_ORIGIN = "origin"
        private const val EXTRA_TOKEN = "token"
        private const val EXTRA_ACTION = "action_id"
        private const val EXTRA_PATHS = "paths"
        private const val EXTRA_LOG = "scheduled_log"
        private const val EXTRA_FAILED = "scheduled_failed"
        private const val EXTRA_PROMPT = "scheduled_prompt"
        private const val CHECK_TIMEOUT_S = 8L
        private const val DOWNLOAD_ATTEMPTS = 2
        private const val RETRY_DELAY_MS = 500L
        private val MODULE_ID = Regex("[A-Za-z0-9._-]{1,128}")
        private val token = java.util.UUID.randomUUID().toString()
        private val ANSI = Regex("\u001B\\[[0-9;]*[A-Za-z]")
        private val UNSAFE_NAME = Regex("[\\\\/:*?\"<>|\\s]+")
        private val UNZIP_LINE = Regex("^(Archive: |\\s+(inflating|creating|extracting|linking): )")
        private val ERROR_WORDS = Regex("(?i)\\b(error|failed|failure|abort|cannot|denied)\\b|^!")

        fun fromUrl(context: Context, url: String, name: String, sha256: String = "", source: String = "", origin: TaskOrigin = TaskOrigin.STORE): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_SHA256, sha256)
                .putExtra(EXTRA_SOURCE, source)
                .putExtra(EXTRA_ORIGIN, origin.name)
                .putExtra(EXTRA_TOKEN, token)

        fun fromAction(context: Context, id: String, name: String): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_ACTION, id)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_TOKEN, token)

        fun fromPaths(context: Context, paths: ArrayList<String>): Intent =
            Intent(context, InstallActivity::class.java)
                .putStringArrayListExtra(EXTRA_PATHS, paths)
                .putExtra(EXTRA_TOKEN, token)

        fun fromLog(context: Context, failed: Boolean, rebootPrompt: Boolean): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_LOG, true)
                .putExtra(EXTRA_FAILED, failed)
                .putExtra(EXTRA_PROMPT, rebootPrompt)
    }

    private enum class Phase { PREPARE, INSTALL, DONE }

    private enum class LogStyle { NORMAL, HEADER, SUBTLE, SUCCESS, ERROR }

    private lateinit var binding: ActivityInstallBinding
    private val fullLog = StringBuilder()
    private val sink = object : CallbackList<String>() {
        override fun onAddElement(e: String) {
            appendLog(e)
        }
    }
    private var saveJob: java.util.concurrent.Future<*>? = null
    private var night = false
    private var counter: ForegroundColorSpan? = null
    private var statusError = false
    private var following = true
    private var autoScrolling = false

    @Volatile
    private var phase = Phase.PREPARE

    @Volatile
    private var cancelled = false

    @Volatile
    private var abortRequested = false

    @Volatile
    private var currentName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        night = isNightMode()
        setupViews()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (phase) {
                    Phase.PREPARE -> {
                        cancelled = true
                        finish()
                    }
                    Phase.INSTALL -> showMessage(R.string.install_in_progress, MessageType.WARNING)
                    Phase.DONE -> finish()
                }
            }
        })
        if (savedInstanceState != null) {
            finish()
            return
        }
        begin()
    }

    private fun setupViews() {
        binding = ActivityInstallBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        binding.btnClose.setOnClickListener { finish() }
        binding.btnExport.setOnClickListener { exportLog() }
        binding.btnAbort.setOnClickListener { requestAbort() }
        binding.btnInstall.setOnClickListener { startInstall() }
        binding.btnSchedule.setOnClickListener {
            downloaded?.let { zip -> showScheduleDialog(listOf(TaskKind.INSTALL)) { _, at, reboot -> scheduleZip(zip, at, reboot) } }
        }
        binding.btnReboot.setOnClickListener {
            App.executor.execute { ModuleInstaller.reboot() }
        }
        val tolerance = (48 * resources.displayMetrics.density).toInt()
        binding.logScroll.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { v, _, scrollY, _, _ ->
                if (autoScrolling) return@OnScrollChangeListener
                val content = v.getChildAt(0) ?: return@OnScrollChangeListener
                following = content.height - v.height - scrollY <= tolerance
            }
        )
        val stickToEnd = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (following) scrollLogToEnd()
        }
        binding.log.addOnLayoutChangeListener(stickToEnd)
        binding.logScroll.addOnLayoutChangeListener(stickToEnd)
    }

    private fun scrollLogToEnd() {
        val scroll = binding.logScroll
        val content = scroll.getChildAt(0) ?: return
        val target = (content.height - scroll.height).coerceAtLeast(0)
        if (scroll.scrollY == target) return
        autoScrolling = true
        scroll.scrollTo(0, target)
        autoScrolling = false
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val nowNight = isNightMode()
        if (nowNight == night) return
        night = nowNight
        val old = binding
        val title = old.title.text
        val status = old.status.text
        val log = SpannableString(old.log.text)
        val indeterminate = old.progress.isIndeterminate
        val progress = old.progress.progress
        val progressVisible = old.progress.isVisible
        val rebootVisible = old.btnReboot.isVisible
        val installVisible = old.btnInstall.isVisible
        val fileVisible = old.fileCard.isVisible
        val fileName = old.fileName.text
        val fileSub = old.fileSub.text
        val abortVisible = old.btnAbort.isVisible
        val abortEnabled = old.btnAbort.isEnabled
        val abortText = old.btnAbort.text
        val scrollY = old.logScroll.scrollY
        reapplyTheme()
        setupViews()
        binding.title.text = title
        binding.log.setText(log, TextView.BufferType.SPANNABLE)
        binding.btnReboot.isVisible = rebootVisible
        binding.btnInstall.isVisible = installVisible
        binding.btnSchedule.isVisible = installVisible
        binding.fileCard.isVisible = fileVisible
        binding.fileName.text = fileName
        binding.fileSub.text = fileSub
        binding.btnAbort.isVisible = abortVisible
        binding.btnAbort.isEnabled = abortEnabled
        binding.btnAbort.text = abortText
        binding.progress.isVisible = progressVisible
        if (indeterminate) binding.progress.isIndeterminate = true
        else {
            binding.progress.isIndeterminate = false
            binding.progress.setProgressCompat(progress, false)
        }
        setStatus(status.toString(), busy = progressVisible, error = statusError)
        binding.logScroll.post { binding.logScroll.scrollTo(0, scrollY) }
    }

    private fun begin() {
        val external = intent.action == Intent.ACTION_VIEW
        if (!external && intent.getBooleanExtra(EXTRA_LOG, false)) {
            showScheduledLog()
            return
        }
        if (!external && intent.getStringExtra(EXTRA_TOKEN) != token) {
            finish()
            return
        }
        val paths = if (external) null else intent.getStringArrayListExtra(EXTRA_PATHS)
        if (!paths.isNullOrEmpty()) {
            beginQueue(paths)
            return
        }
        val actionId = if (external) null else intent.getStringExtra(EXTRA_ACTION)
        if (actionId != null) {
            if (!MODULE_ID.matches(actionId)) {
                finish()
                return
            }
            binding.title.text = intent.getStringExtra(EXTRA_NAME).orEmpty().ifEmpty { actionId }
            setStatus(getString(R.string.action_running), busy = true)
            phase = Phase.INSTALL
            App.executor.execute { runAction(actionId) }
            return
        }
        val url = if (external) null else intent.getStringExtra(EXTRA_URL)
        val uri: Uri? = if (external) intent.data else null
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val sha = intent.getStringExtra(EXTRA_SHA256).orEmpty()
        binding.title.text = name.ifEmpty { getString(R.string.install_title) }
        setStatus(getString(R.string.install_preparing), busy = true)
        if (url != null) {
            val fileName = RepoParser.fileName(url).replace('/', '_').let { if (it.endsWith(".zip", true)) it else "$it.zip" }
            saved = "${ModuleInstaller.DOWNLOAD_DIR}/$fileName"
            binding.fileCard.isVisible = true
            binding.fileName.text = fileName
            binding.fileSub.text = ModuleInstaller.DOWNLOAD_FOLDER
        }
        App.executor.execute {
            val zip: File = try {
                when {
                    url != null -> downloadZip(url, sha)
                    uri != null -> copyZip(uri)
                    else -> {
                        fail(getString(R.string.install_no_source))
                        return@execute
                    }
                }
            } catch (e: DownloadCancelled) {
                return@execute
            } catch (e: ChecksumMismatch) {
                fail(getString(R.string.install_checksum_mismatch))
                return@execute
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                fail(if (url != null) getString(R.string.download_failed, msg) else getString(R.string.install_copy_failed, msg))
                return@execute
            }
            if (cancelled) {
                cleanup(zip, dropSaved = false)
                return@execute
            }
            val props = ModuleInstaller.readProps(zip)
            if (props == null) {
                cleanup(zip)
                fail(getString(R.string.install_not_module))
                return@execute
            }
            pendingProps = props
            pendingSource = if (external) "" else intent.getStringExtra(EXTRA_SOURCE).orEmpty()
            pendingOrigin = if (external) TaskOrigin.FILE else TaskOrigin.of(intent.getStringExtra(EXTRA_ORIGIN))
            val modName = props["name"].orEmpty().ifEmpty { name }
            runOnUiThread { if (modName.isNotEmpty()) binding.title.text = modName }
            if (external) {
                runOnUiThread { confirm(zip, modName, props["version"].orEmpty(), props["author"].orEmpty()) }
            } else {
                runOnUiThread { offerInstall(zip) }
            }
        }
    }

    private var pendingProps = emptyMap<String, String>()
    private val pendingId get() = pendingProps["id"].orEmpty()
    private var pendingSource = ""
    private var pendingOrigin: TaskOrigin? = null
    private var saved = ""
    private val prefs by lazy { getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE) }
    private val savedKey get() = "dl_$saved"
    private var downloaded: File? = null

    private class ChecksumMismatch : IOException()

    private fun downloadZip(url: String, expected: String): File {
        val zip = workFile(File(saved).name)
        if (expected.isNotEmpty() && prefs.getString(savedKey, null).equals(expected, ignoreCase = true)) {
            runOnUiThread { binding.status.text = getString(R.string.install_checking) }
            if (restoreSaved(expected, zip)) {
                appendLog(saved, LogStyle.SUBTLE)
                return zip
            }
            prefs.edit().remove(savedKey).apply()
        }
        val sha = Http.retrying(DOWNLOAD_ATTEMPTS, RETRY_DELAY_MS) {
            Http.download(url, zip, { cancelled }) { done, total ->
                if (done == 0L) appendLog(listOfNotNull(URL(url).host, total.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(this, it) }).joinToString(" \u00b7 "), LogStyle.SUBTLE)
                runOnUiThread {
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                        binding.progress.isIndeterminate = false
                        binding.progress.setProgressCompat(pct, true)
                        binding.status.text = getString(R.string.install_downloading, pct)
                    } else {
                        binding.status.text = getString(R.string.install_downloading_size, Formatter.formatShortFileSize(this, done))
                    }
                }
            }
        }
        appendLog("SHA-256 ${sha.take(16)}${if (expected.isNotEmpty()) " \u2713" else ""}", LogStyle.SUBTLE)
        if (expected.isNotEmpty() && !expected.equals(sha, ignoreCase = true)) {
            cleanup(zip)
            throw ChecksumMismatch()
        }
        saveJob = App.executor.submit(Runnable {
            if (ModuleInstaller.copy(zip.path, saved)) {
                prefs.edit().putString(savedKey, sha).apply()
                MediaScannerConnection.scanFile(this, arrayOf(saved), null, null)
            }
        })
        return zip
    }

    private fun restoreSaved(expected: String, zip: File): Boolean {
        val temp = File(zip.path + ".cached")
        val check = App.executor.submit(Callable { ModuleInstaller.restore(saved, expected, temp.path) })
        return try {
            check.get(CHECK_TIMEOUT_S, TimeUnit.SECONDS) && temp.renameTo(zip)
        } catch (e: Exception) {
            false
        }
    }

    private fun offerInstall(zip: File) {
        if (isFinishing || isDestroyed) return
        downloaded = zip
        setStatus(getString(R.string.install_downloaded), busy = false)
        binding.fileSub.text = listOf(Formatter.formatShortFileSize(this, zip.length()), ModuleInstaller.DOWNLOAD_FOLDER).joinToString(" \u00b7 ")
        binding.btnInstall.isVisible = true
        binding.btnSchedule.isVisible = true
    }

    private fun cleanup(zip: File, dropSaved: Boolean = true) {
        val job = saveJob
        App.executor.execute {
            job?.runCatching { get() }
            zip.parentFile?.deleteRecursively()
            if (dropSaved && saved.isNotEmpty()) {
                ModuleInstaller.remove(saved)
                prefs.edit().remove(savedKey).apply()
            }
        }
    }

    override fun onDestroy() {
        downloaded?.let { cleanup(it, dropSaved = false) }
        super.onDestroy()
    }

    private fun startInstall() {
        val zip = downloaded ?: return
        downloaded = null
        binding.btnInstall.isVisible = false
        binding.btnSchedule.isVisible = false
        App.executor.execute { flash(zip) }
    }

    private fun displayName(uri: Uri): String =
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            .orEmpty().replace('/', '_').ifEmpty { "module.zip" }

    private fun copyZip(uri: Uri): File {
        val zip = workFile(displayName(uri))
        val input = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
        input.use { src -> zip.outputStream().use { dst -> src.copyTo(dst) } }
        return zip
    }

    private fun workFile(name: String): File {
        val attempt = File(File(cacheDir, "install"), System.nanoTime().toString())
        attempt.mkdirs()
        return File(attempt, name)
    }

    private fun confirm(zip: File, name: String, version: String, author: String) {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(getString(R.string.install_confirm_title, name.ifEmpty { zip.name }))
            .setMessage(getString(R.string.install_confirm_message, version.ifEmpty { "?" }, author.ifEmpty { "?" }))
            .setPositiveButton(R.string.install) { _, _ -> App.executor.execute { flash(zip) } }
            .setNeutralButton(R.string.schedule) { _, _ ->
                val retry = { confirm(zip, name, version, author) }
                showScheduleDialog(listOf(TaskKind.INSTALL), onDismiss = retry) { _, at, reboot ->
                    scheduleZip(zip, at, reboot, retry)
                }
            }
            .setNegativeButton(R.string.action_cancel) { _, _ ->
                cleanup(zip)
                finish()
            }
            .setOnCancelListener {
                cleanup(zip)
                finish()
            }
            .show()
    }

    private fun scheduleZip(zip: File, at: Long, reboot: Boolean, retry: (() -> Unit)? = null) {
        val staged = File(ScheduledTasks.newStagingDir(), zip.name)
        App.executor.execute {
            val error = runCatching { zip.copyTo(staged, overwrite = true) }.exceptionOrNull()
            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    staged.parentFile?.deleteRecursively()
                    return@runOnUiThread
                }
                if (error != null) {
                    staged.parentFile?.deleteRecursively()
                    showMessage(getString(R.string.install_copy_failed, error.message.orEmpty()), MessageType.ERROR)
                    retry?.invoke()
                    return@runOnUiThread
                }
                val target = TaskTarget(pendingId, binding.title.text.toString(), staged.path, pendingSource, pendingOrigin)
                commitSchedule(TaskKind.INSTALL, at, reboot, listOf(target)) { done ->
                    if (!done) {
                        staged.parentFile?.deleteRecursively()
                        retry?.invoke()
                        return@commitSchedule
                    }
                    downloaded = null
                    cleanup(zip, dropSaved = false)
                    finish()
                }
            }
        }
    }

    private fun showScheduledLog() {
        phase = Phase.DONE
        binding.title.setText(R.string.schedule_log_title)
        val failed = intent.getBooleanExtra(EXTRA_FAILED, false)
        setStatus(getString(if (failed) R.string.schedule_result_failed else R.string.schedule_result_ok), busy = false, error = failed)
        binding.btnReboot.isVisible = intent.getBooleanExtra(EXTRA_PROMPT, false)
        App.executor.execute {
            runCatching { ScheduledTasks.logFile.readLines() }.getOrDefault(emptyList()).forEach {
                when {
                    it.startsWith(ScheduledTasks.TRACE) -> trace(it.removePrefix(ScheduledTasks.TRACE))
                    it.startsWith("# ") -> appendLog(it.removePrefix("# "), LogStyle.HEADER)
                    it.startsWith("\u2713") -> appendLog(it, LogStyle.SUCCESS)
                    it.startsWith("\u2717") -> appendLog(it, LogStyle.ERROR)
                    else -> appendLog(it)
                }
            }
        }
    }

    private fun requireManager(): ManagerInfo? {
        if (!Shell.getShell().isRoot) {
            fail(getString(R.string.please_grant_root))
            return null
        }
        val manager = ModuleInstaller.detect()
        if (manager == null) fail(getString(R.string.install_no_manager))
        return manager
    }

    private fun flash(zip: File) {
        phase = Phase.INSTALL
        runOnUiThread {
            binding.progress.isIndeterminate = true
            setStatus(getString(R.string.install_running), busy = true)
        }
        val manager = requireManager() ?: return
        appendLog("# ${manager.type.label}")
        val result = execLogged(ModuleInstaller.command(manager, zip.absolutePath), ModuleInstaller.describe(zip, pendingProps))
        cleanup(zip)
        LabState.modulesChanged = true
        runOnUiThread {
            phase = Phase.DONE
            if (result.isSuccess) {
                if (pendingId.isNotEmpty()) ModuleSource.remember(pendingId, pendingSource)
                setStatus(getString(R.string.install_success), busy = false)
                binding.btnReboot.isVisible = true
            } else {
                setStatus(getString(R.string.install_failed, result.code), busy = false, error = true)
            }
        }
    }

    private fun beginQueue(paths: List<String>) {
        phase = Phase.INSTALL
        val bulk = paths.size > 1
        binding.title.text = getString(if (bulk) R.string.bulk_install_title else R.string.install_title)
        setStatus(getString(R.string.install_preparing), busy = true)
        binding.btnAbort.isVisible = bulk
        App.executor.execute { runQueue(paths) }
    }

    private fun requestAbort() {
        if (abortRequested || phase != Phase.INSTALL) return
        abortRequested = true
        binding.btnAbort.isEnabled = false
        binding.btnAbort.setText(R.string.bulk_aborting_btn)
        setStatus(getString(R.string.bulk_aborting, currentName), busy = true)
    }

    private fun awaitFs(): FileSystemManager? {
        var result: FileSystemManager? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        val listener = object : FileSystemService.Listener {
            override fun onServiceAvailable(fs: FileSystemManager) {
                result = fs
                latch.countDown()
            }

            override fun onLaunchFailed() {
                latch.countDown()
            }
        }
        runOnUiThread { FileSystemService.start(listener) }
        latch.await(15, java.util.concurrent.TimeUnit.SECONDS)
        FileSystemService.removeListener(listener)
        return result
    }

    private fun runQueue(paths: List<String>) {
        val manager = requireManager() ?: return
        val fs = awaitFs()
        if (fs == null) {
            fail(getString(R.string.please_grant_root))
            return
        }
        val total = paths.size
        var installed = 0
        var failed = 0
        var skipped = 0
        var lastCode = 0
        val bulk = total > 1
        appendLog("# ${manager.type.label}", LogStyle.SUBTLE)
        for ((index, path) in paths.withIndex()) {
            val fileName = path.substringAfterLast('/')
            if (abortRequested) {
                skipped++
                appendLog("\u2013 " + getString(R.string.bulk_skipped, fileName), LogStyle.SUBTLE)
                continue
            }
            currentName = fileName
            runOnUiThread {
                if (!abortRequested) {
                    setStatus(
                        if (bulk) getString(R.string.bulk_progress, index + 1, total, fileName) else getString(R.string.install_running),
                        busy = true
                    )
                }
            }
            val zip = try {
                workFile(fileName).also { dest ->
                    fs.getFile(path).newInputStream().use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
                }
            } catch (e: Exception) {
                if (bulk) logHeader(index, total, fileName)
                appendLog("\u2717 " + getString(R.string.install_copy_failed, e.message.orEmpty()), LogStyle.ERROR)
                failed++
                continue
            }
            val props = ModuleInstaller.readProps(zip)
            if (props == null) {
                cleanup(zip)
                if (bulk) logHeader(index, total, fileName)
                appendLog("\u2717 " + getString(R.string.install_not_module), LogStyle.ERROR)
                failed++
                continue
            }
            val modName = props["name"].orEmpty().ifEmpty { fileName }
            currentName = modName
            runOnUiThread {
                if (!bulk) binding.title.text = modName
                if (abortRequested) setStatus(getString(R.string.bulk_aborting, modName), busy = true)
            }
            if (bulk) {
                logHeader(index, total, modName)
                val meta = listOfNotNull(
                    fileName,
                    props["version"]?.takeIf { it.isNotEmpty() },
                    props["author"]?.takeIf { it.isNotEmpty() }
                ).joinToString(" \u00b7 ")
                appendLog(meta, LogStyle.SUBTLE)
                appendLog("")
            }
            val result = execLogged(ModuleInstaller.command(manager, zip.absolutePath), ModuleInstaller.describe(zip, props))
            cleanup(zip)
            LabState.modulesChanged = true
            lastCode = result.code
            if (result.isSuccess) {
                installed++
                props["id"].orEmpty().takeIf { it.isNotEmpty() }?.let { ModuleSource.remember(it, "") }
                if (bulk) {
                    appendLog("")
                    appendLog("\u2713 " + getString(R.string.bulk_result_ok), LogStyle.SUCCESS)
                }
            } else {
                failed++
                appendLog("")
                appendLog("\u2717 " + getString(R.string.install_failed, result.code), LogStyle.ERROR)
            }
        }
        if (bulk) {
            appendLog("")
            appendLog("\u2500".repeat(32), LogStyle.SUBTLE)
            appendLog(getString(R.string.bulk_log_summary), LogStyle.HEADER)
            appendLog("\u2713 " + getString(R.string.bulk_log_installed, installed), if (installed > 0) LogStyle.SUCCESS else LogStyle.SUBTLE)
            appendLog("\u2717 " + getString(R.string.bulk_log_failed, failed), if (failed > 0) LogStyle.ERROR else LogStyle.SUBTLE)
            if (skipped > 0) appendLog("\u2013 " + getString(R.string.bulk_log_skipped, skipped), LogStyle.SUBTLE)
        }
        val rebootHint = if (installed > 0) " " + getString(R.string.bulk_reboot_hint) else ""
        runOnUiThread {
            phase = Phase.DONE
            binding.btnAbort.isVisible = false
            when {
                total == 1 && installed == 1 -> setStatus(getString(R.string.install_success), busy = false)
                total == 1 -> setStatus(
                    if (lastCode != 0) getString(R.string.install_failed, lastCode) else getString(R.string.install_not_module),
                    busy = false, error = true
                )
                skipped > 0 -> setStatus(getString(R.string.bulk_summary_aborted, installed, failed, skipped) + rebootHint, busy = false, error = failed > 0)
                else -> setStatus(getString(R.string.bulk_summary_done, installed, failed) + rebootHint, busy = false, error = failed > 0)
            }
            binding.btnReboot.isVisible = installed > 0
        }
    }

    private fun runAction(id: String) {
        if (!Shell.getShell().isRoot) {
            fail(getString(R.string.please_grant_root))
            return
        }
        if (PendingReboot.isPending(id)) {
            fail(getString(R.string.reboot_required_action_message))
            runOnUiThread { binding.btnReboot.isVisible = true }
            return
        }
        val manager = ModuleInstaller.detect()
        val result = execLogged(ModuleInstaller.actionCommand(manager, id), ModuleInstaller.describeInstalled(id))
        runOnUiThread {
            phase = Phase.DONE
            if (result.isSuccess) {
                setStatus(getString(R.string.action_finished), busy = false)
            } else {
                setStatus(getString(R.string.action_failed, result.code), busy = false, error = true)
            }
        }
    }

    private fun execLogged(command: String, info: String? = null): Shell.Result =
        ModuleInstaller.traced(command, info, ::trace) { Shell.cmd(command).to(sink).exec() }

    private fun trace(text: String) {
        runOnUiThread { fullLog.appendLine(text) }
    }

    private fun fail(message: String) {
        runOnUiThread {
            phase = Phase.DONE
            setStatus(message, busy = false, error = true)
        }
    }

    private fun setStatus(text: String, busy: Boolean, error: Boolean = false) {
        statusError = error
        binding.status.text = text
        binding.status.setTextColor(
            if (error) Color.parseColor("#E53935")
            else com.google.android.material.color.MaterialColors.getColor(
                binding.status, com.google.android.material.R.attr.colorOnSurfaceVariant
            )
        )
        binding.progress.isVisible = busy
    }

    private fun logHeader(index: Int, total: Int, title: String) {
        appendLog("")
        appendLog("\u2500".repeat(32), LogStyle.SUBTLE)
        appendLog("[${index + 1}/$total]  $title", LogStyle.HEADER)
    }

    private fun appendLog(raw: String, style: LogStyle = LogStyle.NORMAL) {
        val line = ANSI.replace(raw, "")
        runOnUiThread {
            fullLog.appendLine(line)
            if (UNZIP_LINE.containsMatchIn(line)) return@runOnUiThread
            val span = SpannableString(line + "\n")
            val end = span.length
            fun color(c: Int) = span.setSpan(ForegroundColorSpan(c), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            fun bold() = span.setSpan(StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val green = Color.parseColor("#43A047")
            val red = Color.parseColor("#E53935")
            fun mark(c: Int) {
                val old = counter ?: return
                val text = binding.log.text as Spannable
                counter = ForegroundColorSpan(c).also { text.setSpan(it, text.getSpanStart(old), text.getSpanEnd(old), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                text.removeSpan(old)
            }
            when (style) {
                LogStyle.NORMAL -> if (ERROR_WORDS.containsMatchIn(line)) color(red)
                LogStyle.HEADER -> {
                    color(com.google.android.material.color.MaterialColors.getColor(binding.log, android.R.attr.colorPrimary))
                    bold()
                    span.setSpan(RelativeSizeSpan(1.25f), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    counter = if (line.startsWith("[")) {
                        ForegroundColorSpan(green).also { span.setSpan(it, 0, line.indexOf(']') + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                    } else {
                        null
                    }
                }
                LogStyle.SUBTLE -> color(com.google.android.material.color.MaterialColors.getColor(binding.log, com.google.android.material.R.attr.colorOnSurfaceVariant))
                LogStyle.SUCCESS -> {
                    color(green)
                    bold()
                    mark(green)
                }
                LogStyle.ERROR -> {
                    color(red)
                    bold()
                    mark(red)
                }
            }
            binding.log.append(span)
        }
    }

    private fun exportLog() {
        val title = binding.title.text.toString()
        val body = "Name: $title\nStatus: ${binding.status.text}\n\n$fullLog"
        val kind = if (intent.action != Intent.ACTION_VIEW && intent.hasExtra(EXTRA_ACTION)) "action" else "install"
        val name = "$kind-log_${title.replace(UNSAFE_NAME, "-").take(60)}_" +
            "${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ENGLISH).format(Date())}.log"
        App.executor.execute {
            val manager = if (Shell.getShell().isRoot) ModuleInstaller.detect() else null
            val header = "STingerLab-SN ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                "$deviceModel, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                manager?.let { "${it.type.label} ${managerVersion(it).orEmpty()}\n" }.orEmpty()
            val saved = exportText(name, header + body)
            runOnUiThread {
                if (saved) showMessage(getString(R.string.log_exported, "${ModuleInstaller.DOWNLOAD_FOLDER}/$name"), MessageType.SUCCESS)
                else showMessage(R.string.file_save_failed, MessageType.ERROR)
            }
        }
    }
}
