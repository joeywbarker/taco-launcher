package com.pockettaco.salsa.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.*
import kotlinx.coroutines.launch

/**
 * Appearance pages: theme, home screen look, app icon. Split out of
 * SettingsScreen.kt in the settings overhaul; behaviour and prefs keys
 * are unchanged from the old single "Launcher Look & Controls" tab.
 */

/**
 * Pick the theme. Each theme brings its own colours and its own set of home screen layouts
 * (what Select steps through), and remembers which layout you were on.
 */
@Composable
fun ThemesSection() {
    val custom = com.pockettaco.salsa.Custom
    val current = custom.theme
    com.pockettaco.salsa.Theme.entries.forEach { t ->
        val on = t == current
        val pal = paletteFor(t)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .border(if (on) 2.dp else 1.dp, if (on) Color.White else Color(0xFF444444), RoundedCornerShape(12.dp))
                .focusRing(RoundedCornerShape(12.dp))
                .clickable { if (!on) custom.theme = t }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A small swatch: the theme's own background with its two main colours.
            Box(Modifier.size(width = 64.dp, height = 44.dp).clip(RoundedCornerShape(8.dp))) {
                if (t == com.pockettaco.salsa.Theme.CLASSIC) Box(Modifier.matchParentSize().background(
                    androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFF2B6BFF), Color(0xFF0B1030)))))
                else ThemeBackdrop(t, Modifier.matchParentSize())
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val (a, b) = if (t == com.pockettaco.salsa.Theme.CLASSIC) Color(0xFF8E7CFF) to Color(0xFFFF6B6B)
                        else pal.main to pal.bright
                    Box(Modifier.size(14.dp).background(a, RoundedCornerShape(4.dp)))
                    Box(Modifier.size(14.dp).background(b, RoundedCornerShape(4.dp)))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text((if (on) "✓ " else "") + t.label + if (t == com.pockettaco.salsa.Theme.GOLD) " (default)" else "",
                    color = Color.White, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                Text(t.about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)

            }
        }
    }
    Text("Tip: the theme is chosen here only. On the home screen, Select cycles the three views inside the chosen theme and never changes the theme.",
        color = Color(0xFFCCCCCC), style = MaterialTheme.typography.bodySmall)
    Text("The app icon on your phone is separate. There's a matching Black & Gold icon in App Startup & Behavior.",
        color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
}

/** View, background, hidden systems and a reset for the home screen's look. */
@Composable
fun HomeLookSection(activity: MainActivity, onNeedPro: () -> Unit) {
    val custom = com.pockettaco.salsa.Custom
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val error = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.pockettaco.salsa.savePicture(activity, uri, custom.backgroundFile(), maxSide = 1600, square = false)
            }
            if (error != null) android.widget.Toast.makeText(activity, error, android.widget.Toast.LENGTH_LONG).show()
            else custom.background = -1
        }
    }
    var confirmReset by remember { mutableStateOf(false) }

    Text("View", color = Color.White)
    Text("How consoles are shown on the home screen with the ${custom.theme.label} theme. " +
        "Each theme remembers its own view. Tip: on the home screen, Select cycles these three views.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        custom.theme.views.forEach { v ->
            if (custom.homeView == v) Button(onClick = { custom.homeView = v }) { Text(v.label) }
            else OutlinedButton(onClick = { custom.homeView = v }) { Text(v.label) }
        }
    }
    val view = custom.homeView
    if (view == com.pockettaco.salsa.HomeView.SMALL) {
        Text("Icon grid for ${view.label.lowercase()}: how many icons fit across and down. Icons resize to fit.",
            color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        @Composable
        fun stepper(label: String, value: Int, range: IntRange, set: (Int) -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = Color.White, modifier = Modifier.width(70.dp))
                OutlinedButton(onClick = { set(value - 1) }, enabled = value > range.first) { Text("−") }
                Text("$value", color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                OutlinedButton(onClick = { set(value + 1) }, enabled = value < range.last) { Text("+") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                stepper("Columns", custom.gridColumns(view), custom.GRID_COLS) { custom.setGridColumns(view, it) }
                stepper("Rows", custom.gridRows(view), custom.GRID_ROWS) { custom.setGridRows(view, it) }
            }
            GridPreview(custom.gridColumns(view), custom.gridRows(view), activity.settings.coveredFraction)
        }
    }
    Text("Background", color = Color.White)
    if (goldLook) Text("The ${custom.theme.label} theme draws its own background. Switch to the Classic theme above " +
        "to pick a colour or your own picture.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    else {
    Text("A built-in colour or your own picture behind Taco Launcher's menus.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val proActive = com.pockettaco.salsa.ProBilling.isPro
        com.pockettaco.salsa.BACKDROPS.forEachIndexed { i, b ->
            val locked = b.pro && !proActive
            val picked = custom.background == i && !locked
            Column(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .border(if (picked) 3.dp else 1.dp, if (picked) Color.White else Color(0xFF444444), RoundedCornerShape(12.dp))
                    .clickable {
                        if (locked) onNeedPro() else custom.background = i
                    }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                    .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(b.glow, b.top, b.bottom)))) {
                    if (locked) {
                        Text(
                            "PRO",
                            color = Color(0xFF1A1200),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .background(Color(0xFFFFD25A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 3.dp),
                        )
                    }
                }
                Text(b.name, color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text("Use a picture") }
        if (custom.background == -1) TextButton(onClick = { custom.backgroundFile().delete(); custom.background = 0 }) {
            Text("Remove picture")
        }
    }
    Text("Any picture up to 30 MB works. It's resized to fit.", color = Color(0xFF777777),
        style = MaterialTheme.typography.bodySmall)
    }
    if (custom.hidden.isNotEmpty()) OutlinedButton(onClick = { custom.hidden = emptySet() }) {
        Text("Show ${custom.hidden.size} hidden console(s) again")
    }
    if (!confirmReset) TextButton(onClick = { confirmReset = true }) { Text("Reset the home screen look (names, colors, pictures and order)") }
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { custom.resetAll(); confirmReset = false }) { Text("Yes, reset the look") }
        TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
    }
}

