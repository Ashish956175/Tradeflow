class AuthSession {
  const AuthSession({
    required this.userId,
    required this.fullName,
    required this.email,
    required this.role,
    required this.tokenType,
    required this.accessToken,
  });

  final int userId;
  final String fullName;
  final String email;
  final String role;
  final String tokenType;
  final String accessToken;

  factory AuthSession.fromJson(Map<String, dynamic> json) {
    return AuthSession(
      userId: (json['userId'] as num).toInt(),
      fullName: json['fullName'] as String? ?? '',
      email: json['email'] as String? ?? '',
      role: json['role'] as String? ?? '',
      tokenType: json['tokenType'] as String? ?? 'Bearer',
      accessToken: json['accessToken'] as String,
    );
  }
}

class OrganizationSummary {
  const OrganizationSummary({
    required this.organizationId,
    required this.name,
    required this.businessEmail,
    required this.membershipRole,
    required this.membershipStatus,
    required this.organizationCapabilities,
    required this.memberCapabilities,
  });

  final int organizationId;
  final String name;
  final String businessEmail;
  final String membershipRole;
  final String membershipStatus;
  final List<String> organizationCapabilities;
  final List<String> memberCapabilities;

  bool get hasBuyerCapability => memberCapabilities.contains('BUYER');
  bool get hasSupplierCapability => memberCapabilities.contains('SUPPLIER');

  factory OrganizationSummary.fromJson(Map<String, dynamic> json) {
    return OrganizationSummary(
      organizationId: (json['organizationId'] as num).toInt(),
      name: json['name'] as String? ?? '',
      businessEmail: json['businessEmail'] as String? ?? '',
      membershipRole: json['membershipRole'] as String? ?? '',
      membershipStatus: json['membershipStatus'] as String? ?? '',
      organizationCapabilities:
          (json['organizationCapabilities'] as List<dynamic>? ?? const [])
              .map((e) => e.toString())
              .toList(),
      memberCapabilities:
          (json['memberCapabilities'] as List<dynamic>? ?? const [])
              .map((e) => e.toString())
              .toList(),
    );
  }
}

class ProductItem {
  const ProductItem({
    required this.id,
    required this.name,
    required this.description,
    required this.sku,
    required this.unitPrice,
    required this.availableQuantity,
    required this.lowStockThreshold,
    required this.unit,
  });

  final int id;
  final String name;
  final String? description;
  final String sku;
  final double unitPrice;
  final int availableQuantity;
  final int lowStockThreshold;
  final String unit;

  factory ProductItem.fromJson(Map<String, dynamic> json) {
    return ProductItem(
      id: (json['id'] as num).toInt(),
      name: json['name'] as String? ?? '',
      description: json['description'] as String?,
      sku: json['sku'] as String? ?? '',
      unitPrice: (json['unitPrice'] as num? ?? 0).toDouble(),
      availableQuantity: (json['availableQuantity'] as num? ?? 0).toInt(),
      lowStockThreshold: (json['lowStockThreshold'] as num? ?? 10).toInt(),
      unit: json['unit'] as String? ?? '',
    );
  }
}

class ProcurementRequestItem {
  const ProcurementRequestItem({
    required this.id,
    required this.productName,
    required this.requestedQuantity,
    required this.targetUnitPrice,
    required this.deliveryAddress,
    required this.requiredDeliveryDate,
    required this.status,
  });

  final int id;
  final String productName;
  final int requestedQuantity;
  final double? targetUnitPrice;
  final String deliveryAddress;
  final String? requiredDeliveryDate;
  final String status;

  factory ProcurementRequestItem.fromJson(Map<String, dynamic> json) {
    final productJson = json['product'] as Map<String, dynamic>?;
    return ProcurementRequestItem(
      id: (json['id'] as num).toInt(),
      productName: productJson?['name'] as String? ?? 'Product',
      requestedQuantity: (json['requestedQuantity'] as num? ?? 0).toInt(),
      targetUnitPrice: (json['targetUnitPrice'] as num?)?.toDouble(),
      deliveryAddress: json['deliveryAddress'] as String? ?? '',
      requiredDeliveryDate: json['requiredDeliveryDate'] as String?,
      status: json['status'] as String? ?? '',
    );
  }
}

class QuotationComparisonItem {
  const QuotationComparisonItem({
    required this.quotationId,
    required this.supplierId,
    required this.supplierName,
    required this.status,
    required this.offeredUnitPrice,
    required this.offeredQuantity,
    required this.estimatedTotalAmount,
    required this.estimatedDeliveryDate,
    required this.meetsRequestedQuantity,
    required this.meetsRequiredDeliveryDate,
    required this.lowestPrice,
    required this.fastestDelivery,
  });

