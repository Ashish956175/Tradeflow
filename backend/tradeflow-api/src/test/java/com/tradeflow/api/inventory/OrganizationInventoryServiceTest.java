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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationInventoryServiceTest {

    private static final Long ORG_ID = 10L;
    private static final Long PRODUCT_ID = 20L;
    private static final String MEMBER_EMAIL = "member@tradeflow.test";
    private static final String ADMIN_EMAIL = "admin@tradeflow.test";

    @Mock
    private OrganizationInventoryRepository inventoryRepository;

    @Mock
    private OrganizationInventoryTransactionRepository transactionRepository;

    @Mock
    private InventorySnapshotRepository snapshotRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private MembershipAuthorizationService authorizationService;

    @InjectMocks
    private OrganizationInventoryService service;

    private User member;
    private User admin;
    private Organization organization;
    private Product product;

    @BeforeEach
    void setUp() {
        member = mock(User.class);
        admin = mock(User.class);
        organization = mock(Organization.class);
        product = mock(Product.class);

        lenient().when(member.getId()).thenReturn(1L);
        lenient().when(member.getRole()).thenReturn(UserRole.SUPPLIER);
        lenient().when(admin.getRole()).thenReturn(UserRole.ADMIN);

        lenient().when(organization.getId()).thenReturn(ORG_ID);
        lenient().when(product.getId()).thenReturn(PRODUCT_ID);
        lenient().when(product.getName()).thenReturn("Safety Gloves");
        lenient().when(product.getSku()).thenReturn("TF-GLOVE-01");
        lenient().when(product.getUnit()).thenReturn("PAIR");
        lenient().when(product.getLowStockThreshold()).thenReturn(10);
    }

    private void authorizeMember() {
        when(authorizationService.getAuthenticatedUser(MEMBER_EMAIL))
                .thenReturn(member);
        when(authorizationService.requireAnyOrganizationCapability(
                MEMBER_EMAIL,
                ORG_ID,
                OrganizationCapability.BUYER,
                OrganizationCapability.SUPPLIER
        )).thenReturn(null);
    }

    private void authenticateAdmin() {
        when(authorizationService.getAuthenticatedUser(ADMIN_EMAIL))
                .thenReturn(admin);
    }

    @Test
    void stockIn_shouldInitializeInventoryAndCalculateWeightedAverageCost() {
        authorizeMember();
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        OrganizationInventory existing = new OrganizationInventory(organization, product);
        existing.setOnHandQuantity(100);
        existing.setReservedQuantity(20);
        existing.setAverageUnitCost(new BigDecimal("10.0000"));

        when(inventoryRepository.findByOrganizationAndProductForUpdate(ORG_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existing));
        when(inventoryRepository.save(existing)).thenReturn(existing);

        OrganizationStockInRequest request = new OrganizationStockInRequest(
                PRODUCT_ID,
                50,
                new BigDecimal("16.0000"),
                "Supplier restock"
        );

        OrganizationInventoryResponse response =
                service.stockIn(ORG_ID, request, MEMBER_EMAIL);

        assertEquals(150, response.onHandQuantity());
        assertEquals(20, response.reservedQuantity());
        assertEquals(130, response.availableQuantity());
        // (100 * 10 + 50 * 16) / 150 = 1800 / 150 = 12.0000
        assertEquals(new BigDecimal("12.0000"), response.averageUnitCost());

        ArgumentCaptor<OrganizationInventoryTransaction> txCaptor =
                ArgumentCaptor.forClass(OrganizationInventoryTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());

        OrganizationInventoryTransaction tx = txCaptor.getValue();
        assertEquals(OrganizationInventoryTransactionType.STOCK_IN, tx.getTransactionType());
        assertEquals(50, tx.getQuantity());
        assertEquals(100, tx.getPreviousOnHand());
        assertEquals(150, tx.getNewOnHand());
        assertEquals(new BigDecimal("16.0000"), tx.getUnitCost());
        assertEquals(new BigDecimal("800.0000"), tx.getTotalCost());
    }

    @Test
    void stockIn_shouldRejectPlatformAdmin() {
        authenticateAdmin();

        OrganizationStockInRequest request = new OrganizationStockInRequest(
                PRODUCT_ID,
                10,
                new BigDecimal("12.0000"),
                "Attempt"
        );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.stockIn(ORG_ID, request, ADMIN_EMAIL)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void stockOut_shouldRejectWhenRequestedQuantityExceedsAvailable() {
        authorizeMember();
        when(productRepository.existsById(PRODUCT_ID)).thenReturn(true);

        OrganizationInventory existing = new OrganizationInventory(organization, product);
        existing.setOnHandQuantity(50);
        existing.setReservedQuantity(40);
        existing.setAverageUnitCost(new BigDecimal("10.0000"));

        when(inventoryRepository.findByOrganizationAndProductForUpdate(ORG_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existing));

        OrganizationStockOutRequest request = new OrganizationStockOutRequest(
                PRODUCT_ID,
                15,
                StockOutPurpose.DAMAGE,
                "Damaged batch"
        );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.stockOut(ORG_ID, request, MEMBER_EMAIL)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(inventoryRepository, never()).save(any());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void stockOut_shouldDeductOnHandAndRecordPurposeInTransaction() {
        authorizeMember();
        when(productRepository.existsById(PRODUCT_ID)).thenReturn(true);

        OrganizationInventory existing = new OrganizationInventory(organization, product);
        existing.setOnHandQuantity(50);
        existing.setReservedQuantity(10);
        existing.setAverageUnitCost(new BigDecimal("12.5000"));

        when(inventoryRepository.findByOrganizationAndProductForUpdate(ORG_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existing));
        when(inventoryRepository.save(existing)).thenReturn(existing);

        OrganizationStockOutRequest request = new OrganizationStockOutRequest(
                PRODUCT_ID,
                20,
                StockOutPurpose.INTERNAL_USE,
                "Warehouse use"
        );

        OrganizationInventoryResponse response =
                service.stockOut(ORG_ID, request, MEMBER_EMAIL);

        assertEquals(30, response.onHandQuantity());
        assertEquals(20, response.availableQuantity());

        ArgumentCaptor<OrganizationInventoryTransaction> txCaptor =
                ArgumentCaptor.forClass(OrganizationInventoryTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());

        assertEquals(
                "INTERNAL_USE: Warehouse use",
                txCaptor.getValue().getReason()
        );
        assertEquals(new BigDecimal("250.0000"), txCaptor.getValue().getTotalCost());
    }

    @Test
    void adjustStock_shouldRejectReducingBelowReservedQuantity() {
        authorizeMember();
        when(productRepository.existsById(PRODUCT_ID)).thenReturn(true);

        OrganizationInventory existing = new OrganizationInventory(organization, product);
        existing.setOnHandQuantity(50);
        existing.setReservedQuantity(30);

        when(inventoryRepository.findByOrganizationAndProductForUpdate(ORG_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existing));

        OrganizationStockAdjustmentRequest request =
                new OrganizationStockAdjustmentRequest(
                        PRODUCT_ID,
                        -25,
                        null,
                        "Cycle count mismatch"
                );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.adjustStock(ORG_ID, request, MEMBER_EMAIL)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void reserveReleaseShipAndGrnLifecycle_shouldUpdateBalancesAndCostsCorrectly() {
        PurchaseOrder order = mock(PurchaseOrder.class);
        when(order.getOrderNumber()).thenReturn("TF-ABC123");

        OrganizationInventory supplierInventory =
                new OrganizationInventory(organization, product);
        supplierInventory.setOnHandQuantity(100);
        supplierInventory.setReservedQuantity(0);
        supplierInventory.setAverageUnitCost(new BigDecimal("50.0000"));

        when(inventoryRepository.findByOrganizationAndProductForUpdate(ORG_ID, PRODUCT_ID))
                .thenReturn(Optional.of(supplierInventory));
        when(inventoryRepository.save(any(OrganizationInventory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Reserve 30 -> onHand 100, reserved 30
        service.reserveForOrder(ORG_ID, PRODUCT_ID, 30, member, order);
        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(30, supplierInventory.getReservedQuantity());

        // Release 10 -> onHand 100, reserved 20
        service.releaseForOrder(ORG_ID, PRODUCT_ID, 10, member, order);
        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(20, supplierInventory.getReservedQuantity());

        // Ship 20 -> onHand 80, reserved 0
        service.recordShipmentForOrder(ORG_ID, PRODUCT_ID, 20, member, order);
        assertEquals(80, supplierInventory.getOnHandQuantity());
        assertEquals(0, supplierInventory.getReservedQuantity());

        // Buyer GRN acceptance -> creates/updates buyer org inventory
        Long buyerOrgId = 99L;
        Organization buyerOrg = mock(Organization.class);
        OrganizationInventory buyerInventory =
                new OrganizationInventory(buyerOrg, product);
        buyerInventory.setOnHandQuantity(20);
        buyerInventory.setAverageUnitCost(new BigDecimal("40.0000"));

        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByOrganizationAndProductForUpdate(buyerOrgId, PRODUCT_ID))
                .thenReturn(Optional.of(buyerInventory));

        service.recordGoodsReceivedForOrder(
                buyerOrgId,
                PRODUCT_ID,
                20,
                new BigDecimal("60.00"),
                member,
                order
        );

        assertEquals(40, buyerInventory.getOnHandQuantity());
        assertEquals(new BigDecimal("50.0000"), buyerInventory.getAverageUnitCost());
        verify(transactionRepository, times(4)).save(any(OrganizationInventoryTransaction.class));
    }

    @Test
    void getLowStockProducts_shouldRejectInvalidStatus() {
        authorizeMember();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.getLowStockProducts(
                        ORG_ID, 0, 10, "onHandQuantity", "asc", "UNKNOWN", MEMBER_EMAIL
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void getInventoryValuation_shouldCalculateAverageUnitValue() {
        authenticateAdmin();
        when(organizationRepository.existsById(ORG_ID)).thenReturn(true);

        OrganizationInventoryValuationProjection projection =
                mock(OrganizationInventoryValuationProjection.class);
        when(projection.getTotalProducts()).thenReturn(3L);
        when(projection.getTotalInventoryUnits()).thenReturn(40L);
        when(projection.getTotalInventoryValue()).thenReturn(new BigDecimal("1000.0000"));

        when(inventoryRepository.getOrganizationInventoryValuation(ORG_ID))
                .thenReturn(projection);

        OrganizationInventoryValuationResponse response =
                service.getInventoryValuation(ORG_ID, ADMIN_EMAIL);

        assertEquals(3L, response.totalProducts());
        assertEquals(40L, response.totalInventoryUnits());
        assertEquals(new BigDecimal("1000.0000"), response.totalInventoryValue());
        assertEquals(new BigDecimal("25.0000"), response.averageUnitValue());
    }

    @Test
    void getInventoryMovementAnalytics_shouldComputeNetMovementIncludingGrnAndShipped() {
        authorizeMember();

        OrganizationInventoryMovementAnalyticsProjection projection =
                mock(OrganizationInventoryMovementAnalyticsProjection.class);
        when(projection.getTotalStockIn()).thenReturn(100L);
        when(projection.getTotalGoodsReceived()).thenReturn(40L);
        when(projection.getTotalStockOut()).thenReturn(25L);
        when(projection.getTotalShipped()).thenReturn(35L);
        when(projection.getAdjustmentIncrease()).thenReturn(10L);
        when(projection.getAdjustmentDecrease()).thenReturn(5L);
        when(projection.getTotalTransactions()).thenReturn(6L);

        when(transactionRepository.getOrganizationInventoryMovementAnalytics(
                ORG_ID, null, null
        )).thenReturn(projection);

        OrganizationInventoryMovementAnalyticsResponse response =
                service.getInventoryMovementAnalytics(ORG_ID, null, null, MEMBER_EMAIL);

        // 100 + 40 - 25 - 35 + 10 - 5 = 85
        assertEquals(85L, response.netInventoryMovement());
        assertEquals(6L, response.totalTransactions());
    }

    @Test
    void getSnapshots_shouldReturnSnapshotsForOrganizationAndDateRange() {
        authorizeMember();

        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 15);
        InventorySnapshot snapshot = new InventorySnapshot(
                organization,
                product,
                LocalDate.of(2026, 11, 10),
                50,
                10,
                new BigDecimal("12.0000"),
                new BigDecimal("600.0000")
        );

        when(snapshotRepository
                .findByOrganization_IdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                        ORG_ID, start, end
                )).thenReturn(List.of(snapshot));

        List<InventorySnapshotResponse> responses =
                service.getSnapshots(ORG_ID, start, end, null, MEMBER_EMAIL);

        assertEquals(1, responses.size());
        assertEquals(40, responses.get(0).availableQuantity());
        assertEquals(new BigDecimal("600.0000"), responses.get(0).inventoryValue());
    }

    @Test
    void getInventoryItems_shouldReturnPagedItems() {
        authorizeMember();

        OrganizationInventory item = new OrganizationInventory(organization, product);
        item.setOnHandQuantity(25);
        item.setReservedQuantity(5);
        item.setAverageUnitCost(new BigDecimal("10.0000"));

        Page<OrganizationInventory> page = new PageImpl<>(
                List.of(item),
                PageRequest.of(0, 10),
                1
        );

        when(inventoryRepository.findAll(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(page);

        Page<OrganizationInventoryResponse> result = service.getInventoryItems(
                ORG_ID, 0, 10, "productName", "asc", "Gloves", MEMBER_EMAIL
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(20, result.getContent().get(0).availableQuantity());
    }
}
