package com.iscms.backend.inventory.transfer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "stock_transfer_items")
@NoArgsConstructor
public class StockTransferItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false)
    private StockTransfer transfer;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "source_location_id")
    private Long sourceLocationId;

    @Column(name = "dest_location_id")
    private Long destLocationId;

    @Column(name = "lot_number", length = 64)
    private String lotNumber;

    @Column(name = "requested_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal requestedQuantity;

    @Column(name = "shipped_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal shippedQuantity = BigDecimal.ZERO;

    @Column(name = "received_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedQuantity = BigDecimal.ZERO;

    @Column(name = "damaged_quantity", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedQuantity = BigDecimal.ZERO;

    public BigDecimal getRemainingToReceive() {
        return shippedQuantity.subtract(receivedQuantity).subtract(damagedQuantity);
    }
}
