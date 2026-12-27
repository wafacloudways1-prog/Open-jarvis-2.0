package com.openjarvis.next.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalOfflineNluTest {

    @Test
    fun parsesOpenWhatsApp() {
        val plan = LocalOfflineNlu.parse("Hey Jarvis, open WhatsApp")
        assertNotNull(plan)
        assertEquals("OPEN_APP", plan!!.intent)
        assertEquals("com.whatsapp", plan.actions.first().targetApp)
    }

    @Test
    fun parsesHinglishYouTubeSearch() {
        val plan = LocalOfflineNlu.parse("Jarvis, YouTube kholo aur search karo latest technology news")
        assertNotNull(plan)
        assertEquals("SEARCH_YOUTUBE", plan!!.intent)
        assertTrue(plan.actions.first().query.contains("latest technology news"))
    }

    @Test
    fun parsesFlashlightAndVolume() {
        val flash = LocalOfflineNlu.parse("Turn on the flashlight")
        assertEquals("FLASHLIGHT", flash?.intent)
        assertEquals("on", flash?.actions?.first()?.value)

        val vol = LocalOfflineNlu.parse("Increase volume")
        assertEquals("VOLUME", vol?.intent)
        assertEquals("up", vol?.actions?.first()?.value)
    }

    @Test
    fun parsesMemoryPreference() {
        val mem = LocalOfflineNlu.parse("Remember that I prefer English responses")
        assertEquals("MEMORY_SAVE", mem?.intent)
        assertTrue(mem!!.actions.first().message.contains("English"))
    }

    @Test
    fun parsesReminderAlarm() {
        val alarm = LocalOfflineNlu.parse("Remind me to study at 7 PM")
        assertEquals("SET_ALARM", alarm?.intent)
        assertEquals(19, alarm?.actions?.first()?.hour)
    }

    @Test
    fun parsesCallAndWhatsApp() {
        val call = LocalOfflineNlu.parse("Call Rahul")
        assertEquals("CALL_CONTACT", call?.intent)
        assertEquals("rahul", call?.actions?.first()?.target?.lowercase())

        val wa = LocalOfflineNlu.parse("Send a WhatsApp message to Aman saying I am arriving soon")
        assertEquals("SEND_WHATSAPP", wa?.intent)
        assertEquals("aman", wa?.actions?.first()?.target?.lowercase())
    }
}
