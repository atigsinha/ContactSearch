package com.example.contactsearch.service

import com.example.contactsearch.Contact

class ContactBackupService {

    fun parse(vCardText: String): List<Contact> {
        val contacts = mutableListOf<Contact>()
        val cards = vCardText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n[ \\t]"), "")
            .split(Regex("(?i)BEGIN:VCARD"))

        cards.forEachIndexed { index, card ->
            if (!card.contains(Regex("(?i)END:VCARD"))) {
                return@forEachIndexed
            }

            var name: String? = null
            var fallbackName: String? = null
            val phoneNumbers = mutableListOf<String>()

            card.lineSequence().forEach { line ->
                val separator = line.indexOf(':')
                if (separator < 0) {
                    return@forEach
                }

                val property = line.substring(0, separator)
                val propertyName = property.substringBefore(';').uppercase()
                val value = line.substring(separator + 1)

                when (propertyName) {
                    "FN" -> name = decodeValue(value)
                    "N" -> fallbackName = decodeStructuredName(value)
                    "TEL" -> decodeValue(value).takeIf { it.isNotBlank() }?.let(phoneNumbers::add)
                }
            }

            val displayName = name?.takeIf { it.isNotBlank() } ?: fallbackName
            if (!displayName.isNullOrBlank()) {
                contacts.add(
                    Contact(
                        id = "backup-$index",
                        name = displayName,
                        lookupKey = "",
                        phoneNumbers = phoneNumbers
                    )
                )
            }
        }
        return contacts
    }

    private fun decodeStructuredName(value: String): String {
        val parts = value.split(';')
        val familyName = decodeValue(parts.getOrElse(0) { "" })
        val givenName = decodeValue(parts.getOrElse(1) { "" })
        return listOf(givenName, familyName).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun decodeValue(value: String): String {
        return value
            .replace("\\n", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
    }
}
