package com.example.contactsearch.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactBackupServiceTest {

    @Test
    fun parsesNamesAndPhoneNumbersFromMultipleCards() {
        val backup = """
            BEGIN:VCARD
            VERSION:2.1
            N:Mesh;Shiv;;
            FN:Shiv Mesh
            TEL;HOME:+917987316717
            TEL;CELL:+919584484137
            END:VCARD
            BEGIN:VCARD
            VERSION:3.0
            FN:Alice Smith
            TEL;TYPE=CELL:+123456789
            END:VCARD
        """.trimIndent()

        val contacts = ContactBackupService().parse(backup)

        assertEquals(2, contacts.size)
        assertEquals("Shiv Mesh", contacts[0].name)
        assertEquals(listOf("+917987316717", "+919584484137"), contacts[0].phoneNumbers)
        assertEquals("Alice Smith", contacts[1].name)
        assertTrue(contacts[1].phoneNumbers!!.contains("+123456789"))
    }

    @Test
    fun unfoldsFoldedLines() {
        val backup = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Long
             Name
            TEL:+123
            END:VCARD
        """.trimIndent()

        val contact = ContactBackupService().parse(backup).single()

        assertEquals("LongName", contact.name)
    }
}
