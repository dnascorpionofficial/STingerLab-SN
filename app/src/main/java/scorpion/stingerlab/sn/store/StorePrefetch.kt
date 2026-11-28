package scorpion.stingerlab.sn.store

import scorpion.stingerlab.sn.App

object StorePrefetch {
    @Volatile
    var catalog: List<StoreModule>? = null

    @Volatile
    var installed: Map<String, InstalledModule>? = null

    @Volatile
    private var running = false

    fun warm() {
        if (running || (catalog != null && installed != null)) return
        running = true
        App.executor.execute {
            try {
                if (catalog == null) catalog = RepoStore.cachedAll()
            } catch (e: Throwable) {
                catalog = null
            }
            try {
                if (installed == null) installed = InstalledModules.read().associateBy { it.key }
            } catch (e: Throwable) {
                installed = null
            }
            running = false
        }
    }
}
