package com.tradeflow.api.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/organization-inventory")
@Validated
public class OrganizationInventoryController {

    private final OrganizationInventoryService organizationInventoryService;

    public OrganizationInventoryController(
            OrganizationInventoryService organizationInventoryService
    ) {
        this.organizationInventoryService = organizationInventoryService;
    }

    @PostMapping("/stock-in")
    @ResponseStatus(HttpStatus.OK)
    public OrganizationInventoryResponse stockIn(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @Valid @RequestBody OrganizationStockInRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.stockIn(
                organizationId,
                request,
                jwt.getSubject()
        );
    }

    @PostMapping("/stock-out")
    @ResponseStatus(HttpStatus.OK)
    public OrganizationInventoryResponse stockOut(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @Valid @RequestBody OrganizationStockOutRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.stockOut(
                organizationId,
                request,
                jwt.getSubject()
        );
    }

    @PostMapping("/adjust")
    @ResponseStatus(HttpStatus.OK)
    public OrganizationInventoryResponse adjustStock(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @Valid @RequestBody OrganizationStockAdjustmentRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.adjustStock(
                organizationId,
                request,
                jwt.getSubject()
        );
    }

    @GetMapping
    public Page<OrganizationInventoryResponse> getInventoryItems(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getInventoryItems(
                organizationId,
                page,
                size,
                sortBy,
                direction,
                keyword,
                jwt.getSubject()
        );
    }

    @GetMapping("/low-stock")
    public Page<OrganizationLowStockProductResponse> getLowStockProducts(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "onHandQuantity") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getLowStockProducts(
                organizationId,
                page,
                size,
                sortBy,
                direction,
                status,
                jwt.getSubject()
        );
    }

    @GetMapping("/transactions")
    public Page<OrganizationInventoryTransactionResponse> getTransactionHistory(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false)
            OrganizationInventoryTransactionType transactionType,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime endDate,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getTransactionHistory(
                organizationId,
                page,
                size,
                sortBy,
                direction,
                productId,
                transactionType,
                startDate,
                endDate,
                jwt.getSubject()
        );
    }

    @GetMapping("/summary")
    public OrganizationInventorySummaryResponse getInventorySummary(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getInventorySummary(
                organizationId,
                jwt.getSubject()
        );
    }

    @GetMapping("/valuation")
    public OrganizationInventoryValuationResponse getInventoryValuation(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getInventoryValuation(
                organizationId,
                jwt.getSubject()
        );
    }

    @GetMapping("/analytics")
    public OrganizationInventoryMovementAnalyticsResponse getInventoryMovementAnalytics(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime endDate,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getInventoryMovementAnalytics(
                organizationId,
                startDate,
                endDate,
                jwt.getSubject()
        );
    }

    @GetMapping("/snapshots")
    public List<InventorySnapshotResponse> getSnapshots(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,
            @RequestParam(required = false) Long productId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return organizationInventoryService.getSnapshots(
                organizationId,
                startDate,
                endDate,
                productId,
                jwt.getSubject()
        );
    }
}
