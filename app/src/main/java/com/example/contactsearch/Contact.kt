package com.example.contactsearch

data class Contact(
    val id: String,
    val name: String,
    val lookupKey: String,
    val phoneNumbers: List<String>? = null
)
