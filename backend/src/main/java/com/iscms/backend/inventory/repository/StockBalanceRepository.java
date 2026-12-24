package com.iscms.backend.inventory.repository;

import com.iscms.backend.inventory.entity.StockBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockBalanceRepository extends JpaRepository<StockBalance, Long>, JpaSpecificationExecutor<StockBalance> {

    @Modifying
    @Query(value = """
            INSERT IGNORE INTO stock_balances
            (balance_key, product_id, warehouse_id, location_id, lot_number, expiry_date,
             quantity_on_hand, quantity_reserved, quantity_in_transit, average_unit_cost,
             created_at, created_by, updated_at, updated_by, version)
            VALUES (:balanceKey, :productId, :warehouseId, :locationId, :lotNumber, :expiryDate,
                    0.000, 0.000, 0.000, 0.00, UTC_TIMESTAMP(6), :actor, UTC_TIMESTAMP(6), :actor, 0)
            """, nativeQuery = true)
    void ensureBalanceRowExists(
            @Param("balanceKey") String balanceKey,
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("lotNumber") String lotNumber,
            @Param("expiryDate") LocalDate expiryDate,
            @Param("actor") String actor
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sb FROM StockBalance sb WHERE sb.balanceKey = :balanceKey")
    Optional<StockBalance> findByBalanceKeyForUpdate(@Param("balanceKey") String balanceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sb FROM StockBalance sb WHERE sb.productId = :productId AND sb.warehouseId = :warehouseId ORDER BY sb.id ASC")
    List<StockBalance> findByProductAndWarehouseForUpdate(
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId
    );

    List<StockBalance> findByProductId(Long productId);

    List<StockBalance> findByWarehouseId(Long warehouseId);

    List<StockBalance> findByExpiryDateIsNotNullAndExpiryDateLessThanEqualAndQuantityOnHandGreaterThan(
            LocalDate cutoffDate,
            BigDecimal minQty
    );

    boolean existsByProductId(Long productId);

    boolean existsByWarehouseId(Long warehouseId);

    boolean existsByLocationId(Long locationId);

    @Query("SELECT COALESCE(SUM(sb.quantityOnHand - sb.quantityReserved), 0) FROM StockBalance sb WHERE sb.productId = :productId AND sb.warehouseId = :warehouseId")
    BigDecimal sumAvailableByProductAndWarehouse(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);
}
