package com.iscms.backend.purchase.order.repository;

import com.iscms.backend.purchase.order.entity.PurchaseOrder;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {

    @EntityGraph(attributePaths = "items")
    Optional<PurchaseOrder> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT po FROM PurchaseOrder po WHERE po.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySupplierId(Long supplierId);

    boolean existsByWarehouseIdAndStatusIn(Long warehouseId, Collection<PurchaseOrderStatus> statuses);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM PurchaseOrderItem i WHERE i.productId = :productId")
    boolean existsItemWithProductId(@Param("productId") Long productId);
}
