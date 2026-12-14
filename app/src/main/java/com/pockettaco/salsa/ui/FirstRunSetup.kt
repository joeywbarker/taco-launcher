package com.pockettaco.salsa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.Custom
import com.pockettaco.salsa.FocusKick
import com.pockettaco.salsa.Library
import com.pockettaco.salsa.MainActivity
import com.pockettaco.salsa.Theme
import com.pockettaco.salsa.buttonHelperSettingsIntent
import com.pockettaco.salsa.isMapperOn
import com.pockettaco.salsa.mainEmulator
import com.pockettaco.salsa.openSystemScreen

/**
 * Shown the first time Taco Launcher opens on a phone (and again from Settings → Setup):
 * 1. press A (so any controller's A is right), 2. pick your look (the theme set, applied at
 * once so the rest of setup already wears it), 3. the Taco Line and the RetroArch game
 * picture, 4. the games folder (the scan runs right away and its results show here),
 * 5. RetroArch and its cores, 6. the last few checks.
 * Every step can be skipped and changed later in Settings.
 *
 * The controller works throughout: D-pad to move between buttons, A to press.
 */
@Composable
fun FirstRunSetup(
    activity: MainActivity,
    covered: Float,
    onCoveredChange: (Float) -> Unit,
    hasFolder: Boolean,
    scanState: ScanState,
    library: Library,
    onPickFolder: () -> Unit,
    onDone: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    // Where the Game picture step goes on to: the games folder, or back to the RetroArch test.
    var afterPicture by remember { mutableIntStateOf(3) }
    // B goes back a step (and does nothing on the first one: a launcher never closes itself).
    DisposableEffect(Unit) {
        val handler: () -> Boolean = {
            step = when (step) {
                0 -> 0
                7 -> 0
                1 -> 7
                6 -> 4
                5 -> if (mainEmulator(activity) == null) 6 else 4
                else -> step - 1
            }
            true
        }
        activity.onBackRequest = handler
        onDispose { if (activity.onBackRequest === handler) activity.onBackRequest = null }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(step, FocusKick.count.intValue) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
        kotlinx.coroutines.delay(300)
        runCatching { first.requestFocus() }
    }
    // Controllers disagree on which signal the A button sends (some send "B"), so the first
    // page simply asks you to press A, and learns it. B becomes the other one.
    if (step == 0) DisposableEffect(Unit) {
        val learn: (android.view.KeyEvent) -> Unit = { e ->
            val a = android.view.KeyEvent.KEYCODE_BUTTON_A
            val b = android.view.KeyEvent.KEYCODE_BUTTON_B
            if (e.action == android.view.KeyEvent.ACTION_UP && (e.keyCode == a || e.keyCode == b)) {
                val st = activity.settings
                st.swapAB = e.keyCode == b
                st.selectKey = e.keyCode; st.selectScan = 0
                st.backKey = if (e.keyCode == a) b else a; st.backScan = 0
                activity.onKeyCapture = null
                step = 7
            }
        }
        activity.onKeyCapture = learn
        onDispose { if (activity.onKeyCapture === learn) activity.onKeyCapture = null }
    }
    if (step == 1) {
        TacoLineCalibrator(activity, covered, onCoveredChange, saveLabel = "Looks right, next",
            onSave = { step = 2 }, onBack = { step = 7 })
        return
    }
    if (step == 2) {
        GamePictureStep(activity, covered, saveLabel = "Looks right, next",
            onSave = { step = afterPicture; afterPicture = 3 }, onBack = { step = if (afterPicture == 3) 1 else afterPicture; afterPicture = 3 })
        return
    }
    // The other pages stay above the Taco Line (a first guess until it's set).
    TacoLayout(covered = covered.coerceIn(MIN_COVERED, MAX_COVERED)) { when (step) {
        0 -> SetupPage(
            "Step 1 of 6 · Welcome",
            "🌮 Welcome to Taco Launcher",
            "A home screen built for playing retro games with the GameSir Pocket Taco.\n\n" +
                "Clip your phone into the Taco and switch it to Android mode (hold M + A for 2 seconds), " +
                "then press A to start. (Taco Launcher automatically learns which button is A.)",
            hero = { TacoSplitPreview(Modifier.padding(horizontal = 24.dp)) },
        ) {
            GameCard("Let's go", "Or tap here to set up by touch", SETTINGS_LOOK, tile = "▶", focusRequester = first) { step = 7 }
            GameCard("Skip setup", "Use the usual settings. You can run setup again any time from Settings → Setup & Backup.",
                SETTINGS_LOOK, tile = "⏭") { onDone() }
        }
        7 -> SetupPage(
            "Step 2 of 6 · Pick your look",
            "🎨 Pick your look",
            "Five looks, each with its own colours and home screen layouts. Tap one and it takes " +
                "effect right away, setup and all. Each look starts on its first layout; later, " +
                "Select on the controller cycles that look's three layouts.\n\n" +
                "Not sure? Just press Next: you keep the current look, and you can change it any " +
                "time in Settings, Themes.",
            accent = paletteFor(Custom.theme).main,
        ) {
            val current = Custom.theme
            Theme.entries.forEach { theme ->
                ThemeChoiceCard(theme, selected = theme == current,
                    focusRequester = if (theme == current) first else null) { Custom.theme = theme }
            }
            Spacer(Modifier.height(4.dp))
            GameCard("Next", "Look: ${current.label}. Next, set the Taco Line.",
                SETTINGS_LOOK, tile = "▶") { step = 1 }
        }
        3 -> SetupPage(
            "Step 4 of 6 · Games Folder",
            "📁 Where are your games?",
            "Pick the folder that holds your game files (for example a \"ROMs\" folder). " +
                "Taco Launcher sorts them by console for you, including folders inside it.\n\n" +
                "Taco Launcher doesn't come with any games.",
        ) {
            // Android's folder picker opens full screen with its "Use this folder" button under the
            // Taco. The button helper adds its own "Use this folder" bar above the Taco Line, so
            // offer to switch it on first.
            var helperOn by remember { mutableStateOf(isMapperOn(activity)) }
            var showAccessibilityDisclosure by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); helperOn = isMapperOn(activity) } }
            if (showAccessibilityDisclosure) {
                AccessibilityDisclosureDialog(
                    onAccept = {
                        showAccessibilityDisclosure = false
                        openSystemScreen(activity, buttonHelperSettingsIntent(activity))
                    },
                    onDismiss = { showAccessibilityDisclosure = false },
                )
            }
            // Next comes first once a folder is picked, so it's never pushed below the Taco.
            if (hasFolder) GameCard("Next", "Your games folder is set", SETTINGS_LOOK, tile = "▶",
                focusRequester = first) { step = 4 }
            if (!hasFolder && !helperOn) GameCard("First: turn on the button helper",
                "Android's folder picker puts its \"Use this folder\" button under the Taco. With the helper on, " +
                    "Taco Launcher adds that button above the Taco Line (and Start presses it). It also runs the hotkeys.",
                SETTINGS_LOOK, tile = "!") { showAccessibilityDisclosure = true }
            GameCard(if (hasFolder) "Pick a different folder" else "Pick my games folder",
                if (hasFolder) "✓ Folder chosen" else "Opens Android's folder picker. Then tap \"Use this folder\" in the yellow bar above the Taco, or press Start.",
                SETTINGS_LOOK, tile = "📁", focusRequester = if (hasFolder) null else first) { onPickFolder() }
            if (!hasFolder) GameCard("Skip for now", "You can pick it later in Settings → Games & Emulators",
                SETTINGS_LOOK, tile = "▶") { step = 4 }
            ScanSummary(hasFolder, scanState, library)
        }
        4 -> SetupPage(
            "Step 5 of 6 · Emulators",
            "🎮 Which emulator?",
            "An emulator is the app that plays your games. Taco Launcher is built around RetroArch: one free app " +
                "that plays almost every console here, and Taco Launcher's game picture, looks and hotkeys are " +
                "made for it. We strongly recommend it.\n\n" +
                "If you'd rather use another emulator, pick it below. You can still change the app for any " +
                "console later in Settings.",
        ) {
            EmulatorChoiceCards(activity, library, first, onRetroArch = { step = 6 }, onOther = { step = 5 })
        }
        6 -> SetupPage(
            "Step 5 of 6 · Emulators",
            "🎮 RetroArch and cores",
            "RetroArch plays your games. For each console it needs a \"core\" (the part that plays that console), " +
                "which you download once inside RetroArch.\n\n" +
                "Android doesn't let Taco Launcher look inside RetroArch, so test each console here: it starts one of " +
                "your games, and if it doesn't play, you get the exact steps to fix it.",
        ) {
            GameCard("Next", "You can test these later in Settings → Setup & Backup", SETTINGS_LOOK, tile = "▶",
                focusRequester = first) { step = 5 }
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroArchCheckSection(activity, library, onFixPicture = { afterPicture = 6; step = 2 })
            }
        }
        else -> SetupPage(
            "Step 6 of 6 · Ready",
            "✓ Almost done",
            "Everything else has sensible settings already. To change anything, open Settings: every option " +
                "explains what it does and says when it takes effect.\n\n" +
                "Tip: Select + Start opens the emulator's menu in a game, and Home brings you back here.",
        ) {
            GameCard("Start playing", null, SETTINGS_LOOK, tile = "🎮", focusRequester = first) { onDone() }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SetupCheckSection(activity, onPickFolder)
            }
        }
    } }
}

