package com.tradeflow.api.order;

import com.tradeflow.api.inventory.OrganizationInventory;
import com.tradeflow.api.inventory.OrganizationInventoryRepository;
import com.tradeflow.api.inventory.OrganizationInventoryTransaction;
import com.tradeflow.api.inventory.OrganizationInventoryTransactionRepository;
import com.tradeflow.api.inventory.OrganizationInventoryTransactionType;
import com.tradeflow.api.membership.MembershipCapability;
import com.tradeflow.api.membership.MembershipCapabilityRepository;
import com.tradeflow.api.membership.MembershipRole;
import com.tradeflow.api.membership.MembershipStatus;
import com.tradeflow.api.membership.OrganizationMembership;
import com.tradeflow.api.membership.OrganizationMembershipRepository;
import com.tradeflow.api.organization.Organization;
import com.tradeflow.api.organization.OrganizationCapability;
import com.tradeflow.api.organization.OrganizationCapabilityEntity;
import com.tradeflow.api.organization.OrganizationCapabilityRepository;
import com.tradeflow.api.organization.OrganizationRepository;
import com.tradeflow.api.product.Product;
import com.tradeflow.api.product.ProductRepository;
import com.tradeflow.api.procurement.ProcurementRequest;
import com.tradeflow.api.procurement.ProcurementRequestRepository;
import com.tradeflow.api.quotation.Quotation;
import com.tradeflow.api.quotation.QuotationRepository;
import com.tradeflow.api.supplier.Supplier;
import com.tradeflow.api.supplier.SupplierRepository;
import com.tradeflow.api.user.User;
import com.tradeflow.api.user.UserRepository;
import com.tradeflow.api.user.UserRole;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "JWT_SECRET=VGhpcy1pcy1hLXRlc3Qtc2VjcmV0LWtleS1mb3ItdHJhZGVmbG93"
})
@Testcontainers
class PurchaseOrderServiceIntegrationTest {

