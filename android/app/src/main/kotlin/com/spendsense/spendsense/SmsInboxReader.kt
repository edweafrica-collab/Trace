package com.spendsense.spendsense

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Log

/**
 * Reads SMS inbox to find bank transaction messages.
 * Used for manual resync and historical data import.
 */
class SmsInboxReader(private val context: Context) {
    
    companion object {
        private const val TAG = "SmsInboxReader"
        
        // Bank keywords to identify transaction SMS
        private val BANK_KEYWORDS = listOf(
            "credit", "debit", "credited", "debited", "transfer",
            "ngn", "naira", "₦", "acct", "account", "bal", "balance",
            "trx", "transaction", "payment", "received", "sent"
        )
        
        // Sender IDs for Nigerian banks (common SMS sender names)
        private val BANK_SENDERS = listOf(
            "gtbank", "zenith", "access", "firstbank", "uba",
            "union", "stanbic", "sterling", "fcmb", "fidelity",
            "polaris", "wema", "alat", "ecobank", "opay", "kuda",
            "palmpay", "moniepoint", "carbon", "fairmoney"
        )
    }
    
    /**
     * Read SMS messages from inbox with optional time filter
     * @param sinceTimestamp Only return messages after this timestamp (ms). 0 = all time
     * @param limit Maximum number of messages to return
     */
    fun readBankSms(sinceTimestamp: Long = 0, limit: Int = 500): List<Map<String, Any>> {
        val messages = mutableListOf<Map<String, Any>>()
        
        try {
            val uri = Uri.parse("content://sms/inbox")
            val projection = arrayOf("_id", "address", "body", "date")
            val selection = if (sinceTimestamp > 0) "date > ?" else null
            val selectionArgs = if (sinceTimestamp > 0) arrayOf(sinceTimestamp.toString()) else null
            val sortOrder = "date DESC LIMIT $limit"
            
            val cursor: Cursor? = context.contentResolver.query(
                uri, projection, selection, selectionArgs, sortOrder
            )
            
            cursor?.use {
                val addressIdx = it.getColumnIndex("address")
                val bodyIdx = it.getColumnIndex("body")
                val dateIdx = it.getColumnIndex("date")
                
                while (it.moveToNext()) {
                    val address = it.getString(addressIdx) ?: ""
                    val body = it.getString(bodyIdx) ?: ""
                    val date = it.getLong(dateIdx)
                    
                    // Check if this looks like a bank message
                    if (isBankMessage(address, body)) {
                        messages.add(mapOf(
                            "address" to address,
                            "body" to body,
                            "timestamp" to date
                        ))
                    }
                }
            }
            
            Log.d(TAG, "Found ${messages.size} bank SMS messages")
        } catch (e: Exception) {
            Log.e(TAG, "Error reading SMS: ${e.message}")
        }
        
        return messages
    }
    
    /**
     * Check if a message appears to be from a bank
     */
    private fun isBankMessage(sender: String, body: String): Boolean {
        val lowerSender = sender.lowercase()
        val lowerBody = body.lowercase()
        
        // Check sender name
        for (bank in BANK_SENDERS) {
            if (lowerSender.contains(bank)) {
                return true
            }
        }
        
        // Check body for bank keywords (need at least 2 matches for confidence)
        var keywordMatches = 0
        for (keyword in BANK_KEYWORDS) {
            if (lowerBody.contains(keyword)) {
                keywordMatches++
                if (keywordMatches >= 2) {
                    return true
                }
            }
        }
        
        return false
    }
    
    /**
     * Get the timestamp of the most recent SMS
     */
    fun getLatestSmsTimestamp(): Long {
        try {
            val uri = Uri.parse("content://sms/inbox")
            val cursor = context.contentResolver.query(
                uri, 
                arrayOf("date"), 
                null, null, 
                "date DESC LIMIT 1"
            )
            
            cursor?.use {
                if (it.moveToFirst()) {
                    return it.getLong(0)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting latest SMS timestamp: ${e.message}")
        }
        return 0
    }
}
