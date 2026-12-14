package com.pockettaco.salsa.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * The everyday home screen when no controller is attached: a proper launcher
 * home in the selected theme set's colours. Clock and date up top, search,
 * recent games, recent apps, category shortcuts, and a favorites dock along
 * the bottom. The full apps drawer is one tap or one swipe up away, and it is
 * the same drawer (same favorites, categories and order) as Taco mode.
 */
@Composable
fun NormalLayout(
    activity: MainActivity,
    library: Library = emptyMap(),
    onOpenSettings: () -> Unit,
) {
    AppStore.init(activity)
    val style = drawerStyle()
    var drawerTab by remember { mutableStateOf<AppTab?>(null) }
    var drawerSearch by remember { mutableStateOf(false) }
    val apps by AppCache.apps
    LaunchedEffect(Unit) { AppCache.warmUp(activity) }
    val prefs = AppStore.snapshot()
    val items = remember(apps, prefs) { appItems(apps.orEmpty(), prefs) }
    val dock = remember(items) {
        favoriteApps(items).ifEmpty { recentApps(items, 8) }.take(8)
    }
    val recent = remember(items) { recentApps(items, 12) }
    val counts = remember(items) { appTabCounts(items, showHidden = false) }
    val recentGames = remember(library, Custom.version.intValue) {
        Custom.recentIn(library).take(10)
    }
    val emulators = remember(FocusKick.count.intValue) { installedEmulators(activity) }

    // Back closes the drawer; at home it does nothing, a launcher never closes itself.
    DisposableEffect(drawerTab) {
        val handler: () -> Boolean = {
            if (drawerTab != null) { drawerTab = null; drawerSearch = false; true } else false
        }
        activity.onBackRequest = handler
        onDispose { if (activity.onBackRequest === handler) activity.onBackRequest = null }
    }

    ConsoleBackground(style.main, Modifier.fillMaxSize()) {
        if (drawerTab != null) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                AppsDrawer(
                    activity, emulators, tacoMode = false,
                    onGetMoreEmulators = { openStorePage(activity, SUGGESTED_EMULATORS.first().pkg) },
                    onBack = { drawerTab = null; drawerSearch = false },
                    initialTab = drawerTab,
                    startSearch = drawerSearch,
                )
            }
        } else {
            var swipeUp by remember { mutableFloatStateOf(0f) }
            Column(
                Modifier.fillMaxSize().systemBarsPadding()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { swipeUp = 0f },
                            onDragCancel = { swipeUp = 0f },
                        ) { _, drag ->
                            swipeUp += drag
                            if (swipeUp < -140f) {
                                swipeUp = 0f
                                drawerSearch = false
                                drawerTab = AppStore.lastTab
                            }
                        }
                    },
            ) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(28.dp))
                    HomeClock(style)
                    Spacer(Modifier.height(18.dp))

                    // Search opens the drawer already typing.
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(style.shape)
                            .background(style.card)
                            .border(1.dp, style.line, style.shape)
                            .clickable { drawerSearch = true; drawerTab = AppTab.ALL }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🔍  Search apps", color = style.dim, fontSize = 15.sp,
                            modifier = Modifier.weight(1f))
                        DrawerPill("▦", "All apps", style) {
                            drawerSearch = false; drawerTab = AppStore.lastTab
                        }
                    }

                    if (recentGames.isNotEmpty()) {
                        HomeSection("Recently played", style)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recentGames, key = { it.system.id + it.uri }) { game ->
                                RecentGameCard(activity, game, style) {
                                    val emu = emulatorForGame(activity, game, emulators)
                                    launchGame(activity, game.system, emu,
                                        emulatorChoices(activity, game.system, emulators), game)
                                }
                            }
                        }
                    }

                    if (recent.isNotEmpty()) {
                        HomeSection("Recent apps", style)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(recent, key = { it.pkg }) { item ->
                                HomeAppIcon(item, style, 54.dp) { openApp(activity, item.pkg) }
                            }
                        }
                    }

                    HomeSection("Categories", style)
                    // Two rows of category shortcuts, counts included.
                    val cats = AppTab.entries.filter { it != AppTab.ALL }
                    cats.chunked(5).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { tab ->
                                CategoryShortcut(tab, counts[tab] ?: 0, style,
                                    Modifier.weight(1f)) {
                                    drawerSearch = false; drawerTab = tab
                                }
                            }
                            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DrawerPill("⚙", "Settings", style) { onOpenSettings() }
                        DrawerPill("🎮", "Emulators", style) {
                            drawerSearch = false; drawerTab = AppTab.EMULATORS
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                // Favorites dock: pinned apps, or your recent apps until you pin some.
                Column(
                    Modifier.fillMaxWidth()
                        .background(style.panelBg.copy(alpha = 0.72f))
                        .border(1.dp, style.line)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    if (dock.isEmpty()) {
                        Text(
                            if (apps == null) "Loading your apps…"
                            else "Swipe up for all your apps. Hold an app in the drawer to pin it here.",
                            color = style.dim, fontSize = 12.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                .clickable { drawerSearch = false; drawerTab = AppTab.ALL },
                        )
                    } else {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            dock.forEach { item ->
                                HomeAppIcon(item, style, 52.dp) { openApp(activity, item.pkg) }
                            }
                        }
                    }
                    Text("⌃  Swipe up for all apps", color = style.dim, fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                            .clickable { drawerSearch = false; drawerTab = AppStore.lastTab })
                }
            }
        }
    }
}

