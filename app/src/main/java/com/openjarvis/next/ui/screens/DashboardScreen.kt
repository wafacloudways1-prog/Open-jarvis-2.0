package com.openjarvis.next.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.components.HolographicOrb
import com.openjarvis.next.ui.components.JarvisCard
import com.openjarvis.next.ui.components.StatusPill
import com.openjarvis.next.ui.theme.JarvisColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NavTile(val route: String, val title: String, val subtitle: String, val icon: ImageVector)

@Composable
fun DashboardScreen(
    vm: JarvisViewModel,
    onNavigate: (String) -> Unit
) {
    val orbState by vm.orbState.collectAsState()
    val orbRunning by vm.orbRunning.collectAsState()
    val micActive by vm.micActive.collectAsState()
    val audioLevel by vm.audioLevel.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()
    val lastTranscript by vm.lastTranscript.collectAsState()
    val lastReply by vm.lastReply.collectAsState()
    val settings by vm.settings.collectAsState()
    val logs by vm.actionLogs.collectAsState()
    val pending by vm.pendingConfirmation.collectAsState()
    var commandText by remember { mutableStateOf("") }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val navTiles = remember {
        listOf(
            NavTile("orb_settings", "Floating Orb", "Size, glow, snap & overlay", Icons.Default.BubbleChart),
            NavTile("voice_settings", "Voice System", "Wake phrase, Hindi/English, TTS", Icons.Default.Mic),
            NavTile("ai_settings", "AI Provider", "Groq API, custom, offline", Icons.Default.AutoAwesome),
            NavTile("approved_apps", "Approved Apps", "Individual app allowlist", Icons.Default.Apps),
            NavTile("permissions", "Permissions", "Android 8-16 & vivo tips", Icons.Default.Security),
            NavTile("confirmation", "Action Preview", "Pending confirmations", Icons.Default.PlayArrow),
            NavTile("action_log", "Live Action Log", "Real timestamped activity", Icons.Default.History),
            NavTile("memory", "Memory", "Approved facts & history", Icons.Default.Memory),
            NavTile("routines", "Routines", "Scheduled & location tasks", Icons.Default.Schedule),
            NavTile("custom_commands", "Custom Commands", "Personal voice shortcuts", Icons.Default.Tune),
            NavTile("device_controls", "Device Controls", "Torch, volume, OCR, battery", Icons.Default.SettingsInputComponent),
            NavTile("privacy", "Privacy & Safety", "Keystore vault & mic pause", Icons.Default.Lock),
            NavTile("about", "About JARVIS", "Architecture & limits", Icons.Default.Info)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.NavyDeep)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "OPEN JARVIS 2.0",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = JarvisColors.Cyan
                    )
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                }
                Button(
                    onClick = { vm.emergencyStop() },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Error),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.StopCircle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("STOP", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (pending != null) {
            item {
                JarvisCard(borderColor = JarvisColors.Warning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("confirmation") }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Confirmation Required",
                                color = JarvisColors.Warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                pending?.title.orEmpty(),
                                color = JarvisColors.TextPrimary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("Review →", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Main Holographic Orb Hero
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HolographicOrb(
                    orbState = orbState,
                    micActive = micActive,
                    audioLevel = audioLevel,
                    size = 210.dp,
                    onClick = { vm.startVoiceInput() }
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(if (orbRunning) "Orb Active" else "Orb Hidden", orbRunning)
                    StatusPill(if (micActive) "Mic Listening" else if (settings.micPaused) "Mic Paused" else "Mic Idle", micActive)
                    StatusPill(settings.aiProvider, settings.aiProvider != "OFFLINE")
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { vm.toggleFloatingOrb() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (orbRunning) JarvisColors.NavyCard else JarvisColors.ElectricBlue
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (orbRunning) "Hide Floating Orb" else "Launch Floating Orb")
                    }
                    OutlinedButton(
                        onClick = {
                            vm.updateSettings { it.copy(micPaused = !it.micPaused) }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            if (settings.micPaused) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = null,
                            tint = JarvisColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { vm.interruptSpeaking() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            Icons.Default.VolumeOff,
                            contentDescription = "Interrupt Speech",
                            tint = JarvisColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Transcript & Reply Card
        if (lastTranscript.isNotBlank() || lastReply.isNotBlank()) {
            item {
                JarvisCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (lastTranscript.isNotBlank()) {
                            Text("You: $lastTranscript", color = JarvisColors.CyanSoft, style = MaterialTheme.typography.bodySmall)
                        }
                        if (lastReply.isNotBlank()) {
                            Text("JARVIS: $lastReply", color = JarvisColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Command Input Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = { Text("e.g. YouTube kholo aur search karo AI news", color = JarvisColors.TextSecondary) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisColors.Cyan,
                        unfocusedBorderColor = JarvisColors.NavyBorder,
                        focusedTextColor = JarvisColors.TextPrimary,
                        unfocusedTextColor = JarvisColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                IconButton(
                    onClick = {
                        if (commandText.isNotBlank()) {
                            vm.submitTextCommand(commandText)
                            commandText = ""
                        }
                    },
                    modifier = Modifier
                        .size(50.dp)
                        .background(JarvisColors.ElectricBlue, RoundedCornerShape(14.dp))
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Send", tint = JarvisColors.TextPrimary)
                }
            }
        }

        // Quick real-time action log preview
        item {
            JarvisCard {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Live Activity", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(
                            "View All →",
                            color = JarvisColors.CyanSoft,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable { onNavigate("action_log") }
                        )
                    }
                    if (logs.isEmpty()) {
                        Text("No events recorded yet.", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        logs.take(3).forEach { entry ->
                            Text(
                                text = "${timeFmt.format(Date(entry.timestamp))} — ${entry.message}",
                                color = JarvisColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Module Navigation Grid
        item {
            Text(
                "Control Modules",
                color = JarvisColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(navTiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tile ->
                    JarvisCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigate(tile.route) }
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(tile.icon, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(22.dp))
                            Text(tile.title, color = JarvisColors.TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(tile.subtitle, color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
