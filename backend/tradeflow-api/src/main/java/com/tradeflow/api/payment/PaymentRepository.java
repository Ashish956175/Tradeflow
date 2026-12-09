package com.tradeflow.api.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPurchaseOrder_Id(Long purchaseOrderId);

    List<Payment> findByStatus(PaymentStatus status);

    boolean existsByPurchaseOrder_Id(Long purchaseOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :paymentId")
    Optional<Payment> findByIdForUpdate(
            @Param("paymentId") Long paymentId
    );

    @Query("""
            SELECT p
            FROM Payment p
            WHERE (:status IS NULL OR p.status = :status)
              AND (
                  (:includeBuyer = true
                   AND p.purchaseOrder.quotation.procurementRequest.buyerOrganization.id = :organizationId)
                  OR
                  (:includeSupplier = true
                   AND p.purchaseOrder.quotation.supplier.organization.id = :organizationId)
              )
            ORDER BY p.createdAt DESC
            """)
    List<Payment> findByOrganizationScope(
            @Param("organizationId") Long organizationId,
            @Param("includeBuyer") boolean includeBuyer,
            @Param("includeSupplier") boolean includeSupplier,
            @Param("status") PaymentStatus status
    );
}