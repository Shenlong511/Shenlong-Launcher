package com.shenlong.launcher

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Acciones que la pantalla delega en la actividad (lanzar apps, abrir ajustes del sistema...). */
interface HomeActions {
    fun launch(app: AppEntry)
    fun appInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun pickFile()
    fun freeMemory()
    fun openDefaultLauncherSettings()
    fun openWifiSettings()
    fun openSystemSettings()
    fun registerBackground(view: BackgroundView)
}

/** Medidas que se adaptan al tamaño de pantalla (TV, tablet, móvil horizontal o vertical). */
data class Dims(
    val compact: Boolean,   // pantalla estrecha (móvil en vertical)
    val tileW: Dp,          // ancho de los mosaicos de las filas
    val pad: Dp,            // margen horizontal
    val cols: Int,          // columnas del cajón de apps
    val isTv: Boolean,
    val flat: Boolean = false   // categorías < 100 %: filas sin panel, pegadas abajo (ver Ajustes)
)

private data class Section(val key: String, val titleRes: Int, val apps: List<AppEntry>)
private data class Target(val app: AppEntry, val key: String)

@Composable
fun HomeScreen(state: LauncherState, actions: HomeActions) {
    var panelOpen by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<Target?>(null) }
    var moving by remember { mutableStateOf<Target?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val isTv = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    val drawerMode = state.layout == Prefs.LAYOUT_DRAWER
    val doneFocus = remember { FocusRequester() }

    // Apps visibles, respetando el orden personalizado (las nuevas van al final, por nombre)
    val visible = remember(state.apps, state.hidden, state.order) {
        val idx = state.order.withIndex().associate { it.value to it.index }
        state.apps.filter { it.pkg !in state.hidden }.sortedBy { idx[it.pkg] ?: Int.MAX_VALUE }
    }
    val sections = remember(visible, state.favorites, state.recents, drawerMode) {
        val byPkg = visible.associateBy { it.pkg }
        val all = listOf(
            Section("recents", R.string.row_recents, state.recents.mapNotNull { byPkg[it] }),
            Section("favs", R.string.row_favorites, state.favorites.mapNotNull { byPkg[it] }),
            Section("games", R.string.row_games, visible.filter { it.kind == Kind.GAME }),
            Section("stream", R.string.row_streaming, visible.filter { it.kind == Kind.STREAM }),
            Section("tools", R.string.row_tools, visible.filter { it.kind == Kind.TOOL }),
            Section("all", R.string.row_all, visible)
        )
        val shown = if (drawerMode) all.filter { it.key == "recents" || it.key == "favs" } else all
        shown.filter { it.apps.isNotEmpty() }
    }

    fun pkgsOf(key: String): List<String> =
        if (key == "drawer") visible.map { it.pkg }
        else sections.firstOrNull { it.key == key }?.apps?.map { it.pkg } ?: emptyList()

    fun doMove(delta: Int) {
        val m = moving ?: return
        state.move(m.app.pkg, delta, m.key, pkgsOf(m.key))
    }

    // Al empezar a mover, el foco pasa al botón "Listo" (OK lo confirma; las flechas mueven)
    LaunchedEffect(moving != null) {
        if (moving != null) {
            delay(200)
            try { doneFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    // Atrás: cancela mover → cierra panel → cierra cajón → vuelve arriba
    BackHandler {
        when {
            moving != null -> moving = null
            panelOpen -> panelOpen = false
            drawerOpen -> drawerOpen = false
            else -> scope.launch { listState.animateScrollToItem(0) }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF05030F), Color(0xFF14083A), Color(0xFF0B1A4A))))
    ) {
        val compact = maxWidth < 600.dp
        val short = maxHeight < 480.dp
        val pad = if (compact) 18.dp else if (short) 36.dp else 48.dp
        // Tamaño de las categorías (Ajustes): 25 / 35 / 50 % de la pantalla, o 100 = completo.
        // Si es menor a 100 se muestran sin paneles, pegadas abajo, y los mosaicos se ajustan
        // para que quepa una fila; el resto de la pantalla es fondo despejado.
        val pct = state.rowsPct
        val flat = pct < 100
        val baseTile = if (compact) 132.dp else if (short) 150.dp else 190.dp
        val minTile = if (compact || short) 84.dp else 100.dp
        val tileW = if (flat) {
            minOf(baseTile, maxOf(minTile, ((maxHeight * (pct / 100f)) - 70.dp) / 0.5625f))
        } else {
            baseTile
        }
        val rowArea = maxOf(maxHeight * (pct / 100f), tileW * 0.5625f + 70.dp)
        val cellW = if (compact) 88.dp else 120.dp
        val cols = ((maxWidth - pad * 2) / cellW).toInt().coerceAtLeast(3)
        val dims = Dims(compact, tileW, pad, cols, isTv, flat = flat)
        val panelW = minOf(480.dp, maxWidth * 0.94f)
        val enabled = !panelOpen && !drawerOpen

        Box(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { ev ->
                    val m = moving
                    val dpad = ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight ||
                        ev.key == Key.DirectionUp || ev.key == Key.DirectionDown
                    if (m == null || !dpad) {
                        false
                    } else {
                        if (ev.type == KeyEventType.KeyDown) {
                            when (ev.key) {
                                Key.DirectionLeft -> doMove(-1)
                                Key.DirectionRight -> doMove(1)
                                Key.DirectionUp -> if (m.key == "drawer") doMove(-dims.cols)
                                Key.DirectionDown -> if (m.key == "drawer") doMove(dims.cols)
                                else -> {}
                            }
                        }
                        true // las flechas no mueven el foco mientras se está moviendo
                    }
                }
        ) {
            // Fondo: degradado / imagen / video
            AndroidView(
                factory = { ctx -> BackgroundView(ctx).also { actions.registerBackground(it) } },
                update = {
                    it.setDim(state.dim)
                    it.apply(state.bgMode, state.bgSource)
                    it.setBlur(drawerOpen)
                },
                modifier = Modifier.fillMaxSize()
            )
            // Velo para que el texto siempre se lea
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (dims.flat) Brush.verticalGradient(
                            0f to Color(0x40000000), (0.95f - pct / 100f).coerceAtLeast(0.2f) to Color(0x00000000), 1f to Color(0xB8000000)
                        ) else Brush.verticalGradient(
                            listOf(Color(0x40000000), Color(0x00000000), Color(0x4D000000))
                        )
                    )
            )

            Column(Modifier.fillMaxSize().padding(horizontal = pad)) {
                TopBar(state, dims, enabled) { panelOpen = true }

                if (drawerMode) {
                    // Pantalla limpia: se ve todo el fondo; solo el dock de favoritas abajo
                    val favApps = sections.firstOrNull { it.key == "favs" }?.apps ?: emptyList()
                    Spacer(Modifier.weight(1f))
                    if (favApps.isEmpty()) {
                        T(
                            stringResource(R.string.drawer_empty_hint), 14, Color(0xE6FFFFFF),
                            maxLines = 4, align = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                    Dock(
                        favs = favApps,
                        accent = state.accent,
                        dims = dims,
                        enabled = enabled,
                        movingPkg = moving?.takeIf { it.key == "favs" }?.app?.pkg,
                        onLaunch = { actions.launch(it) },
                        onMenu = { menu = Target(it, "favs") },
                        onOpenDrawer = { drawerOpen = true }
                    )
                } else {
                    if (dims.flat) Spacer(Modifier.weight(1f))
                    LazyColumn(
                        state = listState,
                        modifier = if (dims.flat) Modifier.fillMaxWidth().height(rowArea)
                            else Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(sections, key = { _, s -> s.key }) { index, section ->
                            SectionRow(
                                section = section,
                                index = index,
                                accent = state.accent,
                                dims = dims,
                                enabled = enabled,
                                movingPkg = moving?.takeIf { it.key == section.key }?.app?.pkg,
                                onClick = { actions.launch(it) },
                                onMenu = { menu = Target(it, section.key) }
                            )
                        }
                    }
                }
            }

            // Cajón de apps (modo drawer): sube desde abajo
            AnimatedVisibility(
                visible = drawerOpen,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                AppDrawer(
                    apps = visible,
                    accent = state.accent,
                    dims = dims,
                    movingPkg = moving?.takeIf { it.key == "drawer" }?.app?.pkg,
                    onClick = { actions.launch(it) },
                    onMenu = { menu = Target(it, "drawer") },
                    onClose = { drawerOpen = false }
                )
            }

            // Fondo atenuado detrás del panel (tocar para cerrar)
            AnimatedVisibility(visible = panelOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x33000000))
                        .pointerInput(Unit) { detectTapGestures { panelOpen = false } }
                )
            }

            // Panel lateral: entra deslizando desde la derecha
            AnimatedVisibility(
                visible = panelOpen,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut()
            ) {
                SettingsPanel(state, actions, panelW) { panelOpen = false }
            }

            // Barra de "mover": flechas + Listo
            moving?.let { m ->
                MoveBar(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    label = stringResource(R.string.move_hint, m.app.label),
                    vertical = m.key == "drawer",
                    accent = Neon.forKey(m.app.pkg, state.accent),
                    doneFocus = doneFocus,
                    onMove = { dir ->
                        when (dir) {
                            0 -> doMove(-1)
                            1 -> doMove(1)
                            2 -> doMove(-cols)
                            else -> doMove(cols)
                        }
                    },
                    onDone = { moving = null }
                )
            }
        }
    }

    menu?.let { t ->
        AppMenuDialog(
            app = t.app,
            isFav = t.app.pkg in state.favorites,
            canMove = t.key != "recents",
            accent = Neon.forKey(t.app.pkg, state.accent),
            onDismiss = { menu = null },
            onOpen = { menu = null; actions.launch(t.app) },
            onFav = { state.toggleFavorite(t.app.pkg); menu = null },
            onMove = { menu = null; moving = t },
            onInfo = { menu = null; actions.appInfo(t.app) },
            onUninstall = { menu = null; actions.uninstall(t.app) },
            onHide = { state.hide(t.app.pkg); menu = null }
        )
    }
}

