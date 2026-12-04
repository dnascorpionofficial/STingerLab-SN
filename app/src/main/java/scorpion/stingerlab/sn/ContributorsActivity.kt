package scorpion.stingerlab.sn

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import scorpion.stingerlab.sn.databinding.ActivityContributorsBinding
import scorpion.stingerlab.sn.databinding.ItemContributorBinding
import scorpion.stingerlab.sn.store.Http
import scorpion.stingerlab.sn.store.IconLoader
import scorpion.stingerlab.sn.store.RepoStore
import java.io.File

private const val FOUNDER = "dnascorpionofficial"
private const val UPSTREAM = "$FOUNDER/STingerLab-SN"
private const val TTL = 6 * 60 * 60 * 1000L

class ContributorsActivity : AppCompatActivity() {

    private class Contributor(val login: String, val commits: Int, val icon: String) {
        val founder get() = login.equals(FOUNDER, true)
    }

    private inner class Adapter(private val items: List<Contributor>) : RecyclerView.Adapter<Adapter.Holder>() {
        private val offset = if (items.first().founder) 0 else 1

        inner class Holder(val binding: ItemContributorBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemContributorBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val c = items[position]
            val b = holder.binding
            val commits = getString(R.string.contributor_commits, c.commits)
            b.root.setCardBackgroundColor(getColor(if (c.founder) R.color.founder_card else R.color.card))
            IconLoader.load(b.icon, c.icon, R.drawable.ic_account_circle)
            b.name.text = c.login
            b.tagFounder.isVisible = c.founder
            b.tagRank.isVisible = !c.founder
            b.tagRank.text = "#${position + offset}"
            b.tagCommits.text = commits
            b.btnProfile.contentDescription = c.login
            b.btnProfile.setOnClickListener { openLink("https://github.com/${c.login}") }
            b.btnCommits.contentDescription = commits
            b.btnCommits.setOnClickListener { openLink("https://github.com/$UPSTREAM/commits?author=${c.login}") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableClearEdgeToEdge()
        super.onCreate(savedInstanceState)
        val binding = ActivityContributorsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars(top = true, bottom = true)
        binding.toolbar.setTitle(R.string.contributors_title)
        binding.toolbar.setBackButton(this)
        binding.btnSource.setOnClickListener { openLink("https://github.com/" + BuildConfig.UPDATE_REPO.ifEmpty { UPSTREAM }) }
        binding.info.setText(R.string.loading)
        App.executor.execute {
            val list = load()
            App.handler.post {
                if (isDestroyed) return@post
                if (list.isNullOrEmpty()) {
                    binding.info.setText(R.string.contributors_load_failed)
                    return@post
                }
                binding.info.isVisible = false
                binding.list.adapter = Adapter(list.sortedBy { !it.founder })
            }
        }
    }

    private fun openLink(url: String) = startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))

    private fun parse(text: String) = runCatching {
        val array = JSONArray(text)
        List(array.length()) { array.getJSONObject(it).run { Contributor(getString("login"), getInt("contributions"), optString("icon")) } }
    }.getOrNull()

    private fun load(): List<Contributor>? {
        val file = File(cacheDir, "contributors.json")
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < TTL) parse(file.readText())?.let { return it }
        val url = RepoStore.DEFAULT_URL.substringBeforeLast('/') + "/contributors/contribution.json"
        runCatching { Http.text(url) }.getOrNull()?.let { text -> parse(text)?.let { file.writeText(text); return it } }
        return file.takeIf { it.exists() }?.let { parse(it.readText()) }
    }
}
