// This is a basic Flutter widget test.

import 'package:flutter_test/flutter_test.dart';
import 'package:spendsense/main.dart';

void main() {
  testWidgets('App smoke test', (WidgetTester tester) async {
    // Build our app and trigger a frame.
    await tester.pumpWidget(const SpendSenseApp());

    // Verify that the app starts with SpendSense text.
    expect(find.text('SpendSense'), findsOneWidget);
  });
}
