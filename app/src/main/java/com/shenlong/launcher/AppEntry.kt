package com.shenlong.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

enum class Kind { GAME, STREAM, TOOL, OTHER }

data class AppEntry(
    val label: String,
    val pkg: String,
    val component: ComponentName,
    val icon: ImageBitmap,
    val banner: ImageBitmap?,
    val kind: Kind
)

object AppRepo {

    private val streamWords = listOf(
        "netflix", "youtube", "disney", "hbo", "primevideo", "amazon.avod", "spotify", "twitch",
        "plex", "kodi", "crunchyroll", "vixtv", "pluto", "tubi", "hulu", "paramount", "appletv",
        "stremio", "jellyfin", "emby", "mxtech", "vlc", "smarters", "iptv", "deezer", "tidal",
        "wbd.stream", "televisa", "claro", "movistar"
    )
    private val toolWords = listOf(
        "settings", "filemanager", "files", "explorer", "cleaner", "browser", "chrome", "vpn",
        "remote", "terminal", "installer", "aptoide", "downloader", "clock", "calculator",
        "wifi", "network", "tvsettings", "packageinstaller"
    )

    /** Apps lanzables (Leanback primero, luego las normales). Una entrada por paquete. */
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val result = LinkedHashMap<String, AppEntry>()
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(query, 0)) {
                val ai = ri.activityInfo ?: continue
                if (ai.packageName == context.packageName) continue
                if (result.containsKey(ai.packageName)) continue
                try {
                    val icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap()
                    val banner = try {
                        val d: Drawable? = ai.loadBanner(pm) ?: ai.applicationInfo?.loadBanner(pm)
                        d?.toBitmap(320, 180)?.asImageBitmap()
                    } catch (_: Exception) {
                        null
                    }
                    result[ai.packageName] = AppEntry(
                        label = ri.loadLabel(pm).toString(),
                        pkg = ai.packageName,
                        component = ComponentName(ai.packageName, ai.name),
                        icon = icon,
                        banner = banner,
                        kind = classify(ai.packageName, ai.applicationInfo)
                    )
                } catch (_: Exception) {
                    // app dañada o desinstalándose: se ignora
                }
            }
        }
        return result.values.sortedBy { it.label.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun classify(pkg: String, info: ApplicationInfo?): Kind {
        val p = pkg.lowercase()
        if (info != null) {
            if (info.flags and ApplicationInfo.FLAG_IS_GAME != 0) return Kind.GAME
            if (Build.VERSION.SDK_INT >= 26) {
                when (info.category) {
                    ApplicationInfo.CATEGORY_GAME -> return Kind.GAME
                    ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> return Kind.STREAM
                }
            }
        }
        if (streamWords.any { p.contains(it) }) return Kind.STREAM
        if (toolWords.any { p.contains(it) }) return Kind.TOOL
        if (info != null && info.flags and ApplicationInfo.FLAG_SYSTEM != 0) return Kind.TOOL
        return Kind.OTHER
    }
}
