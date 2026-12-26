package com.example.contactsearch.service

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase II Implementation: Backup Repository & Pathing
 * Manages the user-selected storage location and provides unique naming conventions.
 */
class BackupRepository(private val exportService: ContactExportService) {
    
    // Phase II, Task 1: Dedicated storage path (must be persisted in app settings)
    private var backupDirectoryPath: String? = null

    /**
     * Called during the first run after installation to prompt the user.
     * In a real Android app, this would trigger an Activity or Dialog.
     * @param path The path selected by the user.
     */
    fun initializeBackupPath(path: String) {
        this.backupDirectoryPath = path
        println("Backup directory initialized to: $path")
        // TODO: Persist this path securely using app settings.
    }

    /**
     * Executes the full backup process, combining Phase I and Phase II.
     * @return The full path to the successful backup file.
     * @throws IllegalStateException if the backup path has not been set.
     */
    fun performFullBackup(): String {
        val basePath = backupDirectoryPath ?: throw IllegalStateException("Backup directory has not been set. Please initialize the app with a path first.")
        
        // Phase II, Task 3: Naming convention
        val timestamp = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(Date())
        val backupFileName = "ContactBackup_${timestamp}.json" // Assuming JSON package format
        val fullPath = "${basePath}/$backupFileName"
        
        // Phase I integration: Generate the contact package
        val exportService = exportService // Assuming exportService instance is available
        val packagePath = exportService.createContactPackage(fullPath)
        
        println("Backup successful. File located at: $packagePath")
        return packagePath
    }

    /**
     * Creates the directory if it doesn't exist.
     */
    fun ensureDirectoryExists(path: String) {
        val dir = File(path)
        if (!dir.exists()) {
            dir.mkdirs()
            println("Created backup directory: $path")
        }
    }
}