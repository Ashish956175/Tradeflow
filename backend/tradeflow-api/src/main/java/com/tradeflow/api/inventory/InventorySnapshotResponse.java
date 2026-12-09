package com.tradeflow.api.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record InventorySnapshotResponse(
        Long id,
        Long organizationId,
        Long productId,
        String productName,
        String productSku,
        LocalDate snapshotDate,
        Integer onHandQuantity,
        Integer reservedQuantity,
        Integer availableQuantity,
        BigDecimal averageUnitCost,
        BigDecimal inventoryValue,
        LocalDateTime createdAt
) {

    public static InventorySnapshotResponse from(InventorySnapshot snapshot) {
        int availableQuantity =
                snapshot.getOnHandQuantity() - snapshot.getReservedQuantity();

        return new InventorySnapshotResponse(
                snapshot.getId(),
                snapshot.getOrganization().getId(),
                snapshot.getProduct().getId(),
                snapshot.getProduct().getName(),
                snapshot.getProduct().getSku(),
                snapshot.getSnapshotDate(),
                snapshot.getOnHandQuantity(),
                snapshot.getReservedQuantity(),
                availableQuantity,
                snapshot.getAverageUnitCost(),
                snapshot.getInventoryValue(),
                snapshot.getCreatedAt()
        );
    }
}
