package com.spendsense.spendsense

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters

/**
 * Periodic worker to check if NotificationListenerService is still active.
 * Runs every 15 minutes to ensure the service hasn't been killed by the OS.
 */
class ServiceHealthWorker(
    context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    companion object {
        private const val TAG = "ServiceHealthWorker"
        const val WORK_NAME = "service_health_check"
    }

    override fun doWork(): Result {
        Log.d(TAG, "Running service health check...")
        
        val isEnabled = isNotificationServiceEnabled()
        
        if (isEnabled) {
            Log.d(TAG, "NotificationListenerService is active ✓")
            
            // Also check pending transaction count
            try {
                val dbHelper = PendingTransactionDbHelper(applicationContext)
                val pendingCount = dbHelper.getPendingCount()
                if (pendingCount > 0) {
                    Log.d(TAG, "Warning: $pendingCount pending transactions waiting for sync")
                }
                dbHelper.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error checking pending transactions: ${e.message}")
            }
        } else {
            Log.w(TAG, "NotificationListenerService is NOT enabled! User needs to re-enable.")
            // In a production app, you could show a notification here
        }
        
        return Result.success()
    }
    
    private fun isNotificationServiceEnabled(): Boolean {
        val pkgName = applicationContext.packageName
        val flat = Settings.Secure.getString(
            applicationContext.contentResolver, 
            "enabled_notification_listeners"
        )
        if (!TextUtils.isEmpty(flat)) {
            val names = flat.split(":").toTypedArray()
            for (name in names) {
                val cn = ComponentName.unflattenFromString(name)
                if (cn != null && TextUtils.equals(pkgName, cn.packageName)) {
                    return true
                }
            }
        }
        return false
    }
}
