package com.pockettaco.salsa.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** When a setting takes effect, shown as a small tag beside it. */
enum class Applies(val label: String) {
    NOW("Right away"),
    NEXT_GAME("Next game you start"),
    RESTART("After restarting the app"),
}

@Composable
private fun AppliesTag(applies: Applies?) {
    // "Right away" is what people expect, so only the exceptions get a tag.
    if (applies == null || applies == Applies.NOW) return
    Text(applies.label, color = Color(0xFF8FD3FF), style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.background(Color(0xFF8FD3FF).copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp))
}

/** A heading for a group of settings. */
@Composable
fun SettingHeader(title: String, about: String? = null) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        if (about != null) Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    }
}

/** The colour that marks what the D-pad is on. */
val FocusYellow = Color(0xFFFFD25A)

/**
 * Shows clearly which item the D-pad is on: a thick yellow outline and a light glow.
 * Put it before the clickable / toggleable modifier.
 */
fun Modifier.focusRing(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)): Modifier = composed {
    val focused = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    this.onFocusChanged { focused.value = it.isFocused }
        .then(if (focused.value) Modifier.background(FocusYellow.copy(alpha = 0.12f), shape).border(3.dp, FocusYellow, shape)
              else Modifier)
}

/** An on/off setting with a plain explanation under it. The whole row is one button. */
@Composable
fun SettingSwitch(title: String, about: String, checked: Boolean, applies: Applies? = Applies.NOW, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().focusRing()
        .toggleable(value = checked, onValueChange = onChange).padding(6.dp)) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White)
            Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(2.dp))
            AppliesTag(applies)
        }
        Switch(checked, onCheckedChange = null)
    }
}

/** Pick one of a few options; each has its own explanation, shown for the picked one. */
@Composable
fun <T> SettingChoice(
    title: String, about: String?, options: List<Triple<T, String, String>>, selected: T,
    applies: Applies? = Applies.NOW,
    preview: (@Composable (T) -> Unit)? = null,
    onPick: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, modifier = Modifier.weight(1f))
            AppliesTag(applies)
        }
        if (about != null) Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, label, _) ->
                val on = value == selected
                Column(
                    Modifier.weight(1f).clip8()
                        .border(if (on) 2.dp else 1.dp, if (on) Color.White else Color(0xFF444444), RoundedCornerShape(10.dp))
                        .focusRing()
                        .clickable { onPick(value) }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    preview?.invoke(value)
                    Text((if (on) "✓ " else "") + label, color = if (on) Color.White else Color(0xFFAAAAAA),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        options.firstOrNull { it.first == selected }?.let {
            Text(it.third, color = Color(0xFFCCCCCC), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun Modifier.clip8() = this.then(Modifier.background(Color(0x14FFFFFF), RoundedCornerShape(10.dp)))

/**
 * Small ▲ / ▼ arrows at the top and bottom edge of a scrolling page, shown only while there is
 * more to see in that direction, so a list that's cut off doesn't look like it simply ends.
 * Call inside the Box that holds the scrolling Column.
 */
@Composable
fun androidx.compose.foundation.layout.BoxScope.ScrollHints(state: androidx.compose.foundation.ScrollState) {
    @Composable
    fun arrow(symbol: String, align: Alignment) {
        Box(
            Modifier.align(align).padding(vertical = 4.dp).size(28.dp)
                .background(Color(0xCC000000), androidx.compose.foundation.shape.CircleShape)
                .border(1.dp, Color(0x55FFFFFF), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
    if (state.canScrollBackward) arrow("▲", Alignment.TopCenter)
    if (state.canScrollForward) arrow("▼", Alignment.BottomCenter)
}

/**
 * One boxed section of a Settings page: a coloured heading, an optional line under it, and its
 * settings inside a rounded panel, so each group reads as its own block.
 */
@Composable
fun SettingsGroup(title: String, about: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF1C1A2B), shape).border(1.dp, Color(0x26FFFFFF), shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(title, color = Color(0xFFFFD25A), fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
            if (about != null) Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        }
        content()
    }
}

/** A thin line between related settings inside a [SettingsGroup]. */
@Composable
fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1FFFFFFF)))
}

/**
 * One anchored block on a Settings page: where a search result lands.
 * Registers the block's top position in the page's scrolling column under
 * each of [anchors], so Settings can scroll to it, and draws a gold
 * highlight around it while [highlight] names one of its anchors.
 */
@Composable
fun SettingsAnchor(
    anchors: List<String>,
    highlight: String?,
    positions: MutableMap<String, Int>,
    content: @Composable ColumnScope.() -> Unit,
) {
    val on = highlight != null && highlight in anchors
    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { c ->
                val y = c.positionInParent().y.toInt()
                anchors.forEach { positions[it] = y }
            }
            .then(
                if (on) Modifier
                    .background(Color(0xFFFFD25A).copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .border(2.dp, Color(0xFFFFD25A), RoundedCornerShape(18.dp))
                else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

/** Single-anchor version of [SettingsAnchor]. */
@Composable
fun SettingsAnchor(
    anchor: String,
    highlight: String?,
    positions: MutableMap<String, Int>,
    content: @Composable ColumnScope.() -> Unit,
) = SettingsAnchor(listOf(anchor), highlight, positions, content)

/**
 * A collapsed "More" fold inside a page: rare or advanced settings live
 * behind it, so the page opens short and only grows when you ask it to.
 * Starts open when [startOpen] is set (a search result landed here).
 */
@Composable
fun MoreSection(
    title: String = "More",
    startOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by remember { mutableStateOf(startOpen) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().focusRing(RoundedCornerShape(10.dp))
                .clickable { open = !open }.padding(6.dp),
        ) {
            Text(if (open) "▾  $title" else "▸  $title", color = Color(0xFF8FD3FF),
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (open) "Hide" else "Show", color = Color(0xFFAAAAAA),
                style = MaterialTheme.typography.bodySmall)
        }
        if (open) content()
    }
}
