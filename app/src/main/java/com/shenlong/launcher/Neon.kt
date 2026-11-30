package com.shenlong.launcher

import androidx.compose.ui.graphics.Color

/** Paleta neón: varios colores distintos. */
object Neon {
    val colors = listOf(
        Color(0xFF00E5FF), // cian
        Color(0xFFFF2EC4), // magenta
        Color(0xFFB6FF00), // lima
        Color(0xFFFF7A18), // naranja
        Color(0xFFA855FF), // morado
        Color(0xFF3D7BFF), // azul
        Color(0xFFFFE600), // amarillo
        Color(0xFF00FF9C), // verde
        Color(0xFFFF5C8A)  // rosa
    )

    /** accent 0 = multicolor (según la clave); 1..N = un solo color. */
    fun forKey(key: String, accent: Int): Color =
        if (accent in 1..colors.size) colors[accent - 1]
        else colors[(key.hashCode() and 0x7fffffff) % colors.size]

    fun forIndex(index: Int, accent: Int): Color =
        if (accent in 1..colors.size) colors[accent - 1] else colors[index % colors.size]

    /** Segundo color para los degradados animados del borde. */
    fun partner(c: Color): Color {
        val i = colors.indexOf(c).coerceAtLeast(0)
        return colors[(i + 4) % colors.size]
    }
}
