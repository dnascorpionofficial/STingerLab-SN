package scorpion.stingerlab.sn

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import scorpion.stingerlab.sn.store.InstalledModule
import scorpion.stingerlab.sn.store.Repo
import scorpion.stingerlab.sn.store.RepoParser
import scorpion.stingerlab.sn.store.RepoStore
import scorpion.stingerlab.sn.store.ScheduledTask
import scorpion.stingerlab.sn.store.StoreModule
import scorpion.stingerlab.sn.store.TaskKind
import scorpion.stingerlab.sn.store.TaskOrigin
import scorpion.stingerlab.sn.store.TaskTarget

internal class SharedModule(val module: MainActivity.Module, val state: CardState, val store: StoreModule?) {
    fun installed() = InstalledModule(
        id = module.id,
        name = module.name,
        author = module.author,
        description = module.desc,
        version = module.version,
        versionCode = module.versionCode.toLongOrNull() ?: 0L,
        updateJson = "",
        disabled = module.disabled,
        removing = module.removing,
        pendingReboot = module.pendingReboot,
        hasWebUI = module.hasWebUI,
    )
}

internal class SharedApp(
    val device: String,
    val theme: Int,
    val options: Map<String, Boolean>,
    val sorts: Map<String, String>,
    val repos: List<Repo>,
    val modules: List<SharedModule>,
    val tasks: List<ScheduledTask>,
    val status: List<StatusSection>,
)

internal fun AppCompatActivity.followSharedTheme(savedInstanceState: Bundle?) {
    val theme = AppShare.current?.theme ?: return
    if (savedInstanceState == null) delegate.localNightMode = nightMode(theme)
}

internal object AppShare {
    private const val NAME_PREFIX = "STingerLab-SN"
    private const val EXTENSION = ".json"
    private const val VERSION = 2
    private const val MAX_BYTES = 32 * 1024 * 1024
    private const val MAX_IMAGE_SIDE = 2048
    private const val BANNER_WIDTH = 720
    private const val MAX_MODULES = 200
    private const val MAX_REPOS = 50
    private const val MAX_SECTIONS = 20
    private const val MAX_ROWS = 500
    private const val MAX_SHORT = 200
    private const val MAX_LONG = 2000
    private val ID = Regex("[A-Za-z0-9._-]{1,128}")

    @Volatile
    var current: SharedApp? = null

    fun capture(
        prefs: SharedPreferences,
        repos: List<Repo>,
        modules: List<SharedModule>,
        tasks: List<ScheduledTask>,
        status: List<StatusSection>,
    ) = SharedApp(
        device = deviceModel,
        theme = themeMode(prefs),
        options = optionDefaults.mapValues { (key, default) -> prefs.getBoolean(key, default) },
        sorts = prefs.all.mapNotNull { (key, value) -> if (key.startsWith(KEY_SORT) && value is String) key to value else null }.toMap(),
        repos = repos,
        modules = modules,
        tasks = tasks,
        status = status,
    )