  final int quotationId;
  final int supplierId;
  final String supplierName;
  final String status;
  final double offeredUnitPrice;
  final int offeredQuantity;
  final double estimatedTotalAmount;
  final String estimatedDeliveryDate;
  final bool meetsRequestedQuantity;
  final bool meetsRequiredDeliveryDate;
  final bool lowestPrice;
  final bool fastestDelivery;

  factory QuotationComparisonItem.fromJson(Map<String, dynamic> json) {
    return QuotationComparisonItem(
      quotationId: (json['quotationId'] as num).toInt(),
      supplierId: (json['supplierId'] as num).toInt(),
      supplierName: json['supplierName'] as String? ?? '',
      status: json['status'] as String? ?? '',
      offeredUnitPrice: (json['offeredUnitPrice'] as num? ?? 0).toDouble(),
      offeredQuantity: (json['offeredQuantity'] as num? ?? 0).toInt(),
      estimatedTotalAmount:
          (json['estimatedTotalAmount'] as num? ?? 0).toDouble(),
      estimatedDeliveryDate: json['estimatedDeliveryDate'] as String? ?? '',
      meetsRequestedQuantity: json['meetsRequestedQuantity'] as bool? ?? false,
      meetsRequiredDeliveryDate:
          json['meetsRequiredDeliveryDate'] as bool? ?? false,
      lowestPrice: json['lowestPrice'] as bool? ?? false,
      fastestDelivery: json['fastestDelivery'] as bool? ?? false,
    );
  }
}

class QuotationComparison {
  const QuotationComparison({
    required this.procurementRequestId,
    required this.productName,
    required this.requestedQuantity,
    required this.totalQuotations,
    required this.quotations,
  });

  final int procurementRequestId;
  final String productName;
  final int requestedQuantity;
  final int totalQuotations;
  final List<QuotationComparisonItem> quotations;

  factory QuotationComparison.fromJson(Map<String, dynamic> json) {
    return QuotationComparison(
      procurementRequestId: (json['procurementRequestId'] as num).toInt(),
      productName: json['productName'] as String? ?? '',
      requestedQuantity: (json['requestedQuantity'] as num? ?? 0).toInt(),
      totalQuotations: (json['totalQuotations'] as num? ?? 0).toInt(),
      quotations: (json['quotations'] as List<dynamic>? ?? const [])
          .map(
            (e) => QuotationComparisonItem.fromJson(e as Map<String, dynamic>),
          )
          .toList(),
    );
  }
}

class QuotationAnalysis {
  const QuotationAnalysis({
    required this.disclaimer,
    required this.verifiedComparison,
    required this.executiveSummary,
    required this.recommendedQuotationId,
    required this.recommendationRationale,
    required this.priceVsDeliveryTradeOffs,
    required this.missingInformationAndRisks,
  });

  final String disclaimer;
  final QuotationComparison verifiedComparison;
  final String executiveSummary;
  final int? recommendedQuotationId;
  final String? recommendationRationale;
  final List<String> priceVsDeliveryTradeOffs;
  final List<String> missingInformationAndRisks;

  factory QuotationAnalysis.fromJson(Map<String, dynamic> json) {
    final insights = json['aiInsights'] as Map<String, dynamic>? ?? const {};
    return QuotationAnalysis(
      disclaimer: json['disclaimer'] as String? ?? '',
      verifiedComparison: QuotationComparison.fromJson(
        json['verifiedComparison'] as Map<String, dynamic>,
      ),
      executiveSummary: insights['executiveSummary'] as String? ?? '',
      recommendedQuotationId:
          (insights['recommendedQuotationId'] as num?)?.toInt(),
      recommendationRationale: insights['recommendationRationale'] as String?,
      priceVsDeliveryTradeOffs:
          (insights['priceVsDeliveryTradeOffs'] as List<dynamic>? ?? const [])
              .map((e) => e.toString())
              .toList(),
      missingInformationAndRisks:
          (insights['missingInformationAndRisks'] as List<dynamic>? ?? const [])
              .map((e) => e.toString())
              .toList(),
    );
  }
}

class PurchaseOrderItem {
  const PurchaseOrderItem({
    required this.id,
    required this.orderNumber,
    required this.agreedUnitPrice,
    required this.orderedQuantity,
    required this.totalAmount,
    required this.expectedDeliveryDate,
    required this.status,
  });