// ------------------------------------------------------------------ barra superior

@Composable
private fun TopBar(state: LauncherState, dims: Dims, enabled: Boolean, onSettings: () -> Unit) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(10_000)
        }
    }
    val time = remember(now, state.use24h) {
        SimpleDateFormat(if (state.use24h) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(now))
    }
    val date = remember(now) {
        SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now))
            .replaceFirstChar { it.uppercase() }
    }
    val clockBrush = Brush.horizontalGradient(listOf(Neon.colors[0], Neon.colors[4], Neon.colors[1]))

    if (dims.compact) {
        // Móvil en vertical: reloj + botón de ajustes arriba; fecha + red debajo
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T(time, 44, bold = true, brush = clockBrush)
                Spacer(Modifier.weight(1f))
                SettingsButton(enabled, iconOnly = true, onClick = onSettings)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { T(date, 16, Color(0xDDFFFFFF)) }
                NetChip(state)
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T(time, 56, bold = true, brush = clockBrush)
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) { T(date, 20, Color(0xDDFFFFFF)) }
            NetChip(state)
            Spacer(Modifier.width(14.dp))
            SettingsButton(enabled, iconOnly = false, onClick = onSettings)
        }
    }
}

@Composable
private fun NetChip(state: LauncherState) {
    if (state.network.isEmpty()) return
    val offline = stringResource(R.string.offline)
    Row(
        Modifier.glass(RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (state.network == offline) Neon.colors[3] else Neon.colors[7])
        )
        Spacer(Modifier.width(8.dp))
        T(state.network, 14, Color(0xDDFFFFFF))
    }
}

