package com.example.contactsearch.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class BackupRepository(
    private val context: Context,
    private val baseBackupUri: Uri
) {

    companion object {
        private const val TAG = "BackupRepo"
    }

    private fun generateFileName(): String {
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        return "ContactBackup_${dateFormat.format(Date())}.vcf"
    }

    fun hasBackupForToday(): Boolean {
        val backupDirectory = DocumentFile.fromTreeUri(context, baseBackupUri)
            ?: return false
        return try {
            backupDirectory.findFile(generateFileName()) != null
        } catch (e: SecurityException) {
            Log.e(TAG, "Backup folder permission was revoked.", e)
            false
        }
    }

    fun saveBackup(payload: String): String? {
        val backupDirectory = DocumentFile.fromTreeUri(context, baseBackupUri)
            ?: return null
        val fileName = generateFileName()
        val backupFile = backupDirectory.findFile(fileName)
            ?: backupDirectory.createFile("text/x-vcard", fileName)
            ?: return null

        try {
            context.contentResolver.openOutputStream(backupFile.uri, "wt")?.use {
                it.bufferedWriter().use { writer -> writer.write(payload) }
            } ?: return null
            Log.i(TAG, "Backup successful: ${backupFile.uri}")
            return backupFile.uri.toString()
        } catch (e: IOException) {
            Log.e(TAG, "Error saving backup file.", e)
            return null
        } catch (e: SecurityException) {
            Log.e(TAG, "Backup folder permission was revoked.", e)
            return null
        }
    }

    fun cleanupOldBackups(daysToKeep: Int): List<String> {
        val backupDirectory = DocumentFile.fromTreeUri(context, baseBackupUri)
            ?: return emptyList()
        val cutoff = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysToKeep)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            isLenient = false
        }
        val deletedPaths = mutableListOf<String>()

        backupDirectory.listFiles().forEach { file ->
            val match = Regex("^ContactBackup_(\\d{8})\\.vcf$").matchEntire(file.name ?: "")
            val backupDate = match?.groupValues?.get(1)?.let {
                try {
                    dateFormat.parse(it)
                } catch (_: java.text.ParseException) {
                    null
                }
            }
            if (backupDate != null && backupDate.before(cutoff.time) && file.delete()) {
                deletedPaths.add(file.uri.toString())
            }
        }

        return deletedPaths
    }

    fun getAvailableBackupDates(): List<String> {
        val backupDirectory = DocumentFile.fromTreeUri(context, baseBackupUri)
            ?: return emptyList()
        return backupDirectory.listFiles()
            .mapNotNull { file ->
                Regex("^ContactBackup_(\\d{8})\\.vcf$")
                    .matchEntire(file.name ?: "")
                    ?.groupValues
                    ?.get(1)
            }
            .distinct()
            .sortedDescending()
    }

    fun readBackup(date: String): String? {
        if (!date.matches(Regex("\\d{8}"))) {
            return null
        }
        val backupDirectory = DocumentFile.fromTreeUri(context, baseBackupUri)
            ?: return null
        val backupFile = backupDirectory.findFile("ContactBackup_$date.vcf")
            ?: return null
        return try {
            context.contentResolver.openInputStream(backupFile.uri)?.bufferedReader()?.use {
                it.readText()
            }
        } catch (e: IOException) {
            Log.e(TAG, "Error reading backup file.", e)
            null
        } catch (e: SecurityException) {
            Log.e(TAG, "Backup folder permission was revoked.", e)
            null
        }
    }
}