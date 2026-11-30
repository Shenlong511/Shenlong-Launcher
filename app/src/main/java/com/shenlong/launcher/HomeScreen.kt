package com.shenlong.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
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

private data class Section(val key: String, val titleRes: Int, val apps: List<AppEntry>)

@Composable
fun HomeScreen(state: LauncherState, actions: HomeActions) {
    var panelOpen by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val sections = remember(state.apps, state.hidden, state.favorites, state.recents) {
        val visible = state.apps.filter { it.pkg !in state.hidden }
        val byPkg = visible.associateBy { it.pkg }
        listOf(
            Section("recents", R.string.row_recents, state.recents.mapNotNull { byPkg[it] }),
            Section("favs", R.string.row_favorites, state.favorites.mapNotNull { byPkg[it] }),
            Section("games", R.string.row_games, visible.filter { it.kind == Kind.GAME }),
            Section("stream", R.string.row_streaming, visible.filter { it.kind == Kind.STREAM }),
            Section("tools", R.string.row_tools, visible.filter { it.kind == Kind.TOOL }),
            Section("all", R.string.row_all, visible)
        ).filter { it.apps.isNotEmpty() }
    }

    // Atrás: cierra el panel; si no, vuelve al inicio de la lista (un launcher no se "cierra")
    BackHandler {
        if (panelOpen) panelOpen = false
        else scope.launch { listState.animateScrollToItem(0) }
    }

    val enabled = !panelOpen

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF05030F), Color(0xFF14083A), Color(0xFF0B1A4A))))
    ) {
        // Fondo: degradado / imagen / video
        AndroidView(
            factory = { ctx -> BackgroundView(ctx).also { actions.registerBackground(it) } },
            update = {
                it.setDim(state.dim)
                it.apply(state.bgMode, state.bgSource)
            },
            modifier = Modifier.fillMaxSize()
        )
        // Velo para que el texto siempre se lea
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x99000000), Color(0x1A000000), Color(0xCC000000))
                    )
                )
        )

        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp)) {
            TopBar(state, enabled) { panelOpen = true }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp)
            ) {
                itemsIndexed(sections, key = { _, s -> s.key }) { index, section ->
                    SectionRow(
                        section = section,
                        index = index,
                        accent = state.accent,
                        enabled = enabled,
                        onClick = { actions.launch(it) },
                        onMenu = { menuApp = it }
                    )
                }
            }
        }

        // Fondo atenuado detrás del panel (tocar para cerrar)
        AnimatedVisibility(visible = panelOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x77000000))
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
            SettingsPanel(state, actions) { panelOpen = false }
        }
    }

    menuApp?.let { app ->
        AppMenuDialog(
            app = app,
            isFav = app.pkg in state.favorites,
            accent = Neon.forKey(app.pkg, state.accent),
            onDismiss = { menuApp = null },
            onOpen = { menuApp = null; actions.launch(app) },
            onFav = { state.toggleFavorite(app.pkg); menuApp = null },
            onInfo = { menuApp = null; actions.appInfo(app) },
            onUninstall = { menuApp = null; actions.uninstall(app) },
            onHide = { state.hide(app.pkg); menuApp = null }
        )
    }
}

// ------------------------------------------------------------------ barra superior

@Composable
private fun TopBar(state: LauncherState, enabled: Boolean, onSettings: () -> Unit) {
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
    val offline = stringResource(R.string.offline)

    Row(
        Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(
            time, 56, bold = true,
            brush = Brush.horizontalGradient(listOf(Neon.colors[0], Neon.colors[4], Neon.colors[1]))
        )
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            T(date, 20, Color(0xDDFFFFFF))
        }
        if (state.network.isNotEmpty()) {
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
            Spacer(Modifier.width(14.dp))
        }
        FocusBox(glow = Neon.colors[4], enabled = enabled, focusScale = 1.06f, onClick = onSettings) { focused ->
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

// ------------------------------------------------------------------ filas y mosaicos

@Composable
private fun SectionRow(
    section: Section,
    index: Int,
    accent: Int,
    enabled: Boolean,
    onClick: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit
) {
    val color = Neon.forIndex(index, accent)
    Column(Modifier.padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            T(stringResource(section.titleRes), 18, bold = true)
            Spacer(Modifier.width(8.dp))
            T("${section.apps.size}", 14, Color(0x99FFFFFF))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(section.apps, key = { it.pkg }) { app ->
                AppTile(
                    app = app,
                    accent = Neon.forKey(app.pkg, accent),
                    enabled = enabled,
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
    onClick: () -> Unit,
    onLong: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val banner = app.banner
    FocusBox(
        modifier = Modifier.width(190.dp),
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
                    .background(Color(0x33000000))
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
                                Brush.linearGradient(listOf(accent.copy(alpha = 0.38f), Color(0x66000000)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(64.dp))
                    }
                }
                if (focused) NeonRing(accent, 16.dp)
                else Box(Modifier.fillMaxSize().border(1.dp, Color(0x33FFFFFF), shape))
            }
            Spacer(Modifier.height(8.dp))
            T(
                app.label, 14,
                if (focused) Color.White else Color(0xCCFFFFFF),
                bold = focused,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ------------------------------------------------------------------ diálogos

@Composable
fun DialogCard(accent: Color, width: Int, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .width(width.dp)
            .clip(shape)
            .background(Color(0xF2120B2A))
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
            .padding(20.dp)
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
        modifier = modifier.padding(vertical = 4.dp),
        glow = color,
        focusScale = 1.04f,
        focusRequester = focusRequester,
        onClick = onClick
    ) { focused ->
        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(14.dp), focused, color)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { T(text, 17, bold = focused) }
    }
}

@Composable
private fun AppMenuDialog(
    app: AppEntry,
    isFav: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onFav: () -> Unit,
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
                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                T(app.label, 20, bold = true)
            }
            Spacer(Modifier.height(14.dp))
            DialogButton(stringResource(R.string.open), Neon.colors[0], focusRequester = first, onClick = onOpen)
            DialogButton(
                stringResource(if (isFav) R.string.fav_remove else R.string.fav_add),
                Neon.colors[6], onClick = onFav
            )
            DialogButton(stringResource(R.string.app_info), Neon.colors[5], onClick = onInfo)
            DialogButton(stringResource(R.string.hide), Neon.colors[4], onClick = onHide)
            DialogButton(stringResource(R.string.uninstall), Neon.colors[3], onClick = onUninstall)
        }
    }
}
