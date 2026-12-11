import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:tradeflow_app/main.dart';
import 'package:tradeflow_app/models/tradeflow_models.dart';
import 'package:tradeflow_app/services/api_client.dart';
import 'package:tradeflow_app/services/tradeflow_api_service.dart';
import 'package:tradeflow_app/state/session_controller.dart';

SessionController _buildAuthenticatedSession(MockClient mockClient) {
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
  return sessionController;
}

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

  testWidgets(
      'renders DashboardShell with org switcher and navigates across workflow tabs',
      (WidgetTester tester) async {
    final mockClient = MockClient((request) async {
      switch (request.url.path) {
        case '/api/v1/organization-inventory/summary':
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
        case '/api/v1/organization-inventory':
        case '/api/v1/organization-inventory/transactions':
          return http.Response(jsonEncode({'content': []}), 200);
        case '/api/v1/orders/my':
          return http.Response(
            jsonEncode([
              {
                'id': 501,
                'orderNumber': 'PO-501',
                'agreedUnitPrice': 25.0,
                'orderedQuantity': 4,
                'totalAmount': 100.0,
                'expectedDeliveryDate': '2026-12-20',
                'status': 'CREATED',
              },
            ]),
            200,
          );
        case '/api/v1/payments/my':
          return http.Response(
            jsonEncode([
              {
                'id': 901,
                'purchaseOrderId': 501,
                'amount': 100.0,
                'status': 'COMPLETED',
                'paymentMethod': 'BANK_TRANSFER',
                'transactionReference': 'TXN-901',
                'createdAt': '2026-12-10T10:00:00Z',
              },
            ]),
            200,
          );
        case '/api/v1/shipments/my':
          return http.Response('[]', 200);
        case '/api/v1/memberships/my':
        case '/api/v1/memberships/organization/10':
        case '/api/v1/suppliers/organization/10':
        case '/api/v1/relationships/buyer/10':
          return http.Response('[]', 200);
        default:
          return http.Response('[]', 200);
      }
    });

    final sessionController = _buildAuthenticatedSession(mockClient);

    await tester.pumpWidget(TradeFlowApp(sessionController: sessionController));
    await tester.pumpAndSettle();

    expect(find.text('Acme Procurement (OWNER)'), findsOneWidget);
    expect(find.text('90'), findsOneWidget);
    expect(find.text('Available Units'), findsOneWidget);

    await tester.tap(find.text('Orders'));
    await tester.pumpAndSettle();
    expect(find.text('Purchase Orders'), findsOneWidget);
    expect(find.text('PO-501'), findsOneWidget);
    expect(find.text('Confirm'), findsOneWidget);
    expect(find.text('Pay'), findsOneWidget);

    await tester.tap(find.text('Finance'));
    await tester.pumpAndSettle();
    expect(find.text('Finance & Logistics'), findsOneWidget);
    expect(find.text('Payment #901 • PO #501'), findsOneWidget);
    expect(find.text('Request Refund'), findsOneWidget);

    await tester.tap(find.text('Org'));
    await tester.pumpAndSettle();
    expect(find.text('Organization Capabilities'), findsOneWidget);
    expect(find.text('Invite'), findsOneWidget);
  });
}
