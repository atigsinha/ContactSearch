package com.example.contactsearch.worker

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.contactsearch.manager.BackupManager

class BackupWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val application = applicationContext as Application
        return if (BackupManager(application).triggerAutomaticBackup()) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
