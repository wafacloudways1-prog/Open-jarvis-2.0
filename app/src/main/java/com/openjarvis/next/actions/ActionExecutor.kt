package com.openjarvis.next.actions

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.view.KeyEvent
import com.openjarvis.next.accessibility.JarvisAccessibilityService
import com.openjarvis.next.agent.ActionType
import com.openjarvis.next.agent.PlannedAction
import com.openjarvis.next.data.JarvisRepository
import com.openjarvis.next.data.SettingsStore
import com.openjarvis.next.llm.CloudLlmClient
import com.openjarvis.next.memory.MemoryManager
import com.openjarvis.next.notifications.JarvisNotificationListenerService
import com.openjarvis.next.orb.ChoiceOption
import com.openjarvis.next.orb.JarvisRuntimeState
import com.openjarvis.next.orb.PendingConfirmation
import com.openjarvis.next.permissions.PermissionManager
import com.openjarvis.next.vision.ScreenAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

data class ExecutionResult(
    val success: Boolean,
    val summary: String,
    val awaitingConfirmation: Boolean = false
)

/**
 * Executes strictly validated Android actions.
 * - Never executes arbitrary code.
 * - Strictly refuses interaction with unapproved applications.
 * - Gates calls, SMS, WhatsApp messages, and notification replies behind explicit user confirmation.
 * - Explains Android platform restrictions honestly.
 */
