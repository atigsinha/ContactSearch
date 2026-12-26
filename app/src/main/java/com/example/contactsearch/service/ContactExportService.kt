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
                        vCards.append(input.bufferedReader().readText())
                        vCards.append('\n')
                    }
                } ?: return null
            }
        } catch (e: IOException) {
            return null
        }
        return vCards.toString().takeIf { it.isNotBlank() }
    }
}