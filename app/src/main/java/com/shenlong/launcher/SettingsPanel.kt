package com.shenlong.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * Panel lateral de ajustes. Entra deslizando desde la derecha y su contenido se desplaza
 * verticalmente con el D-pad (arriba/abajo) o con el dedo. Atrás lo cierra.
 */
@Composable
fun SettingsPanel(state: LauncherState, actions: HomeActions, panelWidth: Dp, onClose: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(320)
        try { first.requestFocus() } catch (_: Exception) {}
    }
    var urlDialog by remember { mutableStateOf(false) }
    var donateDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val version = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }
        catch (_: Exception) { "" }
    }
    val c = Neon.colors

    Box(
        Modifier
            .fillMaxHeight()
            .width(panelWidth)
            .background(Brush.horizontalGradient(listOf(Color(0xE60C0720), Color(0xF0150B33))))
            .drawBehind {
                drawRect(Brush.verticalGradient(Neon.colors), size = Size(3.dp.toPx(), size.height))
            }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                T(
                    stringResource(R.string.settings), 30, bold = true,
                    brush = Brush.horizontalGradient(listOf(c[0], c[4], c[1], c[3]))
                )
            }

            // ---------------- Fondo ----------------
            item { SectionTitle(stringResource(R.string.sec_background), c[0]) }
            item { Caption(stringResource(R.string.sec_images)) }
            item { ThumbRow(Builtin.images, state, first) }
            item { Caption(stringResource(R.string.sec_videos)) }
            item { ThumbRow(Builtin.videos, state, null) }
            item { ActionRow(stringResource(R.string.set_pick_file), null, c[5]) { actions.pickFile() } }
            item { ActionRow(stringResource(R.string.set_url), null, c[4]) { urlDialog = true } }
            item {
                ActionRow(stringResource(R.string.set_no_bg), null, c[7]) {
                    state.setBackground(Prefs.BG_DEFAULT, null)
                }
            }
            item { Caption(stringResource(R.string.set_dim)) }
            item {
                val values = listOf(0, 20, 40, 60, 80)
                ChipRow(values.map { "$it%" }, values.indexOf(state.dim), c[6]) { state.updateDim(values[it]) }
            }

            // ---------------- Apariencia ----------------
            item { SectionTitle(stringResource(R.string.sec_look), c[1]) }
            item {
                Caption(
                    stringResource(R.string.set_neon) +
                        if (state.accent == 0) " · " + stringResource(R.string.color_multi) else ""
                )
            }
            item { NeonSwatches(state) }
            item { Caption(stringResource(R.string.set_layout)) }
            item {
                ChipRow(
                    listOf(stringResource(R.string.layout_rows), stringResource(R.string.layout_drawer)),
                    state.layout, c[0]
                ) { state.updateLayout(it) }
            }
            item { Caption(stringResource(R.string.set_rows_size)) }
            item {
                val values = listOf(25, 35, 50, 100)
                ChipRow(
                    listOf("25%", "35%", "50%", stringResource(R.string.rows_full)),
                    values.indexOf(state.rowsPct), c[2]
                ) { state.updateRowsPct(values[it]) }
            }
            item {
                ActionRow(
                    stringResource(R.string.set_24h),
                    stringResource(if (state.use24h) R.string.on else R.string.off),
                    c[2]
                ) { state.toggle24h() }
            }
            item {
                ActionRow(
                    stringResource(R.string.set_restore_hidden),
                    stringResource(R.string.hidden_count, state.hidden.size),
                    c[8]
                ) { state.restoreHidden() }
            }

            // ---------------- Sistema ----------------
            item { SectionTitle(stringResource(R.string.sec_system), c[3]) }
            item { ActionRow(stringResource(R.string.set_kill), null, c[3]) { actions.freeMemory() } }
            item {
                ActionRow(stringResource(R.string.set_default_launcher), null, c[0]) {
                    actions.openDefaultLauncherSettings()
                }
            }
            item { ActionRow(stringResource(R.string.set_wifi), null, c[5]) { actions.openWifiSettings() } }
            item { ActionRow(stringResource(R.string.set_system), null, c[4]) { actions.openSystemSettings() } }
            item { ActionRow(stringResource(R.string.donate), stringResource(R.string.donate_sub), c[1]) { donateDialog = true } }
            item { ActionRow(stringResource(R.string.about), "Shenlong Launcher $version", c[1]) { } }
            item { T(stringResource(R.string.close_hint), 13, Color(0x88FFFFFF)) }
        }
    }

    if (donateDialog) DonateDialog(c[1]) { donateDialog = false }

    if (urlDialog) {
        UrlDialog(
            initial = state.bgSource?.takeIf { it.startsWith("http") } ?: "",
            color = c[4],
            onDismiss = { urlDialog = false },
            onConfirm = { url ->
                urlDialog = false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    state.setBackground(if (looksLikeVideo(url)) Prefs.BG_VIDEO else Prefs.BG_IMAGE, url)
                }
            }
        )
    }
}

