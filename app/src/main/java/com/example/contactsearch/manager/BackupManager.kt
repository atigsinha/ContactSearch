package com.example.contactsearch.manager

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.contactsearch.Contact
import com.example.contactsearch.data.ContactDataSource
import com.example.contactsearch.repository.BackupRepository
import com.example.contactsearch.service.ContactBackupService
import com.example.contactsearch.service.ContactExportService

class BackupManager(private val applicationContext: Application) {

    companion object {
        private const val TAG = "BackupManager"
        private const val PREFS_NAME = "contact_backup_prefs"
        private const val BACKUP_URI_KEY = "backup_tree_uri"
    }

    private val preferences = applicationContext.getSharedPreferences(PREFS_NAME, 0)
    private val backupLock = Any()

    fun hasBackupPath(): Boolean = preferences.contains(BACKUP_URI_KEY)

    fun initializeBackupFeature(selectedUri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return try {
            applicationContext.contentResolver.takePersistableUriPermission(selectedUri, flags)
            preferences.edit().putString(BACKUP_URI_KEY, selectedUri.toString()).apply()
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "Unable to persist backup folder access.", e)
            false
        }
    }

    fun triggerManualBackup(allContacts: List<Contact>): Boolean {
        return backupContacts(allContacts)
    }

    fun triggerAutomaticBackup(): Boolean {
        val contacts = try {
            ContactDataSource(applicationContext).loadAllContacts()
        } catch (e: SecurityException) {
            Log.e(TAG, "Contacts permission is unavailable.", e)
            return false
        }
        return backupContacts(contacts)
    }

    fun ensureTodayBackup(): Boolean = synchronized(backupLock) {
        val backupUri = preferences.getString(BACKUP_URI_KEY, null)?.let(Uri::parse)
            ?: return@synchronized false
        val repository = BackupRepository(applicationContext, backupUri)
        if (repository.hasBackupForToday()) {
            return@synchronized true
        }
        triggerAutomaticBackup()
    }

    fun getAvailableBackupDates(): List<String> {
        val backupUri = preferences.getString(BACKUP_URI_KEY, null)?.let(Uri::parse)
            ?: return emptyList()
        return BackupRepository(applicationContext, backupUri).getAvailableBackupDates()
    }

    fun loadBackupContacts(date: String): List<Contact>? {
        val backupUri = preferences.getString(BACKUP_URI_KEY, null)?.let(Uri::parse)
            ?: return null
        val backupText = BackupRepository(applicationContext, backupUri).readBackup(date)
            ?: return null
        return ContactBackupService().parse(backupText)
    }

    private fun backupContacts(contacts: List<Contact>): Boolean {
        val backupUri = preferences.getString(BACKUP_URI_KEY, null)?.let(Uri::parse)
            ?: return false
        val payload = ContactExportService(applicationContext).generateBackupPackage(contacts)
            ?: return false
        val repository = BackupRepository(applicationContext, backupUri)
        val savedPath = repository.saveBackup(payload) ?: return false

        repository.cleanupOldBackups(daysToKeep = 30)
        Log.i(TAG, "Backup saved to $savedPath")
        return true
    }
}