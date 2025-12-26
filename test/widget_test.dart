// This is a basic Flutter widget test.

import 'package:flutter_test/flutter_test.dart';
import 'package:spendsense/main.dart';

void main() {
  testWidgets('App smoke test', (WidgetTester tester) async {
    // Build our app and trigger a frame.
    await tester.pumpWidget(const TraceApp());

    // Verify that the app starts with Trace text.
    expect(find.text('Trace'), findsOneWidget);
  });
}
