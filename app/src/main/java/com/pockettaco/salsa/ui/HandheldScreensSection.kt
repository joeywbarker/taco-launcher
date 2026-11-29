package com.pockettaco.salsa.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.pockettaco.salsa.HardwareLooks
import com.pockettaco.salsa.MainActivity

/**
 * Settings → Handheld screens: Taco Launcher's real-hardware look for each handheld system in
 * RetroArch (LCD colors, pixel grid, console border) and how big the picture is.
 */
@Composable
fun HandheldScreensSection(activity: MainActivity) {
    val st = activity.settings
    var size by remember { mutableStateOf(st.lookSize) }
    val bounds = remember { activity.windowManager.currentWindowMetrics.bounds }
    val shortPx = minOf(bounds.width(), bounds.height())
    val ppm = remember { HardwareLooks.pxPerMm(activity, shortPx) }

    Text("RetroArch games on these systems look like the real console's screen: the LCD's own colors, " +
        "its pixel grid and a little ghosting, with the console's border around the picture. The picture is shown " +
        "at the real console's screen size on your phone, and always stays above the Taco.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("These games use a RetroArch settings folder of Taco Launcher's own (\"taco-config\" in your games " +
        "folder), so EmuDeck's bezels and stretched picture sizes can't take over. Anything you save in RetroArch " +
        "while playing them (Quick Menu → Shaders → Save, or Quick Menu → Overrides → Save Core Overrides) is kept " +
        "there, wins over Taco Launcher's look, and is used every time for that system. Pick \"Your own\" to go back " +
        "to your usual RetroArch setup for a system.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)

    SettingChoice("Picture size",
        "For every system below that uses the real-hardware look.",
        listOf(
            Triple("real", "Real size",
                "Exactly as big as the real console's screen (1:1). On a Galaxy S26 Ultra, a Game Boy screen is " +
                    "47 mm wide, just like the real one. The Lynx's screen is a little wider than your phone, so it is shown just under the screen's width."),
            Triple("sharp", "Sharpest",
                "The nearest size where every console pixel is a whole number of phone pixels: perfectly even pixels, " +
                    "within a few millimetres of real size."),
            Triple("fill", "Biggest",
                "As big as fits across the screen above the Taco. Not real size, but easiest to see."),
        ), size, Applies.NEXT_GAME) { size = it; st.lookSize = it }

    SettingHeader("Systems", "Real sizes are the lit picture area of the original console.")
    HardwareLooks.SPECS.forEach { spec ->
        var mode by remember { mutableStateOf(st.lookFor(spec.id)) }
        val s = HardwareLooks.scale(spec, size, ppm, bounds.width().toFloat(),
            bounds.height() * (1f - st.coveredFraction))
        val mmW = spec.nativeW * spec.par * s / ppm
        val mmH = spec.nativeH * s / ppm
        val onPhone = String.format(java.util.Locale.US, "On your phone: %.0f × %.0f mm.", mmW, mmH)
        SettingChoice(spec.name, "Real screen: ${spec.sizeNote} $onPhone",
            listOf(
                Triple("taco", "Real hardware",
                    "Taco Launcher's look: the real screen's colors, pixel grid and console border, at the size picked above."),
                Triple("own", "Your own",
                    "Your usual RetroArch setup for this system (including EmuDeck's bezels and shaders, if it has any)."),
                Triple("off", "Plain",
                    "No shader at all: the plain game picture, placed above the Taco as usual."),
            ), mode, Applies.NEXT_GAME) { mode = it; st.setLookFor(spec.id, it) }
    }
    SettingHeader("Home consoles: old TV look",
        "Each console looks like it did on a tube TV through the cable it was usually played with: " +
            "the signal's softness and colour bleed, then a curved screen with scanlines and a shadow mask. No border.")
    HardwareLooks.Signal.entries.forEach { sig ->
        Text("${sig.label}: ${sig.about}", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    }
    HardwareLooks.TVS.forEach { tv ->
        var mode by remember { mutableStateOf(st.lookFor(tv.id)) }
        SettingChoice(tv.name, "Signal: ${tv.signal.label}.",
            listOf(
                Triple("taco", "Old TV",
                    "Taco Launcher's tube-TV look through ${tv.signal.label}. Uses RetroArch's Vulkan video driver for these games."),
                Triple("own", "Your own",
                    "Your usual RetroArch setup for this system (including EmuDeck's bezels and shaders, if it has any)."),
                Triple("off", "Plain",
                    "No shader at all: the plain, sharp game picture."),
            ), mode, Applies.NEXT_GAME) { mode = it; st.setLookFor(tv.id, it) }
    }
    Text("Old TV looks apply to games played in RetroArch. Emulator apps of their own (for example a separate " +
        "PS2 or GameCube app) have their own screen settings.",
        color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
    Text("Not included: the Virtual Boy (a headset, so there is no screen to match) and the Pokémon Mini.",
        color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
}
