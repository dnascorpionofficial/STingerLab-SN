package scorpion.stingerlab.sn.store

import android.content.Context
import scorpion.stingerlab.sn.App
import scorpion.stingerlab.sn.PREFS_SETTINGS

object ModuleSource {
    private const val PREFIX = "module_src_"
    private val prefs get() = App.instance.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)

    private fun norm(s: String) = s.trim().lowercase().trimEnd('/')

    fun fingerprint(m: StoreModule) = norm(m.author)

    private fun site(url: String) = norm(url.substringAfter("://")).removePrefix("www.").removeSuffix(".git")

    fun sameModule(a: StoreModule, b: StoreModule): Boolean =
        if (a.homepage.isNotEmpty() && b.homepage.isNotEmpty()) site(a.homepage) == site(b.homepage)
        else norm(a.name) == norm(b.name) && fingerprint(a) == fingerprint(b)

    fun remember(id: String, fingerprint: String) {
        prefs.edit().apply {
            val k = PREFIX + InstalledModules.key(id)
            if (fingerprint.isEmpty()) remove(k) else putString(k, fingerprint)
        }.apply()
    }

    fun matches(inst: InstalledModule, m: StoreModule) = matches(inst.id, inst.author, inst.updateJson, m)

    fun matches(id: String, author: String, updateJson: String, m: StoreModule): Boolean {
        val fp = fingerprint(m)
        val saved = prefs.getString(PREFIX + InstalledModules.key(id), null)
        if (saved != null && fp.isNotEmpty()) return saved == fp
        return when {
            updateJson.isNotEmpty() && m.updateJson.isNotEmpty() -> norm(updateJson) == norm(m.updateJson)
            author.isNotEmpty() && m.author.isNotEmpty() -> norm(author) == norm(m.author)
            else -> true
        }
    }
}
