package com.iscms.backend.inventory.entity;

import com.iscms.backend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "stock_balances")
@NoArgsConstructor
public class StockBalance extends BaseEntity {

    @Column(name = "balance_key", nullable = false, unique = true, length = 120)
    private String balanceKey;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "location_id")
    private Long locationId;

    @Column(name = "lot_number", nullable = false, length = 64)
    private String lotNumber = "";

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "quantity_on_hand", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityOnHand = BigDecimal.ZERO;

    @Column(name = "quantity_reserved", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityReserved = BigDecimal.ZERO;

    @Column(name = "quantity_in_transit", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityInTransit = BigDecimal.ZERO;

    @Column(name = "average_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal averageUnitCost = BigDecimal.ZERO;

    @Column(name = "last_movement_at")
    private Instant lastMovementAt;

    public BigDecimal getQuantityAvailable() {
        return quantityOnHand.subtract(quantityReserved);
    }

    public static String buildKey(Long productId, Long warehouseId, Long locationId, String lotNumber) {
        String lot = lotNumber == null ? "" : lotNumber.trim();
        long loc = locationId == null ? 0L : locationId;
        return productId + ":" + warehouseId + ":" + loc + ":" + lot;
    }
}
