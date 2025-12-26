package com.spendsense.spendsense

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.flutter.plugin.common.MethodChannel

class SpendSensorService : NotificationListenerService() {
    
    private var dbHelper: PendingTransactionDbHelper? = null
    
    companion object {
        private const val TAG = "SpendSensorService"
        private const val CHANNEL = "com.spendsense/notifications"
        
        // Whitelist of banking app package names (Nigerian Banks & Fintechs)
        private val ALLOWED_PACKAGES = setOf(
            // SMS Apps
            "com.google.android.apps.messaging",   // Google Messages
            "com.samsung.android.messaging",       // Samsung Messages
            
            // Nigerian Banks
            "com.gtbank.gtworldv1",                // GTBank (GTWorld)
            "com.accessbank.nextgen",              // Access Bank (AccessMore)
            "com.zenithBank.eazymoney",            // Zenith Bank
            "com.firstbank.firstmobile",           // First Bank (FirstMobile)
            "com.aboroMobile.nativeapp",           // UBA Mobile
            "com.unionbankng.unionmobile",         // Union Bank (UnionMobile)
            "com.stanbicibtc.mobile",              // Stanbic IBTC
            "com.sterlingng.sterlingmobile",       // Sterling Bank (OneBank)
            "com.fcmbmobile.ui",                   // FCMB
            "com.fidelity.mobilebanking",          // Fidelity Bank
            "com.vulte.app",                       // Polaris Bank (VULTe)
            "com.wemabank.alat.prod",              // Wema Bank (ALAT)
            "com.ecobank.mobilebanking",           // Ecobank
            
            // Nigerian Fintechs
            "com.opayweb.app",                     // OPay
            "com.kudabank.app",                    // Kuda Bank
            "com.transsnet.palmpay",               // PalmPay
            "com.moniepoint.personal",             // Moniepoint
            "com.carbon.android",                  // Carbon
            "com.fairmoney.app",                   // FairMoney
            "com.sparkle.ng",                      // Sparkle
            "com.vfd.app",                         // VBank (VFD)
            "com.cowrywise.android",               // Cowrywise
            "co.raenest.geegpay"                   // Raenest (Geegpay)
        )
        
        // Keywords that ALWAYS indicate non-transaction notifications
        private val STRICT_IGNORE_KEYWORDS = listOf(
            "otp", "one-time", "verification code", "login", "logged in", 
            "password", "pin", "security", "authentication"
        )
        
        var methodChannel: MethodChannel? = null
    }
    
    override fun onCreate() {
        super.onCreate()
        dbHelper = PendingTransactionDbHelper(applicationContext)
        Log.d(TAG, "SpendSensorService created, native DB initialized")
    }
    
    override fun onDestroy() {
        dbHelper?.close()
        super.onDestroy()
        Log.d(TAG, "SpendSensorService destroyed")
    }
    
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName
        
        // Only process notifications from whitelisted apps
        if (packageName !in ALLOWED_PACKAGES) {
            return
        }
        
        val extras = sbn.notification.extras
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""
        val bigText = extras.getCharSequence("android.bigText")?.toString() ?: ""
        
        // Use bigText if available (usually contains full message), otherwise use text
        val content = bigText.ifEmpty { text }
        
        // Skip empty content
        if (content.isBlank()) {
            return
        }
        
        // Filter out strict non-transaction notifications
        val lowerContent = content.lowercase()
        if (STRICT_IGNORE_KEYWORDS.any { lowerContent.contains(it) }) {
            Log.d(TAG, "Filtered out notification: $title (contains ignore keyword)")
            return
        }
        
        // Prepare data
        val data = mapOf(
            "packageName" to packageName,
            "title" to title,
            "content" to content,
            "timestamp" to sbn.postTime
        )
        
        // Try to send to Flutter, fallback to native storage
        val channel = methodChannel
        if (channel != null) {
            try {
                channel.invokeMethod("onNotificationReceived", data)
                Log.d(TAG, "Sent to Flutter: $title")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send to Flutter, storing locally: ${e.message}")
                storeLocally(packageName, title, content, sbn.postTime)
            }
        } else {
            // MethodChannel not available (Flutter not running)
            Log.d(TAG, "Flutter not running, storing locally: $title")
            storeLocally(packageName, title, content, sbn.postTime)
        }
    }
    
    private fun storeLocally(packageName: String, title: String, content: String, timestamp: Long) {
        try {
            dbHelper?.insertPending(packageName, title, content, timestamp)
            val count = dbHelper?.getPendingCount() ?: 0
            Log.d(TAG, "Stored locally. Total pending: $count")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to store locally: ${e.message}")
        }
    }
    
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Not needed for this app
    }
}
