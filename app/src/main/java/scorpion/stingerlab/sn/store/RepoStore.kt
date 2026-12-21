package scorpion.stingerlab.sn.store

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.PREFS_SETTINGS
import scorpion.stingerlab.sn.R
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Callable

object RepoStore {
    private const val KEY_REPOS = "store_repos"

    const val STORE_RAW = "https://raw.githubusercontent.com/dnascorpionofficial/STingerLab-SN-Store/main"
    const val DEFAULT_URL = "$STORE_RAW/modules/modules.json"
    const val DEFAULT_NAME = "STingerLab-SN Store"

    private val DEFAULT_ALIASES = setOf(
        DEFAULT_URL,
        "https://raw.githubusercontent.com/dnascorpionofficial/STingerLab-SN-Store/HEAD/modules/modules.json",
        "https://github.com/dnascorpionofficial/STingerLab-SN-Store",
        "https://github.com/dnascorpionofficial/STingerLab-SN-Store.git",
        "https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json",
    ).map { it.lowercase() }.toSet()

    fun isDefault(url: String): Boolean = url.trim().trimEnd('/').lowercase() in DEFAULT_ALIASES

    class Loaded(val name: String, val modules: List<StoreModule>, val cached: Boolean)
    class Catalog(val modules: List<StoreModule>, val failed: Int, val cached: Boolean)