/** The card shape a theme set uses for its rows, matched in the wizard's choice cards. */
private fun themeCardShape(theme: Theme): Shape = when (theme) {
    Theme.NEON -> CutCornerShape(10.dp)
    Theme.COMIC -> RoundedCornerShape(6.dp)
    Theme.VIDEO_STORE -> RoundedCornerShape(8.dp)
    else -> RoundedCornerShape(14.dp)
}

/** One line of character per set, short enough for a choice card. */
private fun themeTagline(theme: Theme): String = when (theme) {
    Theme.GOLD -> "Gold on black, calm and classy."
    Theme.NEON -> "Hot pink and cyan, full arcade glow."
    Theme.VIDEO_STORE -> "A 90s rental shop, teal and ticket yellow."
    Theme.COMIC -> "Comic book panels with yellow and pink pops."
    Theme.CLASSIC -> "Bright console colours over a soft glow."
}

/**
 * One theme set on the Pick your look step, painted in that set's own palette
 * and shape, with a small preview strip in the same colours. Picking it writes
 * the usual theme setting at once, so the rest of setup (and the home screen
 * after it) already wears the chosen set on its default view.
 */
@Composable
private fun ThemeChoiceCard(
    theme: Theme,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onPick: () -> Unit,
) {
    val pal = paletteFor(theme)
    val shape = themeCardShape(theme)
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .background(Brush.verticalGradient(listOf(pal.card, pal.bg)), shape)
            .border(
                if (selected || focused) 2.dp else 1.dp,
                if (selected) pal.main else if (focused) pal.bright else pal.line,
                shape,
            )
            .clickable { onPick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(theme.label + if (selected) "  ✓" else "", color = pal.bright,
                fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = pal.heading,
                modifier = Modifier.weight(1f))
            Text(theme.views.first().label, color = pal.dim, fontSize = 11.sp)
        }
        Text(themeTagline(theme), color = pal.text, fontSize = 12.sp)
        ThemePreviewStrip(theme)
    }
}