@Composable
private fun SettingsButton(enabled: Boolean, iconOnly: Boolean, onClick: () -> Unit) {
    FocusBox(glow = Neon.colors[4], enabled = enabled, focusScale = 1.06f, onClick = onClick) { focused ->
        if (iconOnly) {
            Box(
                Modifier.size(46.dp).glass(CircleShape, focused, Neon.colors[1]),
                contentAlignment = Alignment.Center
            ) { SlidersIcon(Neon.colors[0]) }
        } else {
            Row(
                Modifier
                    .glass(RoundedCornerShape(24.dp), focused, Neon.colors[1])
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SlidersIcon(Neon.colors[0])
                Spacer(Modifier.width(10.dp))
                T(stringResource(R.string.settings), 16)
            }
        }
    }
}

/** Botón inferior del modo cajón: tocar/OK o deslizar hacia arriba abre todas las apps. */
@Composable
private fun DrawerHandle(count: Int, enabled: Boolean, onOpen: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -60f) onOpen() },
                    onVerticalDrag = { _, d -> total += d }
                )
            }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        FocusBox(glow = Neon.colors[0], enabled = enabled, onClick = onOpen) { focused ->
            Row(
                Modifier
                    .glass(RoundedCornerShape(26.dp), focused, Neon.colors[0])
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArrowIcon(2, Neon.colors[0])
                Spacer(Modifier.width(10.dp))
                T(stringResource(R.string.drawer_open, count), 16, bold = true)
            }
        }
    }
}

