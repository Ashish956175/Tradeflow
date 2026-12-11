import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:tradeflow_app/services/api_client.dart';
import 'package:tradeflow_app/services/tradeflow_api_service.dart';

void main() {
  group('ApiClient & TradeFlowApiService', () {
    test('login parses AuthSession without sending organization header', () async {
      late http.Request captured;
      final mockHttp = MockClient((request) async {
        captured = request;
        return http.Response(
          jsonEncode({
            'userId': 1,
            'fullName': 'Test Buyer',
            'email': 'buyer@example.com',
            'role': 'BUYER',
            'tokenType': 'Bearer',
            'accessToken': 'jwt-token',
          }),
          200,
        );
      });

      final client = ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp);
      final service = TradeFlowApiService(client);

      final session = await service.login(
        email: 'buyer@example.com',
        password: 'StrongPassword123!',
      );

      expect(captured.url.path, '/api/v1/auth/login');
      expect(captured.headers.containsKey('X-Organization-Id'), isFalse);
      expect(session.accessToken, 'jwt-token');
      expect(session.role, 'BUYER');
    });

    test('getInventorySummary attaches Bearer token and X-Organization-Id', () async {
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

      final client = ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp)
        ..accessToken = 'jwt-token'
        ..activeOrganizationId = 42;
      final service = TradeFlowApiService(client);

      final summary = await service.getInventorySummary();

      expect(captured.headers['Authorization'], 'Bearer jwt-token');
      expect(captured.headers['X-Organization-Id'], '42');
      expect(summary.totalAvailableUnits, 120);
      expect(summary.totalInventoryValue, 4500.5);
    });

    test('parses backend ApiError validation errors into ApiException', () async {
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

      final client = ApiClient(baseUrl: 'http://localhost:8080', httpClient: mockHttp);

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
  });
}
