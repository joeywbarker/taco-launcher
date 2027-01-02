package com.pockettaco.salsa.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The apps drawer, one screen shared by Taco mode and the full-screen home.
 * It wears the selected theme set's palette and shapes, the same way themed
 * game lists do: Neon cut corners and glow colours, Video Store ticket yellow,
 * Comics ink panels, Black and Gold serif and hairlines, Classic bright blue.
 * Category chips across the top (L and R jump between them), pinned favorites,
 * search with the Taco keyboard, grid/list/compact views (Select cycles),
 * sorting, and a per-app menu on long-press, Y or Start. Every panel is drawn
 * inside the layout, so nothing ever goes under the Taco Line.
 */

/** Drawer colours and shape for the current theme set. */
class DrawerStyle(
    val shape: Shape,
    val main: Color, val bright: Color, val text: Color, val dim: Color,
    val card: Color, val line: Color, val lit: Color, val onMain: Color,
    val heading: FontFamily, val panelBg: Color,
)

fun drawerStyle(): DrawerStyle {
    val theme = Custom.theme
    if (theme == Theme.CLASSIC) return DrawerStyle(
        shape = RoundedCornerShape(16.dp),
        main = Color(0xFF3DDCFF), bright = Color(0xFFFFD25A),
        text = TextBright, dim = TextDim,
        card = Color.White.copy(alpha = 0.07f), line = Color.White.copy(alpha = 0.14f),
        lit = Color(0xFF1B2A4A), onMain = Color(0xFF06121F),
        heading = FontFamily.Default, panelBg = Color(0xFF0B1030),
    )
    val pal = paletteFor(theme)
    return DrawerStyle(
        shape = when (theme) {
            Theme.NEON -> CutCornerShape(10.dp)
            Theme.COMIC -> RoundedCornerShape(6.dp)
            Theme.VIDEO_STORE -> RoundedCornerShape(8.dp)
            else -> RoundedCornerShape(14.dp)
        },
        main = pal.main, bright = pal.bright, text = pal.text, dim = pal.dim,
        card = pal.card.copy(alpha = 0.88f), line = pal.line, lit = pal.lit,
        onMain = pal.onMain, heading = pal.heading, panelBg = pal.bg,
    )
}

