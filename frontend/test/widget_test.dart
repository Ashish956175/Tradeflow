import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:tradeflow_app/main.dart';
import 'package:tradeflow_app/models/tradeflow_models.dart';
import 'package:tradeflow_app/services/api_client.dart';
import 'package:tradeflow_app/services/tradeflow_api_service.dart';
import 'package:tradeflow_app/state/session_controller.dart';

void main() {
  testWidgets('renders LoginScreen when unauthenticated and toggles Register', (
    WidgetTester tester,
  ) async {
    final mockClient = MockClient((_) async => http.Response('{}', 200));
    final sessionController = SessionController(
      apiService: TradeFlowApiService(
        ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockClient),
      ),
    );

    await tester.pumpWidget(TradeFlowApp(sessionController: sessionController));

    expect(find.text('TradeFlow'), findsOneWidget);
    expect(find.text('Sign In'), findsWidgets);
    expect(find.text('Full Name'), findsNothing);

    await tester.tap(find.text('Register'));
    await tester.pumpAndSettle();

    expect(find.text('Full Name'), findsOneWidget);
    expect(find.text('Create Account'), findsOneWidget);
  });

  testWidgets('renders DashboardShell with org switcher when authenticated', (
    WidgetTester tester,
  ) async {
    final mockClient = MockClient((request) async {
      if (request.url.path == '/api/v1/organization-inventory/summary') {
        return http.Response(
          jsonEncode({
            'totalProducts': 2,
            'totalInventoryUnits': 100,
            'totalReservedUnits': 10,
            'totalAvailableUnits': 90,
            'lowStockProducts': 0,
            'outOfStockProducts': 0,
            'healthyStockProducts': 2,
            'totalInventoryValue': 1200.0,
          }),
          200,
        );
      }
      if (request.url.path == '/api/v1/organization-inventory') {
        return http.Response(jsonEncode({'content': []}), 200);
      }
      return http.Response('[]', 200);
    });

    final apiClient = ApiClient(
      baseUrl: 'http://localhost:8080',
      httpClient: mockClient,
    )..accessToken = 'jwt-token';
    final sessionController = SessionController(
      apiService: TradeFlowApiService(apiClient),
    )
      ..session = const AuthSession(
        userId: 1,
        fullName: 'Buyer User',
        email: 'buyer@example.com',
        role: 'BUYER',
        tokenType: 'Bearer',
        accessToken: 'jwt-token',
      )
      ..organizations = const [
        OrganizationSummary(
          organizationId: 10,
          name: 'Acme Procurement',
          businessEmail: 'acme@example.com',
          membershipRole: 'OWNER',
          membershipStatus: 'ACTIVE',
          organizationCapabilities: ['BUYER'],
          memberCapabilities: ['BUYER'],
        ),
      ];
    sessionController.selectOrganization(sessionController.organizations.first);

    await tester.pumpWidget(TradeFlowApp(sessionController: sessionController));
    await tester.pumpAndSettle();

    expect(find.text('Acme Procurement (OWNER)'), findsOneWidget);
    expect(find.text('90'), findsOneWidget);
    expect(find.text('Available Units'), findsOneWidget);
  });
}
