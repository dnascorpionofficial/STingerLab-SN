package scorpion.stingerlab.sn.store

import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

data class Repo(val url: String, val name: String, val enabled: Boolean = true, val builtin: Boolean = false)

data class StoreAsset(
    val name: String,
    val url: String,
    val size: Long = 0L,
    val sha256: String = "",
) {
    companion object {
        private val PATTERNS = mapOf(
            "arm64-v8a" to "arm64|aarch64",
            "armeabi-v7a" to "armv7a?|armeabi|arm32",
            "x86_64" to "x86[_-]64|x64|amd64",
            "x86" to "x86(?![_-]?64)|i[36]86",
            "riscv64" to "riscv64",
        ).mapValues { (_, tokens) -> Regex("(^|[^a-z0-9])($tokens)([^a-z0-9]|$)", RegexOption.IGNORE_CASE) }

        fun abiIndex(name: String) =
            Build.SUPPORTED_ABIS.indexOfFirst { PATTERNS[it]?.containsMatchIn(name) == true }

        fun foreign(name: String) = abiIndex(name) < 0 && PATTERNS.values.any { it.containsMatchIn(name) }

        fun order(name: String): Int {
            val tier = (if (foreign(name)) 2 else 0) + (if (name.contains("debug", true)) 1 else 0)
            val index = abiIndex(name)
            return tier * 100 + if (index >= 0) index else Build.SUPPORTED_ABIS.size
        }
    }
}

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
        }.sortedBy { StoreAsset.order(it.name) }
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
    val archived: Boolean = false,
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
            .put("updateJson", updateJson).put("versions", vs).put("repoName", repoName).put("stars", stars).put("archived", archived)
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
