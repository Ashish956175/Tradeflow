package com.tradeflow.api.shipment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findByPurchaseOrder_Id(Long purchaseOrderId);

    Optional<Shipment> findByTrackingNumber(String trackingNumber);

    List<Shipment> findByStatus(ShipmentStatus status);

    boolean existsByPurchaseOrder_Id(Long purchaseOrderId);

    boolean existsByTrackingNumber(String trackingNumber);

    @Query("""
            SELECT s
            FROM Shipment s
            WHERE (:status IS NULL OR s.status = :status)
              AND (
                  (:includeBuyer = true
                   AND s.purchaseOrder.quotation.procurementRequest.buyerOrganization.id = :organizationId)
                  OR
                  (:includeSupplier = true
                   AND s.purchaseOrder.quotation.supplier.organization.id = :organizationId)
              )
            ORDER BY s.createdAt DESC
            """)
    List<Shipment> findByOrganizationScope(
            @Param("organizationId") Long organizationId,
            @Param("includeBuyer") boolean includeBuyer,
            @Param("includeSupplier") boolean includeSupplier,
            @Param("status") ShipmentStatus status
    );
}