@Composable
fun AppsDrawer(
    activity: MainActivity,
    emulators: List<Emulator>,
    /** True above the Taco Line: apps open fitted, popup warning may show. */
    tacoMode: Boolean,
    onGetMoreEmulators: () -> Unit,
    onBack: () -> Unit,
    initialTab: AppTab? = null,
    startSearch: Boolean = false,
) {
    AppStore.init(activity)
    val style = drawerStyle()
    var tab by remember { mutableStateOf(initialTab ?: AppStore.lastTab) }
    var query by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(startSearch) }
    var view by remember { mutableStateOf(activity.settings.appsView) }
    var sort by remember { mutableStateOf(activity.settings.appsSort) }
    var menuPkg by remember { mutableStateOf<String?>(null) }
    var categoryPkg by remember { mutableStateOf<String?>(null) }
    var renamePkg by remember { mutableStateOf<String?>(null) }
    var focusedPkg by remember { mutableStateOf<String?>(null) }
    var focusZone by remember { mutableStateOf("chip") }

    val apps by AppCache.apps
    val loading by AppCache.loading
    LaunchedEffect(Unit) { AppCache.warmUp(activity); AppCache.refreshInBackground(activity) }

    // Until the full list lands, the emulators we already know about stand in,
    // so the drawer opens at once and fills in around them.
    val knownApps = remember(apps, emulators) {
        apps ?: emulators.map { AppInfo(it.name, it.pkg, isEmulator = true) }
    }
    val prefs = AppStore.snapshot()
    val items = remember(knownApps, prefs) { appItems(knownApps, prefs) }
    val showHidden = activity.settings.appsShowHidden
    val counts = remember(items, showHidden) { appTabCounts(items, showHidden) }
    val shown = remember(items, tab, query, sort, showHidden) {
        visibleApps(items, tab, query, sort, showHidden)
    }
    val pinned = remember(items) { favoriteApps(items) }
    // Which systems each emulator plays right now, for the Emulators tab rows.
    val usedFor = remember(emulators) {
        emulators.associate { emu ->
            emu.pkg to SYSTEMS.filter { currentEmulator(activity, it, emulators)?.pkg == emu.pkg }
                .map { lookFor(it.id).short }
        }
    }

    val chipRequesters = rememberFocusRequesters(AppTab.entries.size)
    val firstItem = remember { FocusRequester() }
    var firstTab by remember { mutableStateOf(true) }
    LaunchedEffect(tab) {
        AppStore.lastTab = tab
        if (firstTab) {
            firstTab = false
            withFrameNanos { }
            runCatching { chipRequesters[tab.ordinal].requestFocus() }
        } else if (menuPkg == null && !typing) {
            withFrameNanos { }
            // Keep focus in the zone you were using: chips stay on chips,
            // apps land on the first app of the new tab.
            runCatching {
                if (focusZone == "chip") chipRequesters[tab.ordinal].requestFocus()
                else firstItem.requestFocus()
            }
        }
    }

    val openItem: (AppItem) -> Unit = { item ->
        if (tacoMode && item.info.isEmulator) {
            AppStore.recordLaunch(item.pkg)
            openAppFitted(activity, item.pkg)
        } else if (tacoMode) openAppAboveTaco(activity, item.pkg)
        else openApp(activity, item.pkg)
    }

    // Controller hooks: L/R jump category, Select cycles the view, Y and Start
    // open the focused app's menu. All stand down while a panel or the
    // keyboard is up, so buttons never act on something hidden behind them.
    val panelUp = menuPkg != null || categoryPkg != null || renamePkg != null
    val currentTab by rememberUpdatedState(tab)
    val currentFocused by rememberUpdatedState(focusedPkg)
    DisposableEffect(panelUp, typing) {
        val prevShoulder = activity.onShoulder
        val prevSelect = activity.onSelectButton
        val prevFavorite = activity.onFavoriteButton
        val prevStart = activity.onStartButton
        if (!panelUp && !typing) {
            activity.onShoulder = { dir -> tab = nextAppTab(currentTab, dir) }
            activity.onSelectButton = {
                view = AppDrawerView.entries[(view.ordinal + 1) % AppDrawerView.entries.size]
                activity.settings.appsView = view
                true
            }
            val menu: () -> Boolean = {
                val pkg = currentFocused
                if (pkg != null) { menuPkg = pkg; true } else false
            }
            activity.onFavoriteButton = menu
            activity.onStartButton = menu
        }
        onDispose {
            if (activity.onShoulder != null && !panelUp && !typing) activity.onShoulder = prevShoulder
            if (!panelUp && !typing) {
                activity.onSelectButton = prevSelect
                activity.onFavoriteButton = prevFavorite
                activity.onStartButton = prevStart
            }
        }
    }

    // B steps back one layer at a time: panel, keyboard, search, then drawer.
    val backState by rememberUpdatedState(
        Triple(panelUp, typing, query.isNotEmpty()))
    DisposableEffect(Unit) {
        val prev = activity.onBackRequest
        val handler: () -> Boolean = {
            val (panel, typingNow, hasQuery) = backState
            when {
                renamePkg != null -> { renamePkg = null; true }
                categoryPkg != null -> { categoryPkg = null; true }
                menuPkg != null -> { menuPkg = null; true }
                typingNow -> { typing = false; true }
                hasQuery -> { query = ""; true }
                panel -> true
                else -> { onBack(); true }
            }
        }
        activity.onBackRequest = handler
        onDispose { if (activity.onBackRequest === handler) activity.onBackRequest = prev }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Header: back, title and counts, search/view/sort pills.
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DrawerPill("←", null, style, onFocused = { focusZone = "chip" }) { onBack() }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Apps", color = style.main, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        fontFamily = style.heading, maxLines = 1)
                    Text(
                        when {
                            apps == null -> "Loading your apps…"
                            query.isNotBlank() -> "${shown.size} match" +
                                if (shown.size == 1) "" else "es"
                            else -> "${counts[AppTab.ALL] ?: 0} apps · " +
                                "${counts[AppTab.EMULATORS] ?: 0} emulators" +
                                if (tacoMode) " · open above the Taco Line" else ""
                        },
                        color = style.dim, fontSize = 12.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DrawerPill("🔍", null, style, active = typing || query.isNotEmpty(),
                    onFocused = { focusZone = "chip" }) { typing = !typing }
                Spacer(Modifier.width(6.dp))
                DrawerPill("▦", view.label, style, onFocused = { focusZone = "chip" }) {
                    view = AppDrawerView.entries[(view.ordinal + 1) % AppDrawerView.entries.size]
                    activity.settings.appsView = view
                }
                Spacer(Modifier.width(6.dp))
                DrawerPill("⇅", sort.label, style, onFocused = { focusZone = "chip" }) {
                    sort = AppSort.entries[(sort.ordinal + 1) % AppSort.entries.size]
                    activity.settings.appsSort = sort
                }
            }
            if (loading && apps == null) LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                color = style.main, trackColor = style.line,
            )

            // Category chips. The row wraps focus end to end like the home toolbar.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppTab.entries.forEachIndexed { i, t ->
                    CategoryChip(
                        tab = t, count = counts[t] ?: 0, selected = tab == t, style = style,
                        focusRequester = chipRequesters[i],
                        wrapLeft = chipRequesters[wrapFocusIndex(i, AppTab.entries.size, -1)],
                        wrapRight = chipRequesters[wrapFocusIndex(i, AppTab.entries.size, 1)],
                        rowIndex = i, rowCount = AppTab.entries.size,
                        onFocused = { focusZone = "chip" },
                    ) { tab = t }
                }
            }

            if (typing || query.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                        .heightIn(min = 42.dp).clip(style.shape)
                        .background(style.card)
                        .border(if (typing) 2.dp else 1.dp,
                            if (typing) style.bright else style.line, style.shape)
                        .clickable { typing = !typing }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (query.isEmpty()) "🔍  Type to search your apps…"
                        else "🔍  $query" + if (typing) "▏" else "",
                        color = if (query.isEmpty()) style.dim else style.text,
                        fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1,
                    )
                    if (query.isNotEmpty()) DrawerPill("✕", null, style) { query = "" }
                }
            }

            if (tacoMode && !canUsePopupWindows(activity)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(style.shape).background(style.lit)
                        .border(1.dp, style.line, style.shape)
                        .clickable { openPopupWindowsSetting(activity) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("⚠ Apps may open full screen on this phone. Tap for the one-time fix.",
                        color = style.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }

            // Pinned favorites ride above every tab except Favorites itself.
            if (tab != AppTab.FAVORITES && query.isBlank() && pinned.isNotEmpty()) {
                Text("★ Pinned", color = style.main, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    fontFamily = style.heading,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp))
                LazyRow(
                    Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(pinned, key = { "pin:" + it.pkg }) { item ->
                        PinnedApp(item, style,
                            onFocused = { focusedPkg = item.pkg; focusZone = "item" },
                            onLongClick = { menuPkg = item.pkg }) { openItem(item) }
                    }
                }
            }

            Box(Modifier.weight(1f)) {
                when {
                    shown.isEmpty() -> DrawerEmpty(tab, query, apps == null, style,
                        onGetMoreEmulators = if (tab == AppTab.EMULATORS) onGetMoreEmulators else null)
                    view == AppDrawerView.GRID -> {
                        val iconDp = activity.settings.appsIconSize.dp
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(iconDp + 34.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            gridItems(shown, key = { it.pkg }) { item ->
                                AppGridTile(item, style, iconDp,
                                    focusRequester = if (item == shown.first()) firstItem else null,
                                    onFocused = { focusedPkg = item.pkg; focusZone = "item" },
                                    onLongClick = { menuPkg = item.pkg }) { openItem(item) }
                            }
                            if (tab == AppTab.EMULATORS) gridItems(listOf("getmore"), key = { it }) {
                                GetMoreTile(style) { onGetMoreEmulators() }
                            }
                        }
                    }
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        items(shown, key = { it.pkg }) { item ->
                            AppListRow(item, style, compact = view == AppDrawerView.COMPACT,
                                subtitle = appSubtitle(item, usedFor),
                                focusRequester = if (item == shown.first()) firstItem else null,
                                onFocused = { focusedPkg = item.pkg; focusZone = "item" },
                                onLongClick = { menuPkg = item.pkg }) { openItem(item) }
                        }
                        if (tab == AppTab.EMULATORS) item("getmore") {
                            AppListRow(
                                AppItem(AppInfo("Get more emulators", "taco:getmore"),
                                    "Get more emulators", AppCategory.EMULATORS,
                                    favorite = false, hidden = false, launchCount = 0, lastLaunched = 0),
                                style, compact = view == AppDrawerView.COMPACT,
                                subtitle = "Free downloads, RetroArch first",
                                tileText = "↓",
                                onFocused = { focusZone = "item" },
                                onLongClick = null) { onGetMoreEmulators() }
                        }
                    }
                }
            }

            if (typing) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    TacoKeyboard(
                        text = query,
                        onText = { query = it },
                        onDone = {
                            typing = false
                            runCatching {
                                if (shown.isNotEmpty()) firstItem.requestFocus()
                                else chipRequesters[tab.ordinal].requestFocus()
                            }
                        },
                    )
                }
            }
        }

        // Panels replace the drawer inside the layout, never a floating window.
        val menuItem = menuPkg?.let { pkg -> items.firstOrNull { it.pkg == pkg } }
        val categoryItem = categoryPkg?.let { pkg -> items.firstOrNull { it.pkg == pkg } }
        val renameItem = renamePkg?.let { pkg -> items.firstOrNull { it.pkg == pkg } }
        when {
            renameItem != null -> RenameAppPanel(renameItem, style,
                onSave = { name -> AppStore.setRename(renameItem.pkg, name); renamePkg = null },
                onClose = { renamePkg = null })
            categoryItem != null -> CategoryPanel(categoryItem,
                override = prefs.overrides[categoryItem.pkg], style = style,
                onPick = { cat -> AppStore.setCategory(categoryItem.pkg, cat); categoryPkg = null },
                onClose = { categoryPkg = null })
            menuItem != null -> AppMenuPanel(
                item = menuItem, style = style, tacoMode = tacoMode,
                onOpen = { menuPkg = null; openItem(menuItem) },
                onFavorite = { AppStore.toggleFavorite(menuItem.pkg) },
                onHide = {
                    AppStore.setHidden(menuItem.pkg, !menuItem.hidden); menuPkg = null
                },
                onCategory = { categoryPkg = menuItem.pkg; menuPkg = null },
                onRename = { renamePkg = menuItem.pkg; menuPkg = null },
                onInfo = { menuPkg = null; openAppInfo(activity, menuItem.pkg, tacoMode) },
                onUninstall = { menuPkg = null; uninstallApp(activity, menuItem.pkg, tacoMode) },
                onClose = { menuPkg = null },
            )
        }
    }
}

