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

  Future<ProductItem> createProduct({
    required String name,
    String? description,
    required String sku,
    required double unitPrice,
    required int availableQuantity,
    required String unit,
    int lowStockThreshold = 10,
  }) async {
    final data = await client.post(
      '/api/v1/products',
      body: {
        'name': name,
        if (description != null && description.isNotEmpty)
          'description': description,
        'sku': sku,
        'unitPrice': unitPrice,
        'availableQuantity': availableQuantity,
        'unit': unit,
        'lowStockThreshold': lowStockThreshold,
      },
    );
    return ProductItem.fromJson(data as Map<String, dynamic>);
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

  Future<ProcurementRequestItem> createProcurementRequest({
    required int productId,
    required int requestedQuantity,
    double? targetUnitPrice,
    required String deliveryAddress,
    String? requiredDeliveryDate,
  }) async {
    final data = await client.post(
      '/api/v1/procurement-requests',
      includeOrganization: true,
      body: {
        'productId': productId,
        'requestedQuantity': requestedQuantity,
        'targetUnitPrice': ?targetUnitPrice,
        'deliveryAddress': deliveryAddress,
        if (requiredDeliveryDate != null && requiredDeliveryDate.isNotEmpty)
          'requiredDeliveryDate': requiredDeliveryDate,
      },
    );
    return ProcurementRequestItem.fromJson(data as Map<String, dynamic>);
  }

  Future<void> submitQuotation({
    required int procurementRequestId,
    required int supplierId,
    required double offeredUnitPrice,
    required int offeredQuantity,
    required String estimatedDeliveryDate,
  }) async {
    await client.post(
      '/api/v1/quotations',
      includeOrganization: true,
      body: {
        'procurementRequestId': procurementRequestId,
        'supplierId': supplierId,
        'offeredUnitPrice': offeredUnitPrice,
        'offeredQuantity': offeredQuantity,
        'estimatedDeliveryDate': estimatedDeliveryDate,
      },
    );
  }

  Future<QuotationComparison> compareQuotations(int procurementRequestId) async {
    final data = await client.get(
      '/api/v1/quotations/procurement-request/$procurementRequestId/compare',
    );
    return QuotationComparison.fromJson(data as Map<String, dynamic>);
  }

  Future<void> acceptQuotation(int quotationId) async {
    await client.patch('/api/v1/quotations/$quotationId/accept');
  }

  Future<void> rejectQuotation(int quotationId) async {
    await client.patch('/api/v1/quotations/$quotationId/reject');
  }

  Future<QuotationAnalysis> analyzeQuotations(int procurementRequestId) async {
    final data = await client.post(
      '/api/v1/ai/quotations/procurement-request/$procurementRequestId/analyze',
    );
    return QuotationAnalysis.fromJson(data as Map<String, dynamic>);
  }

  Future<PurchaseOrderItem> createOrderFromQuotation(
    int quotationId, {
    String? deliveryAddress,
  }) async {
    final query = <String, String>{};
    if (deliveryAddress != null && deliveryAddress.trim().isNotEmpty) {
      query['deliveryAddress'] = deliveryAddress.trim();
    }
    final data = await client.post(
      '/api/v1/orders/quotation/$quotationId',
      queryParams: query,
    );
    return PurchaseOrderItem.fromJson(data as Map<String, dynamic>);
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

  Future<PurchaseOrderItem> confirmOrder(int orderId) async {
    final data = await client.patch('/api/v1/orders/$orderId/confirm');
    return PurchaseOrderItem.fromJson(data as Map<String, dynamic>);
  }

  Future<PurchaseOrderItem> shipOrder(int orderId) async {
    final data = await client.patch('/api/v1/orders/$orderId/ship');
    return PurchaseOrderItem.fromJson(data as Map<String, dynamic>);
  }

  Future<PurchaseOrderItem> deliverOrder(int orderId) async {
    final data = await client.patch('/api/v1/orders/$orderId/deliver');
    return PurchaseOrderItem.fromJson(data as Map<String, dynamic>);
  }

  Future<PurchaseOrderItem> cancelOrder(int orderId) async {
    final data = await client.patch('/api/v1/orders/$orderId/cancel');
    return PurchaseOrderItem.fromJson(data as Map<String, dynamic>);
  }

  Future<PaymentItem> createPayment({
    required int purchaseOrderId,
    required String paymentMethod,
  }) async {
    final data = await client.post(
      '/api/v1/payments',
      body: {
        'purchaseOrderId': purchaseOrderId,
        'paymentMethod': paymentMethod,
      },
    );
    return PaymentItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<PaymentItem>> getOrganizationPayments({String? status}) async {
    final query = <String, String>{};
    if (status != null && status.isNotEmpty) {
      query['status'] = status;
    }
    final data = await client.get(
      '/api/v1/payments/my',
      queryParams: query,
      includeOrganization: true,
    ) as List<dynamic>;
    return data
        .map((e) => PaymentItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<RefundItem>> getRefundsByPayment(int paymentId) async {
    final data = await client.get('/api/v1/refunds/payment/$paymentId')
        as List<dynamic>;
    return data
        .map((e) => RefundItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<RefundItem> requestRefund({
    required int paymentId,
    required double amount,
    required String reason,
  }) async {
    final data = await client.post(
      '/api/v1/refunds',
      body: {
        'paymentId': paymentId,
        'amount': amount,
        'reason': reason,
      },
    );
    return RefundItem.fromJson(data as Map<String, dynamic>);
  }

  Future<ShipmentItem> createShipment({
    required int purchaseOrderId,
    required String carrierName,
    required String trackingNumber,
    required String deliveryAddress,
    required String estimatedDeliveryDate,
  }) async {
    final data = await client.post(
      '/api/v1/shipments',
      body: {
        'purchaseOrderId': purchaseOrderId,
        'carrierName': carrierName,
        'trackingNumber': trackingNumber,
        'deliveryAddress': deliveryAddress,
        'estimatedDeliveryDate': estimatedDeliveryDate,
      },
    );
    return ShipmentItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<ShipmentItem>> getOrganizationShipments({String? status}) async {
    final query = <String, String>{};
    if (status != null && status.isNotEmpty) {
      query['status'] = status;
    }
    final data = await client.get(
      '/api/v1/shipments/my',
      queryParams: query,
      includeOrganization: true,
    ) as List<dynamic>;
    return data
        .map((e) => ShipmentItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<ShipmentItem> updateShipmentStatus({
    required int shipmentId,
    required String status,
  }) async {
    final data = await client.patch(
      '/api/v1/shipments/$shipmentId/status',
      queryParams: {'status': status},
    );
    return ShipmentItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<SupplierItem>> getOrganizationSuppliers(int organizationId) async {
    final data = await client.get('/api/v1/suppliers/organization/$organizationId')
        as List<dynamic>;
    return data
        .map((e) => SupplierItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<SupplierItem> createSupplier({
    required String name,
    required String email,
    String? phone,
    String? address,
  }) async {
    final data = await client.post(
      '/api/v1/suppliers',
      includeOrganization: true,
      body: {
        'name': name,
        'email': email,
        if (phone != null && phone.isNotEmpty) 'phone': phone,
        if (address != null && address.isNotEmpty) 'address': address,
      },
    );
    return SupplierItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<RelationshipItem>> getBuyerRelationships(int orgId) async {
    final data = await client.get('/api/v1/relationships/buyer/$orgId')
        as List<dynamic>;
    return data
        .map((e) => RelationshipItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<RelationshipItem>> getSupplierRelationships(int supplierId) async {
    final data = await client.get('/api/v1/relationships/supplier/$supplierId')
        as List<dynamic>;
    return data
        .map((e) => RelationshipItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<RelationshipItem> createRelationship(int supplierId) async {
    final data = await client.post(
      '/api/v1/relationships',
      includeOrganization: true,
      body: {'supplierId': supplierId},
    );
    return RelationshipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<RelationshipItem> approveRelationship(int relationshipId) async {
    final data = await client.patch('/api/v1/relationships/$relationshipId/approve');
    return RelationshipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<RelationshipItem> rejectRelationship(int relationshipId) async {
    final data = await client.patch('/api/v1/relationships/$relationshipId/reject');
    return RelationshipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<List<MembershipItem>> getMyMemberships() async {
    final data = await client.get('/api/v1/memberships/my') as List<dynamic>;
    return data
        .map((e) => MembershipItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<MembershipItem>> getOrganizationMemberships(int orgId) async {
    final data = await client.get('/api/v1/memberships/organization/$orgId')
        as List<dynamic>;
    return data
        .map((e) => MembershipItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<MembershipItem> inviteMember({
    required String email,
    required String membershipRole,
    required List<String> capabilities,
  }) async {
    final data = await client.post(
      '/api/v1/memberships/invite',
      includeOrganization: true,
      body: {
        'email': email,
        'membershipRole': membershipRole,
        'capabilities': capabilities,
      },
    );
    return MembershipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<MembershipItem> acceptMembershipInvitation(int membershipId) async {
    final data = await client.patch('/api/v1/memberships/$membershipId/accept');
    return MembershipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<MembershipItem> suspendMembership(int membershipId) async {
    final data = await client.patch('/api/v1/memberships/$membershipId/suspend');
    return MembershipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<MembershipItem> activateMembership(int membershipId) async {
    final data = await client.patch('/api/v1/memberships/$membershipId/activate');
    return MembershipItem.fromJson(data as Map<String, dynamic>);
  }

  Future<void> updateOrganizationCapability({
    required int organizationId,
    required String capability,
    required String action,
    String? reason,
  }) async {
    await client.patch(
      '/api/v1/organizations/$organizationId/capabilities',
      body: {
        'capability': capability,
        'action': action,
        if (reason != null && reason.isNotEmpty) 'reason': reason,
      },
    );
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

  Future<List<InventoryTransactionItem>> getInventoryTransactions() async {
    final data = await client.get(
      '/api/v1/organization-inventory/transactions',
      queryParams: {'page': '0', 'size': '30'},
      includeOrganization: true,
    ) as Map<String, dynamic>;
    final content = data['content'] as List<dynamic>? ?? const [];
    return content
        .map((e) => InventoryTransactionItem.fromJson(e as Map<String, dynamic>))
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

  Future<OrganizationInventoryItem> stockOut({
    required int productId,
    required int quantity,
    required String purpose,
    required String reason,
  }) async {
    final data = await client.post(
      '/api/v1/organization-inventory/stock-out',
      includeOrganization: true,
      body: {
        'productId': productId,
        'quantity': quantity,
        'purpose': purpose,
        'reason': reason,
      },
    );
    return OrganizationInventoryItem.fromJson(data as Map<String, dynamic>);
  }

  Future<OrganizationInventoryItem> adjustStock({
    required int productId,
    required int adjustmentQuantity,
    double? unitCost,
    required String reason,
  }) async {
    final data = await client.post(
      '/api/v1/organization-inventory/adjust',
      includeOrganization: true,
      body: {
        'productId': productId,
        'adjustmentQuantity': adjustmentQuantity,
        'unitCost': ?unitCost,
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