@Composable
private fun HomeClock(style: DrawerStyle) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(15_000) } }
    val time = remember(now) { SimpleDateFormat("h:mm", Locale.getDefault()).format(now) }
    val date = remember(now) { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now) }
    Column {
        Text(time, color = style.text, fontSize = 56.sp, fontWeight = FontWeight.Bold,
            fontFamily = style.heading)
        Text(date, color = style.main, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            fontFamily = style.heading)
    }
}

@Composable
private fun HomeSection(title: String, style: DrawerStyle) {
    Text(title, color = style.main, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        fontFamily = style.heading,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

/** One app icon with its name, for the dock and recent row. */
@Composable
private fun HomeAppIcon(item: AppItem, style: DrawerStyle, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val view = LocalView.current
    Column(
        Modifier.width(size + 22.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconImage(item, style, size)
        Spacer(Modifier.height(4.dp))
        Text(item.displayLabel, color = style.text, fontSize = 10.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CategoryShortcut(
    tab: AppTab, count: Int, style: DrawerStyle, modifier: Modifier, onClick: () -> Unit,
) {
    val view = LocalView.current
    Column(
        modifier.clip(style.shape).background(style.card)
            .border(1.dp, style.line, style.shape)
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(tab.icon, fontSize = 20.sp, color = style.main)
        Spacer(Modifier.height(4.dp))
        Text(tab.label, color = style.text, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            fontFamily = style.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$count", color = style.dim, fontSize = 10.sp)
    }
}

/** A recent game with its scraped cover when there is one, system tile otherwise. */
@Composable
private fun RecentGameCard(activity: MainActivity, game: Game, style: DrawerStyle, onClick: () -> Unit) {
    val view = LocalView.current
    val cover = rememberBoxArt(activity, game)
    val look = lookFor(game.system.id)
    Column(
        Modifier.width(104.dp).clip(style.shape).background(style.card)
            .border(1.dp, style.line, style.shape)
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                Feedback.confirm(view); onClick()
            }
            .padding(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(84.dp).clip(style.shape)
                .background(Brush.linearGradient(listOf(look.top, look.bottom))),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(cover, contentDescription = game.label, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
            } else {
                Text(look.short, color = Color.White, fontWeight = FontWeight.Black,
                    fontSize = 18.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(game.label, color = style.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        Text(systemName(game.system), color = style.dim, fontSize = 10.sp, maxLines = 1)
    }
}