/** Row subtitle: emulator duty first, then category and your marks. */
private fun appSubtitle(item: AppItem, usedFor: Map<String, List<String>>): String {
    val parts = mutableListOf<String>()
    if (item.info.isEmulator) {
        val systems = usedFor[item.pkg].orEmpty()
        parts += if (systems.isEmpty()) "Not used for any system yet"
        else "Plays: " + systems.joinToString(" · ")
    } else {
        parts += item.category.label
        if (item.launchCount > 0) parts += "opened ${item.launchCount}×"
    }
    if (item.hidden) parts += "hidden"
    return parts.joinToString(" · ")
}

/** One app's real icon, loaded off the main thread into the shared cache. */
@Composable
fun AppIconImage(item: AppItem, style: DrawerStyle, size: Dp) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val icon by produceState(AppCache.cachedIcon(item.pkg), item.pkg) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { AppCache.iconBitmap(context, item.pkg) }
        }
    }
    val bmp = icon
    if (bmp != null) {
        Image(bmp, contentDescription = item.displayLabel, contentScale = ContentScale.Fit,
            modifier = Modifier.size(size))
    } else {
        // Letter tile only while the real icon loads, or if it cannot be read.
        Box(
            Modifier.size(size).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(style.main, style.bright))),
            contentAlignment = Alignment.Center,
        ) {
            Text(item.displayLabel.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                color = style.onMain, fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.42f).sp, maxLines = 1)
        }
    }
}

