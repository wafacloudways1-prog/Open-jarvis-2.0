package com.openjarvis.next.llm

import com.openjarvis.next.agent.ActionPlan
import com.openjarvis.next.agent.PlannedAction
import java.util.Locale

/**
 * Fast, offline, rule-based NLU supporting English, Hindi (Devanagari & transliterated),
 * and Hinglish commands. Used both for instant zero-latency safe controls and as an
 * honest offline fallback when no cloud AI key is configured or internet is unavailable.
 */
object LocalOfflineNlu {

    fun parse(rawInput: String): ActionPlan? {
        val text = rawInput.trim()
        if (text.isBlank()) return null
        val lower = text.lowercase(Locale.ROOT)
            .replace(Regex("^(hey\\s+jarvis|jarvis|ok\\s+jarvis|सुनो\\s+जार्विस)[,\\s]*"), "")
            .trim()
        if (lower.isBlank()) {
            return ActionPlan(
                intent = "GREETING",
                reply = "Yes, I am listening. How can I assist you?",
                actions = listOf(PlannedAction(type = "SPEAK", message = "Yes, I am listening."))
            )
        }

        if (lower.contains("youtube") &&
            (lower.contains("scroll up") || lower.contains("scroll down") ||
                lower.contains("upar scroll") || lower.contains("neeche scroll"))) {
            val direction = if (lower.contains("scroll down") || lower.contains("neeche scroll")) "down" else "up"
            return ActionPlan(
                intent = "OPEN_APP_AND_SCROLL",
                reply = "Opening YouTube, then scrolling $direction.",
                actions = listOf(
                    PlannedAction(type = "OPEN_APP", targetApp = "com.google.android.youtube", target = "YouTube", description = "Open YouTube"),
                    PlannedAction(type = "SCROLL", value = direction, description = "Scroll $direction in YouTube")
                )
            )
        }

        // Remember preference / fact
        if (lower.startsWith("remember that ") || lower.startsWith("remember ") || lower.startsWith("yaad rakhna ")) {
            val fact = text.replaceFirst(Regex("(?i)^(hey\\s+jarvis|jarvis)[,\\s]*"), "")
                .replaceFirst(Regex("(?i)^(remember\\s+that|remember|yaad\\s+rakhna)\\s+"), "")
                .trim()
            if (fact.isNotBlank()) {
                val key = if (fact.lowercase().contains("language") || fact.lowercase().contains("english") || fact.lowercase().contains("hindi")) {
                    "Preferred Language"
                } else {
                    fact.split(" ").take(3).joinToString(" ")
                }
                return ActionPlan(
                    intent = "MEMORY_SAVE",
                    reply = "I will remember: $fact",
                    actions = listOf(
                        PlannedAction(
                            type = "MEMORY_SAVE",
                            target = key,
                            message = fact,
                            description = "Save approved memory: $fact"
                        )
                    )
                )
            }
        }

        // YouTube open & search (English + Hinglish)
        if (lower.contains("youtube") && (lower.contains("search") || lower.contains("khoj") || lower.contains("dhund") || lower.contains("play") || lower.contains("chalao"))) {
            val query = extractAfter(
                lower,
                listOf("search karo", "search for", "search", "khojo", "play", "chalao")
            ).ifBlank { lower.replace("youtube", "").replace("open", "").replace("kholo", "").trim() }
            return ActionPlan(
                intent = "SEARCH_YOUTUBE",
                reply = "Searching YouTube for $query.",
                actions = listOf(
                    PlannedAction(
                        type = "SEARCH_YOUTUBE",
                        targetApp = "com.google.android.youtube",
                        query = query,
                        description = "Search YouTube for '$query'"
                    )
                )
            )
        }

        // Chrome / Web search
        if ((lower.contains("chrome") && (lower.contains("search") || lower.contains("for"))) ||
            lower.startsWith("search for ") || lower.startsWith("google ")
        ) {
            val query = extractAfter(lower, listOf("search for", "search karo", "search", "google"))
                .ifBlank { lower.replace("chrome", "").replace("open", "").trim() }
            return ActionPlan(
                intent = "SEARCH_WEB",
                reply = "Searching in Chrome for $query.",
                actions = listOf(
                    PlannedAction(
                        type = "SEARCH_WEB",
                        targetApp = "com.android.chrome",
                        query = query,
                        description = "Open Chrome and search for '$query'"
                    )
                )
            )
        }

        // WhatsApp natural wording: "open WhatsApp contact Kamil type hello bhai kaise ho".
        if (lower.contains("whatsapp") &&
            (lower.contains("send") || lower.contains("message") || lower.contains("msg") ||
                lower.contains("bhejo") || lower.contains("contact") || lower.contains(" type ") || lower.contains(" write "))) {
            val naturalMatch = Regex(
                """(?:open\s+)?whatsapp.*?contact\s+(.+?)\s+(?:type|write|say)\s+(.+)$""",
                RegexOption.IGNORE_CASE
            ).find(text)
            val toRegex = Regex("(?:to|ko)\\s+([a-zA-Z0-9\\s]{1,30}?)(?:\\s+(?:saying|that|msg|message|ki)\\s+(.+))?$")
            val match = toRegex.find(lower)
            val recipient = naturalMatch?.groupValues?.getOrNull(1)?.trim()
                ?: match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val body = naturalMatch?.groupValues?.getOrNull(2)?.trim()
                ?: match?.groupValues?.getOrNull(2)?.trim().orEmpty()
            return if (recipient.isBlank()) {
                ActionPlan(
                    intent = "CLARIFY_WHATSAPP",
                    reply = "Who should I prepare this WhatsApp message for?",
                    needsClarification = true,
                    clarificationQuestion = "Please tell me the contact name and message for WhatsApp."
                )
            } else {
                ActionPlan(
                    intent = "SEND_WHATSAPP",
                    reply = "I have prepared a WhatsApp message for $recipient. Please confirm before proceeding.",
                    actions = listOf(
                        PlannedAction(
                            type = "SEND_WHATSAPP",
                            targetApp = "com.whatsapp",
                            target = recipient,
                            message = body.ifBlank { "Hello" },
                            description = "Prepare WhatsApp message to $recipient"
                        )
                    )
                )
            }
        }

        // SMS composition
        if ((lower.contains("sms") || lower.contains("text message")) && (lower.contains("send") || lower.contains("compose") || lower.contains("to"))) {
            val toRegex = Regex("(?:to|ko)\\s+([a-zA-Z0-9\\s]{1,30}?)(?:\\s+(?:saying|that|ki)\\s+(.+))?$")
            val match = toRegex.find(lower)
            val recipient = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val body = match?.groupValues?.getOrNull(2)?.trim().orEmpty()
            return ActionPlan(
                intent = "SEND_SMS",
                reply = "Preparing SMS draft for confirmation.",
                actions = listOf(
                    PlannedAction(
                        type = "SEND_SMS",
                        targetApp = "com.google.android.apps.messaging",
                        target = recipient,
                        message = body,
                        description = "Prepare SMS to $recipient"
                    )
                )
            )
        }

        // Phone Call
        if (lower.startsWith("call ") || lower.startsWith("phone ") || lower.contains("call karo") || lower.contains("call lagao")) {
            val contact = lower
                .replaceFirst(Regex("^(call|phone)\\s+"), "")
                .replace(Regex("\\s*(ko\\s+)?call\\s*(karo|lagao)$"), "")
                .trim()
            if (contact.isNotBlank()) {
                return ActionPlan(
                    intent = "CALL_CONTACT",
                    reply = "Looking up $contact. I will ask you to confirm before calling.",
                    actions = listOf(
                        PlannedAction(
                            type = "CALL_CONTACT",
                            targetApp = "com.google.android.dialer",
                            target = contact,
                            description = "Prepare phone call to $contact"
                        )
                    )
                )
            }
        }

        // Flashlight
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("light on") || lower.contains("light off")) {
            val turnOn = lower.contains("on") || lower.contains("chalu") || lower.contains("jalao")
            val turnOff = lower.contains("off") || lower.contains("band")
            val state = when {
                turnOff -> "off"
                turnOn -> "on"
                else -> "toggle"
            }
            return ActionPlan(
                intent = "FLASHLIGHT",
                reply = "Turning flashlight $state.",
                actions = listOf(PlannedAction(type = "FLASHLIGHT", value = state, description = "Set flashlight $state"))
            )
        }

