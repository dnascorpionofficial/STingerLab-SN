package scorpion.stingerlab.sn.store

import java.net.URI

object LinkResolver {
    private val GITHUB = Regex(
        "^https://github\\.com/([^/]+)/([^/?#]+?)(?:\\.git)?(?:/releases(?:/latest|/tag/([^/?#]+))?)?/?(?:[?#].*)?$",
        RegexOption.IGNORE_CASE
    )
    private val DRIVE_ID = Regex("(?:/file/d/|[?&]id=)([A-Za-z0-9_-]+)")
    private val CODEBERG = Regex("/src/(branch|tag|commit)/")
    private val DROPBOX_DL = Regex("([?&])dl=0")

    fun resolve(link: String): String {
        val url = link.trim()
        GITHUB.matchEntire(url)?.let {
            return GithubSource.releaseZipUrl(it.groupValues[1], it.groupValues[2], it.groupValues[3].ifEmpty { null })
        }
        val host = URI(url).host.orEmpty().lowercase().removePrefix("www.")
        return when {
            host == "github.com" -> url.replaceFirst("/blob/", "/raw/")
            host == "drive.google.com" -> DRIVE_ID.find(url)
                ?.let { "https://drive.usercontent.google.com/download?id=${it.groupValues[1]}&export=download&confirm=t" }
                ?: url
            host.endsWith("dropbox.com") -> dropbox(url)
            "/-/blob/" in url -> url.replaceFirst("/-/blob/", "/-/raw/")
            host == "codeberg.org" -> CODEBERG.replaceFirst(url, "/raw/$1/")
            else -> url
        }
    }

    private fun dropbox(url: String): String {
        val fixed = DROPBOX_DL.replace(url.substringBefore('#'), "$1dl=1")
        return if ("dl=1" in fixed) fixed else fixed + (if ('?' in fixed) "&" else "?") + "dl=1"
    }
}
