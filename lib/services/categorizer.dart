import '../data/transaction_model.dart';

/// Auto-categorization service based on merchant/remark keywords
class Categorizer {
  
  /// Keyword mappings for each category
  static const Map<String, List<String>> _categoryKeywords = {
    'Food': [
      'chicken', 'rest', 'restaurant', 'food', 'eatery', 'kitchen', 
      'grill', 'pizza', 'burger', 'suya', 'cafe', 'bakery', 'shawarma',
      'jollof', 'amala', 'buka', 'canteen', 'meal', 'lunch', 'dinner',
      'breakfast', 'snack', 'dominos', 'kfc', 'coldstone'
    ],
    'Transport': [
      'uber', 'bolt', 'fuel', 'oil', 'petrol', 'diesel', 'taxi',
      'transport', 'bus', 'tricycle', 'keke', 'okada', 'ride',
      'indriver', 'gokada', 'oride', 'lagride', 'fare'
    ],
    'Bills & Utilities': [
      'airtime', 'topup', 'mtn', 'airtel', 'glo', '9mobile', 'data',
      'dstv', 'gotv', 'startimes', 'nepa', 'phcn', 'electric',
      'power', 'light', 'water', 'waste', 'internet', 'wifi',
      'cable', 'subscription', 'renewal'
    ],
    'Shopping': [
      'shop', 'store', 'mall', 'market', 'supermarket', 'spar',
      'shoprite', 'justrite', 'hubmart', 'ebeano', 'amazon',
      'jumia', 'konga', 'payporte', 'clothes', 'fashion',
      'electronics', 'phone', 'laptop'
    ],
    'Health': [
      'pharmacy', 'hospital', 'clinic', 'medical', 'drug', 'medicine',
      'doctor', 'health', 'lab', 'test', 'medplus', 'healthplus'
    ],
    'Entertainment': [
      'cinema', 'movie', 'netflix', 'spotify', 'game', 'club',
      'lounge', 'bar', 'event', 'ticket', 'concert', 'show'
    ],
    'Transfer': [
      'transfer', 'sent to', 'trf', 'nip'
    ],
  };
  
  /// Categorize a transaction based on its merchant/remark
  static String categorize(String merchant) {
    final lowerMerchant = merchant.toLowerCase();
    
    for (var entry in _categoryKeywords.entries) {
      for (var keyword in entry.value) {
        if (lowerMerchant.contains(keyword)) {
          return entry.key;
        }
      }
    }
    
    return 'Uncategorized';
  }
  
  /// Apply categorization to a transaction
  static Transaction categorizeTransaction(Transaction transaction) {
    final category = categorize(transaction.merchant);
    return transaction.copyWith(category: category);
  }
  
  /// Get all available categories
  static List<String> getAllCategories() {
    return [..._categoryKeywords.keys, 'Uncategorized'];
  }
}
