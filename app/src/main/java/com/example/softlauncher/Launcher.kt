package com.example.softlauncher

import android.content.*
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class Ov { NONE, START, CONTROL, DRAWER }

@Composable
fun HomeItem(
    st: S, app: App, col: Int, row: Int, cellW: Dp, cellH: Dp, dragged: Boolean, dragOff: Offset,
    onStart: () -> Unit, onDrag: (Offset) -> Unit, onEnd: () -> Unit, onTap: () -> Unit, onMenu: () -> Unit
) {
    val d = LocalDensity.current
    val bx = with(d) { (cellW * col).toPx() }
    val by = with(d) { (cellH * row).toPx() }
    val startNow by rememberUpdatedState(onStart)
    val dragNow by rememberUpdatedState(onDrag)
    val endNow by rememberUpdatedState(onEnd)
    val size = minOf(st.icon.dp, cellH - (if (st.labels) 20.dp else 6.dp), cellW - 8.dp)
    Box(
        Modifier
            .offset { IntOffset((bx + if (dragged) dragOff.x else 0f).roundToInt(), (by + if (dragged) dragOff.y else 0f).roundToInt()) }
            .size(cellW, cellH).zIndex(if (dragged) 1f else 0f)
            .tactile(onLong = if (st.locked) onMenu else null, onTap = onTap)
            .pointerInput(st.locked) {
                if (!st.locked) detectDragGesturesAfterLongPress(
                    onDragStart = { startNow() },
                    onDrag = { c, delta -> c.consume(); dragNow(delta) },
                    onDragEnd = { endNow() },
                    onDragCancel = { endNow() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            IconTile(st, app, size)
            if (st.labels) AppLabel(app.label)
        }
    }
}

@Composable
fun Tile(label: String, active: Boolean, st: S, modifier: Modifier, onTap: () -> Unit) {
    Box(
        modifier.height(56.dp).tactile(onTap = onTap).clip(RoundedCornerShape(minOf(st.corner, 20).dp))
            .background(if (active) Accent.copy(.28f) else Color.White.copy(.07f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, color = Color.White, fontSize = 11.sp)
            Box(
                Modifier.width(14.dp).height(4.dp)
                    .then(if (active) Modifier.shadow(6.dp, CircleShape, ambientColor = Accent, spotColor = Accent) else Modifier)
                    .clip(CircleShape).background(if (active) Accent else Color.White.copy(.2f))
            )
        }
    }
}

@Composable
fun LauncherRoot() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(ctx) }
    var st by remember { mutableStateOf(prefs.load()) }
    fun upd(n: S) { st = n; prefs.save(n) }

    var apps by remember { mutableStateOf<List<App>>(emptyList()) }
    LaunchedEffect(Unit) { apps = loadApps(ctx) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { scope.launch { apps = loadApps(ctx) } }
        }
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package")
        }
        ContextCompat.registerReceiver(ctx, r, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { ctx.unregisterReceiver(r) }
    }
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }

    var ov by remember { mutableStateOf(Ov.NONE) }
    var menu by remember { mutableStateOf<App?>(null) }
    var query by remember { mutableStateOf("") }
    var dq by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(setOf<String>()) }
    var dragPkg by remember { mutableStateOf<String?>(null) }
    var dragOff by remember { mutableStateOf(Offset.Zero) }
    val sys = rememberSys()

    fun open(a: App) { launchApp(ctx, a.pkg); running = running + a.pkg; ov = Ov.NONE; query = "" }
    fun addHome(p: String) {
        if (p in st.home) return
        val free = (0 until st.rows * st.cols).firstOrNull { it !in st.home.values }
        if (free == null) { Toast.makeText(ctx, "Home screen is full", Toast.LENGTH_SHORT).show(); return }
        upd(st.copy(home = st.home + (p to free)))
    }
    fun togglePin(p: String) = upd(
        st.copy(dock = if (p in st.dock) st.dock - p else if (st.dock.size < 8) st.dock + p else st.dock)
    )
    fun setGrid(r: Int, c: Int) {
        val n = st.copy(rows = r.coerceIn(2, 6), cols = c.coerceIn(2, 6))
        upd(n.copy(home = n.home.entries.sortedBy { it.value }.take(n.rows * n.cols)
            .mapIndexed { i, e -> e.key to i }.toMap()))
    }

    BackHandler(ov != Ov.NONE || menu != null || query.isNotEmpty()) {
        if (menu != null) menu = null else if (ov != Ov.NONE) ov = Ov.NONE else query = ""
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(bgColors(st.bg)))) {
        val rootH = maxHeight
        val m = st.margin.dp
        if (st.deco) Decor()

        // ---------- Home grid (right aligned) ----------
        BoxWithConstraints(
            Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.55f).fillMaxHeight()
                .padding(top = m + 52.dp, bottom = m + 76.dp, end = 12.dp, start = 8.dp)
        ) {
            val cw = maxWidth / st.cols
            val ch = maxHeight / st.rows
            val cwPx = with(LocalDensity.current) { cw.toPx() }
            val chPx = with(LocalDensity.current) { ch.toPx() }
            fun drop(pkg: String) {
                val idx = st.home[pkg] ?: return
                val c = idx % st.cols; val r = idx / st.cols
                val tc = ((c * cwPx + dragOff.x + cwPx / 2) / cwPx).toInt().coerceIn(0, st.cols - 1)
                val tr = ((r * chPx + dragOff.y + chPx / 2) / chPx).toInt().coerceIn(0, st.rows - 1)
                val t = tr * st.cols + tc
                if (t !in st.home.values) upd(st.copy(home = st.home + (pkg to t)))
            }
            st.home.forEach { (pkg, idx) ->
                val a = byPkg[pkg] ?: return@forEach
                key(pkg) {
                    HomeItem(
                        st, a, idx % st.cols, idx / st.cols, cw, ch, dragPkg == pkg, dragOff,
                        onStart = { dragPkg = pkg; dragOff = Offset.Zero },
                        onDrag = { dragOff += it },
                        onEnd = {
                            val p = dragPkg
                            if (p != null) { if (dragOff.getDistance() < 24f) menu = byPkg[p] else drop(p) }
                            dragPkg = null; dragOff = Offset.Zero
                        },
                        onTap = { open(a) }, onMenu = { menu = a }
                    )
                }
            }
        }

        // ---------- Status bar ----------
        Panel(st, Modifier.align(Alignment.TopCenter).padding(top = m + 4.dp).fillMaxWidth(0.62f).height(40.dp), pill = true) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(sys.time, color = Color.White, fontSize = 14.sp)
                    Text(sys.date, color = Dim, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (sys.wifi) "Wi-Fi" else "No Wi-Fi", color = if (sys.wifi) Color.White else Dim, fontSize = 12.sp)
                    Text((if (sys.charging) "⚡ " else "") + "${sys.pct}%", color = Color.White, fontSize = 12.sp)
                    Box(Modifier.size(26.dp).tactile { expandNotifications(ctx) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Notifications, "Notifications", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // ---------- Scrim ----------
        if (ov != Ov.NONE) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { ov = Ov.NONE } })

        // ---------- Drawer handle ----------
        if (ov != Ov.DRAWER) Box(
            Modifier.align(Alignment.CenterEnd).width(30.dp).height(120.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dx -> if (dx < -4f) ov = Ov.DRAWER }
                }
                .pointerInput(Unit) { detectTapGestures { ov = Ov.DRAWER } },
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(Modifier.padding(end = 4.dp).width(6.dp).height(56.dp).clip(CircleShape).background(Color.White.copy(.35f)))
        }

        // ---------- Drawer ----------
        AnimatedVisibility(
            ov == Ov.DRAWER, Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut()
        ) {
            Panel(st, Modifier.width(320.dp).fillMaxHeight().padding(top = m + 52.dp, bottom = m + 76.dp).padding(end = m)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchPill(dq, "Search all apps", Modifier.fillMaxWidth().height(38.dp)) { dq = it }
                    val list = if (dq.isBlank()) apps else apps.filter { it.label.contains(dq, true) }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(list, key = { it.pkg }) { a ->
                            Row(
                                Modifier.fillMaxWidth().tactile(onLong = { menu = a }, onTap = { open(a) }).padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconTile(st, a, 42.dp)
                                Text(a.label, color = Color.White, fontSize = 14.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // ---------- Search results ----------
        if (query.isNotBlank()) {
            val res = apps.filter { it.label.contains(query, true) }.take(6)
            Panel(st, Modifier.align(Alignment.BottomStart).padding(start = m + 70.dp, bottom = m + 72.dp).width(280.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (res.isEmpty()) Text("No apps found", color = Dim, fontSize = 13.sp)
                    res.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().tactile(onLong = { menu = a }, onTap = { open(a) }).padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconTile(st, a, 36.dp)
                            Text(a.label, color = Color.White, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // ---------- Start / UI Studio ----------
        if (ov == Ov.START) Panel(
            st, Modifier.align(Alignment.BottomStart).padding(start = m, bottom = m + 72.dp).width(360.dp)
                .heightIn(max = rootH - m - 130.dp)
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("UI Studio", color = Color.White, fontSize = 18.sp)
                Text("Window skin", color = Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Acrylic", "Retro", "Flat").forEachIndexed { i, n -> Chip(n, st.skin == i) { upd(st.copy(skin = i)) } }
                }
                SliderRow("Corner roundness: ${st.corner}dp", st.corner.toFloat(), 12f..28f) { upd(st.copy(corner = it.roundToInt())) }
                SliderRow("Taskbar margin: ${st.margin}dp", st.margin.toFloat(), 0f..24f) { upd(st.copy(margin = it.roundToInt())) }
                SliderRow("Glass opacity: ${(st.opacity * 100).roundToInt()}%", st.opacity, 0.3f..1f) { upd(st.copy(opacity = it)) }
                SliderRow("Icon size: ${st.icon}dp", st.icon.toFloat(), 40f..72f) { upd(st.copy(icon = it.roundToInt())) }
                ToggleRow("Dot grid & glow decorations", st.deco) { upd(st.copy(deco = it)) }
                ToggleRow("Show labels", st.labels) { upd(st.copy(labels = it)) }
                ToggleRow("Lock desktop layout", st.locked) { upd(st.copy(locked = it)) }
                Stepper("Grid rows", st.rows) { setGrid(it, st.cols) }
                Stepper("Grid columns", st.cols) { setGrid(st.rows, it) }
                Text("Background", color = Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Midnight", "Aurora", "Graphite").forEachIndexed { i, n -> Chip(n, st.bg == i) { upd(st.copy(bg = i)) } }
                }
                MenuRow("Android System Settings") { safeStart(ctx, Intent(Settings.ACTION_SETTINGS)); ov = Ov.NONE }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Export JSON", false) {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("launcher", st.toJson()))
                        Toast.makeText(ctx, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    }
                    Chip("Import JSON", false) {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        val t = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                        val n = parseS(t)
                        if (n != null) { upd(n); Toast.makeText(ctx, "Imported", Toast.LENGTH_SHORT).show() }
                        else Toast.makeText(ctx, "Clipboard has no valid layout JSON", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        // ---------- Control center ----------
        if (ov == Ov.CONTROL) Panel(st, Modifier.align(Alignment.BottomEnd).padding(end = m, bottom = m + 72.dp).width(330.dp)) {
            val am = remember { ctx.getSystemService(AudioManager::class.java) }
            val volMax = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }
            var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
            var bright by remember {
                mutableFloatStateOf(try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f } catch (e: Exception) { 0.6f })
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile("Wi-Fi", sys.wifi, st, Modifier.weight(1f)) {
                        safeStart(ctx, Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS))
                    }
                    Tile("Bluetooth", sys.bt, st, Modifier.weight(1f)) { safeStart(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                    Tile("Rotation", sys.rot, st, Modifier.weight(1f)) {
                        if (Settings.System.canWrite(ctx)) {
                            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (sys.rot) 0 else 1)
                            sys.rot = !sys.rot
                        } else writeSettingsScreen(ctx)
                    }
                    Tile("Alerts", false, st, Modifier.weight(1f)) { expandNotifications(ctx); ov = Ov.NONE }
                }
                SliderRow("Brightness", bright, 0.05f..1f) {
                    bright = it
                    if (Settings.System.canWrite(ctx)) {
                        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (it * 255).roundToInt())
                    } else ctx.findActivity()?.window?.let { w ->
                        w.attributes = w.attributes.apply { screenBrightness = it }
                    }
                }
                SliderRow("Volume", vol, 0f..volMax) {
                    vol = it
                    try { am.setStreamVolume(AudioManager.STREAM_MUSIC, it.roundToInt(), 0) } catch (e: Exception) { }
                }
            }
        }

        // ---------- Taskbar ----------
        Panel(st, Modifier.align(Alignment.BottomCenter).padding(horizontal = m, vertical = m).fillMaxWidth().height(64.dp)) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier.size(44.dp).tactile { ov = if (ov == Ov.START) Ov.NONE else Ov.START }
                        .clip(RoundedCornerShape(minOf(st.corner, 22).dp))
                        .background(if (ov == Ov.START) Accent.copy(.3f) else Color.White.copy(.08f)),
                    contentAlignment = Alignment.Center
                ) { StartLogo() }
                st.dock.forEach { p ->
                    val a = byPkg[p] ?: return@forEach
                    Column(
                        Modifier.tactile(onLong = { menu = a }, onTap = { open(a) }),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        IconTile(st, a, 42.dp)
                        Box(
                            Modifier.width(if (p in running) 16.dp else 6.dp).height(4.dp)
                                .then(if (p in running) Modifier.shadow(6.dp, CircleShape, ambientColor = Accent, spotColor = Accent) else Modifier)
                                .clip(CircleShape).background(if (p in running) Accent else Color.White.copy(.2f))
                        )
                    }
                }
                SearchPill(query, "Search apps", Modifier.width(190.dp).height(40.dp)) { query = it }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.tactile { ov = if (ov == Ov.CONTROL) Ov.NONE else Ov.CONTROL }.clip(CircleShape)
                        .background(if (ov == Ov.CONTROL) Accent.copy(.3f) else Color.White.copy(.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(if (sys.wifi) "Wi-Fi" else "—", color = Color.White, fontSize = 12.sp)
                    Text("${sys.pct}%", color = Color.White, fontSize = 12.sp)
                    Text(sys.time, color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // ---------- Context menu ----------
        menu?.let { a ->
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(.35f)).pointerInput(Unit) { detectTapGestures { menu = null } },
                contentAlignment = Alignment.Center
            ) {
                Panel(st, Modifier.width(270.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconTile(st, a, 36.dp)
                            Text(a.label, color = Color.White, fontSize = 15.sp, maxLines = 1)
                        }
                        if (a.pkg in st.home) MenuRow("Remove from Home") { upd(st.copy(home = st.home - a.pkg)); menu = null }
                        else MenuRow("Add to Home") { addHome(a.pkg); menu = null }
                        MenuRow(if (a.pkg in st.dock) "Unpin from Taskbar" else "Pin to Taskbar") { togglePin(a.pkg); menu = null }
                        MenuRow("App Info") { appInfo(ctx, a.pkg); menu = null }
                        MenuRow("Uninstall") { uninstall(ctx, a.pkg); menu = null }
                    }
                }
            }
        }
    }
}