// ------------------------------------------------------------------ filas y mosaicos

@Composable
private fun SectionRow(
    section: Section,
    index: Int,
    accent: Int,
    dims: Dims,
    enabled: Boolean,
    movingPkg: String?,
    onClick: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit
) {
    val color = Neon.forIndex(index, accent)
    val rowState = rememberLazyListState()

    // Si la app que se está moviendo sale de la zona visible, la fila se desplaza con ella
    val movingIndex = section.apps.indexOfFirst { it.pkg == movingPkg }
    LaunchedEffect(movingPkg, movingIndex) {
        if (movingIndex >= 0 && rowState.layoutInfo.visibleItemsInfo.none { it.index == movingIndex }) {
            rowState.animateScrollToItem((movingIndex - 1).coerceAtLeast(0))
        }
    }

    Column(
        Modifier
            .padding(top = if (dims.compact) 8.dp else 12.dp)
            .fillMaxWidth()
            .then(if (dims.flat) Modifier else Modifier.glassPanel(RoundedCornerShape(24.dp)))
            .padding(
                start = if (dims.flat) 0.dp else 16.dp,
                end = 8.dp,
                top = if (dims.flat) 4.dp else 12.dp,
                bottom = 2.dp
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(if (dims.compact) 16.dp else 18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            T(stringResource(section.titleRes), if (dims.compact) 16 else 18, bold = true)
            Spacer(Modifier.width(8.dp))
            T("${section.apps.size}", 13, Color(0x99FFFFFF))
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (dims.flat) 6.dp else if (dims.compact) 10.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(if (dims.compact) 14.dp else 20.dp)
        ) {
            items(section.apps, key = { it.pkg }) { app ->
                AppTile(
                    app = app,
                    accent = Neon.forKey(app.pkg, accent),
                    enabled = enabled,
                    dims = dims,
                    lifted = movingPkg == app.pkg,
                    onClick = { onClick(app) },
                    onLong = { onMenu(app) }
                )
            }
        }
    }
}

@Composable
private fun AppTile(
    app: AppEntry,
    accent: Color,
    enabled: Boolean,
    dims: Dims,
    lifted: Boolean,
    onClick: () -> Unit,
    onLong: () -> Unit
) {
    val shape = RoundedCornerShape(if (dims.compact) 12.dp else 16.dp)
    val banner = app.banner
    FocusBox(
        modifier = Modifier
            .width(dims.tileW)
            .then(if (lifted) Modifier.graphicsLayer { scaleX = 1.1f; scaleY = 1.1f } else Modifier),
        enabled = enabled,
        glow = accent,
        onLong = onLong,
        onClick = onClick
    ) { focused ->
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .background(if (dims.flat) Color(0x33000000) else Color(0x22FFFFFF))
            ) {
                if (banner != null) {
                    Image(
                        bitmap = banner,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    if (dims.flat) listOf(accent.copy(alpha = 0.38f), Color(0x66000000))
                                    else listOf(accent.copy(alpha = 0.30f), Color(0x26FFFFFF))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = null,
                            modifier = Modifier.size(dims.tileW * 0.34f)
                        )
                    }
                }
                if (focused || lifted) NeonRing(accent, if (dims.compact) 12.dp else 16.dp)
                else Box(Modifier.fillMaxSize().border(1.dp, Color(0x33FFFFFF), shape))
            }
            Spacer(Modifier.height(if (dims.compact) 6.dp else 8.dp))
            T(
                app.label, if (dims.compact) 12 else 14,
                if (focused || lifted) Color.White else Color(0xCCFFFFFF),
                bold = focused || lifted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ------------------------------------------------------------------ mover

@Composable
private fun MoveBar(
    modifier: Modifier,
    label: String,
    vertical: Boolean,
    accent: Color,
    doneFocus: FocusRequester,
    onMove: (Int) -> Unit,
    onDone: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color(0xF2120B2A))
            .border(1.dp, accent, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MoveButton(0, accent) { onMove(0) }
        if (vertical) {
            MoveButton(2, accent) { onMove(2) }
            MoveButton(3, accent) { onMove(3) }
        }
        MoveButton(1, accent) { onMove(1) }
        T(label, 14, maxLines = 1, modifier = Modifier.widthIn(max = 120.dp).padding(horizontal = 4.dp))
        FocusBox(focusRequester = doneFocus, glow = Neon.colors[7], focusScale = 1.08f, onClick = onDone) { focused ->
            Box(
                Modifier
                    .glass(RoundedCornerShape(20.dp), focused, Neon.colors[7])
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) { T(stringResource(R.string.move_done), 15, bold = true) }
        }
    }
}

@Composable
private fun MoveButton(dir: Int, color: Color, onClick: () -> Unit) {
    FocusBox(glow = color, focusScale = 1.12f, onClick = onClick) { focused ->
        Box(
            Modifier.size(40.dp).glass(CircleShape, focused, color),
            contentAlignment = Alignment.Center
        ) { ArrowIcon(dir, color) }
    }
}

// ------------------------------------------------------------------ diálogos

/** Tarjeta de diálogo con desplazamiento vertical (si no cabe en pantalla, se desliza). */
@Composable
fun DialogCard(accent: Color, width: Int, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    Column(
        Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = width.dp)
            .heightIn(max = maxH)
            .clip(shape)
            .background(Color(0xF2120B2A))
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) { content() }
}

