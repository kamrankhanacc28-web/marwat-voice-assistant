package com.example

import com.example.core.ContactsHelper
import com.example.domain.CommandParser
import com.example.domain.DeviceContact
import com.example.domain.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserAndContactsTest {

    @Test
    fun parsesAminjanCallWithoutKro() {
        val parsed = CommandParser.parse("aminjan ko call kro")
        assertTrue(parsed is ParsedCommand.Call)
        val call = parsed as ParsedCommand.Call
        assertEquals("aminjan", call.target)
        assertEquals(null, call.simSlotHint)
    }

    @Test
    fun parsesCallWithSim2AndStripsSimPhrase() {
        val parsed = CommandParser.parse("Ali ko SIM 2 se call karo")
        assertTrue(parsed is ParsedCommand.Call)
        val call = parsed as ParsedCommand.Call
        assertEquals("Ali", call.target)
        assertEquals(1, call.simSlotHint)
    }

    @Test
    fun parsesCallWithPehliSimAndSpellingVariants() {
        val parsed = CommandParser.parse("Zain ko pehli sim se phone kro")
        assertTrue(parsed is ParsedCommand.Call)
        val call = parsed as ParsedCommand.Call
        assertEquals("Zain", call.target)
        assertEquals(0, call.simSlotHint)

        val kalParsed = CommandParser.parse("Ameen ko kal krdo")
        assertTrue(kalParsed is ParsedCommand.Call)
        assertEquals("Ameen", (kalParsed as ParsedCommand.Call).target)

        val reverseParsed = CommandParser.parse("call kro aminjan")
        assertTrue(reverseParsed is ParsedCommand.Call)
        assertEquals("aminjan", (reverseParsed as ParsedCommand.Call).target)
    }

    @Test
    fun parsesWhatsAppWithNameAndMessage() {
        val parsed = CommandParser.parse("Ami ko WhatsApp par message bhejo ke main aa raha hoon")
        assertTrue(parsed is ParsedCommand.WhatsAppMessage)
        val wa = parsed as ParsedCommand.WhatsAppMessage
        assertEquals("Ami", wa.target)
        assertEquals("main aa raha hoon", wa.message)

        val variant = CommandParser.parse("Tariq ko watsapp msg bejo ke der ho jaye gi")
        assertTrue(variant is ParsedCommand.WhatsAppMessage)
        val wa2 = variant as ParsedCommand.WhatsAppMessage
        assertEquals("Tariq", wa2.target)
        assertEquals("der ho jaye gi", wa2.message)
    }

    @Test
    fun parsesSmsWithNameAndMessage() {
        val parsed = CommandParser.parse("Bilal ko SMS bejo ke main pahunch gaya")
        assertTrue(parsed is ParsedCommand.SmsMessage)
        val sms = parsed as ParsedCommand.SmsMessage
        assertEquals("Bilal", sms.target)
        assertEquals("main pahunch gaya", sms.message)
    }

    @Test
    fun fuzzyMatchesAminjanAcrossJoinedSplitAndPhoneticVariants() {
        val contacts = listOf(
            DeviceContact("1", "Amin Jan", "03001112233", "03001112233"),
            DeviceContact("2", "Ameen Jan", "03004445566", "03004445566"),
            DeviceContact("3", "Ali Khan", "03007778899", "03007778899"),
            DeviceContact("4", "Bilal Ahmad", "03112223344", "03112223344")
        )

        val result = ContactsHelper.searchContacts(contacts, "aminjan")
        assertTrue("Expected confident matches for aminjan", result.confidentMatches.isNotEmpty())
        val names = result.confidentMatches.map { it.name }
        assertTrue("Expected Amin Jan in matches: $names", names.contains("Amin Jan"))
        assertTrue("Expected Ameen Jan in matches: $names", names.contains("Ameen Jan"))
    }

    @Test
    fun returnsSuggestionsWhenNoConfidentMatch() {
        val contacts = listOf(
            DeviceContact("1", "Kamran Marwat", "03001112233", "03001112233"),
            DeviceContact("2", "Salman Khan", "03004445566", "03004445566")
        )

        val result = ContactsHelper.searchContacts(contacts, "kamrn")
        // Should either match confidently or provide closest suggestions — never silently empty
        val total = result.confidentMatches + result.suggestions
        assertTrue("Expected Kamran Marwat in matches or suggestions", total.any { it.name == "Kamran Marwat" })

        val nearMiss = ContactsHelper.searchContacts(contacts, "kamra")
        assertTrue((nearMiss.confidentMatches + nearMiss.suggestions).any { it.name == "Kamran Marwat" })
    }
}
