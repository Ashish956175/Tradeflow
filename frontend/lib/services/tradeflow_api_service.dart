import '../models/tradeflow_models.dart';
import 'api_client.dart';

class TradeFlowApiService {
  const TradeFlowApiService(this.client);

  final ApiClient client;

  Future<AuthSession> login({
    required String email,
    required String password,
  }) async {
    final data = await client.post(
      '/api/v1/auth/login',
      body: {'email': email, 'password': password},
    );
    return AuthSession.fromJson(data as Map<String, dynamic>);
  }

  Future<AuthSession> register({
    required String fullName,
    required String email,
    required String password,
    required String role,
  }) async {
    final data = await client.post(
      '/api/v1/auth/register',
      body: {
        'fullName': fullName,
        'email': email,
        'password': password,
        'role': role,
      },
    );
    return AuthSession.fromJson(data as Map<String, dynamic>);
  }

  Future<List<OrganizationSummary>> getMyOrganizations() async {
    final data = await client.get('/api/v1/organizations/my') as List<dynamic>;
    return data
        .map((e) => OrganizationSummary.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<void> onboardOrganization({
    required String name,
    required String businessEmail,
    String? phone,
    String? address,
    required List<String> capabilities,
  }) async {
    await client.post(
      '/api/v1/organizations/onboard',
      body: {
        'name': name,
        'businessEmail': businessEmail,
        if (phone != null && phone.isNotEmpty) 'phone': phone,
        if (address != null && address.isNotEmpty) 'address': address,
        'capabilities': capabilities,
      },
    );
  }

  Future<List<ProductItem>> getProducts({String? keyword}) async {
    final query = <String, String>{'page': '0', 'size': '50'};
    if (keyword != null && keyword.trim().isNotEmpty) {
      query['keyword'] = keyword.trim();
    }
    final data =
        await client.get('/api/v1/products', queryParams: query)
            as Map<String, dynamic>;
    final content = data['content'] as List<dynamic>? ?? const [];
    return content
        .map((e) => ProductItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<ProcurementRequestItem>> getProcurementRequests() async {
    final data = await client.get(
      '/api/v1/procurement-requests',
      includeOrganization: true,
    ) as List<dynamic>;
    return data
        .map((e) => ProcurementRequestItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<QuotationComparison> compareQuotations(int procurementRequestId) async {
    final data = await client.get(
      '/api/v1/quotations/procurement-request/$procurementRequestId/compare',
    );
    return QuotationComparison.fromJson(data as Map<String, dynamic>);
  }

  Future<QuotationAnalysis> analyzeQuotations(int procurementRequestId) async {
    final data = await client.post(
      '/api/v1/ai/quotations/procurement-request/$procurementRequestId/analyze',
    );
    return QuotationAnalysis.fromJson(data as Map<String, dynamic>);
  }

  Future<List<PurchaseOrderItem>> getOrganizationOrders({
    String? status,
  }) async {
    final query = <String, String>{};
    if (status != null && status.isNotEmpty) {
      query['status'] = status;
    }
    final data = await client.get(
      '/api/v1/orders/my',
      queryParams: query,
      includeOrganization: true,
    ) as List<dynamic>;
    return data
        .map((e) => PurchaseOrderItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<OrganizationInventorySummary> getInventorySummary() async {
    final data = await client.get(
      '/api/v1/organization-inventory/summary',
      includeOrganization: true,
    );
    return OrganizationInventorySummary.fromJson(data as Map<String, dynamic>);
  }

  Future<List<OrganizationInventoryItem>> getInventoryItems({
    String? keyword,
  }) async {
    final query = <String, String>{'page': '0', 'size': '50'};
    if (keyword != null && keyword.trim().isNotEmpty) {
      query['keyword'] = keyword.trim();
    }
    final data = await client.get(
      '/api/v1/organization-inventory',
      queryParams: query,
      includeOrganization: true,
    ) as Map<String, dynamic>;
    final content = data['content'] as List<dynamic>? ?? const [];
    return content
        .map(
          (e) => OrganizationInventoryItem.fromJson(e as Map<String, dynamic>),
        )
        .toList();
  }

  Future<OrganizationInventoryItem> stockIn({
    required int productId,
    required int quantity,
    required double unitCost,
    required String reason,
  }) async {
    final data = await client.post(
      '/api/v1/organization-inventory/stock-in',
      includeOrganization: true,
      body: {
        'productId': productId,
        'quantity': quantity,
        'unitCost': unitCost,
        'reason': reason,
      },
    );
    return OrganizationInventoryItem.fromJson(data as Map<String, dynamic>);
  }

  Future<CopilotAnswer> askCopilot(String question) async {
    final data = await client.post(
      '/api/v1/ai/copilot/ask',
      includeOrganization: true,
      body: {'question': question},
    );
    return CopilotAnswer.fromJson(data as Map<String, dynamic>);
  }
}
