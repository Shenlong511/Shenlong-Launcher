package com.shenlong.launcher

import android.content.Context
import android.content.SharedPreferences

/** Preferencias del launcher (fondo, reloj, color neón, favoritas, ocultas, recientes). */
class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("shenlong_prefs", Context.MODE_PRIVATE)

    companion object {
        const val BG_DEFAULT = 0
        const val BG_IMAGE = 1
        const val BG_VIDEO = 2
        const val MAX_RECENTS = 12
        const val LAYOUT_ROWS = 0
        const val LAYOUT_DRAWER = 1
    }

    /** 0 = degradado, 1 = imagen, 2 = video en bucle. Por defecto: primer fondo integrado. */
    var bgMode: Int
        get() = sp.getInt("bg_mode", BG_IMAGE)
        set(v) { sp.edit().putInt("bg_mode", v).apply() }

    /** "builtin:img1", "builtin:vid3", un content:// o una URL http(s) */
    var bgSource: String?
        get() = sp.getString("bg_source", "builtin:img1")
        set(v) { sp.edit().putString("bg_source", v).apply() }

    var dim: Int
        get() = sp.getInt("dim", 20)
        set(v) { sp.edit().putInt("dim", v).apply() }

    var use24h: Boolean
        get() = sp.getBoolean("use24h", true)
        set(v) { sp.edit().putBoolean("use24h", v).apply() }

    /** 0 = multicolor; 1..N = un solo color neón de la paleta */
    var accent: Int
        get() = sp.getInt("accent", 0)
        set(v) { sp.edit().putInt("accent", v).apply() }

    /** Porcentaje de pantalla que ocupan las categorías: 25, 35, 50 o 100 (completo) */
    var rowsPct: Int
        get() = sp.getInt("rows_pct", 25)
        set(v) { sp.edit().putInt("rows_pct", v).apply() }

    /** 0 = filas por categoría, 1 = cajón de apps (drawer) */
    var layout: Int
        get() = sp.getInt("layout", LAYOUT_ROWS)
        set(v) { sp.edit().putInt("layout", v).apply() }

    /** Orden personalizado de las apps (las que no aparecen van al final, por nombre) */
    var order: List<String>
        get() = readList("order")
        set(v) = writeList("order", v)

    var favorites: List<String>
        get() = readList("favorites")
        set(v) = writeList("favorites", v)

    var hidden: Set<String>
        get() = readList("hidden").toSet()
        set(v) = writeList("hidden", v.toList())

    var recents: List<String>
        get() = readList("recents")
        set(v) = writeList("recents", v.take(MAX_RECENTS))

    private fun readList(key: String): List<String> =
        (sp.getString(key, "") ?: "").split(",").filter { it.isNotBlank() }

    private fun writeList(key: String, list: List<String>) {
        sp.edit().putString(key, list.joinToString(",")).apply()
    }
}
