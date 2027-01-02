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
 * System pages: backup, about and the controls cheat sheet. Split out
 * of SettingsScreen.kt in the settings overhaul; behaviour unchanged.
 * The Permissions page is new (see PermissionsSection below).
 */

/** Save everything to one file, or put it back (for reinstalling or a new phone). */
@Composable
fun BackupSection(activity: MainActivity) {
    var note by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) note = com.pockettaco.salsa.Backup.write(activity, uri).fold(
            { "✓ Saved. Keep this file somewhere safe (it's in the folder you picked)." },
            { "Couldn't save: ${it.message}" })
    }
    var confirm by remember { mutableStateOf(false) }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) com.pockettaco.salsa.Backup.restore(activity, uri).fold(
            { com.pockettaco.salsa.Backup.restartApp(activity) },
            { note = "Nothing was changed: ${it.message}" })
    }
    Text("Saves all your settings, buttons, per-game choices, pictures and home screen look in one file. " +
        "Make one before reinstalling or moving to a new phone.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    GameCard("Back up my settings", "Saves a .zip file wherever you choose. Downloads is a good place.",
        SETTINGS_LOOK, tile = "💾") {
        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        save.launch("taco-launcher-backup-$day.zip")
    }
    GameCard(if (confirm) "Press again to restore" else "Restore from a backup",
        if (confirm) "This replaces all your current settings with the ones in the backup" else
            "Taco Launcher restarts afterwards and asks you to pick your games folder again (Android requires this)",
        SETTINGS_LOOK, tile = "↺") {
        if (!confirm) confirm = true else { confirm = false; load.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
    }
    note?.let { Text(it, color = Color(0xFFFFD25A), style = MaterialTheme.typography.bodySmall) }
}