/**
 * A little phone showing what the home screen grid will look like: the icon area on top,
 * the black strip where the Taco sits, and circles sized the same way the real screen sizes them.
 */
@Composable
fun GridPreview(cols: Int, rows: Int, covered: Float) {
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val screenW = config.screenWidthDp.toFloat().coerceAtLeast(1f)
    val screenH = config.screenHeightDp.toFloat().coerceAtLeast(1f)
    val previewW = 86.dp
    val previewH = previewW * (screenH / screenW)
    val colors = listOf(Color(0xFF7B5CFF), Color(0xFF34C3FF), Color(0xFFFF5C8A), Color(0xFF4CFF9A),
        Color(0xFFFFC34C), Color(0xFFB45CFF))
    androidx.compose.foundation.Canvas(
        Modifier.width(previewW).height(previewH)
            .clip(RoundedCornerShape(10.dp)).background(Color(0xFF15122E))
            .border(2.dp, Color(0xFF666666), RoundedCornerShape(10.dp))
    ) {
        val scale = size.width / screenW          // pixels per real dp
        val topH = size.height * (1f - covered)
        // Same sizing as the home screen: header ~150dp, 8dp side padding, ~50dp label room.
        val header = 150f + 76f   // logo + title, then the shortcut strip
        // The strip of six small shortcut icons above the grid.
        for (k in 0 until 6) {
            drawCircle(Color(0x99FFFFFF), radius = 20f * scale,
                center = androidx.compose.ui.geometry.Offset((8f + (screenW - 16f) / 6 * (k + 0.5f)) * scale, (150f + 30f) * scale))
        }
        val gridW = screenW - 16f
        val gridH = (screenH * (1f - covered) - header).coerceAtLeast(60f)
        val cellW = gridW / cols
        val cellH = gridH / rows
        val icon = minOf(cellW - 14f, cellH - 50f).coerceIn(28f, 170f)
        val rowH = icon + 8f + 20f + 22f   // icon + ring + padding + label, like the real one
        var i = 0
        var y = header + 10f
        while (y * scale < topH) {
            for (c in 0 until cols) {
                val cx = (8f + cellW * c + cellW / 2) * scale
                val cy = (y + icon / 2) * scale
                drawCircle(colors[i++ % colors.size], radius = icon / 2 * scale,
                    center = androidx.compose.ui.geometry.Offset(cx, cy))
                drawRect(Color(0x66FFFFFF), topLeft = androidx.compose.ui.geometry.Offset(cx - icon / 3 * scale, cy + (icon / 2 + 10f) * scale),
                    size = androidx.compose.ui.geometry.Size(icon * 2 / 3 * scale, 4f * scale))
            }
            y += rowH
        }
        // The Taco strip, drawn last so icons that would scroll off are hidden under it.
        drawRect(Color.Black, topLeft = androidx.compose.ui.geometry.Offset(0f, topH),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - topH))
        // Header bar (logo + title), so the preview reads like the real screen.
        drawRect(Color(0x33FFFFFF), topLeft = androidx.compose.ui.geometry.Offset(20f * scale, 50f * scale),
            size = androidx.compose.ui.geometry.Size(size.width * 0.5f, 10f * scale))
    }
}

/** The app icon picker, on its own page so the startup page stays short. */
@Composable
fun AppIconSection(activity: MainActivity) {
    Text("App icon", color = Color.White)
    Text("The Taco Launcher icon on your phone's home screen and app list.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    var icon by remember { mutableStateOf(currentAppIcon(activity)) }
    // Four to a row, so each picture stays big enough to see.
    AppIcon.entries.chunked(4).forEach { rowIcons ->
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        rowIcons.forEach { option ->
            val picked = option == icon
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .border(if (picked) 3.dp else 1.dp,
                        if (picked) Color.White else Color(0xFF444444), RoundedCornerShape(16.dp))
                    .clickable {
                        if (!picked) { setAppIcon(activity, option); icon = option }
                    }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(option.preview), contentDescription = option.label,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1B1550)))
                Text(option.label, color = if (picked) Color.White else Color(0xFFAAAAAA),
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
        // Keep the last row's icons the same size as the others.
        repeat(4 - rowIcons.size) { Spacer(Modifier.weight(1f)) }
    }
    }
    Text("Your phone can take a few seconds to show the new icon.",
        color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
}
