package com.shenlong.launcher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Texto simple (sin Material). */
@Composable
fun T(
    text: String,
    size: Int = 16,
    color: Color = Color.White,
    bold: Boolean = false,
    maxLines: Int = 1,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    align: TextAlign? = null
) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    val style = if (brush != null) {
        TextStyle(brush = brush, fontSize = size.sp, fontWeight = weight, textAlign = align ?: TextAlign.Unspecified, shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 6f))
    } else {
        TextStyle(color = color, fontSize = size.sp, fontWeight = weight, textAlign = align ?: TextAlign.Unspecified, shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 6f))
    }
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape, focused: Boolean = false, accent: Color = Color.White): Modifier =
    this
        .clip(shape)
        .background(if (focused) Color(0x40FFFFFF) else Color(0x26FFFFFF), shape)
        .border(if (focused) 2.dp else 1.dp, if (focused) accent else Color(0x33FFFFFF), shape)

private fun DrawScope.drawGlow(c: Color) {
    for (i in 1..4) {
        val grow = i * 5.dp.toPx()
        drawRoundRect(
            color = c.copy(alpha = 0.10f),
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2, size.height + grow * 2),
            cornerRadius = CornerRadius(16.dp.toPx() + grow)
        )
    }
}

/**
 * Elemento enfocable con control remoto, ratón o táctil.
 * - OK/Enter = clic; mantener OK, tecla MENÚ o pulsación larga = onLong.
 * - Al enfocar: zoom suave y halo de color.
 */
@Composable
fun FocusBox(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusScale: Float = 1.08f,
    glow: Color? = null,
    focusRequester: FocusRequester? = null,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var longFired by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) focusScale else 1f, tween(130), label = "focusScale")
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)

    var m = modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .drawBehind { if (glow != null && focused) drawGlow(glow) }
        .pointerInput(enabled) {
            detectTapGestures(
                onTap = { if (enabled) click() },
                onLongPress = { if (enabled) long?.invoke() }
            )
        }
        .onKeyEvent { ev ->
            if (!enabled) return@onKeyEvent false
            val select = ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter
            when {
                select && ev.type == KeyEventType.KeyDown -> {
                    if (ev.nativeKeyEvent.repeatCount == 0) {
                        longFired = false
                    } else if (!longFired && long != null) {
                        longFired = true
                        long?.invoke()
                    }
                    true
                }
                select && ev.type == KeyEventType.KeyUp -> {
                    if (!longFired) click()
                    longFired = false
                    true
                }
                ev.key == Key.Menu && ev.type == KeyEventType.KeyUp && long != null -> {
                    long?.invoke()
                    true
                }
                else -> false
            }
        }
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    m = m.focusable(enabled)

    Box(m) { content(focused) }
}

/** Borde de neón con degradado que "corre" alrededor del elemento enfocado. */
@Composable
fun NeonRing(color: Color, radius: Dp, width: Dp = 4.dp) {
    val transition = rememberInfiniteTransition(label = "ring")
    val shift by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "shift"
    )
    val c2 = Neon.partner(color)
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val sw = width.toPx()
        val brush = Brush.linearGradient(
            colors = listOf(color, c2, color),
            start = Offset(-w + shift * 2f * w, 0f),
            end = Offset(shift * 2f * w, size.height),
            tileMode = TileMode.Mirror
        )
        drawRoundRect(
            brush = brush,
            topLeft = Offset(sw / 2, sw / 2),
            size = Size(size.width - sw, size.height - sw),
            cornerRadius = CornerRadius(radius.toPx() - sw / 2),
            style = Stroke(sw)
        )
    }
}

/** Icono de ajustes (tres deslizadores) dibujado a mano. */
@Composable
fun SlidersIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val sw = 2.2.dp.toPx()
        val ys = listOf(size.height * 0.2f, size.height * 0.5f, size.height * 0.8f)
        val xs = listOf(size.width * 0.65f, size.width * 0.3f, size.width * 0.55f)
        for (i in 0..2) {
            drawLine(color, Offset(0f, ys[i]), Offset(size.width, ys[i]), strokeWidth = sw)
            drawCircle(Color(0xFF0B0620), radius = 4.2.dp.toPx(), center = Offset(xs[i], ys[i]))
            drawCircle(color, radius = 3.4.dp.toPx(), center = Offset(xs[i], ys[i]), style = Stroke(sw))
        }
    }
}

@Composable
fun BoxScope.PlayBadge() {
    Box(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0xAA000000)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(10.dp)) {
            val p = Path().apply {
                moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height); close()
            }
            drawPath(p, Color.White)
        }
    }
}

@Composable
fun BoxScope.CheckBadge(color: Color) {
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(12.dp)) {
            val p = Path().apply {
                moveTo(size.width * 0.05f, size.height * 0.55f)
                lineTo(size.width * 0.4f, size.height * 0.9f)
                lineTo(size.width * 0.95f, size.height * 0.1f)
            }
            drawPath(p, Color.Black, style = Stroke(2.2.dp.toPx()))
        }
    }
}

/** Panel de cristal translúcido: deja ver el fondo a través. */
fun Modifier.glassPanel(shape: androidx.compose.ui.graphics.Shape): Modifier =
    this
        .clip(shape)
        .background(Color(0x33000000), shape)
        .background(Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0FFFFFFF))), shape)
        .border(1.dp, Color(0x40FFFFFF), shape)

/** Cuadrícula 3x3 multicolor (el mismo motivo del logo) para el botón de "todas las apps". */
@Composable
fun AppsGridIcon(iconSize: Dp) {
    Canvas(Modifier.size(iconSize)) {
        val gap = size.width * 0.08f
        val cell = (size.width - gap * 2) / 3f
        var k = 0
        for (r in 0..2) {
            for (c in 0..2) {
                drawRoundRect(
                    color = Neon.colors[k % Neon.colors.size],
                    topLeft = Offset(c * (cell + gap), r * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(cell * 0.28f)
                )
                k++
            }
        }
    }
}
