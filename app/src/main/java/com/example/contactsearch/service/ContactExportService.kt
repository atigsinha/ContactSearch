package com.example.contactsearch.service

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import com.example.contactsearch.Contact
import java.io.IOException

class ContactExportService(private val context: Context) {

    fun generateBackupPackage(contacts: List<Contact>): String? {
        if (contacts.isEmpty()) {
            return null
        }

        val vCards = StringBuilder()
        try {
            contacts.forEach { contact ->
                val vCardUri = Uri.withAppendedPath(
                    ContactsContract.Contacts.CONTENT_VCARD_URI,
                    contact.lookupKey
                )
                context.contentResolver.openAssetFileDescriptor(vCardUri, "r")?.use { descriptor ->
                    descriptor.createInputStream().use { input ->
                        val vCardStream = input.bufferedReader().readText()
                        val firstCard = extractFirstVCard(vCardStream)
                        if (firstCard != null) {
                            vCards.append(firstCard)
                            vCards.append('\n')
                        }
                    }
                } ?: return null
            }
        } catch (e: IOException) {
            return null
        }
        return vCards.toString().takeIf { it.isNotBlank() }
    }

    private fun extractFirstVCard(vCardStream: String): String? {
        val start = vCardStream.indexOf("BEGIN:VCARD")
        val endMarker = "END:VCARD"
        val end = vCardStream.indexOf(endMarker, start)
        return if (start >= 0 && end >= 0) {
            vCardStream.substring(start, end + endMarker.length)
        } else {
            null
        }
    }
}