    fun write(context: Context, app: SharedApp): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val model = app.device.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-')
        val stamp = SimpleDateFormat("dd-MMM-yyyy.HH-mm-ss", Locale.ENGLISH).format(Date())
        return File(dir, "$NAME_PREFIX.$model.$stamp$EXTENSION").also { it.writeText(encode(app)) }
    }

    private fun hasShareName(context: Context, uri: Uri): Boolean {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        return name != null && name.startsWith(NAME_PREFIX) && name.endsWith(EXTENSION, ignoreCase = true)
    }

    fun read(context: Context, uri: Uri): SharedApp? = try {
        if (!hasShareName(context, uri)) null else context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_BYTES) return@use null
                out.write(buffer, 0, n)
            }
            decode(String(out.toByteArray(), Charsets.UTF_8))
        }
    } catch (e: Exception) {
        null
    }

    private fun encode(app: SharedApp): String = JSONObject()
        .put("v", VERSION)
        .put("device", app.device)
        .put("theme", app.theme)
        .put("options", JSONObject(app.options))
        .put("sorts", JSONObject(app.sorts))
        .put("repos", JSONArray().also { list ->
            app.repos.forEach {
                list.put(JSONObject().put("url", it.url).put("name", it.name).put("enabled", it.enabled).put("builtin", it.builtin))
            }
        })
        .put("modules", JSONArray().also { list -> app.modules.forEach { list.put(encode(it)) } })
        .put("tasks", JSONArray().also { list -> app.tasks.forEach { list.put(encode(it)) } })
        .put("status", JSONArray().also { list -> app.status.forEach { list.put(encode(it)) } })
        .toString()

    private fun encode(task: ScheduledTask) = JSONObject()
        .put("id", task.id).put("kind", task.kind.name).put("at", task.at).put("reboot", task.reboot)
        .put("targets", JSONArray().also { list ->
            task.targets.forEach { list.put(JSONObject().put("id", it.id).put("name", it.name).put("origin", it.origin?.name.orEmpty())) }
        })

    private fun encode(section: StatusSection) = JSONObject()
        .put("title", section.title).put("numbered", section.numbered)
        .put("rows", JSONArray().also { list -> section.rows.forEach { list.put(JSONObject().put("label", it.label).put("value", it.value)) } })

    private fun encode(shared: SharedModule): JSONObject {
        val item = shared.module
        val state = shared.state
        val o = JSONObject()
            .put("id", item.id).put("name", item.name).put("author", item.author).put("desc", item.desc)
            .put("version", item.version).put("versionCode", item.versionCode)
            .put("size", item.size).put("date", item.date).put("dateShort", item.dateShort)
            .put("modified", item.modified).put("sizeKb", item.sizeKb)
            .put("luma", item.luma.toDouble())
            .put("disabled", item.disabled).put("pinned", item.pinned).put("hidden", item.hidden)
            .put("updateAvailable", item.updateAvailable).put("removing", item.removing)
            .put("pendingReboot", item.pendingReboot)
            .put("hasWebUI", item.hasWebUI).put("hasAction", item.hasAction)
            .put("zygiskImpl", item.zygiskImpl).put("zygiskBased", item.zygiskBased)
            .put("metaImpl", item.metaImpl).put("metaBased", item.metaBased)
            .put("systemMod", item.systemMod).put("scriptMod", item.scriptMod)
            .put("hostsMod", item.hostsMod).put("susfsMod", item.susfsMod)
            .put("blend", state.blend).put("iconsOn", state.iconsOn).put("bell", state.bell)
            .put("actionBlocked", state.actionBlocked).put("webuiBlocked", state.webuiBlocked)
            .put("favourite", state.favourite).put("console", state.console)
        state.transparency?.let { o.put("transparency", it.toDouble()) }
        state.scheduled?.let { o.put("scheduled", it) }
        shared.store?.let { o.put("store", it.copy(versions = listOfNotNull(it.latest)).toJson()) }
        pack(item.banner, BANNER_WIDTH)?.let { o.put("banner", it) }
        pack(item.icon, MAX_IMAGE_SIDE)?.let { o.put("icon", it) }
        return o
    }

    private fun decode(text: String): SharedApp? = try {
        val o = JSONObject(text)
        if (o.getInt("v") != VERSION) null else {
            val options = o.getJSONObject("options")
            val sorts = o.getJSONObject("sorts")
            val modules = o.getJSONArray("modules")
            SharedApp(
                device = o.optString("device").take(MAX_SHORT),
                theme = o.getInt("theme").takeIf { it in THEME_SYSTEM..THEME_LIGHT } ?: THEME_SYSTEM,
                options = optionDefaults.mapValues { (key, default) -> options.optBoolean(key, default) },
                sorts = sorts.keys().asSequence()
                    .filter { it.startsWith(KEY_SORT) && it.length <= MAX_SHORT }
                    .associateWith { sorts.optString(it).take(MAX_SHORT) },
                repos = decodeRepos(o.getJSONArray("repos")),
                modules = (0 until minOf(modules.length(), MAX_MODULES)).mapNotNull { decodeModule(modules.getJSONObject(it)) },
                tasks = o.getJSONArray("tasks").let { list ->
                    (0 until minOf(list.length(), MAX_MODULES)).mapNotNull { decodeTask(list.getJSONObject(it)) }
                },
                status = o.getJSONArray("status").let { list ->
                    (0 until minOf(list.length(), MAX_SECTIONS)).map { decodeSection(list.getJSONObject(it)) }
                },
            )
        }
    } catch (e: Exception) {
        null
    }

    private fun decodeTask(o: JSONObject): ScheduledTask? {
        val kind = TaskKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return null
        val list = o.getJSONArray("targets")
        val targets = (0 until minOf(list.length(), MAX_MODULES)).map {
            val t = list.getJSONObject(it)
            TaskTarget(t.optString("id").take(MAX_SHORT), t.getString("name").take(MAX_SHORT), origin = TaskOrigin.of(t.optString("origin")))
        }
        return if (targets.isEmpty()) null else ScheduledTask(o.optInt("id"), kind, o.optLong("at"), o.optBoolean("reboot"), targets)
    }

    private fun decodeSection(o: JSONObject): StatusSection {
        val list = o.getJSONArray("rows")
        return StatusSection(
            o.getString("title").take(MAX_SHORT),
            (0 until minOf(list.length(), MAX_ROWS)).map {
                val r = list.getJSONObject(it)
                StatusRow(r.getString("label").take(MAX_SHORT), r.getString("value").take(MAX_LONG))
            },
            o.optBoolean("numbered"),
        )
    }

    private fun decodeRepos(list: JSONArray): List<Repo> = (0 until minOf(list.length(), MAX_REPOS)).mapNotNull { i ->
        val o = list.optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url").take(MAX_LONG)
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) null else Repo(
            url = url,
            name = o.optString("name").take(MAX_SHORT).ifEmpty { RepoStore.hostOf(url) },
            enabled = o.optBoolean("enabled", true),
            builtin = o.optBoolean("builtin"),
        )
    }

    private fun decodeModule(o: JSONObject): SharedModule? {
        val id = o.getString("id")
        if (!ID.matches(id)) return null
        return SharedModule(
            MainActivity.Module(
                name = o.getString("name").take(MAX_SHORT),
                id = id,
                desc = o.optString("desc").take(MAX_LONG),
                author = o.optString("author").take(MAX_SHORT),
                version = o.optString("version").take(MAX_SHORT),
                banner = unpack(o.optString("banner")),
                icon = unpack(o.optString("icon")),
                size = o.optString("size").take(MAX_SHORT),
                date = o.optString("date").take(MAX_SHORT),
                disabled = o.optBoolean("disabled"),
                pinned = o.optBoolean("pinned"),
                hidden = o.optBoolean("hidden"),
                versionCode = o.optString("versionCode").take(MAX_SHORT),
                updateAvailable = o.optBoolean("updateAvailable"),
                luma = o.optDouble("luma", 0.5).toFloat().coerceIn(0f, 1f),
                hasWebUI = o.optBoolean("hasWebUI"),
                removing = o.optBoolean("removing"),
                hasAction = o.optBoolean("hasAction"),
                zygiskImpl = o.optBoolean("zygiskImpl"),
                zygiskBased = o.optBoolean("zygiskBased"),
                metaImpl = o.optBoolean("metaImpl"),
                metaBased = o.optBoolean("metaBased"),
                systemMod = o.optBoolean("systemMod"),
                scriptMod = o.optBoolean("scriptMod"),
                hostsMod = o.optBoolean("hostsMod"),
                susfsMod = o.optBoolean("susfsMod"),
                dateShort = o.optString("dateShort").take(MAX_SHORT),
                modified = o.optLong("modified"),
                sizeKb = o.optLong("sizeKb"),
                pendingReboot = o.optBoolean("pendingReboot"),
            ),
            CardState(
                blend = o.optBoolean("blend"),
                transparency = if (o.has("transparency")) o.optDouble("transparency").toFloat().coerceIn(0f, 1f) else null,
                iconsOn = o.optBoolean("iconsOn", true),
                scheduled = o.optString("scheduled").take(MAX_SHORT).ifEmpty { null },
                bell = o.optBoolean("bell"),
                actionBlocked = o.optBoolean("actionBlocked"),
                webuiBlocked = o.optBoolean("webuiBlocked"),
                favourite = o.optBoolean("favourite"),
                console = o.optBoolean("console"),
            ),
            o.optJSONObject("store")?.let { RepoParser.module(it, "", "") }?.offline(),
        )
    }

    private fun StoreModule.offline() = copy(icon = "", versions = versions.map { it.copy(changelogUrl = "") })

    private fun pack(bitmap: Bitmap?, maxWidth: Int): String? {
        val soft = bitmap?.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val scaled = if (soft.width > maxWidth) {
            Bitmap.createScaledBitmap(soft, maxWidth, (soft.height * maxWidth.toLong() / soft.width).toInt().coerceAtLeast(1), true)
        } else soft
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun unpack(text: String): Bitmap? {
        if (text.isEmpty()) return null
        val bytes = try {
            Base64.decode(text, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..MAX_IMAGE_SIDE || bounds.outHeight !in 1..MAX_IMAGE_SIDE) return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
}
