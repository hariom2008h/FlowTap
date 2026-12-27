package com.flowtap.app

import com.flowtap.app.data.FlowRepository
import com.flowtap.app.engine.WebAppHandlers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WhatsAppJsonAndCancelTest {

    @Test
    fun whatsappExampleJsonImportsCleanly() {
        val candidatePaths = listOf(
            File("examples/whatsapp_direct_chat.json"),
            File("../examples/whatsapp_direct_chat.json")
        )
        val file = candidatePaths.firstOrNull { it.exists() }
        assertNotNull("examples/whatsapp_direct_chat.json must exist", file)

        val raw = file!!.readText()
        val parsed = FlowRepository.parseShortcutJson(raw)
        assertNotNull("JSON import should parse ShortcutFlow", parsed)
        assertEquals("WhatsApp Direct", parsed!!.title)
        assertEquals(4, parsed.steps.size)
        assertEquals("ASK_INPUT", parsed.steps[0].type)
        assertEquals("IF_CONDITION", parsed.steps[1].type)
        assertEquals("WHATSAPP_CHAT", parsed.steps[2].type)
        assertTrue(parsed.steps[2].indent)
        assertEquals("END_IF", parsed.steps[3].type)
    }

    @Test
    fun parseShortcutJsonHandlesBomMarkdownFencesAndArrays() {
        val json = File("examples/whatsapp_direct_chat.json").let {
            if (it.exists()) it else File("../examples/whatsapp_direct_chat.json")
        }.readText()

        val withBomAndFence = "\uFEFF```json\n$json\n```"
        assertNotNull(FlowRepository.parseShortcutJson(withBomAndFence))

        val asArray = "[$json]"
        val fromArray = FlowRepository.parseShortcutJson(asArray)
        assertNotNull(fromArray)
        assertEquals("WhatsApp Direct", fromArray!!.title)

        assertNull(FlowRepository.parseShortcutJson("not valid json"))
        assertNull(FlowRepository.parseShortcutJson("   "))
    }

    @Test
    fun emptyOrCancelledWhatsAppNumberNeverBuildsUri() {
        assertNull(WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone(""), "Hi"))
        assertNull(WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone("   "), ""))
        assertNull(WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone("12345"), "Hi"))
        assertEquals(
            "https://wa.me/919876543210",
            WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone("9876543210"), "")
        )
        assertEquals(
            "https://wa.me/919876543210",
            WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone("09876543210"), "")
        )
        assertEquals(
            "https://wa.me/919876543210?text=Hello%21",
            WebAppHandlers.buildWhatsAppUri(WebAppHandlers.normalizeWhatsAppPhone("+91 98765-43210"), "Hello!")
        )
    }
}
