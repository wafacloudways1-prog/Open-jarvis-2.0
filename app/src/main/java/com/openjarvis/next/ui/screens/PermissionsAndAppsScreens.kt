package com.openjarvis.next.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openjarvis.next.data.ApprovedAppEntity
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.components.JarvisCard
import com.openjarvis.next.ui.components.JarvisTopBar
import com.openjarvis.next.ui.components.StatusPill
import com.openjarvis.next.ui.theme.JarvisColors

// Screen 5: Approved Applications Manager
@Composable
fun ApprovedAppsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val apps by vm.approvedApps.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Approved Applications", "JARVIS never touches unapproved apps", onBack, { vm.emergencyStop() })
        LazyColumn(
            Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Button(onClick = { showAddDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ Add Installed App")
                }
            }
            items(apps, key = { it.packageName }) { appEntity ->
                JarvisCard(borderColor = if (appEntity.approved) JarvisColors.Cyan else JarvisColors.NavyBorder) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(appEntity.displayName, color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold)
                                Text(appEntity.packageName, color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = appEntity.approved,
                                onCheckedChange = { checked -> vm.upsertApprovedApp(appEntity.copy(approved = checked)) }
                            )
                        }
                        if (appEntity.approved) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Allow Screen Reading", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = appEntity.allowReadScreen,
                                    onCheckedChange = { v -> vm.upsertApprovedApp(appEntity.copy(allowReadScreen = v)) }
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Allow UI Scroll/Tap", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = appEntity.allowUiAutomation,
                                    onCheckedChange = { v -> vm.upsertApprovedApp(appEntity.copy(allowUiAutomation = v)) }
                                )
                            }
                        }
                        if (!appEntity.isBuiltInDefault) {
                            TextButton(onClick = { vm.removeApprovedApp(appEntity) }) {
                                Text("Remove", color = JarvisColors.Error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val installed = remember { vm.getInstalledUserApps() }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = JarvisColors.NavyCard,
            title = { Text("Select App to Add", color = JarvisColors.TextPrimary) },
            text = {
                LazyColumn(Modifier.height(320.dp)) {
                    items(installed) { opt ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.upsertApprovedApp(
                                        ApprovedAppEntity(
                                            packageName = opt.packageName,
                                            displayName = opt.label,
                                            approved = true,
                                            isBuiltInDefault = false
                                        )
                                    )
                                    showAddDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Column {
                                Text(opt.label, color = JarvisColors.TextPrimary)
                                Text(opt.packageName, color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddDialog = false }) { Text("Close") } }
        )
    }
}

// Screen 6: Permission Manager
@Composable
fun PermissionsScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val permissions by vm.permissions.collectAsState()
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.refreshPermissions() }

    LaunchedEffect(Unit) { vm.refreshPermissions() }

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Permission Manager", "Android 8-16 & vivo V2338 controls", onBack, { vm.emergencyStop() })
        LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                OutlinedButton(onClick = { vm.refreshPermissions() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Refresh Permission Status")
                }
            }
            items(permissions, key = { it.id }) { item ->
                JarvisCard(borderColor = if (item.isGranted) JarvisColors.Success.copy(alpha = 0.5f) else JarvisColors.NavyBorder) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.title, color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(if (item.isGranted) "Granted" else "Needed", item.isGranted)
                        }
                        Text(item.description, color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        if (item.limitationNote.isNotBlank()) {
                            Text(item.limitationNote, color = JarvisColors.Warning, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (item.isSpecialSetting || item.runtimePermission == null) {
                                    vm.app.permissionManager.openSpecialSetting(item.id)
                                } else {
                                    runtimeLauncher.launch(item.runtimePermission)
                                }
                            }) {
                                Text(if (item.isGranted) "Manage" else "Grant")
                            }
                            if (item.id == "accessibility") {
                                OutlinedButton(onClick = { vm.app.permissionManager.openAppDetails() }) {
                                    Text("App Info")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Screen 7: Action Preview & Confirmation Screen
@Composable
fun ConfirmationScreen(vm: JarvisViewModel, onBack: () -> Unit) {
    val pending by vm.pendingConfirmation.collectAsState()

    Column(Modifier.fillMaxSize().background(JarvisColors.NavyDeep)) {
        JarvisTopBar("Action Preview & Confirmation", "Sensitive actions always wait for you", onBack, { vm.emergencyStop() })
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val req = pending
            if (req == null) {
                JarvisCard {
                    Column(Modifier.padding(18.dp)) {
                        Text("No actions waiting for confirmation.", color = JarvisColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Before placing a call, composing an SMS, preparing a WhatsApp message, or replying to a notification, JARVIS pauses here to show the recipient, app, destination, and exact action.",
                            color = JarvisColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                JarvisCard(borderColor = JarvisColors.Warning) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(req.title, color = JarvisColors.Warning, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text("Application: ${req.appName}", color = JarvisColors.TextPrimary)
                        if (req.recipient.isNotBlank()) Text("Recipient: ${req.recipient}", color = JarvisColors.CyanSoft)
                        if (req.destination.isNotBlank()) Text("Destination: ${req.destination}", color = JarvisColors.TextPrimary)
                        if (req.messageBody.isNotBlank()) Text("Message: \"${req.messageBody}\"", color = JarvisColors.TextPrimary)
                        Text("Intended Action: ${req.exactActionDescription}", color = JarvisColors.TextSecondary, style = MaterialTheme.typography.bodySmall)

                        if (req.choices.isNotEmpty()) {
                            Text("Choose exact contact:", color = JarvisColors.Cyan, fontWeight = FontWeight.Bold)
                            req.choices.forEach { opt ->
                                OutlinedButton(
                                    onClick = { req.onChoiceSelected(opt) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${opt.label} • ${opt.detail}")
                                }
                            }
                            TextButton(onClick = { req.onCancel() }) { Text("Cancel", color = JarvisColors.Error) }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { req.onConfirm() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.ElectricBlue)
                                ) { Text("Confirm & Proceed") }
                                OutlinedButton(
                                    onClick = { req.onCancel() },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Cancel", color = JarvisColors.Error) }
                            }
                        }
                    }
                }
            }
        }
    }
}