        // Volume
        if (lower.contains("volume") || lower.contains("awaaz") || lower.contains("sound") || lower.contains("mute") || lower.contains("unmute")) {
            val action = when {
                lower.contains("unmute") -> "unmute"
                lower.contains("mute") -> "mute"
                lower.contains("increase") || lower.contains("up") || lower.contains("badhao") || lower.contains("raise") || lower.contains("louder") -> "up"
                lower.contains("decrease") || lower.contains("down") || lower.contains("kam") || lower.contains("lower") || lower.contains("quieter") -> "down"
                lower.contains("max") || lower.contains("full") -> "max"
                else -> "up"
            }
            return ActionPlan(
                intent = "VOLUME",
                reply = "Adjusting volume ($action).",
                actions = listOf(PlannedAction(type = "VOLUME", value = action, description = "Volume $action"))
            )
        }

        // Brightness
        if (lower.contains("brightness") || lower.contains("roshni")) {
            val action = when {
                lower.contains("up") || lower.contains("increase") || lower.contains("badhao") || lower.contains("high") -> "up"
                lower.contains("down") || lower.contains("decrease") || lower.contains("kam") || lower.contains("low") -> "down"
                else -> "settings"
            }
            return ActionPlan(
                intent = "BRIGHTNESS",
                reply = "Handling screen brightness ($action).",
                actions = listOf(PlannedAction(type = "BRIGHTNESS", value = action, description = "Brightness $action"))
            )
        }

