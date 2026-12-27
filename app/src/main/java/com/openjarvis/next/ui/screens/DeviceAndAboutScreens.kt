package com.openjarvis.next.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.components.JarvisCard
import com.openjarvis.next.ui.components.JarvisTopBar
import com.openjarvis.next.ui.theme.JarvisColors

// Screen 12: Advanced Device Controls (+ On-device ML Kit OCR)
@Composable
fun DeviceControlsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val deviceInfo by vm.deviceInfo.collectAsState()
    val ocrResult by vm.ocrResult.collectAsState()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.runOcrOnImage(uri)
    }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Advanced Device Controls", "Real hardware & Android settings panels", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (deviceInfo.isNotBlank()) {
                JarvisCard(borderColor = JarvisColors.Cyan) {
                    Text(deviceInfo, Modifier.padding(12.dp), color = JarvisColors.CyanSoft)
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Flashlight & Media Volume", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.runDeviceControl("flash_on") }, modifier = Modifier.weight(1f)) { Text("Torch ON") }
                        OutlinedButton(onClick = { vm.runDeviceControl("flash_off") }, modifier = Modifier.weight(1f)) { Text("Torch OFF") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.runDeviceControl("vol_up") }, modifier = Modifier.weight(1f)) { Text("Vol +") }
                        Button(onClick = { vm.runDeviceControl("vol_down") }, modifier = Modifier.weight(1f)) { Text("Vol -") }
                        OutlinedButton(onClick = { vm.runDeviceControl("vol_mute") }, modifier = Modifier.weight(1f)) { Text("Mute") }
                    }
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Brightness, Battery & Settings Panels", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.runDeviceControl("bright_up") }, modifier = Modifier.weight(1f)) { Text("Bright +") }
                        OutlinedButton(onClick = { vm.runDeviceControl("bright_down") }, modifier = Modifier.weight(1f)) { Text("Bright -") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.runDeviceControl("wifi") }, modifier = Modifier.weight(1f)) { Text("Wi-Fi") }
                        OutlinedButton(onClick = { vm.runDeviceControl("bluetooth") }, modifier = Modifier.weight(1f)) { Text("Bluetooth") }
                        OutlinedButton(onClick = { vm.runDeviceControl("dnd") }, modifier = Modifier.weight(1f)) { Text("DND") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.runDeviceControl("battery") }, modifier = Modifier.weight(1f)) { Text("Check Battery") }
                        OutlinedButton(onClick = { vm.submitTextCommand("read notifications") }, modifier = Modifier.weight(1f)) { Text("Read Alerts") }
                    }
                    Text(
                        "Note: Ordinary Android apps cannot directly toggle Wi-Fi/Bluetooth on Android 10+. JARVIS opens the official system settings panel honestly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("On-Device OCR & Summarisation (ML Kit)", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Button(onClick = { imagePicker.launch("image/*") }) { Text("Pick Image / Screenshot for OCR") }
                    if (ocrResult.isNotBlank()) {
                        Text(ocrResult, color = JarvisColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// Screen 13: Privacy & Security Settings
@Composable
fun PrivacySecurityScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Privacy & Security", "Zero secret recording • Local Keystore vault", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Pause Microphone", color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text("Blocks tap-to-talk and wake-phrase listening.", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = settings.micPaused, onCheckedChange = { v -> vm.updateSettings { it.copy(micPaused = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Minimal Memory to Cloud", color = JarvisColors.TextPrimary)
                            Text("Only sends relevant approved memories per request.", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = settings.sendMinimalMemoryToCloud, onCheckedChange = { v -> vm.updateSettings { it.copy(sendMinimalMemoryToCloud = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Allow Screen Text Reading", color = JarvisColors.TextPrimary)
                            Text("Only inside explicitly approved apps.", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = settings.allowScreenTextCapture, onCheckedChange = { v -> vm.updateSettings { it.copy(allowScreenTextCapture = v) } })
                    }
                }
            }
            JarvisCard(borderColor = JarvisColors.Error.copy(alpha = 0.5f)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Data Reset Controls", color = JarvisColors.Error, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { vm.clearHistory() }, modifier = Modifier.fillMaxWidth()) { Text("Clear Conversation History") }
                    OutlinedButton(onClick = { vm.clearLogs() }, modifier = Modifier.fillMaxWidth()) { Text("Clear Action Log") }
                    Button(
                        onClick = { vm.clearAllSecrets() },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Wipe Encrypted API Keys & Vault") }
                }
            }
        }
    }
}

// Screen 14: About JARVIS
@Composable
fun AboutScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("About OPEN JARVIS 2.0", "Open-JARVIS-Next • com.openjarvis.next", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JarvisCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("OPEN JARVIS 2.0 (v2.0.0)", color = JarvisColors.Cyan, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text("Package: com.openjarvis.next", color = JarvisColors.TextSecondary)
                    Text("Platform: Android 8.0 (API 26) → Modern Android (API 35/36)", color = JarvisColors.TextSecondary)
                    Text("Stack: Kotlin • Jetpack Compose • Room • DataStore • Android Keystore • WorkManager • OkHttp • ML Kit OCR", color = JarvisColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
            JarvisCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Honest Android Limitations", color = JarvisColors.Warning, fontWeight = FontWeight.Bold)
                    Text(
                        "• Wi-Fi & Bluetooth cannot be silently toggled by ordinary apps on Android 10+; JARVIS opens official system panels.\n" +
                            "• WhatsApp does not provide an official personal-chat auto-send API; JARVIS uses official deep-links/share intents after confirmation.\n" +
                            "• Android restricts silent always-on background microphone recording; wake-phrase mode only runs visibly when enabled.\n" +
                            "• Voice-match is a convenience profile, never biometric authentication.\n" +
                            "• Sideloaded APKs on Android 13–16 may require enabling 'Allow restricted settings' in App Info before toggling Accessibility Service.",
                        color = JarvisColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