@Composable
fun DrawerPill(
    icon: String, label: String?, style: DrawerStyle, active: Boolean = false,
    onFocused: () -> Unit = {}, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (focused || active) style.main else style.card)
            .border(1.dp, if (focused) style.bright else style.line, RoundedCornerShape(50))
            .onFocusChanged {
                if (it.isFocused && !focused) { Feedback.tick(view); onFocused() }
                focused = it.isFocused
            }
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, color = if (focused || active) style.onMain else style.main, fontSize = 13.sp)
        if (label != null) {
            Spacer(Modifier.width(5.dp))
            Text(label, color = if (focused || active) style.onMain else style.text,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun CategoryChip(
    tab: AppTab, count: Int, selected: Boolean, style: DrawerStyle,
    focusRequester: FocusRequester, wrapLeft: FocusRequester, wrapRight: FocusRequester,
    rowIndex: Int, rowCount: Int,
    onFocused: () -> Unit, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "chip")
    Row(
        Modifier.scale(scale)
            .focusWrap(focusRequester, left = wrapLeft, right = wrapRight, rowIndex = rowIndex, rowCount = rowCount)
            .onFocusChanged {
                if (it.isFocused && !focused) { Feedback.tick(view); onFocused() }
                focused = it.isFocused
            }
            .clip(style.shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(style.main, style.bright))
                else Brush.horizontalGradient(listOf(style.card, style.card)))
            .border(if (focused) 2.dp else 1.dp,
                if (focused) style.bright else if (selected) style.main else style.line, style.shape)
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tab.icon, fontSize = 13.sp,
            color = if (selected) style.onMain else style.main)
        Spacer(Modifier.width(6.dp))
        Text(tab.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            fontFamily = style.heading,
            color = if (selected) style.onMain else style.text)
        Spacer(Modifier.width(6.dp))
        Text("$count", fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) style.onMain.copy(alpha = 0.75f) else style.dim)
    }
}

