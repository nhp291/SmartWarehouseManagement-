package com.iscms.backend.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Entity
@Immutable
@Table(name = "stock_movements")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "movement_code", nullable = false, unique = true, length = 64)
    private String movementCode;

    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private Long warehouseId;

    @Column(name = "location_id", updatable = false)
    private Long locationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, updatable = false, length = 30)
    private MovementType movementType;

    @Column(name = "reference_type", nullable = false, updatable = false, length = 40)
    private String referenceType;

    @Column(name = "reference_id", nullable = false, updatable = false)
    private Long referenceId;

    @Column(name = "reference_line_id", updatable = false)
    private Long referenceLineId;

    @Column(name = "reference_code", nullable = false, updatable = false, length = 64)
    private String referenceCode;

    @Column(name = "lot_number", updatable = false, length = 64)
    private String lotNumber;

    @Column(name = "expiry_date", updatable = false)
    private LocalDate expiryDate;

    @Column(name = "quantity_delta", nullable = false, updatable = false, precision = 15, scale = 3)
    private BigDecimal quantityDelta;

    @Column(name = "unit_cost", nullable = false, updatable = false, precision = 15, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "balance_before", nullable = false, updatable = false, precision = 15, scale = 3)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", nullable = false, updatable = false, precision = 15, scale = 3)
    private BigDecimal balanceAfter;

    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    @Column(name = "performed_by", nullable = false, updatable = false, length = 100)
    private String performedBy;

    @Column(name = "movement_at", nullable = false, updatable = false)
    private Instant movementAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