@Composable
fun AboutSection(activity: MainActivity) {
    val version = runCatching {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
    }.getOrNull()
    val pro = com.pockettaco.salsa.ProBilling.isPro
    val price = com.pockettaco.salsa.ProBilling.priceLabel
    val busy = com.pockettaco.salsa.ProBilling.busy
    val status = com.pockettaco.salsa.ProBilling.statusMessage
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0x18FFD25A), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0x55FFD25A), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (pro) "🌮 Supporter, thank you!" else "🌮 Buy me a taco",
                color = Color(0xFFFFD25A),
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleSmall,
            )
            if (!pro && price != null) {
                Text(
                    "$price · One-time",
                    color = Color(0xFF1A1200),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xFFFFD25A), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        if (pro) {
            Text(
                "Thanks for the taco! Your retro UI sound packs and gold supporter star are on.",
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
            )
            var showBadge by remember { mutableStateOf(activity.settings.proBadge) }
            SettingSwitch(
                "Show supporter star in status bar",
                "Displays a small gold star next to TACO LAUNCHER at the top of the screen.",
                showBadge,
            ) { showBadge = it; activity.settings.proBadge = it }
            OutlinedButton(
                onClick = { com.pockettaco.salsa.ProBilling.restorePurchases() },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Check Google Play purchase")
            }
        } else {
            Text(
                "Taco Launcher is free with no ads, and everything in it stays free. If it's made your Taco " +
                    "better, you can buy me a taco once (the Supporter pack). As thanks, you get 3 retro UI sound " +
                    "packs and a gold supporter star.",
                color = Color(0xFFE6E6F2),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { com.pockettaco.salsa.ProBilling.launchUpgrade(activity) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("about_taco_pro_upgrade_button"),
                ) {
                    Text(
                        when {
                            busy -> "Connecting…"
                            price != null -> "Buy me a taco ($price)"
                            else -> "Buy me a taco"
                        },
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = { com.pockettaco.salsa.ProBilling.restorePurchases() },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("about_taco_pro_restore_button"),
                ) {
                    Text("Restore", maxLines = 1)
                }
            }
        }
        if (status != null) {
            Text(
                status,
                color = if (pro) Color(0xFF4CFF9A) else Color(0xFFFFC107),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Text("🌮 Taco Launcher ${version ?: ""}", color = Color(0xFFFFD25A), fontWeight = FontWeight.Bold)
    val updateChecking = com.pockettaco.salsa.PlayUpdater.checking
    val updateAvailable = com.pockettaco.salsa.PlayUpdater.updateAvailable
    val updateDownloading = com.pockettaco.salsa.PlayUpdater.downloading
    val updateProgress = com.pockettaco.salsa.PlayUpdater.downloadProgress
    val updateReady = com.pockettaco.salsa.PlayUpdater.readyToInstall
    val updateStatus = com.pockettaco.salsa.PlayUpdater.statusMessage
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0x14FFFFFF), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("App updates", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(
            "Updates are delivered automatically by Google Play. You can also check right now.",
            color = Color(0xFFAAAAAA),
            style = MaterialTheme.typography.bodySmall,
        )
        if (updateDownloading) {
            if (updateProgress != null) {
                LinearProgressIndicator(
                    progress = { updateProgress },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        OutlinedButton(
            onClick = {
                when {
                    updateReady -> com.pockettaco.salsa.PlayUpdater.completeUpdate()
                    updateAvailable -> com.pockettaco.salsa.PlayUpdater.startUpdate()
                    else -> com.pockettaco.salsa.PlayUpdater.checkForUpdates(userTriggered = true)
                }
            },
            enabled = !updateChecking && !updateDownloading,
            modifier = Modifier.heightIn(min = 48.dp).testTag("check_for_updates_button"),
        ) {
            Text(
                when {
                    updateReady -> "Restart to install update"
                    updateDownloading -> "Downloading update…"
                    updateChecking -> "Checking Google Play…"
                    updateAvailable -> "Update now via Google Play"
                    else -> "Check for updates"
                }
            )
        }
        if (updateStatus != null) {
            Text(
                updateStatus,
                color = if (updateReady || updateStatus.startsWith("✓")) Color(0xFF4CFF9A) else Color(0xFFFFD25A),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Text("Designed by: Joey Wayne Erickson (2026)", color = Color.White)
    Text("Source code & community:", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            runCatching {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/joeywbarker/taco-launcher"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("github.com/joeywbarker/taco-launcher") }
        TextButton(onClick = {
            runCatching {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/joeywbarker/taco-launcher/blob/main/PRIVACY.md"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("Privacy Policy") }
    }
    Text("Taco Launcher is an independent, fan-made app. It is not affiliated with, endorsed by, or sponsored by GameSir, the makers of the Pocket Taco, RetroArch / Libretro, or any other company. All product names and trademarks belong to their respective owners and are used only to describe compatibility.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("Artwork: Taco Launcher ships none. Box art, title screens and screenshots come from libretro-thumbnails when you scrape your own library; system icons come from the libretro retrosystem pack; console pictures and controller pictures are ones you pick or import.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("Screen look shaders & borders: unchanged from libretro/slang-shaders & glsl-shaders, Game Boy borders & shaders by Harlequin (GPL v3+); LCD Grid by cgwg (GPL); CRT-Geom by cgwg, Themaister & DOLLS (GPL); NTSC-Adaptive by Themaister & hunterk (GPL); GBC/GBA color by Pokefan531 & hunterk (public domain).",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("No games are included. Only play games you own.", color = Color(0xFFAAAAAA),
        style = MaterialTheme.typography.bodySmall)
}

/** Quick dynamic cheat-sheet of the user's current controller & hotkey bindings. */
@Composable
fun ControlsCheatSheet(activity: MainActivity) {
    val st = activity.settings
    val fav = st.favoriteButton?.label ?: "Off"
    val sel = buttonName(st.selectKey)
    val back = buttonName(st.backKey)
    val hold = st.raHotkeyButton.label
    val lines = listOf(
        "Menus: Select / Open" to sel,
        "Menus: Back / Close" to back,
        "Game list: Star favorite" to fav,
        "Game list: A–Z jump" to "L / R",
        "Game list: Switch view" to "Select",
        "Home / Game: Menu" to "Start",
        "In RetroArch: Menu" to if (st.raCommands) "Select + Start" else "RetroArch setting",
        "In RetroArch: Quick save / load" to if (st.raStateHotkeys) "$hold + ${st.raSaveButton.label} / $hold + ${st.raLoadButton.label}" else "Off",
        "In RetroArch: Cycle shaders" to if (st.raStateHotkeys && st.raShaderHotkeys) "$hold + L2 / R2" else "Off",
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { (action, combo) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(action, color = Color(0xFFCCCCCC), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(combo, color = Color(0xFFFFD25A), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}


/**
 * The Permissions page (new in the settings overhaul): every Android
 * permission Taco Launcher uses, what it is for, whether it is allowed
 * right now, and a button that goes straight to the fix. Before this
 * page these were scattered through Connection, the checklist and the
 * setup flow; the checks and fixes themselves are the same ones those
 * places use. Everything here is optional: the app works without any of
 * them, each one only powers the feature named under it.
 */
@Composable
fun PermissionsSection(activity: MainActivity) {
    val st = activity.settings
    var btOk by remember { mutableStateOf(hasBluetoothPermission(activity)) }
    var topOk by remember { mutableStateOf(canAppearOnTop(activity)) }
    var mapperOk by remember { mutableStateOf(isMapperOn(activity)) }
    var notifOk by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { btOk = it }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    // Coming back from an Android settings page should tick things off.
    LaunchedEffect(Unit) {
        while (true) {
            topOk = canAppearOnTop(activity)
            mapperOk = isMapperOn(activity)
            kotlinx.coroutines.delay(1000)
        }
    }
    var showDisclosure by remember { mutableStateOf(false) }
    if (showDisclosure) {
        AccessibilityDisclosureDialog(
            onAccept = {
                showDisclosure = false
                openSystemScreen(activity, buttonHelperSettingsIntent(activity))
            },
            onDismiss = { showDisclosure = false },
        )
    }

    @Composable
    fun row(title: String, about: String, ok: Boolean, fixLabel: String, fix: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, color = Color.White)
                Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
                Text(if (ok) "✓ Allowed" else "Not allowed",
                    color = if (ok) Color(0xFF4CFF9A) else Color(0xFFFFC107),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
            if (!ok) OutlinedButton(onClick = fix) { Text(fixLabel) }
        }
    }

    row("Nearby devices (Bluetooth)", "Only for \"Open Taco Launcher when Taco connects\": it lets the app " +
        "notice your Pocket Taco connecting. Taco Launcher never scans for or talks to other devices.",
        btOk, "Allow") {
        if (Build.VERSION.SDK_INT >= 31) askBt.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
    SettingsDivider()
    row("Appear on top", "Also only for open-on-connect: it lets Taco Launcher come to the front when the " +
        "Taco connects. Taco Launcher does not draw windows over other apps with it.",
        topOk, "Allow") {
        activity.startActivity(
            Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${activity.packageName}"))
        )
    }
    SettingsDivider()
    row("Button helper (Accessibility)", "Powers the shortcut buttons that work in any game or app (leave " +
        "game, emulator menu, screenshot) and the folder picker bar. It only watches for those button " +
        "presses; it does not read what is on your screen for anything else.",
        mapperOk, "Open Accessibility") { showDisclosure = true }
    SettingsDivider()
    row("Notifications", "Only for \"Keep running in the background\": the small note that keeps Taco " +
        "Launcher where you left it. Nothing else is ever notified.",
        notifOk, "Allow") {
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (st.openOnConnect && btOk && topOk) Text("Open-on-connect has everything it needs.",
        color = Color(0xFF4CFF9A), style = MaterialTheme.typography.bodySmall)
}
