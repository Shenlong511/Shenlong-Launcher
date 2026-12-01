package com.shenlong.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp

/** Flecha triangular dibujada a mano. dir: 0 = izquierda, 1 = derecha, 2 = arriba, 3 = abajo. */
@Composable
fun ArrowIcon(dir: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val p = Path()
        when (dir) {
            0 -> { p.moveTo(w, 0f); p.lineTo(0f, h / 2); p.lineTo(w, h) }
            1 -> { p.moveTo(0f, 0f); p.lineTo(w, h / 2); p.lineTo(0f, h) }
            2 -> { p.moveTo(0f, h); p.lineTo(w / 2, 0f); p.lineTo(w, h) }
            else -> { p.moveTo(0f, 0f); p.lineTo(w / 2, h); p.lineTo(w, 0f) }
        }
        p.close()
        drawPath(p, color)
    }
}
