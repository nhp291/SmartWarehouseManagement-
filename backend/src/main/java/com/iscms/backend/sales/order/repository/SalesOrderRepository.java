package com.iscms.backend.sales.order.repository;

import com.iscms.backend.sales.order.entity.SalesOrder;
import com.iscms.backend.sales.order.entity.SalesOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long>, JpaSpecificationExecutor<SalesOrder> {

    @EntityGraph(attributePaths = "items")
    Optional<SalesOrder> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT so FROM SalesOrder so WHERE so.id = :id")
    Optional<SalesOrder> findByIdForUpdate(@Param("id") Long id);

    boolean existsByCustomerId(Long customerId);

    boolean existsByWarehouseIdAndStatusIn(Long warehouseId, Collection<SalesOrderStatus> statuses);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM SalesOrderItem i WHERE i.productId = :productId")
    boolean existsItemWithProductId(@Param("productId") Long productId);
}
