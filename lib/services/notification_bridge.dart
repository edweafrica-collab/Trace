import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import '../data/database_helper.dart';
import '../data/transaction_model.dart';
import 'parser.dart';
import 'categorizer.dart';

/// Bridge service to communicate with native Android notification listener
class NotificationBridge {
  static const MethodChannel _channel = MethodChannel('com.spendsense/notifications');
  static final DatabaseHelper _db = DatabaseHelper();
  
  /// Initialize the bridge and set up listeners
  static void initialize({Function(Transaction)? onTransactionReceived}) {
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'onNotificationReceived') {
        final data = Map<String, dynamic>.from(call.arguments);
        await _handleNotification(data, onTransactionReceived);
      }
    });
  }
  
  /// Process incoming notification data
  static Future<void> _handleNotification(
    Map<String, dynamic> data, 
    Function(Transaction)? callback
  ) async {
    final content = data['content'] as String? ?? '';
    final timestamp = data['timestamp'] as int? ?? DateTime.now().millisecondsSinceEpoch;
    
    // Parse the notification content
    final transaction = TransactionParser.parse(content, timestamp);
    
    if (transaction != null) {
      // Apply categorization
      final categorizedTransaction = Categorizer.categorizeTransaction(transaction);
      
      // Save to database
      await _db.insertTransaction(categorizedTransaction);
      
      // Notify callback if provided
      callback?.call(categorizedTransaction);
    }
  }
  
  /// Sync pending transactions that were captured while app was closed
  static Future<int> syncPendingTransactions({Function(Transaction)? onTransactionReceived}) async {
    try {
      final result = await _channel.invokeMethod('getPendingTransactions');
      if (result == null || result is! List) return 0;
      
      final pending = List<Map<dynamic, dynamic>>.from(result);
      if (pending.isEmpty) return 0;
      
      debugPrint('Syncing ${pending.length} pending transactions...');
      
      int synced = 0;
      for (final data in pending) {
        final content = data['content'] as String? ?? '';
        final timestamp = (data['timestamp'] as num?)?.toInt() ?? DateTime.now().millisecondsSinceEpoch;
        
        final transaction = TransactionParser.parse(content, timestamp);
        if (transaction != null) {
          final categorizedTransaction = Categorizer.categorizeTransaction(transaction);
          await _db.insertTransaction(categorizedTransaction);
          onTransactionReceived?.call(categorizedTransaction);
          synced++;
        }
      }
      
      if (synced > 0) {
        await _channel.invokeMethod('clearPendingTransactions');
        debugPrint('Synced $synced transactions, cleared pending queue');
      }
      
      return synced;
    } catch (e) {
      debugPrint('Error syncing pending transactions: $e');
      return 0;
    }
  }
  
  /// Get count of pending transactions
  static Future<int> getPendingCount() async {
    try {
      final result = await _channel.invokeMethod('getPendingCount');
      return result as int? ?? 0;
    } catch (e) {
      return 0;
    }
  }
  
  /// Open Android notification listener settings
  static Future<bool> openNotificationSettings() async {
    try {
      final result = await _channel.invokeMethod('openNotificationSettings');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  /// Check if notification access is granted
  static Future<bool> isNotificationAccessGranted() async {
    try {
      final result = await _channel.invokeMethod('isNotificationAccessGranted');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  /// Request battery optimization exemption
  static Future<bool> requestBatteryOptimization() async {
    try {
      final result = await _channel.invokeMethod('requestBatteryOptimization');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  /// Check if battery optimization is disabled for this app
  static Future<bool> isBatteryOptimizationDisabled() async {
    try {
      final result = await _channel.invokeMethod('isBatteryOptimizationDisabled');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  // ===== SMS METHODS =====
  
  /// Check if SMS permission is granted
  static Future<bool> hasSmsPermission() async {
    try {
      final result = await _channel.invokeMethod('hasSmsPermission');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  /// Request SMS permission
  static Future<bool> requestSmsPermission() async {
    try {
      final result = await _channel.invokeMethod('requestSmsPermission');
      return result == true;
    } catch (e) {
      return false;
    }
  }
  
  /// Read bank SMS from inbox
  /// @param sinceTimestamp Only return messages after this timestamp (0 = all time)
  /// @param limit Maximum number of messages to return
  static Future<List<Map<String, dynamic>>> readBankSms({
    int sinceTimestamp = 0,
    int limit = 500,
  }) async {
    try {
      final result = await _channel.invokeMethod('readBankSms', {
        'sinceTimestamp': sinceTimestamp,
        'limit': limit,
      });
      if (result == null || result is! List) return [];
      return List<Map<String, dynamic>>.from(
        result.map((e) => Map<String, dynamic>.from(e))
      );
    } catch (e) {
      debugPrint('Error reading bank SMS: $e');
      return [];
    }
  }
  
  /// Import transactions from SMS inbox (for historical sync or resync)
  /// Returns number of new transactions imported
  static Future<int> importFromSms({
    int sinceTimestamp = 0,
    int limit = 500,
    Function(Transaction)? onTransactionReceived,
  }) async {
    try {
      final messages = await readBankSms(sinceTimestamp: sinceTimestamp, limit: limit);
      if (messages.isEmpty) return 0;
      
      debugPrint('Processing ${messages.length} SMS messages...');
      
      int imported = 0;
      for (final sms in messages) {
        final body = sms['body'] as String? ?? '';
        final timestamp = (sms['timestamp'] as num?)?.toInt() ?? DateTime.now().millisecondsSinceEpoch;
        
        final transaction = TransactionParser.parse(body, timestamp);
        if (transaction != null) {
          final categorized = Categorizer.categorizeTransaction(transaction);
          await _db.insertTransaction(categorized);
          onTransactionReceived?.call(categorized);
          imported++;
        }
      }
      
      debugPrint('Imported $imported transactions from SMS');
      return imported;
    } catch (e) {
      debugPrint('Error importing from SMS: $e');
      return 0;
    }
  }
  
  /// Get timestamp of most recent logged transaction
  static Future<int> getLatestTransactionTimestamp() async {
    try {
      final transactions = await _db.getAllTransactions();
      if (transactions.isEmpty) return 0;
      return transactions.first.timestamp;
    } catch (e) {
      return 0;
    }
  }
  
  /// Resync: Find and import missed transactions since last logged one
  static Future<int> resyncMissedTransactions({
    Function(Transaction)? onTransactionReceived,
  }) async {
    final lastTimestamp = await getLatestTransactionTimestamp();
    return importFromSms(
      sinceTimestamp: lastTimestamp,
      onTransactionReceived: onTransactionReceived,
    );
  }
}
