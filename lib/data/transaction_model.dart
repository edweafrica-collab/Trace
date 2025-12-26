/// Transaction model for SpendSense
class Transaction {
  final int? id;
  final double amount;
  final String type; // "DEBIT" or "CREDIT"
  final String merchant;
  final String category;
  final int timestamp;

  Transaction({
    this.id,
    required this.amount,
    required this.type,
    required this.merchant,
    required this.category,
    required this.timestamp,
  });

  /// Convert Transaction to Map for database storage
  Map<String, dynamic> toMap() {
    return {
      'id': id,
      'amount': amount,
      'type': type,
      'merchant': merchant,
      'category': category,
      'timestamp': timestamp,
    };
  }

  /// Create Transaction from database Map
  factory Transaction.fromMap(Map<String, dynamic> map) {
    return Transaction(
      id: map['id'] as int?,
      amount: map['amount'] as double,
      type: map['type'] as String,
      merchant: map['merchant'] as String,
      category: map['category'] as String,
      timestamp: map['timestamp'] as int,
    );
  }

  /// Copy with method for immutability
  Transaction copyWith({
    int? id,
    double? amount,
    String? type,
    String? merchant,
    String? category,
    int? timestamp,
  }) {
    return Transaction(
      id: id ?? this.id,
      amount: amount ?? this.amount,
      type: type ?? this.type,
      merchant: merchant ?? this.merchant,
      category: category ?? this.category,
      timestamp: timestamp ?? this.timestamp,
    );
  }
}
