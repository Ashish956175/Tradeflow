package com.tradeflow.api.inventory;

import jakarta.persistence.criteria.Expression;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

public final class OrganizationInventorySpecification {

    private OrganizationInventorySpecification() {
    }

    public static Specification<OrganizationInventory> hasOrganizationId(
            Long organizationId
    ) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(
                        root.get("organization").get("id"),
                        organizationId
                );
    }

    public static Specification<OrganizationInventory> hasKeyword(
            String keyword
    ) {
        return (root, query, criteriaBuilder) -> {
            if (keyword == null || keyword.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchKeyword =
                    "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";

            return criteriaBuilder.or(
                    criteriaBuilder.like(
                            criteriaBuilder.lower(root.get("product").get("name")),
                            searchKeyword
                    ),
                    criteriaBuilder.like(
                            criteriaBuilder.lower(root.get("product").get("sku")),
                            searchKeyword
                    )
            );
        };
    }

    public static Specification<OrganizationInventory> isLowStock() {
        return (root, query, criteriaBuilder) -> {
            Expression<Integer> availableQuantity = criteriaBuilder.diff(
                    root.get("onHandQuantity"),
                    root.get("reservedQuantity")
            );

            return criteriaBuilder.lessThanOrEqualTo(
                    availableQuantity,
                    root.get("product").get("lowStockThreshold")
            );
        };
    }

    public static Specification<OrganizationInventory> hasStockStatus(
            String status
    ) {
        return (root, query, criteriaBuilder) -> {
            if (status == null || status.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            Expression<Integer> availableQuantity = criteriaBuilder.diff(
                    root.get("onHandQuantity"),
                    root.get("reservedQuantity")
            );

            return switch (status.trim().toUpperCase(Locale.ROOT)) {
                case "OUT_OF_STOCK" ->
                        criteriaBuilder.equal(availableQuantity, 0);

                case "LOW_STOCK" ->
                        criteriaBuilder.and(
                                criteriaBuilder.greaterThan(availableQuantity, 0),
                                criteriaBuilder.lessThanOrEqualTo(
                                        availableQuantity,
                                        root.get("product").get("lowStockThreshold")
                                )
                        );

                default -> throw new IllegalArgumentException(
                        "Invalid stock status"
                );
            };
        };
    }
}
