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
 * The Sound page: UI sounds, sound packs and haptics, on their own page
 * so they stop getting lost inside the old Look & Controls tab.
 */

@Composable
fun SoundSection(activity: MainActivity, onNeedPro: () -> Unit) {
    val soundView = androidx.compose.ui.platform.LocalView.current
    var uiSounds by remember { mutableStateOf(activity.settings.uiSounds) }
    var uiHaptics by remember { mutableStateOf(activity.settings.uiHaptics) }
    var soundPack by remember { mutableStateOf(activity.settings.soundPack) }
    val proActive = com.pockettaco.salsa.ProBilling.isPro
    SettingSwitch("UI navigation sounds",
        "Subtle synthesized console clicks and chimes when moving or selecting in menus.",
        uiSounds) { uiSounds = it; activity.settings.uiSounds = it }
    if (uiSounds) {
        Text("UI sound pack", color = Color.White)
        Text(
            if (proActive) "Pick the audio style used for menu navigation and selections."
            else "Classic is included. 8-Bit, Chime, and Soft Cartridge are a thank-you for buying a taco (Supporter pack).",
            color = Color(0xFFAAAAAA),
            style = MaterialTheme.typography.bodySmall,
        )
        val packs = listOf(
            Triple("classic", "Classic", false),
            Triple("8bit", "8-Bit Pulse", true),
            Triple("chime", "Chime", true),
            Triple("soft", "Soft", true),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            packs.forEach { (id, label, isProPack) ->
                val locked = isProPack && !proActive
                val picked = soundPack == id && !locked
                OutlinedButton(
                    onClick = {
                        if (locked) {
                            com.pockettaco.salsa.Feedback.tick(soundView)
                            onNeedPro()
                        } else {
                            soundPack = id
                            activity.settings.soundPack = id
                            com.pockettaco.salsa.Feedback.confirm(soundView)
                        }
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        if (picked) 2.dp else 1.dp,
                        if (picked) Color(0xFFFFD25A) else Color(0xFF555568),
                    ),
                ) {
                    Text(
                        (if (picked) "✓ " else "") + label,
                        color = if (picked) Color(0xFFFFD25A) else Color.White,
                    )
                    if (locked) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "★",
                            color = Color(0xFF1A1200),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .background(Color(0xFFFFD25A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
    SettingSwitch("Tactile haptic feedback",
        "Gentle vibration ticks on controller and touch navigation.",
        uiHaptics) { uiHaptics = it; activity.settings.uiHaptics = it }
}
