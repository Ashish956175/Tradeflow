import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:tradeflow_app/services/api_client.dart';
import 'package:tradeflow_app/services/tradeflow_api_service.dart';

void main() {
  group('ApiClient & TradeFlowApiService', () {
    test('login parses AuthSession without sending organization header',
        () async {
      late http.Request captured;
      final mockHttp = MockClient((request) async {
        captured = request;
        return http.Response(
          jsonEncode({
            'id': 1,
            'fullName': 'Test Buyer',
            'email': 'buyer@example.com',
            'role': 'BUYER',
            'tokenType': 'Bearer',
            'accessToken': 'jwt-token',
          }),
          200,
        );
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp);
      final service = TradeFlowApiService(client);

      final session = await service.login(
        email: 'buyer@example.com',
        password: 'StrongPassword123!',
      );

      expect(captured.url.path, '/api/v1/auth/login');
      expect(captured.headers.containsKey('X-Organization-Id'), isFalse);
      expect(session.userId, 1);
      expect(session.accessToken, 'jwt-token');
      expect(session.role, 'BUYER');
    });

    test('getInventorySummary attaches Bearer token and X-Organization-Id',
        () async {
      late http.Request captured;
      final mockHttp = MockClient((request) async {
        captured = request;
        return http.Response(
          jsonEncode({
            'totalProducts': 3,
            'totalInventoryUnits': 150,
            'totalReservedUnits': 30,
            'totalAvailableUnits': 120,
            'lowStockProducts': 1,
            'outOfStockProducts': 0,
            'healthyStockProducts': 2,
            'totalInventoryValue': 4500.5,
          }),
          200,
        );
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp)
            ..accessToken = 'jwt-token'
            ..activeOrganizationId = 42;
      final service = TradeFlowApiService(client);

      final summary = await service.getInventorySummary();

      expect(captured.headers['Authorization'], 'Bearer jwt-token');
      expect(captured.headers['X-Organization-Id'], '42');
      expect(summary.totalAvailableUnits, 120);
      expect(summary.totalInventoryValue, 4500.5);
    });

    test('parses backend ApiError validation errors into ApiException',
        () async {
      final mockHttp = MockClient((request) async {
        return http.Response(
          jsonEncode({
            'status': 400,
            'error': 'Bad Request',
            'message': 'Request validation failed',
            'path': '/api/v1/auth/login',
            'validationErrors': {'email': 'must be a well-formed email address'},
          }),
          400,
        );
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp);

      expect(
        () => client.post('/api/v1/auth/login', body: {'email': 'bad'}),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', 400)
              .having((e) => e.message, 'message', 'Request validation failed')
              .having((e) => e.validationErrors['email'], 'email error', isNotNull),
        ),
      );
    });

    test('createPayment and requestRefund call finance endpoints correctly',
        () async {
      final requests = <http.Request>[];
      final mockHttp = MockClient((request) async {
        requests.add(request);
        if (request.url.path == '/api/v1/payments') {
          return http.Response(
            jsonEncode({
              'id': 77,
              'purchaseOrderId': 501,
              'amount': 250.0,
              'status': 'COMPLETED',
              'paymentMethod': 'CARD',
              'transactionReference': 'TXN-77',
              'createdAt': '2026-12-10T12:00:00Z',
            }),
            200,
          );
        }
        return http.Response(
          jsonEncode({
            'id': 12,
            'paymentId': 77,
            'amount': 50.0,
            'reason': 'Damaged cartons',
            'status': 'PENDING',
            'failureReason': null,
          }),
          200,
        );
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp)
            ..accessToken = 'jwt-token'
            ..activeOrganizationId = 10;
      final service = TradeFlowApiService(client);

      final payment = await service.createPayment(
        purchaseOrderId: 501,
        paymentMethod: 'CARD',
      );
      final refund = await service.requestRefund(
        paymentId: 77,
        amount: 50.0,
        reason: 'Damaged cartons',
      );

      expect(payment.id, 77);
      expect(payment.status, 'COMPLETED');
      expect(refund.id, 12);
      expect(requests[0].method, 'POST');
      expect(jsonDecode(requests[0].body), {
        'purchaseOrderId': 501,
        'paymentMethod': 'CARD',
      });
      expect(requests[1].url.path, '/api/v1/refunds');
      expect(jsonDecode(requests[1].body), {
        'paymentId': 77,
        'amount': 50.0,
        'reason': 'Damaged cartons',
      });
    });

    test('updateShipmentStatus sends PATCH with status query parameter',
        () async {
      late http.Request captured;
      final mockHttp = MockClient((request) async {
        captured = request;
        return http.Response(
          jsonEncode({
            'id': 88,
            'trackingNumber': 'TRK-88',
            'carrierName': 'BlueDart',
            'deliveryAddress': 'Warehouse A',
            'status': 'IN_TRANSIT',
            'estimatedDeliveryDate': '2026-12-14',
            'actualDeliveryDate': null,
          }),
          200,
        );
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp)
            ..accessToken = 'jwt-token'
            ..activeOrganizationId = 10;
      final service = TradeFlowApiService(client);

      final shipment = await service.updateShipmentStatus(
        shipmentId: 88,
        status: 'IN_TRANSIT',
      );

      expect(captured.method, 'PATCH');
      expect(captured.url.path, '/api/v1/shipments/88/status');
      expect(captured.url.queryParameters['status'], 'IN_TRANSIT');
      expect(shipment.status, 'IN_TRANSIT');
    });

    test('inviteMember and updateOrganizationCapability send expected payloads',
        () async {
      final requests = <http.Request>[];
      final mockHttp = MockClient((request) async {
        requests.add(request);
        if (request.url.path == '/api/v1/memberships/invite') {
          return http.Response(
            jsonEncode({
              'membershipId': 99,
              'organizationId': 10,
              'organizationName': 'Acme Procurement',
              'userId': 22,
              'userName': 'Alex',
              'userEmail': 'alex@example.com',
              'membershipRole': 'MANAGER',
              'status': 'INVITED',
              'capabilities': ['BUYER'],
            }),
            200,
          );
        }
        return http.Response('{}', 200);
      });

      final client =
          ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp)
            ..accessToken = 'jwt-token'
            ..activeOrganizationId = 10;
      final service = TradeFlowApiService(client);

      final membership = await service.inviteMember(
        email: 'alex@example.com',
        membershipRole: 'MANAGER',
        capabilities: const ['BUYER'],
      );
      await service.updateOrganizationCapability(
        organizationId: 10,
        capability: 'SUPPLIER',
        action: 'ENABLE',
        reason: 'Enable supplier workflows',
      );

      expect(membership.membershipId, 99);
      expect(requests[0].method, 'POST');
      expect(requests[1].method, 'PATCH');
      expect(requests[1].url.path, '/api/v1/organizations/10/capabilities');
      expect(jsonDecode(requests[1].body), {
        'capability': 'SUPPLIER',
        'action': 'ENABLE',
        'reason': 'Enable supplier workflows',
      });
    });
  });
}
