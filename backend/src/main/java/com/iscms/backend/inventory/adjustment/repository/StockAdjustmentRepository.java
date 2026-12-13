package com.iscms.backend.inventory.adjustment.repository;

import com.iscms.backend.inventory.adjustment.entity.StockAdjustment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long>, JpaSpecificationExecutor<StockAdjustment> {

    @EntityGraph(attributePaths = "items")
    Optional<StockAdjustment> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.id = :id")
    Optional<StockAdjustment> findByIdForUpdate(@Param("id") Long id);
}
