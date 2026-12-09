package com.tradeflow.api.inventory;

public record OrganizationLowStockProductResponse(
        Long productId,
        String productName,
        String sku,
        Integer onHandQuantity,
        Integer reservedQuantity,
        Integer availableQuantity,
        Integer lowStockThreshold,
        String unit,
        String status
) {

    public static OrganizationLowStockProductResponse from(
            OrganizationInventory inventory
    ) {
        int availableQuantity =
                inventory.getOnHandQuantity() - inventory.getReservedQuantity();

        String status = availableQuantity == 0
                ? "OUT_OF_STOCK"
                : "LOW_STOCK";

        return new OrganizationLowStockProductResponse(
                inventory.getProduct().getId(),
                inventory.getProduct().getName(),
                inventory.getProduct().getSku(),
                inventory.getOnHandQuantity(),
                inventory.getReservedQuantity(),
                availableQuantity,
                inventory.getProduct().getLowStockThreshold(),
                inventory.getProduct().getUnit(),
                status
        );
    }
}
