package com.openjarvis.next.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.openjarvis.next.data.SecureStorage
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.components.HolographicOrb
import com.openjarvis.next.ui.components.JarvisCard
import com.openjarvis.next.ui.components.JarvisTopBar
import com.openjarvis.next.ui.theme.JarvisColors

// Screen 2: Floating Orb Control Settings
@Composable
fun OrbSettingsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val orbRunning by vm.orbRunning.collectAsState()
    val orbState by vm.orbState.collectAsState()
    val micActive by vm.micActive.collectAsState()

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Floating Orb Controls", "Customize holographic overlay", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JarvisCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HolographicOrb(orbState, micActive, 0.2f, size = settings.orbSizeDp.dp.coerceIn(52.dp, 120.dp))
                    Button(
                        onClick = { vm.toggleFloatingOrb() },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.ElectricBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (orbRunning) "Hide Floating Orb" else "Start Floating Orb Overlay")
                    }
                    Text(
                        "Tap orb = Quick Command Panel • Hold orb = Voice Input • Drag = Move anywhere",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Orb Size: ${settings.orbSizeDp.toInt()} dp", color = JarvisColors.TextPrimary)
                    Slider(
                        value = settings.orbSizeDp,
                        onValueChange = { v -> vm.updateSettings { it.copy(orbSizeDp = v) } },
                        valueRange = 48f..96f
                    )
                    Text("Opacity: ${(settings.orbOpacity * 100).toInt()}%", color = JarvisColors.TextPrimary)
                    Slider(
                        value = settings.orbOpacity,
                        onValueChange = { v -> vm.updateSettings { it.copy(orbOpacity = v) } },
                        valueRange = 0.45f..1.0f
                    )
                    Text("Glow Intensity: ${(settings.orbGlowIntensity * 100).toInt()}%", color = JarvisColors.TextPrimary)
                    Slider(
                        value = settings.orbGlowIntensity,
                        onValueChange = { v -> vm.updateSettings { it.copy(orbGlowIntensity = v) } },
                        valueRange = 0.3f..1.4f
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Snap to screen edge", color = JarvisColors.TextPrimary)
                        Switch(
                            checked = settings.orbSnapToEdge,
                            onCheckedChange = { v -> vm.updateSettings { it.copy(orbSnapToEdge = v) } }
                        )
                    }
                }
            }
        }
    }
}

// Screen 3: Voice Settings
@Composable
fun VoiceSettingsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val voiceMatchStatus by vm.voiceMatchStatus.collectAsState()
    val locales = listOf("en-IN" to "English/Hinglish (IN)", "en-US" to "English (US)", "hi-IN" to "Hindi (IN)")
    var wakeText by remember(settings.wakePhrase) { mutableStateOf(settings.wakePhrase) }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Voice System", "Speech recognition, TTS & wake phrase", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Language / Locale", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        locales.forEach { (tag, label) ->
                            FilterChip(
                                selected = settings.speechLocale == tag,
                                onClick = { vm.updateSettings { it.copy(speechLocale = tag) } },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Prefer natural male voice", color = JarvisColors.TextPrimary)
                        Switch(checked = settings.preferMaleVoice, onCheckedChange = { v -> vm.updateSettings { it.copy(preferMaleVoice = v) } })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Speak replies automatically", color = JarvisColors.TextPrimary)
                        Switch(checked = settings.autoSpeakReplies, onCheckedChange = { v -> vm.updateSettings { it.copy(autoSpeakReplies = v) } })
                    }
                    Text("Speech Speed: ${"%.2f".format(settings.ttsRate)}x", color = JarvisColors.TextPrimary)
                    Slider(value = settings.ttsRate, onValueChange = { v -> vm.updateSettings { it.copy(ttsRate = v) } }, valueRange = 0.7f..1.5f)
                    Text("Speech Volume: ${(settings.ttsVolume * 100).toInt()}%", color = JarvisColors.TextPrimary)
                    Slider(value = settings.ttsVolume, onValueChange = { v -> vm.updateSettings { it.copy(ttsVolume = v) } }, valueRange = 0.2f..1.0f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.app.voiceEngine.speak("Systems online. OPEN JARVIS 2.0 is ready.") }) { Text("Test Voice") }
                        OutlinedButton(onClick = { vm.interruptSpeaking() }) { Text("Interrupt") }
                    }
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Wake Phrase Mode (Foreground Only)", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = wakeText,
                        onValueChange = { wakeText = it },
                        label = { Text("Wake Phrase") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { vm.updateSettings { it.copy(wakePhrase = wakeText.ifBlank { "hey jarvis" }) } }) {
                        Text("Save Wake Phrase")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Foreground Wake Mode", color = JarvisColors.TextPrimary)
                        Switch(
                            checked = settings.wakeWordModeEnabled,
                            onCheckedChange = { v -> vm.updateSettings { it.copy(wakeWordModeEnabled = v) } }
                        )
                    }
                    Text(
                        "Android honesty note: Unlimited silent background listening is restricted by Android. Wake-phrase listening only runs visibly when enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextSecondary
                    )
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Voice-Match Personalisation", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Text("Status: $voiceMatchStatus", color = JarvisColors.TextPrimary)
                    Text(
                        "Convenience feature only — NOT secure biometric authentication. Calls, messages, and sensitive actions always require explicit confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.Warning
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable convenience check", color = JarvisColors.TextPrimary)
                        Switch(checked = settings.voiceMatchEnabled, onCheckedChange = { v -> vm.updateSettings { it.copy(voiceMatchEnabled = v) } })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.app.voiceEngine.enrollCurrentSampleAsOwner() }) { Text("Save Last Voice Sample") }
                        OutlinedButton(onClick = { vm.app.voiceEngine.clearVoiceProfile() }) { Text("Clear") }
                    }
                }
            }
        }
    }
}