        // System Settings shortcuts
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return ActionPlan(
                intent = "OPEN_SETTING",
                reply = "Opening Wi-Fi settings. On modern Android, apps cannot silently toggle Wi-Fi directly.",
                actions = listOf(PlannedAction(type = "OPEN_SETTING", target = "wifi", description = "Open Wi-Fi settings panel"))
            )
        }
        if (lower.contains("bluetooth")) {
            return ActionPlan(
                intent = "OPEN_SETTING",
                reply = "Opening Bluetooth settings.",
                actions = listOf(PlannedAction(type = "OPEN_SETTING", target = "bluetooth", description = "Open Bluetooth settings"))
            )
        }
        if (lower.contains("do not disturb") || lower.contains("dnd")) {
            return ActionPlan(
                intent = "OPEN_SETTING",
                reply = "Opening Do Not Disturb settings.",
                actions = listOf(PlannedAction(type = "OPEN_SETTING", target = "dnd", description = "Open DND settings"))
            )
        }

        // Battery info
        if (lower.contains("battery") || lower.contains("charge")) {
            return ActionPlan(
                intent = "BATTERY_INFO",
                reply = "Checking battery status.",
                actions = listOf(PlannedAction(type = "BATTERY_INFO", description = "Read battery percentage and charging status"))
            )
        }

        // Alarm / Reminder
        if (lower.contains("alarm") || lower.contains("remind me") || lower.contains("reminder")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower)
            var hour = timeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 7
            val minute = timeMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
            val ampm = timeMatch?.groupValues?.getOrNull(3).orEmpty()
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            val label = text
                .replaceFirst(Regex("(?i).*remind me (to\\s+)?"), "")
                .replaceFirst(Regex("(?i)\\s+at\\s+\\d{1,2}(:\\d{2})?\\s*(am|pm)?"), "")
                .replaceFirst(Regex("(?i).*set\\s+(an\\s+)?alarm\\s*(for\\s+)?\\d{1,2}(:\\d{2})?\\s*(am|pm)?"), "")
                .trim()
                .ifBlank { "JARVIS Reminder" }
            return ActionPlan(
                intent = "SET_ALARM",
                reply = "Setting an alarm for ${String.format(Locale.ROOT, "%02d:%02d", hour, minute)} — $label.",
                actions = listOf(
                    PlannedAction(
                        type = "SET_ALARM",
                        hour = hour,
                        minute = minute,
                        message = label,
                        description = "Set alarm for $hour:${String.format(Locale.ROOT, "%02d", minute)} ($label)"
                    )
                )
            )
        }

        // Timer
        if (lower.contains("timer")) {
            val match = Regex("(\\d+)\\s*(second|sec|minute|min|hour|hr)").find(lower)
            val amount = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
            val unit = match?.groupValues?.getOrNull(2) ?: "minute"
            val seconds = when {
                unit.startsWith("hour") || unit.startsWith("hr") -> amount * 3600
                unit.startsWith("min") -> amount * 60
                else -> amount
            }
            return ActionPlan(
                intent = "SET_TIMER",
                reply = "Starting a $amount $unit timer.",
                actions = listOf(
                    PlannedAction(type = "SET_TIMER", seconds = seconds, message = "JARVIS Timer", description = "Set timer for $amount $unit")
                )
            )
        }

        // Scroll & navigation
        if (lower.contains("scroll down") || lower.contains("niche scroll") || lower.contains("neeche jao")) {
            return ActionPlan(
                intent = "SCROLL",
                reply = "Scrolling down.",
                actions = listOf(PlannedAction(type = "SCROLL", value = "down", description = "Scroll down on current approved app"))
            )
        }
        if (lower.contains("scroll up") || lower.contains("upar scroll") || lower.contains("upar jao")) {
            return ActionPlan(
                intent = "SCROLL",
                reply = "Scrolling up.",
                actions = listOf(PlannedAction(type = "SCROLL", value = "up", description = "Scroll up on current approved app"))
            )
        }
        if (lower == "go home" || lower == "home screen" || lower == "home") {
            return ActionPlan(
                intent = "NAVIGATE_GLOBAL",
                reply = "Going to the home screen.",
                actions = listOf(PlannedAction(type = "NAVIGATE_GLOBAL", value = "home", description = "Press Home"))
            )
        }
        if (lower == "go back" || lower == "back") {
            return ActionPlan(
                intent = "NAVIGATE_GLOBAL",
                reply = "Going back.",
                actions = listOf(PlannedAction(type = "NAVIGATE_GLOBAL", value = "back", description = "Press Back"))
            )
        }
        if (lower.contains("recent apps") || lower.contains("switch app")) {
            return ActionPlan(
                intent = "NAVIGATE_GLOBAL",
                reply = "Opening recent apps.",
                actions = listOf(PlannedAction(type = "NAVIGATE_GLOBAL", value = "recents", description = "Open Recents"))
            )
        }

        // Screenshot
        if (lower.contains("screenshot") || lower.contains("screen shot")) {
            return ActionPlan(
                intent = "TAKE_SCREENSHOT",
                reply = "Taking a screenshot using Accessibility Service.",
                actions = listOf(PlannedAction(type = "TAKE_SCREENSHOT", description = "Capture user-approved screenshot"))
            )
        }

        // Summarize screen
        if (lower.contains("summarise this screen") || lower.contains("summarize this screen") || lower.contains("read this screen") || lower.contains("screen summary")) {
            return ActionPlan(
                intent = "SUMMARIZE_SCREEN",
                reply = "Reading exposed screen text from the approved app.",
                actions = listOf(PlannedAction(type = "SUMMARIZE_SCREEN", description = "Summarize current screen text"))
            )
        }

        // Notifications
        if (lower.contains("notification") && (lower.contains("read") || lower.contains("check") || lower.contains("batao") || lower.contains("sunao"))) {
            return ActionPlan(
                intent = "READ_NOTIFICATIONS",
                reply = "Reading your permitted notifications.",
                actions = listOf(PlannedAction(type = "READ_NOTIFICATIONS", description = "Read permitted notifications aloud"))
            )
        }

        // Media controls
        if (lower.contains("pause music") || lower.contains("stop music")) {
            return ActionPlan(
                intent = "MEDIA_CONTROL",
                reply = "Pausing media playback.",
                actions = listOf(PlannedAction(type = "MEDIA_CONTROL", value = "pause", description = "Pause music"))
            )
        }
        if (lower.contains("play music") || lower.contains("resume music")) {
            return ActionPlan(
                intent = "MEDIA_CONTROL",
                reply = "Resuming media playback.",
                actions = listOf(PlannedAction(type = "MEDIA_CONTROL", value = "play", description = "Play/resume music"))
            )
        }
        if (lower.contains("next song") || lower.contains("next track") || lower.contains("skip song")) {
            return ActionPlan(
                intent = "MEDIA_CONTROL",
                reply = "Skipping to the next track.",
                actions = listOf(PlannedAction(type = "MEDIA_CONTROL", value = "next", description = "Next track"))
            )
        }
        if (lower.contains("previous song") || lower.contains("previous track")) {
            return ActionPlan(
                intent = "MEDIA_CONTROL",
                reply = "Going to the previous track.",
                actions = listOf(PlannedAction(type = "MEDIA_CONTROL", value = "previous", description = "Previous track"))
            )
        }

        // Clipboard
        if (lower.contains("read clipboard") || lower.contains("what is copied")) {
            return ActionPlan(
                intent = "CLIPBOARD_READ",
                reply = "Checking your clipboard.",
                actions = listOf(PlannedAction(type = "CLIPBOARD_READ", description = "Read clipboard text"))
            )
        }

        // Open approved app (English + Hindi/Hinglish "kholo")
        val appTargets = mapOf(
            "whatsapp" to Pair("com.whatsapp", "WhatsApp"),
            "youtube" to Pair("com.google.android.youtube", "YouTube"),
            "chrome" to Pair("com.android.chrome", "Chrome"),
            "instagram" to Pair("com.instagram.android", "Instagram"),
            "messages" to Pair("com.google.android.apps.messaging", "Messages"),
            "settings" to Pair("com.android.settings", "Settings"),
            "camera" to Pair("com.android.camera2", "Camera"),
            "phone" to Pair("com.google.android.dialer", "Phone"),
            "dialer" to Pair("com.google.android.dialer", "Phone")
        )
        if (lower.contains("open ") || lower.contains("kholo") || lower.contains("launch ") || lower.contains("start ")) {
            for ((keyword, pair) in appTargets) {
                if (lower.contains(keyword)) {
                    return ActionPlan(
                        intent = "OPEN_APP",
                        reply = "Checking approval and opening ${pair.second}.",
                        actions = listOf(
                            PlannedAction(
                                type = "OPEN_APP",
                                targetApp = pair.first,
                                target = pair.second,
                                description = "Open ${pair.second}"
                            )
                        )
                    )
                }
            }
            // Generic app open
            val appName = lower
                .replaceFirst(Regex("^(open|launch|start)\\s+"), "")
                .replace(Regex("\\s*kholo$"), "")
                .trim()
            if (appName.isNotBlank()) {
                return ActionPlan(
                    intent = "OPEN_APP",
                    reply = "Checking if $appName is approved.",
                    actions = listOf(
                        PlannedAction(
                            type = "OPEN_APP",
                            target = appName,
                            description = "Open $appName"
                        )
                    )
                )
            }
        }

        return null
    }

    private fun extractAfter(text: String, markers: List<String>): String {
        for (m in markers) {
            val idx = text.indexOf(m)
            if (idx >= 0) {
                return text.substring(idx + m.length).trim()
            }
        }
        return ""
    }
}
