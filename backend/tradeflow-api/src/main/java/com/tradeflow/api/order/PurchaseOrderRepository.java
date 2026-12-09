package com.tradeflow.api.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository
        extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByOrderNumber(String orderNumber);

    Optional<PurchaseOrder> findByQuotation_Id(Long quotationId);

    List<PurchaseOrder> findByStatus(OrderStatus status);

    boolean existsByQuotation_Id(Long quotationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT po FROM PurchaseOrder po WHERE po.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT po
            FROM PurchaseOrder po
            WHERE (:status IS NULL OR po.status = :status)
              AND (
                  (:includeBuyer = true
                   AND po.quotation.procurementRequest.buyerOrganization.id = :organizationId)
                  OR
                  (:includeSupplier = true
                   AND po.quotation.supplier.organization.id = :organizationId)
              )
            ORDER BY po.createdAt DESC
            """)
    List<PurchaseOrder> findByOrganizationScope(
            @Param("organizationId") Long organizationId,
            @Param("includeBuyer") boolean includeBuyer,
            @Param("includeSupplier") boolean includeSupplier,
            @Param("status") OrderStatus status
    );

}
