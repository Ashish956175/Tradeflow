package com.tradeflow.api.inventory;

import com.tradeflow.api.order.PurchaseOrder;
import com.tradeflow.api.organization.Organization;
import com.tradeflow.api.organization.OrganizationCapability;
import com.tradeflow.api.organization.OrganizationRepository;
import com.tradeflow.api.product.Product;
import com.tradeflow.api.product.ProductRepository;
import com.tradeflow.api.security.MembershipAuthorizationService;
import com.tradeflow.api.user.User;
import com.tradeflow.api.user.UserRole;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class OrganizationInventoryService {

    private static final int COST_SCALE = 4;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Map<String, String> INVENTORY_SORT_PROPERTY_MAP = Map.of(
            "id", "id",
            "onHandQuantity", "onHandQuantity",
            "reservedQuantity", "reservedQuantity",
            "averageUnitCost", "averageUnitCost",
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "productName", "product.name",
            "sku", "product.sku",
            "lowStockThreshold", "product.lowStockThreshold"
    );

    private static final Set<String> ALLOWED_TRANSACTION_SORT_FIELDS = Set.of(
            "id",
            "createdAt",
            "quantity",
            "transactionType",
            "previousOnHand",
            "newOnHand",
            "unitCost",
            "totalCost"
    );

    private final OrganizationInventoryRepository inventoryRepository;
    private final OrganizationInventoryTransactionRepository transactionRepository;
    private final InventorySnapshotRepository snapshotRepository;
    private final OrganizationRepository organizationRepository;
    private final ProductRepository productRepository;
    private final MembershipAuthorizationService authorizationService;

    public OrganizationInventoryService(
            OrganizationInventoryRepository inventoryRepository,
            OrganizationInventoryTransactionRepository transactionRepository,
            InventorySnapshotRepository snapshotRepository,
            OrganizationRepository organizationRepository,
            ProductRepository productRepository,
            MembershipAuthorizationService authorizationService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.snapshotRepository = snapshotRepository;
        this.organizationRepository = organizationRepository;
        this.productRepository = productRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public OrganizationInventoryResponse stockIn(
            Long organizationId,
            OrganizationStockInRequest request,
            String authenticatedEmail
    ) {
        User performedBy = authorizeWrite(authenticatedEmail, organizationId);
        validateQuantity(request.quantity());
        validateUnitCost(request.unitCost());

        OrganizationInventory inventory = getOrCreateInventoryForUpdate(
                organizationId,
                request.productId()
        );

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();

        if (previousOnHand > Integer.MAX_VALUE - request.quantity()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory quantity exceeds the supported limit"
            );
        }

        int newOnHand = previousOnHand + request.quantity();
        BigDecimal incomingUnitCost =
                request.unitCost().setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal newAverageUnitCost = calculateWeightedAverageCost(
                previousOnHand,
                inventory.getAverageUnitCost(),
                request.quantity(),
                incomingUnitCost
        );
        BigDecimal totalCost = incomingUnitCost
                .multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setOnHandQuantity(newOnHand);
        inventory.setAverageUnitCost(newAverageUnitCost);

        OrganizationInventory savedInventory = inventoryRepository.save(inventory);

        recordTransaction(
                savedInventory.getOrganization(),
                savedInventory.getProduct(),
                null,
                performedBy,
                OrganizationInventoryTransactionType.STOCK_IN,
                request.quantity(),
                previousOnHand,
                newOnHand,
                previousReserved,
                previousReserved,
                incomingUnitCost,
                totalCost,
                request.reason().trim()
        );

        return OrganizationInventoryResponse.from(savedInventory);
    }

    @Transactional
    public OrganizationInventoryResponse stockOut(
            Long organizationId,
            OrganizationStockOutRequest request,
            String authenticatedEmail
    ) {
        User performedBy = authorizeWrite(authenticatedEmail, organizationId);
        validateQuantity(request.quantity());

        OrganizationInventory inventory =
                getExistingInventoryForUpdate(organizationId, request.productId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Insufficient available inventory for stock-out"
                        ));

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();
        int availableQuantity = previousOnHand - previousReserved;

        if (availableQuantity < request.quantity()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient available inventory for stock-out"
            );
        }

        int newOnHand = previousOnHand - request.quantity();
        BigDecimal unitCost = inventory.getAverageUnitCost()
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalCost = unitCost
                .multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setOnHandQuantity(newOnHand);
        OrganizationInventory savedInventory = inventoryRepository.save(inventory);

        String formattedReason =
                request.purpose().name() + ": " + request.reason().trim();

        recordTransaction(
                savedInventory.getOrganization(),
                savedInventory.getProduct(),
                null,
                performedBy,
                OrganizationInventoryTransactionType.STOCK_OUT,
                request.quantity(),
                previousOnHand,
                newOnHand,
                previousReserved,
                previousReserved,
                unitCost,
                totalCost,
                formattedReason
        );

        return OrganizationInventoryResponse.from(savedInventory);
    }

    @Transactional
    public OrganizationInventoryResponse adjustStock(
            Long organizationId,
            OrganizationStockAdjustmentRequest request,
            String authenticatedEmail
    ) {
        User performedBy = authorizeWrite(authenticatedEmail, organizationId);

        int adjustmentQuantity = request.adjustmentQuantity();
        if (adjustmentQuantity == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adjustment quantity cannot be zero"
            );
        }

        if (request.unitCost() != null) {
            validateUnitCost(request.unitCost());
        }

        OrganizationInventory inventory;
        if (adjustmentQuantity > 0) {
            inventory = getOrCreateInventoryForUpdate(
                    organizationId,
                    request.productId()
            );
        } else {
            inventory = getExistingInventoryForUpdate(
                    organizationId,
                    request.productId()
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock adjustment cannot reduce inventory below zero"
            ));
        }

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();
        long calculatedOnHand = (long) previousOnHand + adjustmentQuantity;

        if (calculatedOnHand < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock adjustment cannot reduce inventory below zero"
            );
        }

        if (calculatedOnHand < previousReserved) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock adjustment cannot reduce on-hand quantity below reserved quantity"
            );
        }

        if (calculatedOnHand > Integer.MAX_VALUE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory quantity exceeds the supported limit"
            );
        }

        int newOnHand = (int) calculatedOnHand;
        int absoluteQuantity = Math.abs(adjustmentQuantity);

        BigDecimal effectiveUnitCost;
        if (adjustmentQuantity > 0 && request.unitCost() != null) {
            effectiveUnitCost =
                    request.unitCost().setScale(COST_SCALE, RoundingMode.HALF_UP);
            BigDecimal newAverageUnitCost = calculateWeightedAverageCost(
                    previousOnHand,
                    inventory.getAverageUnitCost(),
                    adjustmentQuantity,
                    effectiveUnitCost
            );
            inventory.setAverageUnitCost(newAverageUnitCost);
        } else {
            effectiveUnitCost = inventory.getAverageUnitCost()
                    .setScale(COST_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal totalCost = effectiveUnitCost
                .multiply(BigDecimal.valueOf(absoluteQuantity))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setOnHandQuantity(newOnHand);
        OrganizationInventory savedInventory = inventoryRepository.save(inventory);

        recordTransaction(
                savedInventory.getOrganization(),
                savedInventory.getProduct(),
                null,
                performedBy,
                OrganizationInventoryTransactionType.ADJUSTMENT,
                absoluteQuantity,
                previousOnHand,
                newOnHand,
                previousReserved,
                previousReserved,
                effectiveUnitCost,
                totalCost,
                request.reason().trim()
        );

        return OrganizationInventoryResponse.from(savedInventory);
    }

    @Transactional
    public void reserveForOrder(
            Long supplierOrganizationId,
            Long productId,
            int quantity,
            User performedBy,
            PurchaseOrder purchaseOrder
    ) {
        validateQuantity(quantity);

        OrganizationInventory inventory =
                inventoryRepository.findByOrganizationAndProductForUpdate(
                        supplierOrganizationId,
                        productId
                ).orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient inventory for this order"
                ));

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();
        int availableQuantity = previousOnHand - previousReserved;

        if (availableQuantity < quantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient inventory for this order"
            );
        }

        int newReserved = previousReserved + quantity;
        BigDecimal unitCost = inventory.getAverageUnitCost()
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalCost = unitCost
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setReservedQuantity(newReserved);
        inventoryRepository.save(inventory);

        recordTransaction(
                inventory.getOrganization(),
                inventory.getProduct(),
                purchaseOrder,
                performedBy,
                OrganizationInventoryTransactionType.RESERVED,
                quantity,
                previousOnHand,
                previousOnHand,
                previousReserved,
                newReserved,
                unitCost,
                totalCost,
                "Inventory reserved for purchase order"
        );
    }

    @Transactional
    public void releaseForOrder(
            Long supplierOrganizationId,
            Long productId,
            int quantity,
            User performedBy,
            PurchaseOrder purchaseOrder
    ) {
        validateQuantity(quantity);

        OrganizationInventory inventory =
                inventoryRepository.findByOrganizationAndProductForUpdate(
                        supplierOrganizationId,
                        productId
                ).orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reserved inventory record not found for release"
                ));

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();

        if (previousReserved < quantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Reserved inventory is insufficient for release"
            );
        }

        int newReserved = previousReserved - quantity;
        BigDecimal unitCost = inventory.getAverageUnitCost()
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalCost = unitCost
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setReservedQuantity(newReserved);
        inventoryRepository.save(inventory);

        recordTransaction(
                inventory.getOrganization(),
                inventory.getProduct(),
                purchaseOrder,
                performedBy,
                OrganizationInventoryTransactionType.RELEASED,
                quantity,
                previousOnHand,
                previousOnHand,
                previousReserved,
                newReserved,
                unitCost,
                totalCost,
                "Inventory released after purchase order cancellation"
        );
    }

    @Transactional
    public void recordShipmentForOrder(
            Long supplierOrganizationId,
            Long productId,
            int quantity,
            User performedBy,
            PurchaseOrder purchaseOrder
    ) {
        validateQuantity(quantity);

        OrganizationInventory inventory =
                inventoryRepository.findByOrganizationAndProductForUpdate(
                        supplierOrganizationId,
                        productId
                ).orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reserved inventory record not found for shipment"
                ));

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();

        if (previousReserved < quantity || previousOnHand < quantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient reserved inventory for shipment"
            );
        }

        int newOnHand = previousOnHand - quantity;
        int newReserved = previousReserved - quantity;
        BigDecimal unitCost = inventory.getAverageUnitCost()
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalCost = unitCost
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setOnHandQuantity(newOnHand);
        inventory.setReservedQuantity(newReserved);
        inventoryRepository.save(inventory);

        recordTransaction(
                inventory.getOrganization(),
                inventory.getProduct(),
                purchaseOrder,
                performedBy,
                OrganizationInventoryTransactionType.SHIPPED,
                quantity,
                previousOnHand,
                newOnHand,
                previousReserved,
                newReserved,
                unitCost,
                totalCost,
                "Inventory dispatched for purchase order"
        );
    }

    @Transactional
    public void recordGoodsReceivedForOrder(
            Long buyerOrganizationId,
            Long productId,
            int quantity,
            BigDecimal unitCost,
            User performedBy,
            PurchaseOrder purchaseOrder
    ) {
        validateQuantity(quantity);
        validateUnitCost(unitCost);

        OrganizationInventory inventory =
                getOrCreateInventoryForUpdate(buyerOrganizationId, productId);

        int previousOnHand = inventory.getOnHandQuantity();
        int previousReserved = inventory.getReservedQuantity();

        if (previousOnHand > Integer.MAX_VALUE - quantity) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory quantity exceeds the supported limit"
            );
        }

        int newOnHand = previousOnHand + quantity;
        BigDecimal incomingUnitCost =
                unitCost.setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal newAverageUnitCost = calculateWeightedAverageCost(
                previousOnHand,
                inventory.getAverageUnitCost(),
                quantity,
                incomingUnitCost
        );
        BigDecimal totalCost = incomingUnitCost
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        inventory.setOnHandQuantity(newOnHand);
        inventory.setAverageUnitCost(newAverageUnitCost);
        inventoryRepository.save(inventory);

        recordTransaction(
                inventory.getOrganization(),
                inventory.getProduct(),
                purchaseOrder,
                performedBy,
                OrganizationInventoryTransactionType.GRN_ACCEPTED,
                quantity,
                previousOnHand,
                newOnHand,
                previousReserved,
                previousReserved,
                incomingUnitCost,
                totalCost,
                "Goods received for purchase order " + purchaseOrder.getOrderNumber()
        );
    }

    @Transactional(readOnly = true)
    public Page<OrganizationInventoryResponse> getInventoryItems(
            Long organizationId,
            int page,
            int size,
            String sortBy,
            String direction,
            String keyword,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        Pageable pageable = buildInventoryPageable(page, size, sortBy, direction);

        Specification<OrganizationInventory> specification =
                Specification.<OrganizationInventory>unrestricted()
                        .and(OrganizationInventorySpecification.hasOrganizationId(organizationId))
                        .and(OrganizationInventorySpecification.hasKeyword(keyword));

        return inventoryRepository.findAll(specification, pageable)
                .map(OrganizationInventoryResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationLowStockProductResponse> getLowStockProducts(
            Long organizationId,
            int page,
            int size,
            String sortBy,
            String direction,
            String status,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        Pageable pageable = buildInventoryPageable(page, size, sortBy, direction);

        String normalizedStatus = status == null || status.isBlank()
                ? null
                : status.trim().toUpperCase(Locale.ROOT);

        if (normalizedStatus != null
                && !Set.of("LOW_STOCK", "OUT_OF_STOCK").contains(normalizedStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Status must be 'LOW_STOCK' or 'OUT_OF_STOCK'"
            );
        }

        Specification<OrganizationInventory> specification =
                Specification.<OrganizationInventory>unrestricted()
                        .and(OrganizationInventorySpecification.hasOrganizationId(organizationId))
                        .and(OrganizationInventorySpecification.isLowStock())
                        .and(OrganizationInventorySpecification.hasStockStatus(normalizedStatus));

        return inventoryRepository.findAll(specification, pageable)
                .map(OrganizationLowStockProductResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<OrganizationInventoryTransactionResponse> getTransactionHistory(
            Long organizationId,
            int page,
            int size,
            String sortBy,
            String direction,
            Long productId,
            OrganizationInventoryTransactionType transactionType,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        validatePagination(page, size);

        if (sortBy == null || !ALLOWED_TRANSACTION_SORT_FIELDS.contains(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field. Allowed fields: " + ALLOWED_TRANSACTION_SORT_FIELDS
            );
        }

        Sort.Direction sortDirection = parseSortDirection(direction);

        if (productId != null && productId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product ID must be greater than zero"
            );
        }

        validateDateTimeRange(startDate, endDate);

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );

        Specification<OrganizationInventoryTransaction> specification =
                Specification.<OrganizationInventoryTransaction>unrestricted()
                        .and(OrganizationInventoryTransactionSpecification.hasOrganizationId(organizationId))
                        .and(OrganizationInventoryTransactionSpecification.hasProductId(productId))
                        .and(OrganizationInventoryTransactionSpecification.hasTransactionType(transactionType))
                        .and(OrganizationInventoryTransactionSpecification.hasStartDate(startDate))
                        .and(OrganizationInventoryTransactionSpecification.hasEndDate(endDate));

        return transactionRepository.findAll(specification, pageable)
                .map(OrganizationInventoryTransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public OrganizationInventorySummaryResponse getInventorySummary(
            Long organizationId,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        OrganizationInventorySummaryProjection summary =
                inventoryRepository.getOrganizationInventorySummary(organizationId);

        BigDecimal totalInventoryValue = summary.getTotalInventoryValue() == null
                ? BigDecimal.ZERO.setScale(COST_SCALE, RoundingMode.HALF_UP)
                : summary.getTotalInventoryValue().setScale(COST_SCALE, RoundingMode.HALF_UP);

        return new OrganizationInventorySummaryResponse(
                summary.getTotalProducts(),
                summary.getTotalInventoryUnits(),
                summary.getTotalReservedUnits(),
                summary.getTotalAvailableUnits(),
                summary.getLowStockProducts(),
                summary.getOutOfStockProducts(),
                summary.getHealthyStockProducts(),
                totalInventoryValue
        );
    }

    @Transactional(readOnly = true)
    public OrganizationInventoryValuationResponse getInventoryValuation(
            Long organizationId,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        OrganizationInventoryValuationProjection valuation =
                inventoryRepository.getOrganizationInventoryValuation(organizationId);

        Long totalInventoryUnits = valuation.getTotalInventoryUnits();
        BigDecimal totalInventoryValue = valuation.getTotalInventoryValue() == null
                ? BigDecimal.ZERO.setScale(COST_SCALE, RoundingMode.HALF_UP)
                : valuation.getTotalInventoryValue().setScale(COST_SCALE, RoundingMode.HALF_UP);

        BigDecimal averageUnitValue = totalInventoryUnits == 0L
                ? BigDecimal.ZERO.setScale(COST_SCALE, RoundingMode.HALF_UP)
                : totalInventoryValue.divide(
                        BigDecimal.valueOf(totalInventoryUnits),
                        COST_SCALE,
                        RoundingMode.HALF_UP
                );

        return new OrganizationInventoryValuationResponse(
                valuation.getTotalProducts(),
                totalInventoryUnits,
                totalInventoryValue,
                averageUnitValue
        );
    }

    @Transactional(readOnly = true)
    public OrganizationInventoryMovementAnalyticsResponse getInventoryMovementAnalytics(
            Long organizationId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);
        validateDateTimeRange(startDate, endDate);

        OrganizationInventoryMovementAnalyticsProjection analytics =
                transactionRepository.getOrganizationInventoryMovementAnalytics(
                        organizationId,
                        startDate,
                        endDate
                );

        Long totalStockIn = analytics.getTotalStockIn();
        Long totalGoodsReceived = analytics.getTotalGoodsReceived();
        Long totalStockOut = analytics.getTotalStockOut();
        Long totalShipped = analytics.getTotalShipped();
        Long adjustmentIncrease = analytics.getAdjustmentIncrease();
        Long adjustmentDecrease = analytics.getAdjustmentDecrease();

        Long netInventoryMovement =
                totalStockIn
                        + totalGoodsReceived
                        - totalStockOut
                        - totalShipped
                        + adjustmentIncrease
                        - adjustmentDecrease;

        return new OrganizationInventoryMovementAnalyticsResponse(
                totalStockIn,
                totalGoodsReceived,
                totalStockOut,
                totalShipped,
                adjustmentIncrease,
                adjustmentDecrease,
                netInventoryMovement,
                analytics.getTotalTransactions()
        );
    }

    @Transactional(readOnly = true)
    public List<InventorySnapshotResponse> getSnapshots(
            Long organizationId,
            LocalDate startDate,
            LocalDate endDate,
            Long productId,
            String authenticatedEmail
    ) {
        authorizeRead(authenticatedEmail, organizationId);

        LocalDate resolvedEndDate = endDate != null ? endDate : LocalDate.now();
        LocalDate resolvedStartDate =
                startDate != null ? startDate : resolvedEndDate.minusDays(30);

        if (resolvedStartDate.isAfter(resolvedEndDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date cannot be after end date"
            );
        }

        if (productId != null && productId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product ID must be greater than zero"
            );
        }

        List<InventorySnapshot> snapshots = productId != null
                ? snapshotRepository
                        .findByOrganization_IdAndProduct_IdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                                organizationId,
                                productId,
                                resolvedStartDate,
                                resolvedEndDate
                        )
                : snapshotRepository
                        .findByOrganization_IdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                                organizationId,
                                resolvedStartDate,
                                resolvedEndDate
                        );

        return snapshots.stream()
                .map(InventorySnapshotResponse::from)
                .toList();
    }

    private User authorizeWrite(String authenticatedEmail, Long organizationId) {
        User user = authorizationService.getAuthenticatedUser(authenticatedEmail);

        if (user.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Platform administrators cannot modify organization inventory"
            );
        }

        authorizationService.requireAnyOrganizationCapability(
                authenticatedEmail,
                organizationId,
                OrganizationCapability.BUYER,
                OrganizationCapability.SUPPLIER
        );

        return user;
    }

    private void authorizeRead(String authenticatedEmail, Long organizationId) {
        if (organizationId == null || organizationId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid organization ID is required"
            );
        }

        User user = authorizationService.getAuthenticatedUser(authenticatedEmail);

        if (user.getRole() == UserRole.ADMIN) {
            if (!organizationRepository.existsById(organizationId)) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Organization not found"
                );
            }
            return;
        }

        authorizationService.requireAnyOrganizationCapability(
                authenticatedEmail,
                organizationId,
                OrganizationCapability.BUYER,
                OrganizationCapability.SUPPLIER
        );
    }

    private java.util.Optional<OrganizationInventory> getExistingInventoryForUpdate(
            Long organizationId,
            Long productId
    ) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        return inventoryRepository.findByOrganizationAndProductForUpdate(
                organizationId,
                productId
        );
    }

    private OrganizationInventory getOrCreateInventoryForUpdate(
            Long organizationId,
            Long productId
    ) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        return inventoryRepository
                .findByOrganizationAndProductForUpdate(organizationId, productId)
                .orElseGet(() -> {
                    Organization organization = organizationRepository
                            .findByIdForUpdate(organizationId)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Organization not found"
                            ));

                    return inventoryRepository
                            .findByOrganizationAndProductForUpdate(
                                    organizationId,
                                    productId
                            )
                            .orElseGet(() -> inventoryRepository.saveAndFlush(
                                    new OrganizationInventory(organization, product)
                            ));
                });
    }

    private BigDecimal calculateWeightedAverageCost(
            int previousOnHand,
            BigDecimal previousAverageUnitCost,
            int addedQuantity,
            BigDecimal incomingUnitCost
    ) {
        int newOnHand = previousOnHand + addedQuantity;

        if (previousOnHand == 0) {
            return incomingUnitCost.setScale(COST_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal existingValue = previousAverageUnitCost
                .multiply(BigDecimal.valueOf(previousOnHand));
        BigDecimal incomingValue = incomingUnitCost
                .multiply(BigDecimal.valueOf(addedQuantity));

        return existingValue.add(incomingValue)
                .divide(
                        BigDecimal.valueOf(newOnHand),
                        COST_SCALE,
                        RoundingMode.HALF_UP
                );
    }

    private Pageable buildInventoryPageable(
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        validatePagination(page, size);

        String resolvedSortProperty = sortBy == null
                ? null
                : INVENTORY_SORT_PROPERTY_MAP.get(sortBy);

        if (resolvedSortProperty == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field. Allowed fields: "
                            + INVENTORY_SORT_PROPERTY_MAP.keySet()
            );
        }

        Sort.Direction sortDirection = parseSortDirection(direction);

        return PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, resolvedSortProperty)
        );
    }

    private void validatePagination(int page, int size) {
        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page index cannot be negative"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and " + MAX_PAGE_SIZE
            );
        }
    }

    private Sort.Direction parseSortDirection(String direction) {
        try {
            return Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sort direction must be 'asc' or 'desc'"
            );
        }
    }

    private void validateDateTimeRange(
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date cannot be after end date"
            );
        }
    }

    private void validateQuantity(int quantity) {
        if (quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Inventory quantity must be greater than zero"
            );
        }
    }

    private void validateUnitCost(BigDecimal unitCost) {
        if (unitCost == null || unitCost.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unit cost cannot be negative"
            );
        }
    }

    private void recordTransaction(
            Organization organization,
            Product product,
            PurchaseOrder purchaseOrder,
            User performedBy,
            OrganizationInventoryTransactionType transactionType,
            int quantity,
            int previousOnHand,
            int newOnHand,
            int previousReserved,
            int newReserved,
            BigDecimal unitCost,
            BigDecimal totalCost,
            String reason
    ) {
        OrganizationInventoryTransaction transaction =
                new OrganizationInventoryTransaction(
                        organization,
                        product,
                        purchaseOrder,
                        performedBy,
                        transactionType,
                        quantity,
                        previousOnHand,
                        newOnHand,
                        previousReserved,
                        newReserved,
                        unitCost,
                        totalCost,
                        reason
                );

        transactionRepository.save(transaction);
    }
}
