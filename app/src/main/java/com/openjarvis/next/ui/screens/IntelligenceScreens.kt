package com.openjarvis.next.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openjarvis.next.data.CustomCommandEntity
import com.openjarvis.next.data.RoutineEntity
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.components.JarvisCard
import com.openjarvis.next.ui.components.JarvisTopBar
import com.openjarvis.next.ui.theme.JarvisColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Screen 8: Live Action Log
@Composable
fun ActionLogScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val logs by vm.actionLogs.collectAsState()
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Live Action Log", "Transparent real execution events", onBack, { vm.emergencyStop() })
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${logs.size} events", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { vm.clearLogs() }) { Text("Clear Log") }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(logs, key = { it.id }) { log ->
                    val statusColor = when (log.status) {
                        "OK" -> JarvisColors.Success
                        "DENIED", "ERROR" -> JarvisColors.Error
                        "CANCELLED", "PENDING" -> JarvisColors.Warning
                        else -> JarvisColors.Cyan
                    }
                    JarvisCard(borderColor = statusColor.copy(alpha = 0.45f)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${fmt.format(Date(log.timestamp))} • ${log.stage}", color = statusColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                Text(log.status, color = statusColor, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(log.message, color = JarvisColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                            if (log.intentName.isNotBlank() || log.targetApp.isNotBlank()) {
                                Text("Intent: ${log.intentName}  App: ${log.targetApp}", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Screen 9: Memory Manager
@Composable
fun MemoryManagerScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val memories by vm.memories.collectAsState()
    var key by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Memory Manager", "User-approved local Room memories", onBack, { vm.emergencyStop() })
        LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                JarvisCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Approved Memory", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Label / Key") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("What should JARVIS remember?") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (key.isNotBlank() && content.isNotBlank()) {
                                    vm.addMemory(key, content)
                                    key = ""; content = ""
                                }
                            }) { Text("Save Memory") }
                            OutlinedButton(onClick = { vm.clearHistory() }) { Text("Clear Chat History") }
                        }
                    }
                }
            }
            if (memories.isEmpty()) {
                item { Text("No approved memories yet.", color = JarvisColors.TextSecondary) }
            }
            items(memories, key = { it.id }) { m ->
                JarvisCard {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.key} (${m.category})", color = JarvisColors.CyanSoft, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { vm.deleteMemory(m) }) { Text("Delete", color = JarvisColors.Error) }
                        }
                        Text(m.content, color = JarvisColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (memories.isNotEmpty()) {
                item {
                    OutlinedButton(onClick = { vm.clearMemories() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear All Memories", color = JarvisColors.Error)
                    }
                }
            }
        }
    }
}

// Screen 10: Scheduled Routines
@Composable
fun RoutinesScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val routines by vm.routines.collectAsState()
    var name by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var hourText by remember { mutableStateOf("19") }
    var minText by remember { mutableStateOf("00") }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Scheduled Routines", "WorkManager time routines", onBack, { vm.emergencyStop() })
        LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                JarvisCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Create Daily Routine", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Routine Name (e.g. Study Reminder)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Command / Reminder Text") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = hourText, onValueChange = { hourText = it.filter(Char::isDigit).take(2) }, label = { Text("Hour (0-23)") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = minText, onValueChange = { minText = it.filter(Char::isDigit).take(2) }, label = { Text("Minute") }, modifier = Modifier.weight(1f))
                        }
                        Button(onClick = {
                            if (name.isNotBlank() && prompt.isNotBlank()) {
                                vm.saveRoutine(
                                    RoutineEntity(
                                        name = name.trim(),
                                        triggerType = "TIME",
                                        hour = (hourText.toIntOrNull() ?: 19).coerceIn(0, 23),
                                        minute = (minText.toIntOrNull() ?: 0).coerceIn(0, 59),
                                        commandPrompt = prompt.trim(),
                                        requireConfirmation = true,
                                        enabled = true
                                    )
                                )
                                name = ""; prompt = ""
                            }
                        }) { Text("Save Routine") }
                    }
                }
            }
            items(routines, key = { it.id }) { r ->
                JarvisCard {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold)
                                Text("%02d:%02d • %s".format(r.hour, r.minute, r.commandPrompt), color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = r.enabled, onCheckedChange = { v -> vm.saveRoutine(r.copy(enabled = v)) })
                        }
                        TextButton(onClick = { vm.deleteRoutine(r) }) { Text("Delete", color = JarvisColors.Error) }
                    }
                }
            }
        }
    }
}

// Screen 11: Custom Voice Commands
@Composable
fun CustomCommandsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val commands by vm.customCommands.collectAsState()
    var trigger by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf("SEARCH_YOUTUBE") }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Custom Voice Commands", "Personal shortcut triggers", onBack, { vm.emergencyStop() })
        LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                JarvisCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("New Voice Shortcut", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("When I say...") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("SEARCH_YOUTUBE", "SEARCH_WEB", "OPEN_APP", "FLASHLIGHT").forEach { t ->
                                FilterChip(selected = actionType == t, onClick = { actionType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        OutlinedTextField(value = payload, onValueChange = { payload = it }, label = { Text("Target / Query / on|off") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            if (trigger.isNotBlank() && payload.isNotBlank()) {
                                vm.saveCustomCommand(
                                    CustomCommandEntity(
                                        triggerPhrase = trigger.trim(),
                                        description = "$actionType: ${payload.trim()}",
                                        actionType = actionType,
                                        actionPayload = payload.trim()
                                    )
                                )
                                trigger = ""; payload = ""
                            }
                        }) { Text("Save Shortcut") }
                    }
                }
            }
            items(commands, key = { it.id }) { cmd ->
                JarvisCard {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("\"${cmd.triggerPhrase}\"", color = JarvisColors.CyanSoft, fontWeight = FontWeight.Bold)
                            Text("${cmd.actionType} → ${cmd.actionPayload} (used ${cmd.usageCount}x)", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Row {
                            TextButton(onClick = { vm.submitTextCommand(cmd.triggerPhrase) }) { Text("Run") }
                            TextButton(onClick = { vm.deleteCustomCommand(cmd) }) { Text("Del", color = JarvisColors.Error) }
                        }
                    }
                }
            }
        }
    }
}
