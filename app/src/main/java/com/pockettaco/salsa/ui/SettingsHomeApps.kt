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
 * Home & Apps pages: startup, the apps drawer, game lists and touch.
 * Split out of SettingsScreen.kt in the settings overhaul; behaviour
 * and prefs keys are unchanged.
 */

/**
 * Startup extras under "Starts on": skip the intro, and keep running in
 * the background. The "Starts on" picker itself is StartSpotSettings.
 */
@Composable
fun StartupMoreSection(activity: MainActivity) {
    var skipSplash by remember { mutableStateOf(!activity.settings.showSplash) }
    SettingSwitch("Skip the intro",
        "Skips the startup animation so Taco Launcher opens faster.",
        skipSplash, Applies.RESTART) { skipSplash = it; activity.settings.showSplash = !it }
    var keepRunning by remember { mutableStateOf(activity.settings.keepRunning) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        com.pockettaco.salsa.KeepAliveService.update(activity)
    }
    SettingSwitch("Keep running in the background",
        "Keeps Taco Launcher where you left it when you switch to another app, instead of Android closing it. " +
            "Shows a small note in your notifications.",
        keepRunning) {
        keepRunning = it
        activity.settings.keepRunning = it
        if (it && Build.VERSION.SDK_INT >= 33 &&
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            com.pockettaco.salsa.KeepAliveService.update(activity)
        }
    }
}

/** Apps drawer choices: view, sort, grid icon size and hidden apps. */
@Composable
fun AppsDrawerSection(activity: MainActivity) {
    var view by remember { mutableStateOf(activity.settings.appsView) }
    var sort by remember { mutableStateOf(activity.settings.appsSort) }
    var iconSize by remember { mutableIntStateOf(activity.settings.appsIconSize) }
    var showHidden by remember { mutableStateOf(activity.settings.appsShowHidden) }

    Text("Drawer view", color = Color.White)
    Text("Grid, list or compact. Select cycles the same three inside the drawer.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.pockettaco.salsa.AppDrawerView.entries.forEach { v ->
            OutlinedButton(onClick = { view = v; activity.settings.appsView = v }) {
                Text((if (view == v) "✓ " else "") + v.label,
                    color = if (view == v) Color(0xFFFFD25A) else Color.White)
            }
        }
    }
    Text("Sort apps by", color = Color.White)
    Text("Recently used and most used count only launches from Taco Launcher, no usage permission needed.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.pockettaco.salsa.AppSort.entries.forEach { v ->
            OutlinedButton(onClick = { sort = v; activity.settings.appsSort = v }) {
                Text((if (sort == v) "✓ " else "") + v.label,
                    color = if (sort == v) Color(0xFFFFD25A) else Color.White)
            }
        }
    }
    Text("Grid icon size: $iconSize", color = Color.White)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            iconSize = (iconSize - 6).coerceIn(40, 84); activity.settings.appsIconSize = iconSize
        }) { Text("Smaller") }
        OutlinedButton(onClick = {
            iconSize = (iconSize + 6).coerceIn(40, 84); activity.settings.appsIconSize = iconSize
        }) { Text("Bigger") }
    }
    SettingSwitch("Show hidden apps",
        "Apps you hid stay out of the drawer and dock. Turn this on to see them dimmed and unhide them from their menu.",
        showHidden) { showHidden = it; activity.settings.appsShowHidden = it }
    Text("Hold an app in the drawer (or press Y on it) to favorite, hide, rename or move it to another category. Favorites pin to the top of the drawer and fill the home dock.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
}

/** Which button adds a game to favorites in a game list (Y unless you change it). */
@Composable
fun FavoriteButtonSection(activity: MainActivity) {
    val options = listOf(TacoButton.Y, TacoButton.X, TacoButton.L, TacoButton.R, null)
    var current by remember { mutableStateOf(activity.settings.favoriteButton) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Favorite button: ${current?.label ?: "Off"}", color = Color.White)
            Text("Which button adds or removes a game from your favorites. Holding A on a game (or Start) also works.",
                color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = {
            val next = options[(options.indexOf(current) + 1) % options.size]
            activity.settings.favoriteButton = next; current = next
        }) { Text("Change") }
    }
}

/** How game names look: tidy title by default, with switches to add details back. */
@Composable
fun GameNamesSection(activity: MainActivity) {
    val st = activity.settings
    Text("Game names", color = Color.White)
    Text("Which extra details from the file name show next to game titles. Names are tidied up by default.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    val example = "Tetris (NINTENDO) 1989 USA V1.1 (Proto).gb"
    Text("Example: $example  →  ${GameNames.label(example, example.substringBeforeLast('.'))}",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    // Six switches, linked: "entire file name" means all five details are on. Turning it on
    // turns them all on; turning any detail off turns it off (and all five on turns it on).
    val details = listOf(
        "nameRegion" to "Show country / region (US, EU, JP…)",
        "nameYear" to "Show year",
        "namePublisher" to "Show developer or publisher",
        "nameExtension" to "Show file extension (.gba, .zip…)",
        "nameTags" to "Show extra tags (Prototype, Beta, version numbers)",
    )
    fun get(key: String): Boolean = when (key) {
        "nameFull" -> GameNames.showFullName
        "nameRegion" -> GameNames.showRegion
        "nameYear" -> GameNames.showYear
        "namePublisher" -> GameNames.showPublisher
        "nameExtension" -> GameNames.showExtension
        else -> GameNames.showTags
    }
    fun put(key: String, on: Boolean) {
        when (key) {
            "nameFull" -> GameNames.showFullName = on
            "nameRegion" -> GameNames.showRegion = on
            "nameYear" -> GameNames.showYear = on
            "namePublisher" -> GameNames.showPublisher = on
            "nameExtension" -> GameNames.showExtension = on
            else -> GameNames.showTags = on
        }
        st.setNameFlag(key, on)
    }
    fun toggle(key: String, on: Boolean) {
        put(key, on)
        if (key == "nameFull") {
            if (on) details.forEach { put(it.first, true) }
        } else if (!on) put("nameFull", false)
        else if (details.all { get(it.first) }) put("nameFull", true)
    }
    @Composable
    fun option(key: String, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, modifier = Modifier.weight(1f))
            Switch(get(key), { toggle(key, it) })
        }
    }
    Text("These apply to every system. To change them for one system, press Start on it on the home screen, then choose Game names.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    option("nameFull", "Show the full file name")
    details.forEach { (key, label) -> option(key, label) }
}

