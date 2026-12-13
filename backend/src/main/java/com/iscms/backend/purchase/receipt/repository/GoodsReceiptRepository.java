package com.iscms.backend.purchase.receipt.repository;

import com.iscms.backend.purchase.receipt.entity.GoodsReceipt;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long>, JpaSpecificationExecutor<GoodsReceipt> {

    @EntityGraph(attributePaths = "items")
    Optional<GoodsReceipt> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT gr FROM GoodsReceipt gr WHERE gr.id = :id")
    Optional<GoodsReceipt> findByIdForUpdate(@Param("id") Long id);

    boolean existsByPurchaseOrderId(Long purchaseOrderId);

    boolean existsByPurchaseOrderIdAndStatusNot(Long purchaseOrderId, GoodsReceiptStatus status);

    boolean existsByWarehouseIdAndStatusIn(Long warehouseId, Collection<GoodsReceiptStatus> statuses);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM GoodsReceiptItem i WHERE i.locationId = :locationId")
    boolean existsItemWithLocationId(@Param("locationId") Long locationId);
}