class ActionExecutor(
    private val context: Context,
    private val repository: JarvisRepository,
    private val permissionManager: PermissionManager,
    private val settingsStore: SettingsStore,
    private val memoryManager: MemoryManager,
    private val cloudLlmClient: CloudLlmClient,
    private val screenAnalyzer: ScreenAnalyzer
) {
    private var torchEnabled = false
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun execute(action: PlannedAction): ExecutionResult {
        val type = action.actionType()
        return when (type) {
            ActionType.SPEAK -> ExecutionResult(true, action.message)
            ActionType.OPEN_APP -> openApprovedApp(action)
            ActionType.SEARCH_YOUTUBE -> searchYouTube(action)
            ActionType.SEARCH_WEB -> searchChrome(action)
            ActionType.OPEN_URL -> openUrl(action)
            ActionType.FLASHLIGHT -> controlFlashlight(action.value)
            ActionType.VOLUME -> controlVolume(action.value)
            ActionType.BRIGHTNESS -> controlBrightness(action.value)
            ActionType.OPEN_SETTING -> openSystemSetting(action.target)
            ActionType.BATTERY_INFO -> readBatteryInfo()
            ActionType.SET_ALARM -> setAlarm(action)
            ActionType.SET_TIMER -> setTimer(action)
            ActionType.ADD_CALENDAR_EVENT -> addCalendarEvent(action)
            ActionType.SCROLL -> performScroll(action.value)
            ActionType.NAVIGATE_GLOBAL -> performGlobalNav(action.value)
            ActionType.TAP_ELEMENT -> performTapElement(action.target)
            ActionType.TAKE_SCREENSHOT -> performScreenshot()
            ActionType.SUMMARIZE_SCREEN -> summarizeCurrentScreen()
            ActionType.READ_NOTIFICATIONS -> readNotifications()
            ActionType.REPLY_NOTIFICATION -> prepareNotificationReply(action)
            ActionType.CALL_CONTACT -> prepareCall(action)
            ActionType.SEND_SMS -> prepareSms(action)
            ActionType.SEND_WHATSAPP -> prepareWhatsApp(action)
            ActionType.MEMORY_SAVE -> saveApprovedMemory(action)
            ActionType.CLIPBOARD_READ -> readClipboard()
            ActionType.CLIPBOARD_WRITE -> writeClipboard(action.message)
            ActionType.MEDIA_CONTROL -> controlMedia(action.value)
            ActionType.WEB_RESEARCH -> performWebResearch(action.query)
            ActionType.CLARIFY -> ExecutionResult(true, action.message)
            ActionType.NONE -> ExecutionResult(false, "No executable action matched.")
        }
    }

    private suspend fun openApprovedApp(action: PlannedAction): ExecutionResult {
        val candidate = if (action.targetApp.isNotBlank()) {
            repository.getAppByPackage(action.targetApp)
        } else {
            repository.findAppByName(action.target)
        }

        if (candidate == null) {
            return ExecutionResult(
                false,
                "App '${action.target.ifBlank { action.targetApp }}' is not in your Approved Applications list. Add and approve it first."
            )
        }
        repository.logEvent(
            stage = "PERMISSION",
            message = "${candidate.displayName} approval checked: ${if (candidate.approved) "APPROVED" else "BLOCKED"}",
            intentName = "OPEN_APP",
            targetApp = candidate.displayName,
            status = if (candidate.approved) "OK" else "DENIED"
        )
        if (!candidate.approved || !candidate.allowLaunch) {
            return ExecutionResult(
                false,
                "Blocked: ${candidate.displayName} is not approved. Enable it in Approved Apps Manager."
            )
        }

        // Resolve device-specific fallbacks (e.g. vivo dialer / camera)
        val packagesToTry = listOf(candidate.packageName) + when (candidate.displayName.lowercase()) {
            "phone" -> listOf("com.vivo.dialer", "com.android.dialer", "com.samsung.android.dialer")
            "camera" -> listOf("com.vivo.camera", "com.android.camera", "com.google.android.GoogleCamera")
            "messages" -> listOf("com.android.mms", "com.google.android.apps.messaging")
            else -> emptyList()
        }

        val pm = context.packageManager
        for (pkg in packagesToTry) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return ExecutionResult(true, "Opened ${candidate.displayName}.")
            }
        }
        // Fallback for Phone/Camera via system intents
        if (candidate.displayName.equals("Phone", true)) {
            context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return ExecutionResult(true, "Opened system Dialer.")
        }
        if (candidate.displayName.equals("Settings", true)) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return ExecutionResult(true, "Opened system Settings.")
        }
        return ExecutionResult(false, "${candidate.displayName} is not installed on this device.")
    }

    private suspend fun searchYouTube(action: PlannedAction): ExecutionResult {
        val approved = repository.isPackageApproved("com.google.android.youtube")
        if (!approved) {
            return ExecutionResult(false, "Blocked: Approve YouTube in Approved Apps Manager first.")
        }
        val q = action.query.ifBlank { action.target }
        val encoded = URLEncoder.encode(q, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Searching YouTube for '$q'.")
        }.getOrElse {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            ExecutionResult(true, "Opened YouTube search in browser for '$q'.")
        }
    }

    private suspend fun searchChrome(action: PlannedAction): ExecutionResult {
        val approved = repository.isPackageApproved("com.android.chrome")
        if (!approved) {
            return ExecutionResult(false, "Blocked: Approve Chrome in Approved Apps Manager first.")
        }
        val q = action.query.ifBlank { action.target }
        val encoded = URLEncoder.encode(q, "UTF-8")
        val url = "https://www.google.com/search?q=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.android.chrome")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Searching Chrome for '$q'.")
        }.getOrElse {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ExecutionResult(true, "Opened web search for '$q'.")
        }
    }

    private suspend fun openUrl(action: PlannedAction): ExecutionResult {
        val raw = action.target.ifBlank { action.query }
        val url = if (raw.startsWith("http")) raw else "https://$raw"
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ExecutionResult(true, "Opened $url.")
        }.getOrElse { ExecutionResult(false, "Unable to open URL: ${it.message}") }
    }

    fun controlFlashlight(mode: String): ExecutionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ExecutionResult(false, "CameraManager unavailable.")
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ExecutionResult(false, "No flashlight hardware found.")

        val desired = when (mode.lowercase()) {
            "on" -> true
            "off" -> false
            else -> !torchEnabled
        }
        return runCatching {
            cm.setTorchMode(camId, desired)
            torchEnabled = desired
            ExecutionResult(true, if (desired) "Flashlight turned ON." else "Flashlight turned OFF.")
        }.getOrElse { ExecutionResult(false, "Flashlight error: ${it.message}") }
    }

    fun controlVolume(mode: String): ExecutionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ExecutionResult(false, "AudioManager unavailable.")
        when (mode.lowercase()) {
            "up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            "unmute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
            "max" -> {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
            }
            else -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
        }
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return ExecutionResult(true, "Media volume adjusted ($current/$max).")
    }

    fun controlBrightness(mode: String): ExecutionResult {
        if (!permissionManager.hasWriteSettings()) {
            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return ExecutionResult(
                true,
                "Opened Display settings. Grant 'Modify System Settings' to let JARVIS adjust brightness directly."
            )
        }
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        val next = when (mode.lowercase()) {
            "up" -> (current + 45).coerceAtMost(255)
            "down" -> (current - 45).coerceAtLeast(15)
            else -> {
                context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return ExecutionResult(true, "Opened Display settings.")
            }
        }
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
        return ExecutionResult(true, "Screen brightness set to ${(next * 100 / 255)}%.")
    }

    fun openSystemSetting(target: String): ExecutionResult {
        val (intent, note) = when (target.lowercase()) {
            "wifi", "wi-fi" -> Intent(
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q)
                    android.provider.Settings.Panel.ACTION_WIFI
                else
                    Settings.ACTION_WIFI_SETTINGS
            ) to "Opened Wi-Fi settings (Android 10+ restricts ordinary apps from directly toggling Wi-Fi)."
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS) to
                "Opened Bluetooth settings (direct toggle restricted on modern Android)."
            "dnd", "do not disturb" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) to
                "Opened Do Not Disturb settings."
            "sound" -> Intent(Settings.ACTION_SOUND_SETTINGS) to "Opened Sound settings."
            "battery" -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY) to "Opened Battery usage."
            "display" -> Intent(Settings.ACTION_DISPLAY_SETTINGS) to "Opened Display settings."
            "location" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS) to "Opened Location settings."
            else -> Intent(Settings.ACTION_SETTINGS) to "Opened System Settings."
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ExecutionResult(true, note)
        }.getOrElse {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ExecutionResult(true, "Opened Settings.")
        }
    }

    fun readBatteryInfo(): ExecutionResult {
        val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val tempC = (batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        return ExecutionResult(true, "Battery is at $pct% (${if (charging) "charging" else "on battery"}), ${tempC}°C.")
    }

    private fun setAlarm(action: PlannedAction): ExecutionResult {
        val h = if (action.hour in 0..23) action.hour else 7
        val m = if (action.minute in 0..59) action.minute else 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, action.message.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Alarm opened for %02d:%02d — %s.".format(h, m, action.message.ifBlank { "JARVIS Alarm" }))
        }.getOrElse { ExecutionResult(false, "Could not launch clock app: ${it.message}") }
    }

    private fun setTimer(action: PlannedAction): ExecutionResult {
        val secs = if (action.seconds > 0) action.seconds else 60
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, secs)
            putExtra(AlarmClock.EXTRA_MESSAGE, action.message.ifBlank { "JARVIS Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Timer opened for $secs seconds.")
        }.getOrElse { ExecutionResult(false, "Could not start timer: ${it.message}") }
    }

    private fun addCalendarEvent(action: PlannedAction): ExecutionResult {
        val start = System.currentTimeMillis() + 3600_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, action.message.ifBlank { action.target.ifBlank { "JARVIS Event" } })
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 3600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionResult(true, "Opened Calendar event composer.")
        }.getOrElse { ExecutionResult(false, "Calendar app unavailable.") }
    }

    private suspend fun performScroll(direction: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable Accessibility Service in Permission Manager to scroll.")
        val pkg = service.currentActivePackage()
        if (pkg.isBlank() || !repository.isPackageApproved(pkg)) {
            return ExecutionResult(false, "Blocked: Current app ($pkg) is not in Approved Apps.")
        }
        val ok = service.scroll(forward = !direction.equals("up", true))
        return if (ok) ExecutionResult(true, "Scrolled $direction in $pkg.")
        else ExecutionResult(false, "No scrollable area found on screen.")
    }

    private fun performGlobalNav(target: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable Accessibility Service for global navigation.")
        val ok = when (target.lowercase()) {
            "home" -> service.pressHome()
            "back" -> service.pressBack()
            "recents" -> service.openRecents()
            "notifications" -> service.openNotifications()
            else -> false
        }
        return ExecutionResult(ok, if (ok) "Performed $target." else "Navigation failed.")
    }

    private suspend fun performTapElement(label: String): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable Accessibility Service to tap elements.")
        val pkg = service.currentActivePackage()
        if (pkg.isBlank() || !repository.isPackageApproved(pkg)) {
            return ExecutionResult(false, "Blocked: Current app ($pkg) is not approved.")
        }
        val ok = service.clickByText(label)
        return ExecutionResult(ok, if (ok) "Tapped '$label'." else "Could not find clickable element '$label'.")
    }

    private fun performScreenshot(): ExecutionResult {
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable Accessibility Service to take user-approved screenshots.")
        val ok = service.takeUserApprovedScreenshot()
        return ExecutionResult(
            ok,
            if (ok) "Screenshot requested." else "Screenshot requires Android 9+ and Accessibility Service."
        )
    }

    private suspend fun summarizeCurrentScreen(): ExecutionResult {
        val settings = settingsStore.settingsFlow.first()
        if (!settings.allowScreenTextCapture) {
            return ExecutionResult(false, "Screen text reading is disabled in Privacy & Security settings.")
        }
        val service = JarvisAccessibilityService.instance
            ?: return ExecutionResult(false, "Enable Accessibility Service to read exposed screen text.")
        val pkg = service.currentActivePackage()
        if (pkg.isBlank() || !repository.isPackageApproved(pkg)) {
            return ExecutionResult(false, "Blocked: Current app ($pkg) is not approved for screen reading.")
        }
        val text = service.readExposedScreenText()
        if (text.isBlank()) {
            return ExecutionResult(false, "No readable text exposed on this screen.")
        }
        val summary = screenAnalyzer.summarizeText(text, settings)
        return ExecutionResult(true, summary)
    }

    private fun readNotifications(): ExecutionResult {
        if (!permissionManager.isNotificationListenerEnabled()) {
            return ExecutionResult(false, "Enable Notification Access in Permission Manager first.")
        }
        val list = JarvisNotificationListenerService.activeNotificationsList()
        if (list.isEmpty()) {
            return ExecutionResult(true, "No permitted notifications right now.")
        }
        val spoken = list.take(5).joinToString(". ") { "${it.appLabel}: ${it.title} — ${it.text}" }
        return ExecutionResult(true, "Recent permitted notifications: $spoken")
    }

    private fun prepareNotificationReply(action: PlannedAction): ExecutionResult {
        val target = action.target
        val replyText = action.message
        val note = JarvisNotificationListenerService.activeNotificationsList().firstOrNull {
            it.title.contains(target, true) || it.appLabel.contains(target, true)
        } ?: return ExecutionResult(false, "No replyable notification found for '$target'.")

        JarvisRuntimeState.setPendingConfirmation(
            PendingConfirmation(
                id = "reply_${System.currentTimeMillis()}",
                title = "Confirm Notification Reply",
                appName = note.appLabel,
                recipient = note.title,
                destination = note.packageName,
                messageBody = replyText,
                exactActionDescription = "Send notification reply via RemoteInput",
                onConfirm = {
                    val sent = JarvisNotificationListenerService.sendReply(context, note.key, replyText)
                    JarvisRuntimeState.setLastReply(if (sent) "Reply sent to ${note.title}." else "Notification reply failed.")
                    JarvisRuntimeState.setPendingConfirmation(null)
                },
                onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
            )
        )
        return ExecutionResult(true, "Please confirm your reply to ${note.title}.", awaitingConfirmation = true)
    }

    private fun lookupContacts(nameQuery: String): List<ContactMatch> {
        if (!permissionManager.hasContacts()) return emptyList()
        val matches = mutableListOf<ContactMatch>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$nameQuery%")
        context.contentResolver.query(uri, projection, selection, args, null)?.use { c ->
            while (c.moveToNext() && matches.size < 8) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                if (matches.none { it.displayName == name && it.phoneNumber == num }) {
                    matches.add(ContactMatch(name, num))
                }
            }
        }
        return matches
    }

    private fun prepareCall(action: PlannedAction): ExecutionResult {
        val raw = action.target.trim()
        if (raw.matches(Regex("[+\\d\\s-]{4,}"))) {
            showCallConfirmation(raw, raw)
            return ExecutionResult(true, "Confirm call to $raw before placing.", awaitingConfirmation = true)
        }
        if (!permissionManager.hasContacts()) {
            context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return ExecutionResult(false, "Grant Contacts permission to look up '$raw', or dial manually.")
        }
        val matches = lookupContacts(raw)
        if (matches.isEmpty()) {
            return ExecutionResult(false, "No contact found matching '$raw'.")
        }
        if (matches.size > 1) {
            JarvisRuntimeState.setPendingConfirmation(
                PendingConfirmation(
                    id = "pick_call_${System.currentTimeMillis()}",
                    title = "Multiple Contacts Found",
                    appName = "Phone",
                    exactActionDescription = "Multiple contacts match '$raw'. Please choose who to call.",
                    choices = matches.map { ChoiceOption(it.phoneNumber, it.displayName, it.phoneNumber) },
                    onChoiceSelected = { opt -> showCallConfirmation(opt.label, opt.detail) },
                    onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
                )
            )
            return ExecutionResult(true, "Multiple contacts match '$raw'. Please choose one.", awaitingConfirmation = true)
        }
        showCallConfirmation(matches.first().displayName, matches.first().phoneNumber)
        return ExecutionResult(true, "Please confirm call to ${matches.first().displayName}.", awaitingConfirmation = true)
    }

    private fun showCallConfirmation(name: String, number: String) {
        JarvisRuntimeState.setPendingConfirmation(
            PendingConfirmation(
                id = "call_${System.currentTimeMillis()}",
                title = "Confirm Phone Call",
                appName = "Phone",
                recipient = name,
                destination = number,
                exactActionDescription = if (permissionManager.hasCallPhone())
                    "Place direct phone call (ACTION_CALL)" else "Open Dialer pre-filled (ACTION_DIAL)",
                onConfirm = {
                    val intent = Intent(
                        if (permissionManager.hasCallPhone()) Intent.ACTION_CALL else Intent.ACTION_DIAL,
                        Uri.parse("tel:$number")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                    JarvisRuntimeState.setPendingConfirmation(null)
                },
                onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
            )
        )
    }

    private fun prepareSms(action: PlannedAction): ExecutionResult {
        val raw = action.target.trim()
        val matches = if (raw.isNotBlank() && permissionManager.hasContacts()) lookupContacts(raw) else emptyList()
        val destination = when {
            raw.matches(Regex("[+\\d\\s-]{4,}")) -> raw
            matches.size == 1 -> matches.first().phoneNumber
            matches.size > 1 -> {
                JarvisRuntimeState.setPendingConfirmation(
                    PendingConfirmation(
                        id = "pick_sms_${System.currentTimeMillis()}",
                        title = "Multiple Contacts Found",
                        appName = "Messages",
                        exactActionDescription = "Choose the SMS recipient for '$raw':",
                        choices = matches.map { ChoiceOption(it.phoneNumber, it.displayName, it.phoneNumber) },
                        onChoiceSelected = { opt -> showSmsConfirmation(opt.label, opt.detail, action.message) },
                        onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
                    )
                )
                return ExecutionResult(true, "Multiple contacts match '$raw'. Please choose one.", awaitingConfirmation = true)
            }
            else -> ""
        }
        showSmsConfirmation(matches.firstOrNull()?.displayName ?: raw, destination, action.message)
        return ExecutionResult(true, "Review and confirm SMS draft.", awaitingConfirmation = true)
    }

    private fun showSmsConfirmation(name: String, number: String, body: String) {
        JarvisRuntimeState.setPendingConfirmation(
            PendingConfirmation(
                id = "sms_${System.currentTimeMillis()}",
                title = "Confirm SMS Composition",
                appName = "Messages",
                recipient = name.ifBlank { "Choose in Messages" },
                destination = number.ifBlank { "(enter number)" },
                messageBody = body,
                exactActionDescription = "Open Messages app with pre-filled draft (user presses Send).",
                onConfirm = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                        putExtra("sms_body", body)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                    JarvisRuntimeState.setPendingConfirmation(null)
                },
                onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
            )
        )
    }

    private suspend fun prepareWhatsApp(action: PlannedAction): ExecutionResult {
        if (!repository.isPackageApproved("com.whatsapp")) {
            return ExecutionResult(false, "Blocked: Approve WhatsApp in Approved Apps Manager first.")
        }
        val raw = action.target.trim()
        val matches = if (raw.isNotBlank() && permissionManager.hasContacts()) lookupContacts(raw) else emptyList()
        if (matches.size > 1) {
            JarvisRuntimeState.setPendingConfirmation(
                PendingConfirmation(
                    id = "pick_wa_${System.currentTimeMillis()}",
                    title = "Multiple Contacts Found",
                    appName = "WhatsApp",
                    exactActionDescription = "Choose who should receive this WhatsApp message:",
                    choices = matches.map { ChoiceOption(it.phoneNumber, it.displayName, it.phoneNumber) },
                    onChoiceSelected = { opt -> showWhatsAppConfirmation(opt.label, opt.detail, action.message) },
                    onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
                )
            )
            return ExecutionResult(true, "Multiple contacts match '$raw'. Please choose one.", awaitingConfirmation = true)
        }
        val num = when {
            raw.matches(Regex("[+\\d\\s-]{7,}")) -> raw
            matches.size == 1 -> matches.first().phoneNumber
            else -> ""
        }
        showWhatsAppConfirmation(matches.firstOrNull()?.displayName ?: raw, num, action.message)
        return ExecutionResult(
            true,
            "Prepared WhatsApp workflow. Confirm to open WhatsApp (no official auto-send API exists).",
            awaitingConfirmation = true
        )
    }

    private fun showWhatsAppConfirmation(name: String, rawNumber: String, body: String) {
        val cleanDigits = rawNumber.replace(Regex("[^\\d]"), "")
        JarvisRuntimeState.setPendingConfirmation(
            PendingConfirmation(
                id = "wa_${System.currentTimeMillis()}",
                title = "Confirm WhatsApp Message",
                appName = "WhatsApp",
                recipient = name.ifBlank { "Select chat in WhatsApp" },
                destination = cleanDigits.ifBlank { "Share sheet" },
                messageBody = body,
                exactActionDescription = if (cleanDigits.isNotBlank())
                    "Open official WhatsApp deep-link with pre-filled text. You tap Send inside WhatsApp."
                else "Open WhatsApp share composer with pre-filled text.",
                onConfirm = {
                    val intent = if (cleanDigits.isNotBlank()) {
                        val url = "https://api.whatsapp.com/send?phone=$cleanDigits&text=${URLEncoder.encode(body, "UTF-8")}"
                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            setPackage("com.whatsapp")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            setPackage("com.whatsapp")
                            putExtra(Intent.EXTRA_TEXT, body)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        val fallback = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, body)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(fallback) }
                    }
                    JarvisRuntimeState.setPendingConfirmation(null)
                },
                onCancel = { JarvisRuntimeState.setPendingConfirmation(null) }
            )
        )
    }

    private suspend fun saveApprovedMemory(action: PlannedAction): ExecutionResult {
        memoryManager.rememberFact(
            key = action.target.ifBlank { "Note" },
            content = action.message.ifBlank { action.query },
            category = if (action.target.contains("lang", true)) "PREFERENCE" else "FACT"
        )
        return ExecutionResult(true, "Saved to personal memory: ${action.message}.")
    }

    private fun readClipboard(): ExecutionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        return if (text.isBlank()) ExecutionResult(true, "Clipboard is empty.")
        else ExecutionResult(true, "Clipboard: ${text.take(240)}")
    }

    private fun writeClipboard(text: String): ExecutionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("JARVIS", text))
        return ExecutionResult(true, "Copied to clipboard.")
    }

    private fun controlMedia(mode: String): ExecutionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ExecutionResult(false, "AudioManager unavailable.")
        val code = when (mode.lowercase()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return ExecutionResult(true, "Sent media command: $mode.")
    }

    private suspend fun performWebResearch(query: String): ExecutionResult = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext ExecutionResult(false, "No research query provided.")
        val settings = settingsStore.settingsFlow.first()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1"
        runCatching {
            val req = Request.Builder().url(url).addHeader("User-Agent", "OpenJarvisNext/2.0").build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || body.isBlank()) {
                    return@withContext ExecutionResult(false, "Web research endpoint returned HTTP ${resp.code}.")
                }
                val summary = cloudLlmClient.summarizeText(
                    body.take(4500),
                    settings,
                    "Extract a concise factual answer to: $query"
                )
                ExecutionResult(true, summary)
            }
        }.getOrElse {
            ExecutionResult(false, "Web research unavailable: ${it.message}")
        }
    }
}
