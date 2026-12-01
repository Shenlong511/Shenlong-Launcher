package com.shenlong.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Cajón de apps: pantalla completa con rejilla de todas las apps (y búsqueda en móvil/tablet).
 * Se abre con el botón inferior o deslizando hacia arriba; se cierra con Atrás, el botón
 * Cerrar o deslizando hacia abajo desde la barra superior.
 */
@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    accent: Int,
    dims: Dims,
    movingPkg: String?,
    onClick: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(380)
        try { firstFocus.requestFocus() } catch (_: Exception) {}
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0x55000000), Color(0x8C000000))))
            // absorbe toques para no activar lo que hay detrás
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = dims.pad)) {
            // Barra superior: asa para deslizar hacia abajo + título + cerrar
            Column(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total > 90f) onClose() },
                            onVerticalDrag = { _, d -> total += d }
                        )
                    }
                    .padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .width(44.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0x66FFFFFF))
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    T(
                        stringResource(R.string.row_all), 26, bold = true,
                        brush = Brush.horizontalGradient(listOf(Neon.colors[0], Neon.colors[4], Neon.colors[1]))
                    )
                    Spacer(Modifier.width(10.dp))
                    T("${apps.size}", 16, Color(0x99FFFFFF))
                    Spacer(Modifier.weight(1f))
                    FocusBox(glow = Neon.colors[1], focusScale = 1.06f, onClick = onClose) { focused ->
                        Row(
                            Modifier
                                .glass(RoundedCornerShape(22.dp), focused, Neon.colors[1])
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArrowIcon(3, Neon.colors[1])
                            Spacer(Modifier.width(8.dp))
                            T(stringResource(R.string.close), 15)
                        }
                    }
                }
            }

            if (!dims.isTv) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(26.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                        cursorBrush = SolidColor(Neon.colors[0]),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (query.isEmpty()) T(stringResource(R.string.search_hint), 16, Color(0x66FFFFFF))
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(dims.cols),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(filtered, key = { _, a -> a.pkg }) { i, app ->
                    DrawerCell(
                        app = app,
                        color = Neon.forKey(app.pkg, accent),
                        compact = dims.compact,
                        lifted = movingPkg == app.pkg,
                        focusRequester = if (i == 0) firstFocus else null,
                        onClick = { onClick(app) },
                        onLong = { onMenu(app) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerCell(
    app: AppEntry,
    color: Color,
    compact: Boolean,
    lifted: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onLong: () -> Unit
) {
    FocusBox(
        modifier = Modifier.fillMaxWidth(),
        glow = color,
        focusRequester = focusRequester,
        onLong = onLong,
        onClick = onClick
    ) { focused ->
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (focused || lifted) Modifier.glass(RoundedCornerShape(16.dp), true, color) else Modifier)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 54.dp else 66.dp)
            )
            Spacer(Modifier.height(6.dp))
            T(
                app.label, if (compact) 11 else 12,
                if (focused || lifted) Color.White else Color(0xCCFFFFFF),
                bold = focused || lifted,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                align = TextAlign.Center
            )
        }
    }
}
