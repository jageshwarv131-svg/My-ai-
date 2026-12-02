package com.example

import com.example.nexora.data.db.CustomCommandEntity
import com.example.nexora.data.prefs.LanguageMode
import com.example.nexora.engine.A11yAction
import com.example.nexora.engine.CommandProcessor
import com.example.nexora.engine.SystemSettingsPage
import com.example.nexora.engine.VoiceIntent
import com.example.nexora.engine.VolumeAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandProcessorTest {

    private val processor = CommandProcessor()

    @Test
    fun `hindi commands map to expected intents`() {
        val whatsapp = processor.process("व्हाट्सएप खोलो", LanguageMode.AUTO_DETECT, emptyList())
        assertTrue(whatsapp.intent is VoiceIntent.OpenApp)
        assertEquals("व्हाट्सएप", (whatsapp.intent as VoiceIntent.OpenApp).appQuery)

        val torch = processor.process("टॉर्च चालू करो", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.ToggleFlashlight(true), torch.intent)

        val battery = processor.process("बैटरी कितनी है?", LanguageMode.AUTO_DETECT, emptyList())
        assertEquals(VoiceIntent.BatteryStatus, battery.intent)

        val volDown = processor.process("आवाज कम करो", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.VolumeChange(VolumeAction.DOWN), volDown.intent)

        val date = processor.process("आज की तारीख बताओ", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.DateAndTime, date.intent)

        val settings = processor.process("सेटिंग्स खोलो", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.OpenSettings(SystemSettingsPage.MAIN), settings.intent)

        val scroll = processor.process("स्क्रीन पर नीचे स्क्रॉल करो", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.AccessibilityAction(A11yAction.SCROLL_DOWN), scroll.intent)

        val back = processor.process("वापस जाओ", LanguageMode.HINDI, emptyList())
        assertEquals(VoiceIntent.AccessibilityAction(A11yAction.GO_BACK), back.intent)
    }

    @Test
    fun `english, extended actions, and custom commands map cleanly`() {
        val custom = CustomCommandEntity(
            id = 1L,
            triggerPhrase = "Start my work",
            targetPackage = "com.whatsapp",
            targetAppName = "WhatsApp",
            spokenGreeting = "Good morning!",
            isEnabled = true
        )
        val matchedCustom = processor.process("Hey Nexora start my work", LanguageMode.ENGLISH, listOf(custom))
        assertTrue(matchedCustom.intent is VoiceIntent.CustomMatch)

        val flashOff = processor.process("Turn off flashlight", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.ToggleFlashlight(false), flashOff.intent)

        val wifi = processor.process("Open wifi settings", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.OpenSettings(SystemSettingsPage.WIFI), wifi.intent)

        val dial = processor.process("Call 9876543210", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.DialNumber("9876543210"), dial.intent)

        val yt = processor.process("Search YouTube for lo-fi music", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.SearchYouTube("lo-fi music"), yt.intent)

        val timer = processor.process("Set timer for 5 minutes", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.SetTimer(300), timer.intent)

        val alarm = processor.process("Set alarm for 7:30 am", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.SetAlarm(7, 30), alarm.intent)

        val camera = processor.process("Open camera", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.OpenCamera, camera.intent)

        val compound = processor.process("Open Instagram and scroll down", LanguageMode.ENGLISH, emptyList())
        assertTrue(compound.intent is VoiceIntent.CompoundSteps)
        assertEquals(2, (compound.intent as VoiceIntent.CompoundSteps).steps.size)

        val typeCmd = processor.process("Type good morning", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.AccessibilityAction(A11yAction.TYPE_TEXT, "good morning"), typeCmd.intent)

        val swipeCmd = processor.process("Swipe left", LanguageMode.ENGLISH, emptyList())
        assertEquals(VoiceIntent.AccessibilityAction(A11yAction.SWIPE_LEFT), swipeCmd.intent)
    }
}
