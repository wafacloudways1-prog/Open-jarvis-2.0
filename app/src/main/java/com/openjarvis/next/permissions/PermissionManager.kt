package com.openjarvis.next.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.openjarvis.next.accessibility.JarvisAccessibilityService
import com.openjarvis.next.notifications.JarvisNotificationListenerService

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isSpecialSetting: Boolean,
    val runtimePermission: String? = null,
    val limitationNote: String = ""
)

class PermissionManager(private val context: Context) {

    fun hasOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun hasMicrophone(): Boolean = isRuntimeGranted(Manifest.permission.RECORD_AUDIO)

    fun hasNotifications(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        isRuntimeGranted(Manifest.permission.POST_NOTIFICATIONS)
    } else true

    fun hasContacts(): Boolean = isRuntimeGranted(Manifest.permission.READ_CONTACTS)

    fun hasCallPhone(): Boolean = isRuntimeGranted(Manifest.permission.CALL_PHONE)

    fun hasCalendar(): Boolean =
        isRuntimeGranted(Manifest.permission.READ_CALENDAR) &&
            isRuntimeGranted(Manifest.permission.WRITE_CALENDAR)

    fun hasLocation(): Boolean =
        isRuntimeGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isRuntimeGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun hasDndPolicy(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        return nm?.isNotificationPolicyAccessGranted == true
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(context, JarvisAccessibilityService::class.java).flattenToString()
        val shortExpected = "${context.packageName}/${JarvisAccessibilityService::class.java.canonicalName}"
        return enabledServices.split(':').any {
            it.equals(expected, ignoreCase = true) || it.equals(shortExpected, ignoreCase = true)
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val cn = ComponentName(context, JarvisNotificationListenerService::class.java).flattenToString()
        return flat.split(':').any { it.equals(cn, ignoreCase = true) }
    }

    private fun isRuntimeGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun getAllStatuses(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem(
            id = "overlay",
            title = "Display Over Other Apps",
            description = "Required for the floating electric-blue holographic orb.",
            isGranted = hasOverlay(),
            isSpecialSetting = true,
            limitationNote = "On vivo V2338 (FuntouchOS), also enable 'Floating window' in App Info if hidden."
        ),
        PermissionStatusItem(
            id = "mic",
            title = "Microphone",
            description = "Voice input, tap-to-talk, and optional foreground wake phrase.",
            isGranted = hasMicrophone(),
            isSpecialSetting = false,
            runtimePermission = Manifest.permission.RECORD_AUDIO,
            limitationNote = "Android prohibits silent background microphone recording."
        ),
        PermissionStatusItem(
            id = "notifications",
            title = "Post Notifications",
            description = "Foreground service indicator, emergency stop action, and routine alerts.",
            isGranted = hasNotifications(),
            isSpecialSetting = false,
            runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.POST_NOTIFICATIONS else null
        ),
        PermissionStatusItem(
            id = "accessibility",
            title = "Accessibility Service",
            description = "Scroll, tap, navigate, take user-approved screenshots, and read text in approved apps only.",
            isGranted = isAccessibilityEnabled(),
            isSpecialSetting = true,
            limitationNote = "Strictly guarded by your Approved Apps list. Android 13+ sideloaded APKs may require 'Allow restricted settings' in App Info."
        ),
        PermissionStatusItem(
            id = "notification_listener",
            title = "Notification Access",
            description = "Read permitted notifications aloud and reply after confirmation.",
            isGranted = isNotificationListenerEnabled(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "contacts",
            title = "Contacts",
            description = "Look up recipients for calls, SMS, and WhatsApp preparation.",
            isGranted = hasContacts(),
            isSpecialSetting = false,
            runtimePermission = Manifest.permission.READ_CONTACTS
        ),
        PermissionStatusItem(
            id = "call_phone",
            title = "Phone Calls",
            description = "Place calls directly AFTER your explicit confirmation (otherwise opens Dialer).",
            isGranted = hasCallPhone(),
            isSpecialSetting = false,
            runtimePermission = Manifest.permission.CALL_PHONE
        ),
        PermissionStatusItem(
            id = "calendar",
            title = "Calendar",
            description = "Create approved reminders and calendar events.",
            isGranted = hasCalendar(),
            isSpecialSetting = false,
            runtimePermission = Manifest.permission.WRITE_CALENDAR
        ),
        PermissionStatusItem(
            id = "location",
            title = "Location (Optional)",
            description = "Used only if you configure location-based routines.",
            isGranted = hasLocation(),
            isSpecialSetting = false,
            runtimePermission = Manifest.permission.ACCESS_FINE_LOCATION
        ),
        PermissionStatusItem(
            id = "write_settings",
            title = "Modify System Settings",
            description = "Adjust screen brightness directly when permitted.",
            isGranted = hasWriteSettings(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "dnd",
            title = "Do Not Disturb Access",
            description = "Adjust Do Not Disturb mode with your approval.",
            isGranted = hasDndPolicy(),
            isSpecialSetting = true
        ),
        PermissionStatusItem(
            id = "battery",
            title = "Unrestricted Battery (vivo tip)",
            description = "Helps keep the floating orb and scheduled routines alive on vivo V2338.",
            isGranted = isBatteryOptimizationIgnored(),
            isSpecialSetting = true
        )
    )

    fun openSpecialSetting(id: String) {
        val intent = when (id) {
            "overlay" -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "notification_listener" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            "write_settings" -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            "dnd" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            "battery" -> Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            )
            else -> Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    }

    fun openAppDetails() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
