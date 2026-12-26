package scorpion.stingerlab.sn.store

import org.json.JSONArray
import org.json.JSONObject
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.R
import java.net.URL

object RepoParser {
    class Parsed(val name: String, val modules: List<StoreModule>)

    private val ID = Regex("[A-Za-z0-9._-]{1,128}")

    private fun str(o: JSONObject, key: String): String =
        if (o.isNull(key)) "" else o.optString(key).trim()

    fun resolve(base: String, ref: String): String {
        val r = ref.trim()
        if (r.isEmpty()) return ""
        val full = try {
            URL(URL(base), r).toString()
        } catch (e: Exception) {
            r
        }
        return if (full.startsWith("http://", true) || full.startsWith("https://", true)) full else ""
    }

    fun fileName(url: String): String {
        val raw = url.substringBefore('#').substringBefore('?').trimEnd('/').substringAfterLast('/')
        return try {
            java.net.URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
        } catch (e: Exception) {
            raw
        }.ifEmpty { url }
    }

    fun parse(text: String, base: String, fallbackName: String): Parsed {
        val body = text.trim().removePrefix("\uFEFF")
        val name: String
        val arr: JSONArray
        if (body.startsWith("[")) {
            name = fallbackName
            arr = JSONArray(body)
        } else {
            val o = JSONObject(body)
            name = str(o, "name").ifEmpty { fallbackName }
            arr = o.optJSONArray("modules") ?: throw IllegalArgumentException(App.instance.getString(R.string.repo_no_modules))
        }
        val out = ArrayList<StoreModule>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            module(m, base, name)?.let { out.add(it) }
        }
        return Parsed(name, out)
    }

    fun module(o: JSONObject, base: String, repoName: String): StoreModule? {
        val id = str(o, "id")
        if (!ID.matches(id)) return null
        val versions = ArrayList<StoreVersion>()
        o.optJSONArray("versions")?.let { a ->
            for (i in 0 until a.length()) {
                a.optJSONObject(i)?.let { v -> version(v, base)?.let { versions.add(it) } }
            }
        }
        if (versions.isEmpty()) version(o, base)?.let { versions.add(it) }
        return StoreModule(
            id = id,
            name = str(o, "name").ifEmpty { id },
            author = str(o, "author"),
            description = str(o, "description").ifEmpty { str(o, "desc") },
            icon = resolve(base, str(o, "icon")),
            homepage = resolve(base, str(o, "homepage").ifEmpty { str(o, "website") }),
            license = str(o, "license"),
            category = str(o, "category"),
            updateJson = resolve(base, str(o, "updateJson")),
            versions = versions.sortedByDescending { it.versionCode },
            repoName = str(o, "repoName").ifEmpty { repoName },
            stars = o.optInt("stars", 0),
            webui = if (o.has("webui")) o.optBoolean("webui") else null,
            archived = o.optBoolean("archived"),
        )
    }

    fun version(o: JSONObject, base: String): StoreVersion? {
        val zip = resolve(base, str(o, "zipUrl").ifEmpty { str(o, "url") })
        if (zip.isEmpty()) return null
        val code = str(o, "versionCode").toLongOrNull() ?: 0L
        val log = str(o, "changelog")
        val logIsUrl = log.startsWith("http", true)
        val rawTime = str(o, "timestamp").toLongOrNull() ?: 0L
        val assets = ArrayList<StoreAsset>()
        o.optJSONArray("assets")?.let { a ->
            for (i in 0 until a.length()) {
                val x = a.optJSONObject(i) ?: continue
                val url = resolve(base, str(x, "zipUrl").ifEmpty { str(x, "url") })
                if (url.isEmpty() || assets.any { it.url == url }) continue
                assets.add(
                    StoreAsset(
                        name = str(x, "name").ifEmpty { fileName(url) },
                        url = url,
                        size = x.optLong("size", 0L),
                        sha256 = str(x, "sha256").lowercase(),
                    )
                )
            }
        }
        return StoreVersion(
            assets = assets,
            version = str(o, "version").ifEmpty { code.toString() },
            versionCode = code,
            zipUrl = zip,
            changelog = if (logIsUrl) "" else log,
            changelogUrl = if (logIsUrl) resolve(base, log) else resolve(base, str(o, "changelogUrl")),
            size = o.optLong("size", 0L),
            sha256 = str(o, "sha256").lowercase(),
            timestamp = if (rawTime in 1..99_999_999_999L) rawTime * 1000 else rawTime,
            prerelease = o.optBoolean("prerelease", false),
        )
    }
}
