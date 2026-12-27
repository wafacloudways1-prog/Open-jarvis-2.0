package com.openjarvis.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.openjarvis.next.ui.JarvisViewModel
import com.openjarvis.next.ui.screens.AboutScreen
import com.openjarvis.next.ui.screens.ActionLogScreen
import com.openjarvis.next.ui.screens.AiProviderSettingsScreen
import com.openjarvis.next.ui.screens.ApprovedAppsScreen
import com.openjarvis.next.ui.screens.ConfirmationScreen
import com.openjarvis.next.ui.screens.CustomCommandsScreen
import com.openjarvis.next.ui.screens.DashboardScreen
import com.openjarvis.next.ui.screens.DeviceControlsScreen
import com.openjarvis.next.ui.screens.MemoryManagerScreen
import com.openjarvis.next.ui.screens.OrbSettingsScreen
import com.openjarvis.next.ui.screens.PermissionsScreen
import com.openjarvis.next.ui.screens.PrivacySecurityScreen
import com.openjarvis.next.ui.screens.RoutinesScreen
import com.openjarvis.next.ui.screens.VoiceSettingsScreen
import com.openjarvis.next.ui.theme.JarvisColors
import com.openjarvis.next.ui.theme.OpenJarvisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenJarvisTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = JarvisColors.NavyDeep
                ) {
                    val vm: JarvisViewModel = viewModel()
                    val navController = rememberNavController()
                    val pending by vm.pendingConfirmation.collectAsState()

                    // Automatically open Action Preview when a sensitive action awaits user approval
                    LaunchedEffect(pending?.id) {
                        if (pending != null && navController.currentDestination?.route != "confirmation") {
                            navController.navigate("confirmation")
                        }
                    }

                    NavHost(navController = navController, startDestination = "dashboard") {
                        composable("dashboard") {
                            DashboardScreen(vm, onNavigate = { route -> navController.navigate(route) })
                        }
                        composable("orb_settings") {
                            OrbSettingsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("voice_settings") {
                            VoiceSettingsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("ai_settings") {
                            AiProviderSettingsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("approved_apps") {
                            ApprovedAppsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("permissions") {
                            PermissionsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("confirmation") {
                            ConfirmationScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("action_log") {
                            ActionLogScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("memory") {
                            MemoryManagerScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("routines") {
                            RoutinesScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("custom_commands") {
                            CustomCommandsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("device_controls") {
                            DeviceControlsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("privacy") {
                            PrivacySecurityScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable("about") {
                            AboutScreen(vm, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