/** A tiny home screen in the set's own colours: side rail, three tiles, bottom bar. */
@Composable
private fun ThemePreviewStrip(theme: Theme) {
    val pal = paletteFor(theme)
    val shape = themeCardShape(theme)
    Row(
        Modifier
            .fillMaxWidth()
            .background(pal.panel, shape)
            .border(1.dp, pal.line, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(8.dp).height(30.dp).background(pal.main, shape))
        listOf(pal.main, pal.bright, pal.line).forEach { c ->
            Box(
                Modifier.weight(1f).height(30.dp)
                    .background(Brush.verticalGradient(listOf(c, pal.card)), shape)
                    .border(1.dp, pal.line, shape),
            )
        }
        Box(Modifier.width(8.dp).height(30.dp).background(pal.bright, shape))
    }
}

/** Visual illustration of how Taco Launcher splits the screen above the Pocket Taco. */
@Composable
private fun TacoSplitPreview(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFFFD25A).copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(width = 44.dp, height = 74.dp)) {
            val cr = CornerRadius(8.dp.toPx())
            drawRoundRect(Color(0xFF15122E), cornerRadius = cr)
            val splitY = size.height * 0.60f
            drawRect(
                Color(0xFF8E7CFF).copy(alpha = 0.42f),
                topLeft = Offset(3.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 6.dp.toPx(), splitY - 6.dp.toPx()),
            )
            drawRect(
                Color(0xFF2B2216),
                topLeft = Offset(0f, splitY),
                size = Size(size.width, size.height - splitY),
            )
            drawLine(
                Color(0xFFFFD25A),
                start = Offset(0f, splitY),
                end = Offset(size.width, splitY),
                strokeWidth = 2.dp.toPx(),
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.45f),
                cornerRadius = cr,
                style = Stroke(1.5.dp.toPx()),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Top area · Games, art & menus", color = Color(0xFFFFD25A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Everything stays clear above the yellow Taco Line.", color = Color(0xFFDDDDE6), fontSize = 12.sp, lineHeight = 16.sp)
            Text("Bottom · GameSir Pocket Taco", color = Color(0xFFB4BCD6), fontSize = 11.sp)
        }
    }
}

/** What the scan found so far, in plain words. */
@Composable
private fun ScanSummary(hasFolder: Boolean, scan: ScanState, library: Library) {
    if (!hasFolder) return
    val total = library.values.sumOf { it.size }
    val text = when {
        scan.scanning -> "🔎 Looking for games… ${scan.count} found so far"
        total == 0 -> "No games found in that folder. Pick the folder that holds your game files (like .gba or .sfc " +
            "files), or one with a folder for each console inside it."
        else -> {
            // The biggest few only, so the page stays short.
            val systems = library.entries.filter { it.value.isNotEmpty() }.sortedByDescending { it.value.size }
            "✓ Found $total game${if (total == 1) "" else "s"}: " +
                systems.take(5).joinToString(", ") { "${it.key.name} ${it.value.size}" } +
                if (systems.size > 5) ", and ${systems.size - 5} more consoles" else ""
        }
    }
    Text(text, color = if (!scan.scanning && total == 0) Color(0xFFFFD25A) else Color(0xFFDDDDE6), fontSize = 14.sp,
        lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 24.dp))
}

@Composable
private fun SetupPage(
    stepLabel: String,
    title: String,
    body: String,
    hero: (@Composable () -> Unit)? = null,
    accent: Color = Color(0xFFFFD25A),
    buttons: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .background(accent.copy(alpha = 0.14f), RoundedCornerShape(50))
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(stepLabel.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Text(title, color = accent, fontSize = 24.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = 24.dp))
        hero?.invoke()
        Text(body, color = Color(0xFFDDDDE6), fontSize = 15.sp, lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(4.dp))
        buttons()
    }
}