// Screen 4: AI Provider Settings
@Composable
fun AiProviderSettingsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    var groqKeyInput by remember { mutableStateOf("") }
    var customKeyInput by remember { mutableStateOf("") }
    var customUrl by remember(settings.customBaseUrl) { mutableStateOf(settings.customBaseUrl) }
    var customModel by remember(settings.customModel) { mutableStateOf(settings.customModel) }
    var groqModel by remember(settings.groqModel) { mutableStateOf(settings.groqModel) }
    var statusBanner by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("AI Provider Settings", "Keys encrypted in Android Keystore", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Active AI Engine", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GROQ", "CUSTOM", "OFFLINE").forEach { mode ->
                            FilterChip(
                                selected = settings.aiProvider == mode,
                                onClick = { vm.updateSettings { it.copy(aiProvider = mode) } },
                                label = { Text(mode) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Offline fallback for basic commands", color = JarvisColors.TextPrimary)
                        Switch(checked = settings.offlineFallbackEnabled, onCheckedChange = { v -> vm.updateSettings { it.copy(offlineFallbackEnabled = v) } })
                    }
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Groq API (Free Tier Supported)", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    Text(
                        if (vm.hasGroqKey()) "Status: Key securely stored in Keystore" else "Status: No key stored yet",
                        color = if (vm.hasGroqKey()) JarvisColors.Success else JarvisColors.Warning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = groqKeyInput,
                        onValueChange = { groqKeyInput = it },
                        label = { Text("Enter Groq API Key (never committed)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = groqModel,
                        onValueChange = { groqModel = it },
                        label = { Text("Model") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        if (groqKeyInput.isNotBlank()) vm.saveApiKey(SecureStorage.KEY_GROQ_API, groqKeyInput)
                        vm.updateSettings { it.copy(groqModel = groqModel.trim()) }
                        groqKeyInput = ""
                        statusBanner = "Groq settings saved securely."
                    }) { Text("Save Groq Config") }
                }
            }
            JarvisCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom OpenAI-Compatible Provider", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = customModel, onValueChange = { customModel = it }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = customKeyInput,
                        onValueChange = { customKeyInput = it },
                        label = { Text("API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        if (customKeyInput.isNotBlank()) vm.saveApiKey(SecureStorage.KEY_CUSTOM_LLM_API, customKeyInput)
                        vm.updateSettings { it.copy(customBaseUrl = customUrl.trim(), customModel = customModel.trim()) }
                        customKeyInput = ""
                        statusBanner = "Custom provider saved securely."
                    }) { Text("Save Custom Provider") }
                }
            }
            if (statusBanner.isNotBlank()) {
                Text(statusBanner, color = JarvisColors.Success, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
