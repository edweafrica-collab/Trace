package com.spendsense.spendsense

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Native SQLite helper for storing pending transactions when Flutter is not running.
 * Transactions are queued here and synced to Flutter when the app opens.
 */
class PendingTransactionDbHelper(context: Context) : SQLiteOpenHelper(
    context, DATABASE_NAME, null, DATABASE_VERSION
) {
    companion object {
        private const val DATABASE_NAME = "pending_transactions.db"
        private const val DATABASE_VERSION = 1
        
        private const val TABLE_NAME = "pending_transactions"
        private const val COLUMN_ID = "id"
        private const val COLUMN_PACKAGE_NAME = "package_name"
        private const val COLUMN_TITLE = "title"
        private const val COLUMN_CONTENT = "content"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_RAW_DATA = "raw_data"
    }
    
    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NAME (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_PACKAGE_NAME TEXT NOT NULL,
                $COLUMN_TITLE TEXT,
                $COLUMN_CONTENT TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_RAW_DATA TEXT
            )
        """.trimIndent()
        db.execSQL(createTable)
    }
    
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }
    
    /**
     * Insert a pending transaction when MethodChannel is unavailable
     */
    fun insertPending(packageName: String, title: String, content: String, timestamp: Long): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_PACKAGE_NAME, packageName)
            put(COLUMN_TITLE, title)
            put(COLUMN_CONTENT, content)
            put(COLUMN_TIMESTAMP, timestamp)
            put(COLUMN_RAW_DATA, "$packageName|$title|$content")
        }
        return db.insert(TABLE_NAME, null, values)
    }
    
    /**
     * Get all pending transactions for sync
     */
    fun getPendingTransactions(): List<Map<String, Any>> {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(COLUMN_ID, COLUMN_PACKAGE_NAME, COLUMN_TITLE, COLUMN_CONTENT, COLUMN_TIMESTAMP),
            null, null, null, null,
            "$COLUMN_TIMESTAMP ASC"
        )
        
        val transactions = mutableListOf<Map<String, Any>>()
        
        cursor.use {
            while (it.moveToNext()) {
                val transaction = mapOf(
                    "id" to it.getLong(it.getColumnIndexOrThrow(COLUMN_ID)),
                    "packageName" to it.getString(it.getColumnIndexOrThrow(COLUMN_PACKAGE_NAME)),
                    "title" to (it.getString(it.getColumnIndexOrThrow(COLUMN_TITLE)) ?: ""),
                    "content" to it.getString(it.getColumnIndexOrThrow(COLUMN_CONTENT)),
                    "timestamp" to it.getLong(it.getColumnIndexOrThrow(COLUMN_TIMESTAMP))
                )
                transactions.add(transaction)
            }
        }
        
        return transactions
    }
    
    /**
     * Clear all pending transactions after successful sync
     */
    fun clearPending() {
        val db = writableDatabase
        db.delete(TABLE_NAME, null, null)
    }
    
    /**
     * Delete specific transaction by ID
     */
    fun deletePending(id: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_NAME, "$COLUMN_ID = ?", arrayOf(id.toString()))
    }
    
    /**
     * Get count of pending transactions
     */
    fun getPendingCount(): Int {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_NAME", null)
        cursor.use {
            if (it.moveToFirst()) {
                return it.getInt(0)
            }
        }
        return 0
    }
}
