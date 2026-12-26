package com.example.contactsearch.data

import android.content.Context
import android.provider.ContactsContract
import com.example.contactsearch.Contact

class ContactDataSource(private val context: Context) {

    fun loadAllContacts(): List<Contact> {
        val contacts = mutableListOf<Contact>()
        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.LOOKUP_KEY
            ),
            null,
            null,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                val lookupKey = cursor.getString(2)
                if (!name.isNullOrEmpty()) {
                    contacts.add(Contact(id, name, lookupKey))
                }
            }
        }
        return contacts
    }
}