  final int id;
  final String orderNumber;
  final double agreedUnitPrice;
  final int orderedQuantity;
  final double totalAmount;
  final String expectedDeliveryDate;
  final String status;

  factory PurchaseOrderItem.fromJson(Map<String, dynamic> json) {
    return PurchaseOrderItem(
      id: (json['id'] as num).toInt(),
      orderNumber: json['orderNumber'] as String? ?? '',
      agreedUnitPrice: (json['agreedUnitPrice'] as num? ?? 0).toDouble(),
      orderedQuantity: (json['orderedQuantity'] as num? ?? 0).toInt(),
      totalAmount: (json['totalAmount'] as num? ?? 0).toDouble(),
      expectedDeliveryDate: json['expectedDeliveryDate'] as String? ?? '',
      status: json['status'] as String? ?? '',
    );
  }
}

class OrganizationInventorySummary {
  const OrganizationInventorySummary({
    required this.totalProducts,
    required this.totalInventoryUnits,
    required this.totalReservedUnits,
    required this.totalAvailableUnits,
    required this.lowStockProducts,
    required this.outOfStockProducts,
    required this.healthyStockProducts,
    required this.totalInventoryValue,
  });

  final int totalProducts;
  final int totalInventoryUnits;
  final int totalReservedUnits;
  final int totalAvailableUnits;
  final int lowStockProducts;
  final int outOfStockProducts;
  final int healthyStockProducts;
  final double totalInventoryValue;

  factory OrganizationInventorySummary.fromJson(Map<String, dynamic> json) {
    return OrganizationInventorySummary(
      totalProducts: (json['totalProducts'] as num? ?? 0).toInt(),
      totalInventoryUnits: (json['totalInventoryUnits'] as num? ?? 0).toInt(),
      totalReservedUnits: (json['totalReservedUnits'] as num? ?? 0).toInt(),
      totalAvailableUnits: (json['totalAvailableUnits'] as num? ?? 0).toInt(),
      lowStockProducts: (json['lowStockProducts'] as num? ?? 0).toInt(),
      outOfStockProducts: (json['outOfStockProducts'] as num? ?? 0).toInt(),
      healthyStockProducts: (json['healthyStockProducts'] as num? ?? 0).toInt(),
      totalInventoryValue:
          (json['totalInventoryValue'] as num? ?? 0).toDouble(),
    );
  }
}

class OrganizationInventoryItem {
  const OrganizationInventoryItem({
    required this.id,
    required this.productId,
    required this.productName,
    required this.productSku,
    required this.unit,
    required this.onHandQuantity,
    required this.reservedQuantity,
    required this.availableQuantity,
    required this.lowStockThreshold,
    required this.averageUnitCost,
    required this.totalValue,
  });

  final int id;
  final int productId;
  final String productName;
  final String productSku;
  final String unit;
  final int onHandQuantity;
  final int reservedQuantity;
  final int availableQuantity;
  final int lowStockThreshold;
  final double averageUnitCost;
  final double totalValue;

  bool get isOutOfStock => availableQuantity == 0;
  bool get isLowStock =>
      availableQuantity > 0 && availableQuantity <= lowStockThreshold;

  factory OrganizationInventoryItem.fromJson(Map<String, dynamic> json) {
    return OrganizationInventoryItem(
      id: (json['id'] as num).toInt(),
      productId: (json['productId'] as num).toInt(),
      productName: json['productName'] as String? ?? '',
      productSku: json['productSku'] as String? ?? '',
      unit: json['unit'] as String? ?? '',
      onHandQuantity: (json['onHandQuantity'] as num? ?? 0).toInt(),
      reservedQuantity: (json['reservedQuantity'] as num? ?? 0).toInt(),
      availableQuantity: (json['availableQuantity'] as num? ?? 0).toInt(),
      lowStockThreshold: (json['lowStockThreshold'] as num? ?? 10).toInt(),
      averageUnitCost: (json['averageUnitCost'] as num? ?? 0).toDouble(),
      totalValue: (json['totalValue'] as num? ?? 0).toDouble(),
    );
  }
}

class CopilotAnswer {
  const CopilotAnswer({
    required this.organizationId,
    required this.question,
    required this.answer,
    required this.disclaimer,
  });

  final int organizationId;
  final String question;
  final String answer;
  final String disclaimer;

  factory CopilotAnswer.fromJson(Map<String, dynamic> json) {
    return CopilotAnswer(
      organizationId: (json['organizationId'] as num).toInt(),
      question: json['question'] as String? ?? '',
      answer: json['answer'] as String? ?? '',
      disclaimer: json['disclaimer'] as String? ?? '',
    );
  }
}