/** A pinned favorite: icon and name in a slim themed card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedApp(
    item: AppItem, style: DrawerStyle,
    onFocused: () -> Unit, onLongClick: () -> Unit, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    Column(
        Modifier.width(76.dp).clip(style.shape)
            .background(if (focused) style.lit else style.card)
            .border(if (focused) 2.dp else 1.dp,
                if (focused) style.bright else style.line, style.shape)
            .onFocusChanged {
                if (it.isFocused && !focused) { Feedback.tick(view); onFocused() }
                focused = it.isFocused
            }
            .combinedClickable(
                remember { MutableInteractionSource() }, indication = null,
                onLongClick = TouchControls.gateHold { Feedback.confirm(view); onLongClick() },
                onClick = { Feedback.confirm(view); onClick() },
            )
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconImage(item, style, 42.dp)
        Spacer(Modifier.height(4.dp))
        Text(item.displayLabel, color = if (focused) style.text else style.dim, fontSize = 10.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** One app in the grid: real icon on a themed card, name under it, star when pinned. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridTile(
    item: AppItem, style: DrawerStyle, iconSize: Dp,
    focusRequester: FocusRequester?, onFocused: () -> Unit,
    onLongClick: () -> Unit, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "tile")
    Column(
        Modifier.scale(scale).clip(style.shape)
            .background(
                if (focused) Brush.verticalGradient(listOf(style.lit, style.card))
                else Brush.verticalGradient(listOf(style.card, style.card)))
            .border(if (focused) 2.5.dp else 1.dp,
                if (focused) style.bright else style.line, style.shape)
            .then(if (focusRequester != null)
                Modifier.focusWrap(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.isFocused && !focused) { Feedback.tick(view); onFocused() }
                focused = it.isFocused
            }
            .combinedClickable(
                remember { MutableInteractionSource() }, indication = null,
                onLongClick = TouchControls.gateHold { Feedback.confirm(view); onLongClick() },
                onClick = { Feedback.confirm(view); onClick() },
            )
            .alpha(if (item.hidden) 0.45f else 1f)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AppIconImage(item, style, iconSize)
            if (item.favorite) Text("★", color = style.bright, fontSize = 14.sp,
                modifier = Modifier.offset(x = 6.dp, y = (-4).dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(item.displayLabel, color = if (focused) style.text else style.dim, fontSize = 11.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            lineHeight = 13.sp)
        if (item.hidden) Text("hidden", color = style.main, fontSize = 9.sp, maxLines = 1)
    }
}

/** The Get more emulators tile at the end of the Emulators grid. */
@Composable
private fun GetMoreTile(style: DrawerStyle, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    Column(
        Modifier.clip(style.shape).background(style.lit)
            .border(if (focused) 2.5.dp else 1.dp,
                if (focused) style.bright else style.main, style.shape)
            .onFocusChanged {
                if (it.isFocused && !focused) Feedback.tick(view)
                focused = it.isFocused
            }
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Text("↓", color = style.main, fontSize = 30.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(6.dp))
        Text("Get more emulators", color = style.text, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center,
            lineHeight = 13.sp)
    }
}

