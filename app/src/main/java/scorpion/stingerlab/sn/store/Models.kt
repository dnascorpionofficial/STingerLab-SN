package scorpion.stingerlab.sn.store

import org.json.JSONArray
import org.json.JSONObject

data class Repo(val url: String, val name: String, val enabled: Boolean = true, val builtin: Boolean = false)

data class StoreAsset(
    val name: String,
    val url: String,
    val size: Long = 0L,
    val sha256: String = "",
)

data class StoreVersion(
    val version: String,
    val versionCode: Long,
    val zipUrl: String,
    val changelog: String = "",
    val changelogUrl: String = "",
    val size: Long = 0L,
    val sha256: String = "",
    val timestamp: Long = 0L,
    val assets: List<StoreAsset> = emptyList(),
    val prerelease: Boolean = false,
) {
    val choices: List<StoreAsset>
        get() = assets.ifEmpty {
            listOf(StoreAsset(RepoParser.fileName(zipUrl), zipUrl, size, sha256))
        }.sortedBy { it.name.contains("debug", true) }
}

data class StoreModule(
    val id: String,
    val name: String,
    val author: String,
    val description: String,
    val icon: String = "",
    val homepage: String = "",
    val license: String = "",
    val category: String = "",
    val updateJson: String = "",
    val versions: List<StoreVersion> = emptyList(),
    val repoName: String = "",
    val stars: Int = 0,
    val webui: Boolean? = null,
) {
    val latest: StoreVersion? get() = versions.maxByOrNull { it.versionCode }

    val sortName: String
        get() = name.dropWhile { !it.isLetterOrDigit() }.ifEmpty { name }.lowercase()

    fun toJson(): JSONObject {
        val vs = JSONArray()
        versions.take(30).forEach {
            val assets = JSONArray()
            it.assets.forEach { a ->
                assets.put(
                    JSONObject().put("name", a.name).put("zipUrl", a.url).put("size", a.size).put("sha256", a.sha256)
                )
            }
            vs.put(
                JSONObject()
                    .put("assets", assets)
                    .put("version", it.version)
                    .put("versionCode", it.versionCode)
                    .put("zipUrl", it.zipUrl)
                    .put("changelog", it.changelog.take(10000))
                    .put("changelogUrl", it.changelogUrl)
                    .put("size", it.size)
                    .put("sha256", it.sha256)
                    .put("timestamp", it.timestamp)
                    .put("prerelease", it.prerelease)
            )
        }
        return JSONObject()
            .put("id", id).put("name", name).put("author", author).put("description", description)
            .put("icon", icon).put("homepage", homepage).put("license", license).put("category", category)
            .put("updateJson", updateJson).put("versions", vs).put("repoName", repoName).put("stars", stars)
            .also { o -> webui?.let { o.put("webui", it) } }
    }
}

data class InstalledModule(
    val id: String,
    val name: String,
    val author: String,
    val description: String,
    val version: String,
    val versionCode: Long,
    val updateJson: String,
    val disabled: Boolean,
    val removing: Boolean,
    val pendingReboot: Boolean = false,
    val hasWebUI: Boolean = false,
) {
    val key: String get() = InstalledModules.key(id)
}

object LabState {
    @Volatile
    var modulesChanged = false
}
