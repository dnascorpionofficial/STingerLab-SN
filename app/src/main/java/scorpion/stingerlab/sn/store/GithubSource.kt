package scorpion.stingerlab.sn.store

import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.R
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

object GithubSource {
    private val RE = Regex("^https://github\\.com/([^/]+)/([^/]+?)(?:\\.git)?/?$", RegexOption.IGNORE_CASE)

    fun matches(url: String) = RE.matches(url)

    fun rawIndex(url: String): String {
        val (o, r) = RE.matchEntire(url)!!.destructured
        return "https://raw.githubusercontent.com/$o/$r/HEAD/modules.json"
    }

    private fun props(url: String): Map<String, String> = try {
        Http.text(url, 64 * 1024).lineSequence().mapNotNull { l ->
            val i = l.indexOf('=')
            if (i <= 0) null else l.substring(0, i).trim() to l.substring(i + 1).trim()
        }.toMap()
    } catch (e: Exception) {
        emptyMap()
    }

    private fun release(owner: String, repo: String, tag: String? = null) = JSONObject(
        try {
            Http.text("https://api.github.com/repos/$owner/$repo/releases/${if (tag == null) "latest" else "tags/$tag"}")
        } catch (e: Exception) {
            throw if (e.message == "HTTP 404") IllegalArgumentException(App.instance.getString(R.string.repo_no_release)) else e
        }
    )

    fun releaseZipUrl(owner: String, repo: String, tag: String? = null): String {
        val assets = release(owner, repo, tag).optJSONArray("assets") ?: JSONArray()
        return (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".zip", true) }
            .minByOrNull { it.optString("name").contains("debug", true) }
            ?.optString("browser_download_url")
            ?: throw IllegalArgumentException(App.instance.getString(R.string.repo_no_zip))
    }

    fun indexJson(url: String): String {
        val (owner, repo) = RE.matchEntire(url)!!.destructured
        val rel = release(owner, repo)
        val tag = rel.optString("tag_name")
        val assets = rel.optJSONArray("assets") ?: JSONArray()
        val zip = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".zip", true) }
            ?: throw IllegalArgumentException(App.instance.getString(R.string.repo_no_zip))
        val raw = "https://raw.githubusercontent.com/$owner/$repo"
        val p = props("$raw/$tag/module.prop").ifEmpty { props("$raw/HEAD/module.prop") }
        val digest = zip.optString("digest")
        val zips = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".zip", true) }
        val assetList = JSONArray()
        zips.forEach { a ->
            val d = a.optString("digest")
            assetList.put(
                JSONObject()
                    .put("name", a.optString("name"))
                    .put("zipUrl", a.optString("browser_download_url"))
                    .put("size", a.optLong("size", 0L))
                    .put("sha256", if (d.startsWith("sha256:")) d.removePrefix("sha256:") else "")
            )
        }
        val version = JSONObject()
            .put("assets", assetList)
            .put("version", p["version"].orEmpty().ifEmpty { tag })
            .put("versionCode", p["versionCode"]?.toLongOrNull() ?: 0L)
            .put("zipUrl", zip.optString("browser_download_url"))
            .put("changelog", rel.optString("body"))
            .put("changelogUrl", rel.optString("html_url"))
            .put("size", zip.optLong("size", 0L))
            .put("sha256", if (digest.startsWith("sha256:")) digest.removePrefix("sha256:") else "")
            .put("timestamp", runCatching { Instant.parse(rel.optString("published_at")).toEpochMilli() }.getOrDefault(0L))
        val module = JSONObject()
            .put("id", p["id"].orEmpty().ifEmpty { repo })
            .put("name", p["name"].orEmpty().ifEmpty { repo })
            .put("author", p["author"].orEmpty().ifEmpty { owner })
            .put("description", p["description"].orEmpty())
            .put("homepage", "https://github.com/$owner/$repo")
            .put("updateJson", p["updateJson"].orEmpty())
            .put("versions", JSONArray().put(version))
        return JSONObject().put("name", "$owner/$repo").put("modules", JSONArray().put(module)).toString()
    }
}