/** One app as a list or compact row, in the set's colours like game lists. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    item: AppItem, style: DrawerStyle, compact: Boolean, subtitle: String,
    focusRequester: FocusRequester? = null, tileText: String? = null,
    onFocused: () -> Unit, onLongClick: (() -> Unit)?, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    val scale by animateFloatAsState(if (focused && !compact) 1.015f else 1f, label = "row")
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (compact) 1.dp else 4.dp)
            .scale(scale).clip(style.shape)
            .background(
                if (focused) Brush.horizontalGradient(listOf(style.lit, style.card))
                else Brush.horizontalGradient(
                    listOf(if (compact) Color.Transparent else style.card, style.card.copy(alpha = 0.55f))))
            .border(if (focused) 2.dp else if (compact) 0.dp else 1.dp,
                if (focused) style.bright else style.line, style.shape)
            .then(if (focusRequester != null) Modifier.focusWrap(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.isFocused && !focused) { Feedback.tick(view); onFocused() }
                focused = it.isFocused
            }
            .combinedClickable(
                remember { MutableInteractionSource() }, indication = null,
                onLongClick = TouchControls.gateHold(onLongClick?.let { fn ->
                    { Feedback.confirm(view); fn() }
                }),
                onClick = { Feedback.confirm(view); onClick() },
            )
            .alpha(if (item.hidden) 0.45f else 1f)
            .padding(horizontal = 12.dp, vertical = if (compact) 5.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tileText != null) {
            Box(Modifier.size(if (compact) 30.dp else 44.dp).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(style.main, style.bright))),
                contentAlignment = Alignment.Center) {
                Text(tileText, color = style.onMain, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        } else AppIconImage(item, style, if (compact) 30.dp else 44.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(item.displayLabel, color = style.text,
                fontSize = if (compact) 14.sp else 16.sp, fontFamily = style.heading,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!compact) Text(subtitle, color = style.dim, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (item.favorite) Text("★", color = style.bright, fontSize = 15.sp)
        if (focused) Text("  ▶", color = style.main, fontSize = 14.sp)
    }
}

@Composable
private fun DrawerEmpty(
    tab: AppTab, query: String, loading: Boolean, style: DrawerStyle,
    onGetMoreEmulators: (() -> Unit)?,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(tab.icon, fontSize = 40.sp, color = style.main)
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                loading -> "Loading your apps…"
                query.isNotBlank() -> "No apps match \"$query\""
                tab == AppTab.FAVORITES -> "No favorite apps yet"
                tab == AppTab.EMULATORS -> "No emulators installed yet"
                else -> "Nothing in ${tab.label} yet"
            },
            color = style.text, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            fontFamily = style.heading, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                loading -> "One moment, reading every app on the phone."
                query.isNotBlank() -> "Try fewer words, or clear the search."
                tab == AppTab.FAVORITES ->
                    "Hold an app, or press Y on it, and pick Favorite. Favorites pin to the top of the drawer and your home screen."
                tab == AppTab.EMULATORS -> "Games need an emulator app. Start with RetroArch."
                else -> "Apps land here from their Android category. Hold any app to move it here yourself."
            },
            color = style.dim, fontSize = 13.sp, textAlign = TextAlign.Center,
        )
        if (onGetMoreEmulators != null && !loading) {
            Spacer(Modifier.height(14.dp))
            DrawerPill("↓", "Get emulators", style) { onGetMoreEmulators() }
        }
    }
}

/** Panel shell: full drawer area, set background, title, scrollable options. */
@Composable
private fun DrawerPanel(
    title: String, subtitle: String?, style: DrawerStyle,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(style.panelBg.copy(alpha = 0.97f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(title, color = style.main, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            fontFamily = style.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, color = style.dim, fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 8.dp), maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        content()
    }
}

/** One option row inside a panel. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PanelRow(
    icon: String, label: String, style: DrawerStyle,
    focusRequester: FocusRequester? = null, checked: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val view = LocalView.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(style.shape)
            .background(if (focused) style.lit else style.card)
            .border(if (focused) 2.dp else 1.dp,
                if (focused) style.bright else style.line, style.shape)
            .then(if (focusRequester != null) Modifier.focusWrap(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.isFocused && !focused) Feedback.tick(view)
                focused = it.isFocused
            }
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 16.sp, color = style.main,
            modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
        Text(label, color = style.text, fontSize = 15.sp, fontFamily = style.heading,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (checked) Text("✓", color = style.bright, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AppMenuPanel(
    item: AppItem, style: DrawerStyle, tacoMode: Boolean,
    onOpen: () -> Unit, onFavorite: () -> Unit, onHide: () -> Unit,
    onCategory: () -> Unit, onRename: () -> Unit, onInfo: () -> Unit,
    onUninstall: () -> Unit, onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; runCatching { first.requestFocus() } }
    DrawerPanel(item.displayLabel,
        item.pkg + " · " + item.category.label +
            if (item.displayLabel != item.info.label) " · really ${item.info.label}" else "",
        style) {
        LazyColumn(Modifier.fillMaxSize()) {
            item { PanelRow("▶", "Open", style, first) { onOpen() } }
            item {
                PanelRow("★", if (item.favorite) "Remove from favorites" else "Add to favorites",
                    style, checked = item.favorite) { onFavorite() }
            }
            item { PanelRow("▦", "Category: ${item.category.label}", style) { onCategory() } }
            item { PanelRow("✎", "Rename in drawer", style) { onRename() } }
            item {
                PanelRow("◐", if (item.hidden) "Unhide app" else "Hide app", style,
                    checked = item.hidden) { onHide() }
            }
            item { PanelRow("ⓘ", "App info", style) { onInfo() } }
            if (!item.info.isSystem) item {
                PanelRow("🗑", "Uninstall", style) { onUninstall() }
            }
            item { PanelRow("✕", "Close", style) { onClose() } }
        }
    }
}

@Composable
private fun CategoryPanel(
    item: AppItem, override: AppCategory?, style: DrawerStyle,
    onPick: (AppCategory?) -> Unit, onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; runCatching { first.requestFocus() } }
    DrawerPanel("Category", "Where ${item.displayLabel} lives in the drawer.", style) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                PanelRow("↺", "Automatic (${appCategoryFor(item.info, null).label})", style,
                    first, checked = override == null) { onPick(null) }
            }
            items(AppCategory.entries.toList(), key = { it.name }) { cat ->
                PanelRow(cat.icon, cat.label, style, checked = override == cat) { onPick(cat) }
            }
            item { PanelRow("✕", "Close", style) { onClose() } }
        }
    }
}

@Composable
private fun RenameAppPanel(
    item: AppItem, style: DrawerStyle,
    onSave: (String?) -> Unit, onClose: () -> Unit,
) {
    var text by remember(item.pkg) { mutableStateOf(item.displayLabel) }
    DrawerPanel("Rename", "The name ${item.info.label} shows in the drawer and on your home screen.", style) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(style.shape)
                .background(style.card).border(2.dp, style.bright, style.shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (text.isEmpty()) "Type a name…" else text + "▏",
                color = if (text.isEmpty()) style.dim else style.text, fontSize = 16.sp,
                modifier = Modifier.weight(1f), maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        TacoKeyboard(
            text = text,
            onText = { text = it },
            onDone = { onSave(text) },
            maxLength = 40,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawerPill("✓", "Save name", style) { onSave(text) }
            DrawerPill("↺", "Use real name", style) { onSave(null) }
            DrawerPill("✕", "Cancel", style) { onClose() }
        }
    }
}