    @Container
    static final MySQLContainer<?> mysql =
            new MySQLContainer<>("mysql:8.0.36")
                    .withDatabaseName("tradeflow_test")
                    .withUsername("test")
                    .withPassword("test")
                    .withCommand("--log-bin-trust-function-creators=1");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add(
                "spring.datasource.driver-class-name",
                mysql::getDriverClassName
        );
    }

    @Autowired
    private PurchaseOrderService purchaseOrderService;

    @Autowired
    private PurchaseOrderRepository purchaseOrderRepository;

    @Autowired
    private OrganizationInventoryRepository organizationInventoryRepository;

    @Autowired
    private OrganizationInventoryTransactionRepository organizationInventoryTransactionRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProcurementRequestRepository procurementRequestRepository;

    @Autowired
    private QuotationRepository quotationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private MembershipCapabilityRepository membershipCapabilityRepository;

    @Autowired
    private OrganizationCapabilityRepository organizationCapabilityRepository;

    private record TestData(
            Long buyerOrganizationId,
            Long supplierOrganizationId,
            Long productId,
            Long orderId,
            String buyerEmail,
            String supplierEmail
    ) {
    }

    private TestData createTestData(int supplierOnHandQuantity) {
        String testId = String.valueOf(System.nanoTime());

        return transactionTemplate.execute(status -> {

            Organization buyer = new Organization();
            buyer.setName("Test Buyer");
            buyer.setBusinessEmail("buyer-" + testId + "@tradeflow.test");
            organizationRepository.saveAndFlush(buyer);

            Organization supplierOrganization = new Organization();
            supplierOrganization.setName("Test Supplier Organization");
            supplierOrganization.setBusinessEmail(
                    "supplier-org-" + testId + "@tradeflow.test"
            );
            organizationRepository.saveAndFlush(supplierOrganization);

            organizationCapabilityRepository.saveAndFlush(
                    new OrganizationCapabilityEntity(
                            buyer,
                            OrganizationCapability.BUYER
                    )
            );

            organizationCapabilityRepository.saveAndFlush(
                    new OrganizationCapabilityEntity(
                            supplierOrganization,
                            OrganizationCapability.SUPPLIER
                    )
            );

            String buyerEmail =
                    "buyer-user-" + testId + "@tradeflow.test";

            User buyerUser = userRepository.saveAndFlush(
                    new User(
                            "Test Buyer User",
                            buyerEmail,
                            "test-password-hash",
                            UserRole.BUYER
                    )
            );

            String supplierEmail =
                    "supplier-user-" + testId + "@tradeflow.test";

            User supplierUser = userRepository.saveAndFlush(
                    new User(
                            "Test Supplier User",
                            supplierEmail,
                            "test-password-hash",
                            UserRole.SUPPLIER
                    )
            );

            OrganizationMembership buyerMembership =
                    membershipRepository.saveAndFlush(
                            new OrganizationMembership(
                                    buyerUser,
                                    buyer,
                                    MembershipRole.MEMBER,
                                    MembershipStatus.ACTIVE,
                                    LocalDateTime.now()
                            )
                    );

            membershipCapabilityRepository.saveAndFlush(
                    new MembershipCapability(
                            buyerMembership,
                            OrganizationCapability.BUYER
                    )
            );

            OrganizationMembership supplierMembership =
                    membershipRepository.saveAndFlush(
                            new OrganizationMembership(
                                    supplierUser,
                                    supplierOrganization,
                                    MembershipRole.MEMBER,
                                    MembershipStatus.ACTIVE,
                                    LocalDateTime.now()
                            )
                    );

            membershipCapabilityRepository.saveAndFlush(
                    new MembershipCapability(
                            supplierMembership,
                            OrganizationCapability.SUPPLIER
                    )
            );

            Supplier supplier = new Supplier();
            supplier.setOrganization(supplierOrganization);
            supplier.setName("Test Supplier");
            supplier.setEmail("supplier-" + testId + "@tradeflow.test");
            supplierRepository.saveAndFlush(supplier);

            Product product = new Product();
            product.setName("Integration Test Product");
            product.setDescription("Purchase order integration test");
            product.setSku("TEST-" + testId);
            product.setUnitPrice(new BigDecimal("100.00"));
            product.setAvailableQuantity(0);
            product.setUnit("PIECE");
            productRepository.saveAndFlush(product);

            OrganizationInventory supplierInventory =
                    new OrganizationInventory(supplierOrganization, product);
            supplierInventory.setOnHandQuantity(supplierOnHandQuantity);
            supplierInventory.setReservedQuantity(0);
            supplierInventory.setAverageUnitCost(new BigDecimal("75.0000"));
            organizationInventoryRepository.saveAndFlush(supplierInventory);

            ProcurementRequest request = new ProcurementRequest(
                    buyer,
                    product,
                    80,
                    new BigDecimal("100.00"),
                    "Test delivery address",
                    LocalDate.now().plusDays(30)
            );
            procurementRequestRepository.saveAndFlush(request);

            Quotation quotation = new Quotation(
                    request,
                    supplier,
                    new BigDecimal("100.00"),
                    80,
                    LocalDate.now().plusDays(20)
            );
            quotation.accept();
            quotationRepository.saveAndFlush(quotation);

            PurchaseOrder order = new PurchaseOrder(
                    quotation,
                    "Test delivery address"
            );
            purchaseOrderRepository.saveAndFlush(order);

            return new TestData(
                    buyer.getId(),
                    supplierOrganization.getId(),
                    product.getId(),
                    order.getId(),
                    buyerEmail,
                    supplierEmail
            );
        });
    }

    @Test
    void confirmOrder_shouldReserveSupplierInventoryAndPersistConfirmedStatus() {

        TestData data = createTestData(100);

        PurchaseOrder confirmedOrder =
                purchaseOrderService.confirmOrder(
                        data.orderId(),
                        data.supplierEmail()
                );

        OrganizationInventory supplierInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.supplierOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        PurchaseOrder persistedOrder = purchaseOrderRepository
                .findById(data.orderId())
                .orElseThrow();

        assertEquals(OrderStatus.CONFIRMED, confirmedOrder.getStatus());
        assertEquals(OrderStatus.CONFIRMED, persistedOrder.getStatus());
        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(80, supplierInventory.getReservedQuantity());
    }

    @Test
    void shipAndDeliverOrder_shouldDispatchSupplierStockAndReceiveIntoBuyerInventory() {

        TestData data = createTestData(100);

        // Confirm order: onHand 100, reserved 0 -> 80 (available 20).
        purchaseOrderService.confirmOrder(
                data.orderId(),
                data.supplierEmail()
        );

        // Ship order: onHand 100 -> 20, reserved 80 -> 0.
        PurchaseOrder shippedOrder = purchaseOrderService.shipOrder(
                data.orderId(),
                data.supplierEmail()
        );

        OrganizationInventory supplierInventoryAfterShip =
                organizationInventoryRepository
                        .findByOrganization_IdAndProduct_Id(
                                data.supplierOrganizationId(),
                                data.productId()
                        )
                        .orElseThrow();

        assertEquals(OrderStatus.SHIPPED, shippedOrder.getStatus());
        assertEquals(20, supplierInventoryAfterShip.getOnHandQuantity());
        assertEquals(0, supplierInventoryAfterShip.getReservedQuantity());

        List<OrganizationInventoryTransaction> supplierTransactions =
                organizationInventoryTransactionRepository
                        .findByOrganization_IdAndPurchaseOrder_IdOrderByCreatedAtDesc(
                                data.supplierOrganizationId(),
                                data.orderId()
                        );

        OrganizationInventoryTransaction shipmentTransaction =
                supplierTransactions.stream()
                        .filter(transaction ->
                                transaction.getTransactionType()
                                        == OrganizationInventoryTransactionType.SHIPPED)
                        .findFirst()
                        .orElseThrow();

        assertEquals(80, shipmentTransaction.getQuantity());
        assertEquals(100, shipmentTransaction.getPreviousOnHand());
        assertEquals(20, shipmentTransaction.getNewOnHand());
        assertEquals(80, shipmentTransaction.getPreviousReserved());
        assertEquals(0, shipmentTransaction.getNewReserved());

        // Deliver order: buyer receives 80 units at agreed unit price 100.0000.
        PurchaseOrder deliveredOrder = purchaseOrderService.deliverOrder(
                data.orderId(),
                data.buyerEmail()
        );

        OrganizationInventory buyerInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.buyerOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        assertEquals(OrderStatus.DELIVERED, deliveredOrder.getStatus());
        assertEquals(80, buyerInventory.getOnHandQuantity());
        assertEquals(0, buyerInventory.getReservedQuantity());
        assertEquals(
                new BigDecimal("100.0000"),
                buyerInventory.getAverageUnitCost()
        );

        List<OrganizationInventoryTransaction> buyerTransactions =
                organizationInventoryTransactionRepository
                        .findByOrganization_IdAndPurchaseOrder_IdOrderByCreatedAtDesc(
                                data.buyerOrganizationId(),
                                data.orderId()
                        );

        assertEquals(1, buyerTransactions.size());
        assertEquals(
                OrganizationInventoryTransactionType.GRN_ACCEPTED,
                buyerTransactions.get(0).getTransactionType()
        );
        assertEquals(80, buyerTransactions.get(0).getQuantity());
    }

    @Test
    void cancelConfirmedOrder_shouldReleaseReservedInventoryAndPersistCancelledStatus() {

        TestData data = createTestData(100);

        purchaseOrderService.confirmOrder(
                data.orderId(),
                data.supplierEmail()
        );

        PurchaseOrder cancelledOrder =
                purchaseOrderService.cancelOrder(
                        data.orderId(),
                        data.buyerEmail()
                );

        OrganizationInventory supplierInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.supplierOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        PurchaseOrder persistedOrder = purchaseOrderRepository
                .findById(data.orderId())
                .orElseThrow();

        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());
        assertEquals(OrderStatus.CANCELLED, persistedOrder.getStatus());
        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(0, supplierInventory.getReservedQuantity());
    }

    @Test
    void confirmOrder_withInsufficientInventory_shouldNotChangeOrderOrInventory() {

        TestData data = createTestData(50);

        org.springframework.web.server.ResponseStatusException exception =
                assertThrows(
                        org.springframework.web.server.ResponseStatusException.class,
                        () -> purchaseOrderService.confirmOrder(
                                data.orderId(),
                                data.supplierEmail()
                        )
                );

        OrganizationInventory supplierInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.supplierOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        PurchaseOrder order = purchaseOrderRepository
                .findById(data.orderId())
                .orElseThrow();

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(50, supplierInventory.getOnHandQuantity());
        assertEquals(0, supplierInventory.getReservedQuantity());
        assertEquals(OrderStatus.CREATED, order.getStatus());
    }

    @Test
    void shipOrder_whenDatabaseUpdateFails_shouldRollbackShipmentTransaction() {

        TestData data = createTestData(100);

        purchaseOrderService.confirmOrder(
                data.orderId(),
                data.supplierEmail()
        );

        jdbcTemplate.execute("""
                CREATE TRIGGER test_fail_shipment_order_update
                BEFORE UPDATE ON purchase_orders
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Simulated shipment database failure'
                """);

        try {
            assertThrows(
                    RuntimeException.class,
                    () -> purchaseOrderService.shipOrder(
                            data.orderId(),
                            data.supplierEmail()
                    )
            );

        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS test_fail_shipment_order_update"
            );
        }

        OrganizationInventory supplierInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.supplierOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        PurchaseOrder order = purchaseOrderRepository
                .findById(data.orderId())
                .orElseThrow();

        List<OrganizationInventoryTransaction> transactions =
                organizationInventoryTransactionRepository
                        .findByOrganization_IdAndPurchaseOrder_IdOrderByCreatedAtDesc(
                                data.supplierOrganizationId(),
                                data.orderId()
                        );

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(80, supplierInventory.getReservedQuantity());

        assertTrue(
                transactions.stream().noneMatch(transaction ->
                        transaction.getTransactionType()
                                == OrganizationInventoryTransactionType.SHIPPED)
        );
    }

    @Test
    void cancelOrder_whenDatabaseUpdateFails_shouldRollbackInventoryRelease() {

        TestData data = createTestData(100);

        purchaseOrderService.confirmOrder(
                data.orderId(),
                data.supplierEmail()
        );

        jdbcTemplate.execute("""
                CREATE TRIGGER test_fail_order_update
                BEFORE UPDATE ON purchase_orders
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Simulated database failure'
                """);

        try {
            assertThrows(
                    RuntimeException.class,
                    () -> purchaseOrderService.cancelOrder(
                            data.orderId(),
                            data.buyerEmail()
                    )
            );

        } finally {
            jdbcTemplate.execute(
                    "DROP TRIGGER IF EXISTS test_fail_order_update"
            );
        }

        OrganizationInventory supplierInventory = organizationInventoryRepository
                .findByOrganization_IdAndProduct_Id(
                        data.supplierOrganizationId(),
                        data.productId()
                )
                .orElseThrow();

        PurchaseOrder order = purchaseOrderRepository
                .findById(data.orderId())
                .orElseThrow();

        assertEquals(100, supplierInventory.getOnHandQuantity());
        assertEquals(80, supplierInventory.getReservedQuantity());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }
}
