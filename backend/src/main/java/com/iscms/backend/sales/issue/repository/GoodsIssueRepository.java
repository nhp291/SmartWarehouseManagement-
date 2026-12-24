package com.iscms.backend.sales.issue.repository;

import com.iscms.backend.sales.issue.entity.GoodsIssue;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface GoodsIssueRepository extends JpaRepository<GoodsIssue, Long>, JpaSpecificationExecutor<GoodsIssue> {

    @EntityGraph(attributePaths = "items")
    Optional<GoodsIssue> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT gi FROM GoodsIssue gi WHERE gi.id = :id")
    Optional<GoodsIssue> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySalesOrderId(Long salesOrderId);

    boolean existsBySalesOrderIdAndStatusNot(Long salesOrderId, GoodsIssueStatus status);

    boolean existsByWarehouseIdAndStatusIn(Long warehouseId, Collection<GoodsIssueStatus> statuses);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM GoodsIssueItem i WHERE i.locationId = :locationId")
    boolean existsItemWithLocationId(@Param("locationId") Long locationId);
}
