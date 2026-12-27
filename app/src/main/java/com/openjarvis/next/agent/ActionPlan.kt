package com.openjarvis.next.agent

import kotlinx.serialization.Serializable

enum class RiskLevel {
    SAFE,
    MEDIUM,
    SENSITIVE
}

enum class ActionType(val riskLevel: RiskLevel) {
    SPEAK(RiskLevel.SAFE),
    OPEN_APP(RiskLevel.SAFE),
    SEARCH_YOUTUBE(RiskLevel.SAFE),
    SEARCH_WEB(RiskLevel.SAFE),
    OPEN_URL(RiskLevel.SAFE),
    FLASHLIGHT(RiskLevel.SAFE),
    VOLUME(RiskLevel.SAFE),
    BRIGHTNESS(RiskLevel.SAFE),
    OPEN_SETTING(RiskLevel.SAFE),
    BATTERY_INFO(RiskLevel.SAFE),
    SET_ALARM(RiskLevel.SAFE),
    SET_TIMER(RiskLevel.SAFE),
    ADD_CALENDAR_EVENT(RiskLevel.MEDIUM),
    SCROLL(RiskLevel.SAFE),
    NAVIGATE_GLOBAL(RiskLevel.SAFE),
    TAP_ELEMENT(RiskLevel.MEDIUM),
    TAKE_SCREENSHOT(RiskLevel.MEDIUM),
    SUMMARIZE_SCREEN(RiskLevel.SAFE),
    READ_NOTIFICATIONS(RiskLevel.SAFE),
    REPLY_NOTIFICATION(RiskLevel.SENSITIVE),
    CALL_CONTACT(RiskLevel.SENSITIVE),
    SEND_SMS(RiskLevel.SENSITIVE),
    SEND_WHATSAPP(RiskLevel.SENSITIVE),
    MEMORY_SAVE(RiskLevel.SAFE),
    CLIPBOARD_READ(RiskLevel.SAFE),
    CLIPBOARD_WRITE(RiskLevel.MEDIUM),
    MEDIA_CONTROL(RiskLevel.SAFE),
    WEB_RESEARCH(RiskLevel.SAFE),
    CLARIFY(RiskLevel.SAFE),
    NONE(RiskLevel.SAFE)
}

@Serializable
data class PlannedAction(
    val type: String = "SPEAK",
    val targetApp: String = "",
    val target: String = "",
    val query: String = "",
    val message: String = "",
    val value: String = "",
    val hour: Int = -1,
    val minute: Int = -1,
    val seconds: Int = 0,
    val description: String = ""
) {
    fun actionType(): ActionType = runCatching {
        ActionType.valueOf(type.uppercase())
    }.getOrDefault(ActionType.NONE)
}

@Serializable
data class ActionPlan(
    val intent: String = "CONVERSATION",
    val reply: String = "",
    val language: String = "en",
    val needsClarification: Boolean = false,
    val clarificationQuestion: String = "",
    val actions: List<PlannedAction> = emptyList()
)
