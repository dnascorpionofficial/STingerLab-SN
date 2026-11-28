package scorpion.stingerlab.sn.store

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.R
import scorpion.stingerlab.sn.databinding.ActivityInstallBinding
import scorpion.stingerlab.sn.isNightMode
import scorpion.stingerlab.sn.reapplyTheme
import scorpion.stingerlab.sn.showToast
import java.io.File
import java.io.IOException

class InstallActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_SHA256 = "sha256"
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_URI = "uri"
        private const val EXTRA_TOKEN = "token"
        private const val EXTRA_ACTION = "action_id"
        private val MODULE_ID = Regex("[A-Za-z0-9._-]{1,128}")
        private val token = java.util.UUID.randomUUID().toString()
        private const val REBOOT_CMD = "svc power reboot || reboot"
        private val ANSI = Regex("\u001B\\[[0-9;]*[A-Za-z]")
        private val ERROR_WORDS = Regex("(?i)\\b(error|failed|failure|abort|cannot|denied)\\b|^!")

        fun fromUrl(context: Context, url: String, name: String, sha256: String = "", source: String = ""): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_SHA256, sha256)
                .putExtra(EXTRA_SOURCE, source)
                .putExtra(EXTRA_TOKEN, token)

        fun fromAction(context: Context, id: String, name: String): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_ACTION, id)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_TOKEN, token)

        fun fromUri(context: Context, uri: Uri): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_URI, uri.toString())
                .putExtra(EXTRA_TOKEN, token)
                .setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private enum class Phase { PREPARE, INSTALL, DONE }

    private lateinit var binding: ActivityInstallBinding
    private val plainLog = StringBuilder()
    private var night = false
    private var statusError = false

    @Volatile
    private var phase = Phase.PREPARE

    @Volatile
    private var cancelled = false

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
                    Phase.INSTALL -> showToast(this@InstallActivity, R.string.install_in_progress)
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        binding.btnClose.setOnClickListener { finish() }
        binding.btnCopy.setOnClickListener { copyLog() }
        binding.btnReboot.setOnClickListener {
            App.executor.execute { Shell.cmd(REBOOT_CMD).exec() }
        }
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
        val scrollY = old.logScroll.scrollY
        reapplyTheme()
        setupViews()
        binding.title.text = title
        binding.log.text = log
        binding.btnReboot.isVisible = rebootVisible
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
        if (!external && intent.getStringExtra(EXTRA_TOKEN) != token) {
            finish()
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
        val uri: Uri? = if (external) intent.data else intent.getStringExtra(EXTRA_URI)?.toUri()
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val sha = intent.getStringExtra(EXTRA_SHA256).orEmpty()
        binding.title.text = name.ifEmpty { getString(R.string.install_title) }
        setStatus(getString(R.string.install_preparing), busy = true)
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
            if (cancelled) return@execute
            val props = ModuleInstaller.readProps(zip)
            if (props == null) {
                zip.delete()
                fail(getString(R.string.install_not_module))
                return@execute
            }
            pendingId = props["id"].orEmpty()
            pendingSource = if (external) "" else intent.getStringExtra(EXTRA_SOURCE).orEmpty()
            val modName = props["name"].orEmpty().ifEmpty { name }
            runOnUiThread { if (modName.isNotEmpty()) binding.title.text = modName }
            if (external) {
                runOnUiThread { confirm(zip, modName, props["version"].orEmpty(), props["author"].orEmpty()) }
            } else {
                flash(zip)
            }
        }
    }

    private var pendingId = ""
    private var pendingSource = ""

    private class ChecksumMismatch : IOException()

    private fun downloadZip(url: String, expected: String): File {
        val zip = workFile()
        val sha = Http.download(url, zip, { cancelled }) { done, total ->
            if (total > 0) {
                val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                runOnUiThread {
                    binding.progress.isIndeterminate = false
                    binding.progress.setProgressCompat(pct, true)
                    binding.status.text = getString(R.string.install_downloading, pct)
                }
            }
        }
        if (expected.isNotEmpty() && !expected.equals(sha, ignoreCase = true)) {
            zip.delete()
            throw ChecksumMismatch()
        }
        return zip
    }

    private fun copyZip(uri: Uri): File {
        val zip = workFile()
        val input = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
        input.use { src -> zip.outputStream().use { dst -> src.copyTo(dst) } }
        return zip
    }

    private fun workFile(): File {
        val dir = File(cacheDir, "install")
        dir.mkdirs()
        dir.listFiles()?.forEach { if (it.isFile) it.delete() }
        return File(dir, "module.zip")
    }

    private fun confirm(zip: File, name: String, version: String, author: String) {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_STingerLabSN_ButtonDialog)
            .setTitle(getString(R.string.install_confirm_title, name.ifEmpty { zip.name }))
            .setMessage(getString(R.string.install_confirm_message, version.ifEmpty { "?" }, author.ifEmpty { "?" }))
            .setPositiveButton(R.string.install) { _, _ -> App.executor.execute { flash(zip) } }
            .setNegativeButton(R.string.action_cancel) { _, _ ->
                zip.delete()
                finish()
            }
            .setOnCancelListener {
                zip.delete()
                finish()
            }
            .show()
    }

    private fun flash(zip: File) {
        phase = Phase.INSTALL
        runOnUiThread {
            binding.progress.isIndeterminate = true
            setStatus(getString(R.string.install_running), busy = true)
        }
        if (!Shell.getShell().isRoot) {
            fail(getString(R.string.please_grant_root))
            return
        }
        val manager = ModuleInstaller.detect()
        if (manager == null) {
            fail(getString(R.string.install_no_manager))
            return
        }
        val command = ModuleInstaller.command(manager, zip.absolutePath)
        appendLog("# ${manager.type.label}")
        val out = object : CallbackList<String>() {
            override fun onAddElement(e: String) {
                appendLog(e)
            }
        }
        val result = Shell.cmd(command).to(out).exec()
        zip.delete()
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
        val out = object : CallbackList<String>() {
            override fun onAddElement(e: String) {
                appendLog(e)
            }
        }
        val result = Shell.cmd(ModuleInstaller.actionCommand(manager, id)).to(out).exec()
        runOnUiThread {
            phase = Phase.DONE
            if (result.isSuccess) {
                setStatus(getString(R.string.action_finished), busy = false)
            } else {
                setStatus(getString(R.string.action_failed, result.code), busy = false, error = true)
            }
        }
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

    private fun appendLog(raw: String) {
        val line = ANSI.replace(raw, "")
        runOnUiThread {
            plainLog.append(line).append('\n')
            val span = SpannableString(line + "\n")
            if (ERROR_WORDS.containsMatchIn(line)) {
                span.setSpan(ForegroundColorSpan(Color.parseColor("#E53935")), 0, span.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            binding.log.append(span)
            binding.logScroll.post { binding.logScroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun copyLog() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("log", plainLog.toString()))
        showToast(this, R.string.log_copied)
    }
}