    private val prefs get() = App.instance.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)

    fun hostOf(url: String): String = try {
        URL(url).host.ifEmpty { url }
    } catch (e: Exception) {
        url
    }

    fun label(url: String): String = try {
        val u = URL(url)
        val seg = u.path.split('/').filter { it.isNotEmpty() }
        val github = u.host.equals("github.com", true) || u.host.equals("raw.githubusercontent.com", true)
        if (github && seg.size >= 2) "github.com/${seg[0]}/${seg[1]}" else u.host + u.path
    } catch (e: Exception) {
        url
    }

    private fun stored(): List<Repo> {
        val raw = prefs.getString(KEY_REPOS, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            val list = ArrayList<Repo>()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val url = o.optString("url")
                if (url.isEmpty()) continue
                list.add(Repo(url, o.optString("name").ifEmpty { hostOf(url) }, o.optBoolean("enabled", true)))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun repos(): List<Repo> {
        val saved = stored()
        val enabled = saved.firstOrNull { isDefault(it.url) }?.enabled ?: true
        return listOf(Repo(DEFAULT_URL, DEFAULT_NAME, enabled, builtin = true)) + saved.filter { !isDefault(it.url) }
    }

    private fun save(list: List<Repo>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("url", it.url).put("name", it.name).put("enabled", it.enabled)) }
        prefs.edit { putString(KEY_REPOS, a.toString()) }
    }

    fun add(url: String, name: String): Boolean {
        if (isDefault(url)) return false
        val list = repos()
        if (list.any { it.url == url }) return false
        save(list + Repo(url, name))
        return true
    }

    fun remove(url: String) {
        if (isDefault(url)) return
        save(repos().filter { it.url != url })
        cacheFile(url).delete()
    }

    fun setEnabled(url: String, enabled: Boolean) {
        save(repos().map { if (it.url == url) it.copy(enabled = enabled) else it })
    }

    fun normalize(input: String): String {
        var u = input.trim()
        if (u.isEmpty()) return ""
        if (!u.contains("://")) u = "https://$u"
        val url = try {
            URL(u)
        } catch (e: Exception) {
            return ""
        }
        if (url.protocol != "https" && url.protocol != "http") return ""
        if (url.host.equals("github.com", true)) {
            val seg = url.path.split('/').filter { it.isNotEmpty() }
            if (seg.size == 2) return "https://github.com/${seg[0]}/${seg[1].removeSuffix(".git")}"
            if (seg.size >= 5 && seg[2] == "blob") {
                return "https://raw.githubusercontent.com/${seg[0]}/${seg[1]}/${seg[3]}/${seg.drop(4).joinToString("/")}"
            }
        }
        return u
    }

    class Added(val url: String, val name: String, val count: Int, val existing: String = "")

    private fun fetch(url: String): String =
        if (GithubSource.matches(url)) GithubSource.indexJson(url) else Http.text(url)

    private fun resolve(url: String): String {
        if (!GithubSource.matches(url)) return url
        val index = GithubSource.rawIndex(url)
        return try {
            Http.text(index)
            index
        } catch (e: Exception) {
            url
        }
    }

    fun validate(input: String): Added {
        val url = resolve(input)
        val parsed = RepoParser.parse(fetch(url), url, hostOf(url))
        if (parsed.modules.isEmpty()) throw IllegalArgumentException(App.instance.getString(R.string.repo_no_modules))
        val known = cachedCatalog().values.flatten()
        val dup = parsed.modules.filter { m -> known.any { ModuleSource.sameModule(m, it) } }
        val existing = if (dup.size == parsed.modules.size) dup.first().name else ""
        return Added(url, parsed.name, parsed.modules.size, existing)
    }

    private fun cacheFile(url: String): File {
        val h = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(App.instance.filesDir, "repos"), "$h.json")
    }

    private fun load(repo: Repo): Loaded {
        val file = cacheFile(repo.url)
        try {
            val text = fetch(repo.url)
            val parsed = RepoParser.parse(text, repo.url, repo.name)
            file.parentFile?.mkdirs()
            file.writeText(text)
            return Loaded(parsed.name, resolveVersions(parsed.modules), false)
        } catch (e: Exception) {
            if (file.isFile) {
                try {
                    val parsed = RepoParser.parse(file.readText(), repo.url, repo.name)
                    return Loaded(parsed.name, parsed.modules, true)
                } catch (ignored: Exception) {
                }
            }
            throw e
        }
    }

    private fun resolveVersions(mods: List<StoreModule>): List<StoreModule> {
        val pending = mods.filter { it.versions.isEmpty() && it.updateJson.isNotEmpty() }
        if (pending.isEmpty()) return mods
        val futures = pending.associateWith { m ->
            App.executor.submit(Callable { scorpion.stingerlab.sn.ModuleUpdateChecker.latest(m.updateJson) })
        }
        return mods.map { m ->
            val f = futures[m] ?: return@map m
            val v = try {
                f.get()
            } catch (e: Exception) {
                null
            }
            if (v == null) m else m.copy(versions = listOf(v))
        }
    }

    private fun merge(lists: List<List<StoreModule>>): List<StoreModule> {
        val byKey = LinkedHashMap<String, StoreModule>()
        for (modules in lists) {
            for (m in modules) {
                val key = m.id + "|" + ModuleSource.fingerprint(m)
                val cur = byKey[key]
                if (cur == null || (m.latest?.versionCode ?: 0L) > (cur.latest?.versionCode ?: 0L)) byKey[key] = m
            }
        }
        return byKey.values.sortedBy { it.sortName }
    }

    fun loadAll(): Catalog {
        val tasks = repos().filter { it.enabled }.map { r -> r to App.executor.submit(Callable { load(r) }) }
        val lists = ArrayList<List<StoreModule>>()
        var failed = 0
        var cached = false
        for ((_, task) in tasks) {
            val loaded = try {
                task.get()
            } catch (e: Exception) {
                failed++
                continue
            }
            if (loaded.cached) cached = true
            lists.add(loaded.modules)
        }
        return Catalog(merge(lists), failed, cached)
    }

    fun cachedAll(): List<StoreModule>? {
        val lists = repos().filter { it.enabled }.mapNotNull { r ->
            val f = cacheFile(r.url)
            if (!f.isFile) return@mapNotNull null
            try {
                RepoParser.parse(f.readText(), r.url, r.name).modules
            } catch (e: Exception) {
                null
            }
        }
        return if (lists.isEmpty()) null else merge(lists)
    }

    fun cachedModule(id: String, accept: (StoreModule) -> Boolean = { true }): StoreModule? {
        var best: StoreModule? = null
        for (r in repos()) {
            val f = cacheFile(r.url)
            if (!f.isFile) continue
            val m = try {
                RepoParser.parse(f.readText(), r.url, r.name).modules.firstOrNull { it.id == id && accept(it) }
            } catch (e: Exception) {
                null
            } ?: continue
            if (best == null || (m.latest?.versionCode ?: 0L) > (best.latest?.versionCode ?: 0L)) best = m
        }
        return best
    }

    fun cachedCatalog(): Map<String, List<StoreModule>> {
        val out = HashMap<String, MutableList<StoreModule>>()
        for (r in repos()) {
            val f = cacheFile(r.url)
            if (!f.isFile) continue
            val mods = try {
                RepoParser.parse(f.readText(), r.url, r.name).modules
            } catch (e: Exception) {
                continue
            }
            for (m in mods) out.getOrPut(m.id) { ArrayList() }.add(m)
        }
        return out
    }
}