private fun looksLikeVideo(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return listOf(".mp4", ".mov", ".m4v", ".webm", ".mkv", ".3gp", ".m3u8", ".ts").any { path.endsWith(it) }
}

// ------------------------------------------------------------------ piezas

@Composable
private fun SectionTitle(text: String, color: Color) {
    Row(Modifier.padding(top = 14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(20.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(10.dp))
        T(text, 20, bold = true)
    }
}

@Composable
private fun Caption(text: String) {
    T(text, 14, Color(0xB3FFFFFF), modifier = Modifier.padding(start = 4.dp))
}

@Composable
private fun ActionRow(title: String, subtitle: String?, color: Color, onClick: () -> Unit) {
    FocusBox(Modifier.fillMaxWidth(), glow = color, focusScale = 1.03f, onClick = onClick) { focused ->
        Column(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(14.dp), focused, color)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            T(title, 17, maxLines = 2)
            if (!subtitle.isNullOrEmpty()) T(subtitle, 13, Color(0xAAFFFFFF))
        }
    }
}

@Composable
private fun ChipRow(labels: List<String>, selected: Int, color: Color, onSelect: (Int) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
    ) {
        itemsIndexed(labels) { i, label ->
            FocusBox(glow = color, onClick = { onSelect(i) }) { focused ->
                Box(
                    Modifier
                        .glass(RoundedCornerShape(20.dp), focused || i == selected, color)
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) { T(label, 15, bold = i == selected) }
            }
        }
    }
}

@Composable
private fun NeonSwatches(state: LauncherState) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    ) {
        items(Neon.colors.size + 1) { i ->
            val color: Color? = if (i == 0) null else Neon.colors[i - 1]
            val fill: Brush = if (color == null) {
                Brush.sweepGradient(Neon.colors + Neon.colors[0])
            } else {
                SolidColor(color)
            }
            FocusBox(glow = color ?: Neon.colors[0], focusScale = 1.2f, onClick = { state.updateAccent(i) }) { focused ->
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .border(
                            if (state.accent == i) 3.dp else if (focused) 2.dp else 0.dp,
                            Color.White,
                            CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun ThumbRow(items: List<Builtin.Item>, state: LauncherState, firstFocus: FocusRequester?) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)
    ) {
        itemsIndexed(items) { i, item ->
            val source = Builtin.sourceOf(item)
            val selected = state.bgMode != Prefs.BG_DEFAULT && state.bgSource == source
            val color = Neon.forIndex(i + (if (item.isVideo) 4 else 0), state.accent)
            val shape = RoundedCornerShape(12.dp)
            FocusBox(
                modifier = Modifier.width(170.dp),
                glow = color,
                focusRequester = if (i == 0) firstFocus else null,
                onClick = {
                    state.setBackground(if (item.isVideo) Prefs.BG_VIDEO else Prefs.BG_IMAGE, source)
                }
            ) { focused ->
                Column {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape)) {
                        Image(
                            painter = painterResource(item.thumb),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.isVideo) PlayBadge()
                        if (selected) CheckBadge(color)
                        if (focused) NeonRing(color, 12.dp, 3.dp)
                    }
                    Spacer(Modifier.height(6.dp))
                    T(
                        stringResource(item.nameRes), 13,
                        if (focused || selected) Color.White else Color(0xBBFFFFFF),
                        bold = selected,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UrlDialog(initial: String, color: Color, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        try { fr.requestFocus() } catch (_: Exception) {}
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogCard(color, 520) {
            T(stringResource(R.string.set_url), 20, bold = true)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(color),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().focusRequester(fr)
                )
                if (text.isEmpty()) T(stringResource(R.string.set_url_hint), 16, Color(0x66FFFFFF))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(stringResource(R.string.cancel), Neon.colors[3], Modifier.weight(1f)) { onDismiss() }
                DialogButton(stringResource(R.string.ok), Neon.colors[7], Modifier.weight(1f)) { onConfirm(text.trim()) }
            }
        }
    }
}

private const val DONATE_CARD = "5195377314527450"
private const val DONATE_CLABE = "638180010171917003"

@Composable
private fun DonateDialog(color: Color, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        try { first.requestFocus() } catch (_: Exception) {}
    }
    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogCard(color, 460) {
            T(stringResource(R.string.donate), 20, bold = true)
            Spacer(Modifier.height(10.dp))
            Image(
                painter = painterResource(R.drawable.donation),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(12.dp))
            DialogButton(stringResource(R.string.donate_copy_card), Neon.colors[0], focusRequester = first) { copy(DONATE_CARD) }
            DialogButton(stringResource(R.string.donate_copy_clabe), Neon.colors[4]) { copy(DONATE_CLABE) }
            DialogButton(stringResource(R.string.close), Neon.colors[3]) { onDismiss() }
        }
    }
}
