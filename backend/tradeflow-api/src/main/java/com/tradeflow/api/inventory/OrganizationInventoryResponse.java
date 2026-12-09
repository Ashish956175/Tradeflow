package com.tradeflow.api.inventory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public record OrganizationInventoryResponse(
        Long id,
        Long organizationId,
        Long productId,
        String productName,
        String productSku,
        String unit,
        Integer onHandQuantity,
        Integer reservedQuantity,
        Integer availableQuantity,
        Integer lowStockThreshold,
        BigDecimal averageUnitCost,
        BigDecimal totalValue,
        LocalDateTime updatedAt
) {

    private static final int COST_SCALE = 4;

    public static OrganizationInventoryResponse from(
            OrganizationInventory inventory
    ) {
        int onHand = inventory.getOnHandQuantity();
        int reserved = inventory.getReservedQuantity();
        int available = onHand - reserved;
        BigDecimal averageUnitCost = inventory.getAverageUnitCost()
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalValue = averageUnitCost
                .multiply(BigDecimal.valueOf(onHand))
                .setScale(COST_SCALE, RoundingMode.HALF_UP);

        return new OrganizationInventoryResponse(
                inventory.getId(),
                inventory.getOrganization().getId(),
                inventory.getProduct().getId(),
                inventory.getProduct().getName(),
                inventory.getProduct().getSku(),
                inventory.getProduct().getUnit(),
                onHand,
                reserved,
                available,
                inventory.getProduct().getLowStockThreshold(),
                averageUnitCost,
                totalValue,
                inventory.getUpdatedAt()
        );
    }
}
