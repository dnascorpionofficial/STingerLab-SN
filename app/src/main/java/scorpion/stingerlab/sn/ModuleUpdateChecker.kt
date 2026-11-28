package scorpion.stingerlab.sn

import org.json.JSONObject
import scorpion.stingerlab.sn.store.Http
import scorpion.stingerlab.sn.store.RepoParser
import scorpion.stingerlab.sn.store.StoreVersion

object ModuleUpdateChecker {
    private const val TIMEOUT_MS = 6000
    private const val MAX_BYTES = 256 * 1024

    fun latest(url: String): StoreVersion? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        return try {
            RepoParser.version(JSONObject(Http.text(url, MAX_BYTES, TIMEOUT_MS)), url)
        } catch (e: Exception) {
            null
        }
    }
}
