package com.shenlong.launcher

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Estado observable por Compose; cada cambio se guarda también en Prefs. */
class LauncherState(private val prefs: Prefs) {

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
    var bgMode by mutableStateOf(prefs.bgMode)
        private set
    var bgSource by mutableStateOf(prefs.bgSource)
        private set
    var dim by mutableStateOf(prefs.dim)
        private set
    var use24h by mutableStateOf(prefs.use24h)
        private set
    var accent by mutableStateOf(prefs.accent)
        private set
    var favorites by mutableStateOf(prefs.favorites)
        private set
    var hidden by mutableStateOf(prefs.hidden)
        private set
    var recents by mutableStateOf(prefs.recents)
        private set
    var network by mutableStateOf("")
        private set

    fun setBackground(mode: Int, source: String?) {
        bgMode = mode; bgSource = source
        prefs.bgMode = mode; prefs.bgSource = source
    }

    fun updateDim(v: Int) { dim = v; prefs.dim = v }
    fun toggle24h() { use24h = !use24h; prefs.use24h = use24h }
    fun updateAccent(v: Int) { accent = v; prefs.accent = v }

    fun toggleFavorite(pkg: String) {
        favorites = if (pkg in favorites) favorites - pkg else favorites + pkg
        prefs.favorites = favorites
    }

    fun hide(pkg: String) {
        hidden = hidden + pkg
        prefs.hidden = hidden
    }

    fun restoreHidden() {
        hidden = emptySet()
        prefs.hidden = hidden
    }

    fun addRecent(pkg: String) {
        recents = (listOf(pkg) + recents.filter { it != pkg }).take(Prefs.MAX_RECENTS)
        prefs.recents = recents
    }

    @Suppress("DEPRECATION")
    fun refreshNetwork(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val info = try { cm.activeNetworkInfo } catch (_: Exception) { null }
        network = when {
            info == null || !info.isConnected -> context.getString(R.string.offline)
            info.type == ConnectivityManager.TYPE_WIFI -> "Wi-Fi"
            info.type == ConnectivityManager.TYPE_ETHERNET -> "Ethernet"
            else -> "Online"
        }
    }
}
