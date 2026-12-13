package com.iscms.backend.inventory.transfer.repository;

import com.iscms.backend.inventory.transfer.entity.StockTransfer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long>, JpaSpecificationExecutor<StockTransfer> {

    @EntityGraph(attributePaths = "items")
    Optional<StockTransfer> findWithItemsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "items")
    @Query("SELECT st FROM StockTransfer st WHERE st.id = :id")
    Optional<StockTransfer> findByIdForUpdate(@Param("id") Long id);
}
