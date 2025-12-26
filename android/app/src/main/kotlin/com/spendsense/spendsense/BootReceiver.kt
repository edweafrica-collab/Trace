package com.spendsense.spendsense

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Boot receiver to ensure notification listener service is active after device reboot.
 * NotificationListenerService should restart automatically, but this provides extra reliability.
 */
class BootReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "BootReceiver"
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Device boot completed - SpendSense ready to receive notifications")
            
            // NotificationListenerService is managed by the system and should restart automatically
            // when the user has granted notification access permission.
            // This receiver just logs the boot event for debugging purposes.
            
            // Check if there are pending transactions and log
            try {
                val dbHelper = PendingTransactionDbHelper(context)
                val pendingCount = dbHelper.getPendingCount()
                if (pendingCount > 0) {
                    Log.d(TAG, "Found $pendingCount pending transactions waiting for sync")
                }
                dbHelper.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error checking pending transactions: ${e.message}")
            }
        }
    }
}
