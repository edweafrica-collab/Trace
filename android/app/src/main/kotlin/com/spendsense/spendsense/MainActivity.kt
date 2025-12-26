package com.spendsense.spendsense

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.content.ComponentName
import android.text.TextUtils
import android.os.PowerManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.Manifest
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : FlutterActivity() {
    private val CHANNEL = "com.spendsense/notifications"
    private var dbHelper: PendingTransactionDbHelper? = null
    private var smsReader: SmsInboxReader? = null
    
    companion object {
        private const val TAG = "MainActivity"
        private const val SMS_PERMISSION_REQUEST_CODE = 1001
    }
    
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        
        // Initialize helpers
        dbHelper = PendingTransactionDbHelper(applicationContext)
        smsReader = SmsInboxReader(applicationContext)
        
        // Schedule WorkManager health check
        scheduleServiceHealthCheck()
        
        val methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        
        // Share the channel with the service
        SpendSensorService.methodChannel = methodChannel
        
        methodChannel.setMethodCallHandler { call, result ->
            when (call.method) {
                // Notification settings
                "openNotificationSettings" -> {
                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    startActivity(intent)
                    result.success(true)
                }
                "isNotificationAccessGranted" -> {
                    result.success(isNotificationServiceEnabled())
                }
                
                // Battery optimization
                "requestBatteryOptimization" -> {
                    requestBatteryOptimizationExemption()
                    result.success(true)
                }
                "isBatteryOptimizationDisabled" -> {
                    result.success(isBatteryOptimizationDisabled())
                }
                
                // Pending transactions
                "getPendingTransactions" -> {
                    result.success(dbHelper?.getPendingTransactions() ?: emptyList<Map<String, Any>>())
                }
                "clearPendingTransactions" -> {
                    dbHelper?.clearPending()
                    result.success(true)
                }
                "getPendingCount" -> {
                    result.success(dbHelper?.getPendingCount() ?: 0)
                }
                
                // SMS permissions
                "hasSmsPermission" -> {
                    result.success(hasSmsPermission())
                }
                "requestSmsPermission" -> {
                    requestSmsPermission()
                    result.success(true)
                }
                
                // SMS reading
                "readBankSms" -> {
                    val sinceTimestamp = (call.argument<Number>("sinceTimestamp") ?: 0).toLong()
                    val limit = call.argument<Int>("limit") ?: 500
                    val messages = smsReader?.readBankSms(sinceTimestamp, limit) ?: emptyList()
                    result.success(messages)
                }
                "getLatestSmsTimestamp" -> {
                    result.success(smsReader?.getLatestSmsTimestamp() ?: 0L)
                }
                
                else -> {
                    result.notImplemented()
                }
            }
        }
        
        // Log pending count on app start
        val pendingCount = dbHelper?.getPendingCount() ?: 0
        if (pendingCount > 0) {
            Log.d(TAG, "App started with $pendingCount pending transactions")
        }
    }
    
    private fun scheduleServiceHealthCheck() {
        val healthCheckRequest = PeriodicWorkRequestBuilder<ServiceHealthWorker>(
            15, TimeUnit.MINUTES
        ).build()
        
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            ServiceHealthWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            healthCheckRequest
        )
        Log.d(TAG, "Scheduled service health check every 15 minutes")
    }
    
    override fun onDestroy() {
        SpendSensorService.methodChannel = null
        dbHelper?.close()
        super.onDestroy()
    }
    
    private fun isNotificationServiceEnabled(): Boolean {
        val pkgName = packageName
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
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
    
    private fun requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            try {
                startActivity(intent)
            } catch (e: Exception) {
                val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                startActivity(fallbackIntent)
            }
        }
    }
    
    private fun isBatteryOptimizationDisabled(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = getSystemService(POWER_SERVICE) as PowerManager
            return powerManager.isIgnoringBatteryOptimizations(packageName)
        }
        return true
    }
    
    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    private fun requestSmsPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.READ_SMS),
            SMS_PERMISSION_REQUEST_CODE
        )
    }
}
