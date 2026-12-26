package com.example.contactsearch.service

import java.io.File
import java.util.Calendar
import java.util.Date

/**
 * Phase III Implementation: Cleanup Worker
 * This task runs periodically to enforce the retention policy.
 */
class CleanupWorker(private val backupDirectoryPath: String) {

    /**
     * Scans the backup directory and deletes files older than the retention period (30 days).
     * @return The count of files deleted.
     */
    fun runRetentionPolicyCleanup(): Int {
        val backupDir = File(backupDirectoryPath)
        if (!backupDir.isDirectory) {
            println("Error: Backup directory does not exist or is inaccessible.")
            return 0
        }

        println("Starting retention policy cleanup scan...")
        val cutoffDate = getCutoffDate(30)
        
        val allFiles = backupDir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") } ?: return 0
        
        var deletedCount = 0
        
        // In a production app, we would parse the timestamp from the filename.
        // For this implementation, we assume we can check the file's last modified time.
        for (file in allFiles) {
            val lastModified = file.lastModified()
            val modifiedDate = Date(lastModified)
            
            if (modifiedDate.before(cutoffDate)) {
                println("Deleting old backup file: ${file.name} (Modified: $modifiedDate)")
                if (file.delete()) {
                    deletedCount++
                } else {
                    println("Failed to delete file: ${file.name}")
                }
            }
        }
        
        println("Cleanup complete. Deleted $deletedCount files.")
        return deletedCount
    }

    /**
     * Calculates the date threshold (e.g., 30 days ago).
     */
    private fun getCutoffDate(days: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -days)
        return calendar.time
    }
}