package com.example.contactsearch.service

import com.example.contactsearch.data.model.Contact
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.util.List
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * COORDINATOR: Coordinates between UI, Persistence, and Service Layers.
 * This class brings Phases I, II, and III together into a single workflow.
 */
class BackupManager(
    private val exportService: ContactExportService,
    private val backupRepository: BackupRepository,
    private val cleanupWorker: CleanupWorker
) {
    /**
     * Phase II, Task 1: Called by the app on first run to establish storage.
     */
    fun initializeBackupFlow(storagePath: String) {
        // 1. Ensure the directory exists before any operation
        val backupDir = File(storagePath)
        backupDir.mkdirs()
        
        // 2. Initialize the repository with the path
        backupRepository.initializeBackupPath(storagePath)
        println("Backup system initialized successfully with path: $storagePath")
        // TODO: Persist this path in app settings.
    }

    /**
     * Phase IV, Task 2: Triggered by the user action ("Manual Backup").
     * This executes the full workflow (Phase I -> Phase II).
     * @return The path of the successful backup file, or null if failed.
     */
    fun triggerManualBackup(): String? {
        return try {
            // 1. Perform the full backup (uses ContactExportService and naming logic in BackupRepository)
            val successPath = backupRepository.performFullBackup()
            
            // 2. Immediately trigger the cleanup routine after a successful backup
            val deletedCount = cleanupWorker.runRetentionPolicyCleanup()
            println("Cleanup ran after successful backup. Deleted $deletedCount old file(s).")
            
            successPath
        } catch (e: Exception) {
            println("FATAL ERROR during backup: ${e.message}")
            null
        }
    }
}