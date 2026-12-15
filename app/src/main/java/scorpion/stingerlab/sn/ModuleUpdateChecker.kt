package scorpion.stingerlab.sn

import org.json.JSONObject
import scorpion.stingerlab.sn.store.Http
import scorpion.stingerlab.sn.store.InstalledModules
import scorpion.stingerlab.sn.store.ModuleSource
import scorpion.stingerlab.sn.store.RepoParser
import scorpion.stingerlab.sn.store.StoreModule
import scorpion.stingerlab.sn.store.StoreVersion

object ModuleUpdateChecker {
    private const val TIMEOUT_MS = 6000
    private const val MAX_BYTES = 256 * 1024

    private fun http(url: String) = url.startsWith("http", ignoreCase = true)

    fun latest(url: String): StoreVersion? {
        if (!http(url)) return null
        return try {
            RepoParser.version(JSONObject(Http.text(url, MAX_BYTES, TIMEOUT_MS)), url)
        } catch (e: Exception) {
            null
        }
    }

    private fun listed(id: String, author: String, updateJson: String, catalog: Map<String, List<StoreModule>>) =
        catalog[InstalledModules.key(id)].orEmpty().filter { ModuleSource.matches(id, author, updateJson, it) }

    fun notifiable(id: String, author: String, updateJson: String, catalog: Map<String, List<StoreModule>>) =
        http(updateJson) || listed(id, author, updateJson, catalog).isNotEmpty()

    fun best(id: String, author: String, updateJson: String, catalog: Map<String, List<StoreModule>>): StoreVersion? {
        val store = listed(id, author, updateJson, catalog).mapNotNull { it.latest }.maxByOrNull { it.versionCode }
        val remote = latest(updateJson)
        return if (remote != null && (store == null || remote.versionCode >= store.versionCode)) remote else store
    }
}