@Composable
fun DialogButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    FocusBox(
        modifier = modifier.padding(vertical = 3.dp),
        glow = color,
        focusScale = 1.03f,
        focusRequester = focusRequester,
        onClick = onClick
    ) { focused ->
        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(14.dp), focused, color)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) { T(text, 16, bold = focused) }
    }
}

@Composable
private fun AppMenuDialog(
    app: AppEntry,
    isFav: Boolean,
    canMove: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onFav: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
    onHide: () -> Unit
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        try { first.requestFocus() } catch (_: Exception) {}
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogCard(accent, 360) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(12.dp))
                T(app.label, 19, bold = true)
            }
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.open), Neon.colors[0], focusRequester = first, onClick = onOpen)
            DialogButton(
                stringResource(if (isFav) R.string.fav_remove else R.string.fav_add),
                Neon.colors[6], onClick = onFav
            )
            if (canMove) DialogButton(stringResource(R.string.move), Neon.colors[7], onClick = onMove)
            DialogButton(stringResource(R.string.app_info), Neon.colors[5], onClick = onInfo)
            DialogButton(stringResource(R.string.hide), Neon.colors[4], onClick = onHide)
            DialogButton(stringResource(R.string.uninstall), Neon.colors[3], onClick = onUninstall)
        }
    }
}

// ------------------------------------------------------------------ dock (modo cajón)

/** Barra de cristal con las favoritas y el botón del cajón. Deslizar hacia arriba abre el cajón. */
@Composable
private fun Dock(
    favs: List<AppEntry>,
    accent: Int,
    dims: Dims,
    enabled: Boolean,
    movingPkg: String?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val iconSize = if (dims.compact) 54.dp else 64.dp
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 14.dp)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -50f) onOpenDrawer() },
                    onVerticalDrag = { _, d -> total += d }
                )
            }
            .glassPanel(RoundedCornerShape(32.dp)),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(favs, key = { it.pkg }) { app ->
                val color = Neon.forKey(app.pkg, accent)
                FocusBox(
                    modifier = Modifier
                        .size(iconSize)
                        .then(if (movingPkg == app.pkg) Modifier.graphicsLayer { scaleX = 1.12f; scaleY = 1.12f } else Modifier),
                    enabled = enabled,
                    glow = color,
                    onLong = { onMenu(app) },
                    onClick = { onLaunch(app) }
                ) { focused ->
                    Box(Modifier.fillMaxSize()) {
                        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.fillMaxSize())
                        if (focused || movingPkg == app.pkg) NeonRing(color, 14.dp, 3.dp)
                    }
                }
            }
            item {
                FocusBox(glow = Neon.colors[0], enabled = enabled, focusScale = 1.1f, onClick = onOpenDrawer) { focused ->
                    Box(
                        Modifier.size(iconSize).glass(RoundedCornerShape(16.dp), focused, Neon.colors[0]),
                        contentAlignment = Alignment.Center
                    ) { AppsGridIcon(iconSize * 0.5f) }
                }
            }
        }
    }
}
