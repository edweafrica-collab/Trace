import '../data/transaction_model.dart';

/// Advanced regex-based parser for Nigerian bank transaction messages
/// Supports GTBank, Zenith, Access, UBA, First Bank, OPay, Kuda, PalmPay, Moniepoint
class TransactionParser {
  
  /// Parse a raw notification message and extract transaction data
  static Transaction? parse(String message, int timestamp) {
    if (message.isEmpty) return null;
    
    // Extract amount (supports multiple Nigerian currency formats)
    final amount = _extractAmount(message);
    if (amount == null) return null;
    
    // Determine transaction type
    final type = _extractType(message);
    
    // Extract merchant/description
    final merchant = _extractMerchant(message);
    
    return Transaction(
      amount: amount,
      type: type,
      merchant: merchant,
      category: 'Uncategorized', // Will be set by Categorizer
      timestamp: timestamp,
    );
  }
  
  /// Extract amount from message - Enhanced with bank-specific patterns
  /// Supports: N5,000.00, NGN 5000, ₦5,000, Naira 5,000, Amt: 5000.00
  static double? _extractAmount(String message) {
    // Bank-specific patterns derived from Nigerian bank SMS analysis
    final patterns = [
      // GTBank/UBA style: Amt: 5,000.00
      RegExp(r'Amt[:\s]*(?:NGN|N)?[\s]*([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // Zenith/Access style: NGN 12,500.00 or Amt: NGN 1,000.00
      RegExp(r'(?:NGN|N|₦)\s*([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // Kuda style: N5,000.00 from
      RegExp(r'(?:Credit|Debit)[:\s]*N([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // PalmPay/OPay style: received N1,500 or NGN 2,000.00
      RegExp(r'(?:received|sent)\s*N?([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // Moniepoint style: Amt: NGN 50,000.00
      RegExp(r'(?:amount|amt|value)[:\s]*(?:NGN|N)?[\s]*([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // Naira spelled out
      RegExp(r'naira\s*([0-9,]+\.?\d{0,2})', caseSensitive: false),
      // Currency after amount (5000 NGN)
      RegExp(r'([0-9,]+\.?\d{0,2})\s*(?:NGN|Naira)', caseSensitive: false),
      // Fallback: Debit/Credit with amount
      RegExp(r'(?:debit|credit|debited|credited)[:\s]*([0-9,]+\.?\d{0,2})', caseSensitive: false),
    ];
    
    for (var pattern in patterns) {
      final match = pattern.firstMatch(message);
      if (match != null) {
        String cleanAmount = match.group(1)!.replaceAll(',', '');
        final parsed = double.tryParse(cleanAmount);
        // Validate reasonable amount range (10 to 100 million)
        if (parsed != null && parsed >= 10 && parsed <= 100000000) {
          return parsed;
        }
      }
    }
    
    return null;
  }
  
  /// Determine if it's a debit or credit transaction - Bank-aware
  static String _extractType(String message) {
    final lowerMessage = message.toLowerCase();
    
    // GTBank uses DR/CR
    if (RegExp(r'\bdr\b').hasMatch(lowerMessage)) return 'DEBIT';
    if (RegExp(r'\bcr\b').hasMatch(lowerMessage)) return 'CREDIT';
    
    // Explicit Credit keywords (check first - more specific)
    final creditPatterns = [
      'credit alert', 'credit:', 'credited', 'you received',
      'has been credited', 'was credited', 'inflow', 
      'incoming', 'received from', 'credit'
    ];
    for (var keyword in creditPatterns) {
      if (lowerMessage.contains(keyword)) {
        return 'CREDIT';
      }
    }
    
    // Explicit Debit keywords
    final debitPatterns = [
      'debit alert', 'debit:', 'debited', 'you sent',
      'has been debited', 'was debited', 'outflow',
      'outgoing', 'sent to', 'transfer', 'purchase',
      'payment', 'withdrawal', 'atm', 'pos', 'ussd', 'debit'
    ];
    for (var keyword in debitPatterns) {
      if (lowerMessage.contains(keyword)) {
        return 'DEBIT';
      }
    }
    
    // Check for Txn: Debit (UBA style)
    if (RegExp(r'txn[:\s]*debit', caseSensitive: false).hasMatch(message)) {
      return 'DEBIT';
    }
    if (RegExp(r'txn[:\s]*credit', caseSensitive: false).hasMatch(message)) {
      return 'CREDIT';
    }
    
    // Default to debit if unclear
    return 'DEBIT';
  }
  
  /// Extract merchant/remark from message - Enhanced for Nigerian banks
  static String _extractMerchant(String message) {
    // Bank-specific patterns (order matters - most specific first)
    final patterns = [
      // Moniepoint: Sender: [Name]
      RegExp(r'(?:sender|from)[:\s]*([A-Za-z][A-Za-z\s]+?)(?:\s+Bank|\s+Date|\s+Bal|$)', caseSensitive: false),
      // Kuda: from [Name] to your account
      RegExp(r'from\s+([A-Za-z][A-Za-z\s]+?)\s+to\s+your', caseSensitive: false),
      // PalmPay: from [Phone] (extract phone as identifier)
      RegExp(r'from\s+(0\d{10}|234\d{10})', caseSensitive: false),
      // OPay: From: [Phone/Name]
      RegExp(r'From[:\s]+([^\s]+(?:\s+[A-Za-z]+)?)', caseSensitive: false),
      // GTBank/UBA/Zenith: Desc: USSD/TRF TO... or Des: ATM...
      RegExp(r'(?:desc|des|narration|details)[:\s]*([^\n.]+?)(?:\s+Date|\s+Bal|$)', caseSensitive: false),
      // Beneficiary pattern
      RegExp(r'(?:beneficiary|recipient)[:\s]*([^\n.]+)', caseSensitive: false),
      // Merchant name
      RegExp(r'(?:merchant)[:\s]*([^\n.]+)', caseSensitive: false),
      // At location pattern (at Shoprite)
      RegExp(r'\bat\s+([A-Z][a-zA-Z\s]+)', caseSensitive: true),
      // To patterns
      RegExp(r'(?:sent\s+)?to[:\s]*([^\n.]+?)(?:\s+Date|\s+Bal|$)', caseSensitive: false),
      // Via pattern
      RegExp(r'(?:via)[:\s]*([^\n.]+?)(?:\s+Date|\s+Bal|$)', caseSensitive: false),
      // Transfer to pattern
      RegExp(r'transfer\s+to\s+([^\n.]+?)(?:\s+Date|\s+Bal|$)', caseSensitive: false),
      // Ref pattern
      RegExp(r'(?:ref|reference)[:\s]*([^\n.]+)', caseSensitive: false),
    ];
    
    for (var pattern in patterns) {
      final match = pattern.firstMatch(message);
      if (match != null) {
        String merchant = match.group(1)!.trim();
        // Clean up common noise
        merchant = _cleanMerchant(merchant);
        // Skip if result is too short or too long
        if (merchant.length >= 2 && merchant.length <= 60) {
          return merchant;
        }
      }
    }
    
    return 'Unknown';
  }
  
  /// Clean up extracted merchant name
  static String _cleanMerchant(String merchant) {
    return merchant
        .replaceAll(RegExp(r'^[\s\-:]+'), '')  // Leading noise
        .replaceAll(RegExp(r'[\s\-:]+$'), '')  // Trailing noise
        .replaceAll(RegExp(r'\s+'), ' ')       // Multiple spaces
        .replaceAll(RegExp(r'Date$', caseSensitive: false), '')
        .replaceAll(RegExp(r'Bal$', caseSensitive: false), '')
        .replaceAll(RegExp(r'Avail$', caseSensitive: false), '')
        .replaceAll(RegExp(r'Time$', caseSensitive: false), '')
        .trim();
  }
}
