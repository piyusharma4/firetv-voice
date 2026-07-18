package com.ftvvoice.tv

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Turns parsed voice commands into Android intents.
 *
 * Deep-link search works reliably for YouTube; Netflix supports it on most builds.
 * Everything else falls back to launching the app, or Fire TV global search.
 */
class CommandExecutor(private val context: Context) {

    // Fire OS package names (these differ from Google Play package names for some apps)
    private val packages = mapOf(
        "youtube" to "com.amazon.firetv.youtube",
        "netflix" to "com.netflix.ninja",
        "prime" to "com.amazon.avod",
        "prime video" to "com.amazon.avod",
        "amazon prime" to "com.amazon.avod",
        "spotify" to "com.spotify.tv.android",
        "plex" to "com.plexapp.android",
        "hotstar" to "in.startv.hotstar",
        "jiohotstar" to "in.startv.hotstar",
        "sonyliv" to "com.sonyliv",
        "zee5" to "com.graymatrix.did",
        "mx player" to "com.mxtech.videoplayer.television.ad",
        "vlc" to "org.videolan.vlc",
        "kodi" to "org.xbmc.kodi",
        "settings" to "com.amazon.tv.settings",
    )

    fun execute(action: String, app: String, query: String): Boolean = when (action.lowercase()) {
        "search" -> search(app.lowercase(), query)
        "open", "launch" -> openApp(app.lowercase())
        else -> false
    }

    private fun openApp(app: String): Boolean {
        val pkg = resolvePackage(app) ?: return false
        val launch = context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }

    private fun search(app: String, query: String): Boolean {
        if (query.isEmpty()) return openApp(app)
        return when (resolvePackage(app)) {
            "com.amazon.firetv.youtube" -> view(
                "https://www.youtube.com/results?search_query=${Uri.encode(query)}",
                "com.amazon.firetv.youtube"
            )
            "com.netflix.ninja" -> view(
                "https://www.netflix.com/search?q=${Uri.encode(query)}",
                "com.netflix.ninja"
            ) || openApp("netflix")
            else -> globalSearch(query) || openApp(app)
        }
    }

    private fun view(url: String, pkg: String?): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            pkg?.let { setPackage(it) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /** Fire TV system-wide search — covers apps without a usable deep-link scheme. */
    private fun globalSearch(query: String): Boolean = try {
        val intent = Intent("android.search.action.GLOBAL_SEARCH").apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    private fun resolvePackage(app: String): String? {
        if (app.isEmpty()) return null
        packages[app]?.let { return it }
        // Fuzzy: "the youtube app" -> youtube
        packages.entries.firstOrNull { app.contains(it.key) }?.let { return it.value }
        // Last resort: match against installed app labels
        val pm = context.packageManager
        return pm.getInstalledApplications(0)
            .firstOrNull { pm.getApplicationLabel(it).toString().lowercase().contains(app) }
            ?.packageName
    }
}
