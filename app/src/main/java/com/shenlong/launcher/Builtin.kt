package com.shenlong.launcher

import android.content.Context

/** Fondos integrados en el APK (res/raw + miniaturas en res/drawable-nodpi). */
object Builtin {

    data class Item(
        val key: String,      // se guarda en preferencias como "builtin:<key>"
        val nameRes: Int,
        val raw: Int,
        val thumb: Int,
        val isVideo: Boolean
    )

    // Importante: se referencian con R.raw.* para que el reductor de recursos no los elimine.
    val images = listOf(
        Item("img1", R.string.bg_img_1, R.raw.bg_img_1, R.drawable.thumb_img_1, false),
        Item("img2", R.string.bg_img_2, R.raw.bg_img_2, R.drawable.thumb_img_2, false),
        Item("img3", R.string.bg_img_3, R.raw.bg_img_3, R.drawable.thumb_img_3, false),
        Item("img4", R.string.bg_img_4, R.raw.bg_img_4, R.drawable.thumb_img_4, false),
        Item("img5", R.string.bg_img_5, R.raw.bg_img_5, R.drawable.thumb_img_5, false)
    )

    val videos = listOf(
        Item("vid1", R.string.bg_vid_1, R.raw.bg_vid_1, R.drawable.thumb_vid_1, true),
        Item("vid2", R.string.bg_vid_2, R.raw.bg_vid_2, R.drawable.thumb_vid_2, true),
        Item("vid3", R.string.bg_vid_3, R.raw.bg_vid_3, R.drawable.thumb_vid_3, true),
        Item("vid4", R.string.bg_vid_4, R.raw.bg_vid_4, R.drawable.thumb_vid_4, true),
        Item("vid5", R.string.bg_vid_5, R.raw.bg_vid_5, R.drawable.thumb_vid_5, true)
    )

    private const val PREFIX = "builtin:"

    fun sourceOf(item: Item) = PREFIX + item.key

    /** Convierte "builtin:vid2" en un URI android.resource://; cualquier otra fuente se deja igual. */
    fun resolve(context: Context, source: String): String {
        if (!source.startsWith(PREFIX)) return source
        val key = source.removePrefix(PREFIX)
        val item = (images + videos).firstOrNull { it.key == key } ?: return source
        return "android.resource://${context.packageName}/${item.raw}"
    }
}
